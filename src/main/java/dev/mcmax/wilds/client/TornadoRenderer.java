package dev.mcmax.wilds.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.mcmax.water.Field;
import java.util.Arrays;
import java.util.Comparator;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Next-gen ground-locked volumetric 3D Tornado & Waterspout renderer:
 * - Anchors solidly INTO the terrain (using 5-point minimum loaded heightmap OR distant SkylineMap elevation,
 *   sunk 4 blocks below touchdown so funnels NEVER hover over hills, slopes, or valleys).
 * - Automatically transforms into a foaming turquoise-white Marine Waterspout over oceans & lakes!
 * - Renders 240+ depth-sorted, rotating, upward-boiling volumetric cloud/debris puffs (zero flat polygon cones!),
 *   orbiting multi-vortex suction tendrils, a colossal rotating mesocyclone wall cloud, 40 tumbling 3D voxel
 *   debris chunks, and jagged 3D branching lightning bolts arcing out of the wall cloud.
 */
public final class TornadoRenderer {
    private static final Identifier WEATHER_FX = Identifier.of("mcmax2", "textures/environment/weather_fx.png");
    private static final int MAX_PUFFS = 320;

    private static final class VortexPuff {
        double rx, ry, rz; // Camera-relative position
        double distSq;
        float size, rollRad;
        float r, g, b, a;
        int sprite;

        void set(double rx, double ry, double rz, float size, float rollRad,
                 float r, float g, float b, float a, int sprite) {
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.distSq = rx * rx + ry * ry + rz * rz;
            this.size = size; this.rollRad = rollRad;
            this.r = r; this.g = g; this.b = b; this.a = a;
            this.sprite = sprite;
        }
    }

    private static final VortexPuff[] POOL = new VortexPuff[MAX_PUFFS];
    private static final VortexPuff[] ACTIVE = new VortexPuff[MAX_PUFFS];
    private static int puffCount = 0;
    private static final Comparator<VortexPuff> FAR_TO_NEAR = (a, b) -> Double.compare(b.distSq, a.distSq);

    // Debris cube palette (rich earthy soil, grass, dark oak timber, leafy canopy, weathered stone)
    private static final float[][] LAND_DEBRIS_COLORS = {
        {0.34f, 0.25f, 0.17f}, // Dirt
        {0.24f, 0.38f, 0.16f}, // Torn canopy leaves
        {0.44f, 0.33f, 0.21f}, // Splintered oak planks
        {0.38f, 0.39f, 0.40f}, // Cobble/gravel
        {0.22f, 0.30f, 0.14f}, // Pine needles / turf
    };
    private static final float[][] WATER_DEBRIS_COLORS = {
        {0.82f, 0.94f, 0.98f}, // Sea foam
        {0.42f, 0.72f, 0.84f}, // Ocean spray
        {0.92f, 0.98f, 1.00f}, // Whitecap mist
    };

    private static final BlockPos.Mutable WATER_PROBE = new BlockPos.Mutable();

    static {
        for (int i = 0; i < MAX_PUFFS; i++) POOL[i] = new VortexPuff();
    }

    private static void addPuff(double rx, double ry, double rz, float size, float rollRad,
                                float r, float g, float b, float a, int sprite) {
        if (puffCount >= MAX_PUFFS || a <= 0.01f) return;
        VortexPuff p = POOL[puffCount];
        p.set(rx, ry, rz, size, rollRad, r, g, b, a, sprite);
        ACTIVE[puffCount++] = p;
    }

    /**
     * Computes exact grounded touchdown Y across a 5-point cross around the tornado footprint so the funnel
     * NEVER hovers on hills, slopes, cliffs, or distant unloaded valleys.
     */
    public static double computeGroundedTouchdownY(ClientWorld world, double sx, double sz, double funnelR, double fallbackEyeY) {
        int tx = (int) Math.floor(sx), tz = (int) Math.floor(sz);
        int sampleR = Math.max(4, (int) Math.round(funnelR * 0.85));
        int bottomFloor = world.getBottomY() + 4;
        int minY = Integer.MAX_VALUE;
        int[][] offsets = {{0, 0}, {sampleR, 0}, {-sampleR, 0}, {0, sampleR}, {0, -sampleR}};
        for (int[] off : offsets) {
            int qx = tx + off[0], qz = tz + off[1];
            if (world.getChunkManager().isChunkLoaded(qx >> 4, qz >> 4)) {
                int solidTop = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, qx, qz);
                int surfTop = world.getTopY(Heightmap.Type.WORLD_SURFACE, qx, qz);
                int top = Math.max(solidTop, surfTop);
                // Ignore empty/uninitialized client chunks where getTopY() returns world.getBottomY() (-64)!
                if (top > bottomFloor && top < minY) minY = top;
            }
        }
        if (minY != Integer.MAX_VALUE) {
            // Sink 3.5 blocks BELOW the lowest real surface point so ground/water contact is 100% sealed on any slope!
            return Math.max(58.0, minY - 3.5);
        }
        double skyGround = MountainSky.sampleGroundY(sx, sz);
        if (!Double.isNaN(skyGround) && skyGround > bottomFloor) {
            return Math.max(58.0, skyGround - 3.5);
        }
        return Math.max(60.0, fallbackEyeY - 12.0);
    }

    private static boolean isOverWater(ClientWorld world, double sx, double sz, double groundTopY) {
        int tx = (int) Math.floor(sx), tz = (int) Math.floor(sz);
        if (!world.getChunkManager().isChunkLoaded(tx >> 4, tz >> 4)) {
            return groundTopY <= 60.5;
        }
        int surfY = world.getTopY(Heightmap.Type.WORLD_SURFACE, tx, tz);
        if (surfY <= world.getBottomY() + 4) {
            return groundTopY <= 60.5;
        }
        WATER_PROBE.set(tx, surfY - 1, tz);
        if (world.getFluidState(WATER_PROBE).getFluid() == Fluids.WATER) return true;
        WATER_PROBE.set(tx, surfY, tz);
        return world.getFluidState(WATER_PROBE).getFluid() == Fluids.WATER;
    }

    public static void render(WorldRenderContext context) {
        var frame = WildernessClient.frame();
        var client = MinecraftClient.getInstance();
        if (frame == null || client.world == null) return;
        Camera camera = context.camera();
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;

        Vec3d eye = camera.getPos();
        boolean any = false;
        for (var s : frame.storms()) {
            if (!s.isTornado()) continue;
            if (Math.hypot(s.x() - eye.x, s.z() - eye.z) <= 820.0) {
                any = true;
                break;
            }
        }
        if (!any) return;

        float delta = context.tickCounter().getTickDelta(false);
        double animTime = (client.world.getTime() + delta) * 0.05;
        float day = client.world.getSkyBrightness(delta);
        float globalFlash = WildernessClient.lightningFlash();
        double sunAngle = client.world.getSkyAngle(delta) * 2.0 * Math.PI;
        double sunDirX = -Math.sin(sunAngle);

        // Camera basis vectors for smooth 3D billboard puffs
        Quaternionf camRot = camera.getRotation();
        Vector3f camRight = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f camUp = new Vector3f(0, 1, 0).rotate(camRot);
        Matrix4f mat = context.matrixStack().peek().getPositionMatrix();

        puffCount = 0;

        for (var s : frame.storms()) {
            if (!s.isTornado()) continue;
            double dx = s.x() - eye.x;
            double dz = s.z() - eye.z;
            double dist = Math.hypot(dx, dz);
            if (dist > 820.0) continue;

            double funnelR = s.funnelRadius();
            // Sculpted real-world vortex scale: keeps an iconic crisp twisting stovepipe/wedge silhouette
            // (~5-6 blocks core radius, ~11-24 blocks wide funnel, ~46 blocks wall cloud) instead of a 370-block fog wall!
            double coreScale = Field.clamp(funnelR * 0.32, 2.8, 6.2);
            double baseY = computeGroundedTouchdownY(client.world, s.x(), s.z(), coreScale * 1.5, eye.y);
            boolean waterspout = isOverWater(client.world, s.x(), s.z(), baseY);
            double by = baseY - eye.y;
            double height = 136.0;
            float distFade = (float) Field.clamp(1.0 - Math.max(0.0, dist - 480.0) / 340.0, 0.0, 1.0);
            float strength = (float) Math.min(1.25, s.strength());

            // Internal mesocyclone lightning pulse illuminating wall cloud & upper funnel
            double boltWave = Math.sin(animTime * 3.8 + s.x() * 0.01) * Math.sin(animTime * 9.7 + s.z() * 0.01);
            float internalBolt = boltWave > 0.58 ? (float) Math.min(1.0, (boltWave - 0.58) / 0.30) * 0.90f : 0.0f;
            float boltLight = Math.max(globalFlash * 0.65f, internalBolt);
            float baseLight = 0.26f + 0.62f * day;

            // 1. Violent churning Ground Debris Bowl (warm earthy brown-charcoal over land, turquoise-white foam over ocean!)
            int bowlCount = 52;
            for (int i = 0; i < bowlCount; i++) {
                double u = Field.unit(1301, i, 1);
                double v = Field.unit(1307, i, 2);
                double climb = (u + animTime * (0.55 + 0.28 * v)) % 1.0;
                double t = climb * 0.14; // Ground contact zone: baseY .. baseY + 19
                double ang = v * Math.PI * 2.0 + animTime * (5.6 - 1.8 * climb) + climb * 5.0;
                double rad = coreScale * (0.55 + 1.85 * (1.0 - climb * 0.55) * (0.45 + 0.55 * Field.unit(1319, i, 3)));
                double ox = dx + bendX(t, animTime) * 0.60 + Math.cos(ang) * rad;
                double oz = dz + bendZ(t, animTime) * 0.60 + Math.sin(ang) * rad;
                double oy = by + 1.0 + climb * 18.0 + Field.unit(1321, i, 4) * 2.0;

                float sunSide = (float) Math.cos(ang) * (float) (Math.abs(sunDirX) < 0.25 ? 0.85 : Math.signum(sunDirX));
                float rimBoost = Math.max(0f, sunSide) * 0.28f;
                float puffR, puffG, puffB;
                int sprite;
                if (waterspout) {
                    puffR = Math.min(1f, baseLight * 0.68f + rimBoost + boltLight * 0.35f);
                    puffG = Math.min(1f, baseLight * 0.86f + rimBoost + boltLight * 0.38f);
                    puffB = Math.min(1f, baseLight * 0.94f + rimBoost + boltLight * 0.42f);
                    sprite = (i % 3 == 0) ? 7 : 6;
                } else {
                    float earthy = (float) (1.0 - climb * 0.60);
                    puffR = Math.min(1f, baseLight * (0.36f + 0.22f * earthy) + rimBoost * 0.55f + boltLight * 0.18f);
                    puffG = Math.min(1f, baseLight * (0.26f + 0.12f * earthy) + rimBoost * 0.42f + boltLight * 0.18f);
                    puffB = Math.min(1f, baseLight * (0.16f + 0.04f * earthy) + rimBoost * 0.30f + boltLight * 0.20f);
                    sprite = (i % 4 == 0) ? (i % 4) : 6;
                }
                float size = (float) (coreScale * (0.58 + 0.45 * (1.0 - climb * 0.35) + 0.18 * u));
                float alpha = (float) (0.88 * (1.0 - climb * 0.46) * distFade * Math.min(1f, strength));
                float roll = (float) (animTime * (i % 2 == 0 ? 1.9 : -1.7) + i * 0.73);
                addPuff(ox, oy, oz, size, roll, puffR, puffG, puffB, alpha, sprite);
            }

            // 2. Primary Sculpted S-Curve Volumetric Condensation Funnel (136 crisp, sharp billowing puffs!)
            int coreCount = 136;
            for (int i = 0; i < coreCount; i++) {
                double seedA = Field.unit(2111, i, 1);
                double seedB = Field.unit(2113, i, 2);
                double t = (i / (double) coreCount + animTime * (0.28 + 0.06 * seedA)) % 1.0;
                double funnelT = 0.010 + t * 0.95;
                double spineX = dx + bendX(funnelT, animTime);
                double spineZ = dz + bendZ(funnelT, animTime);
                double profileR = profileRadius(funnelT, coreScale);

                // Tight swirling double-helix condensation wall with unmistakable crisp silhouette
                double ang = (i * 2.39996) + animTime * (5.8 - 2.6 * funnelT) + funnelT * 11.5;
                double shellJitter = 0.32 + 0.68 * seedB;
                double rad = profileR * shellJitter;
                double ox = spineX + Math.cos(ang) * rad;
                double oz = spineZ + Math.sin(ang) * rad;
                double oy = by + funnelT * height;

                // Dramatic high-contrast lighting: menacing dark charcoal-slate core vs bright sunlit silver rim!
                float sunSide = (float) Math.cos(ang) * (float) (Math.abs(sunDirX) < 0.25 ? 0.85 : Math.signum(sunDirX));
                float coreShade = 0.14f + 0.10f * (1.0f - (float) funnelT * 0.35f);
                float rimLight = (float) Math.pow(Math.max(0.0, sunSide), 1.5) * 0.56f;
                float upperBolt = boltLight * (float) Field.clamp((funnelT - 0.30) / 0.70, 0.0, 1.0);
                float pr, pg, pb;
                if (waterspout) {
                    pr = Math.min(1f, baseLight * (coreShade * 1.4f + rimLight * 0.85f) + upperBolt * 0.45f);
                    pg = Math.min(1f, baseLight * (coreShade * 1.65f + rimLight * 0.95f) + upperBolt * 0.50f);
                    pb = Math.min(1f, baseLight * (coreShade * 1.80f + rimLight * 1.00f) + upperBolt * 0.58f);
                } else {
                    pr = Math.min(1f, baseLight * (coreShade * 0.86f + rimLight * 0.92f) + upperBolt * 0.45f);
                    pg = Math.min(1f, baseLight * (coreShade * 0.92f + rimLight * 0.96f) + upperBolt * 0.52f);
                    pb = Math.min(1f, baseLight * (coreShade * 1.02f + rimLight * 1.00f) + upperBolt * 0.62f);
                }

                // Crisp high-resolution puff radii (2.2..11 blocks MAX -> razor sharp billowing texture at 1080p!)
                float size = (float) Field.clamp(profileR * (0.62 + 0.24 * seedA), 2.2, 11.5);
                float alpha = (float) (0.94 * (1.0 - Math.max(0.0, funnelT - 0.88) * 1.5) * distFade * Math.min(1f, strength));
                float roll = (float) (animTime * (i % 2 == 0 ? 1.5 : -1.3) + seedB * 6.28);
                addPuff(ox, oy, oz, size, roll, pr, pg, pb, alpha, i % 4);
            }

            // 3. Orbiting Secondary Suction Sub-Vortices whipping around the base
            if (strength >= 0.70f && dist < 440.0) {
                for (int sv = 0; sv < 2; sv++) {
                    double orbitAng = animTime * 2.8 + sv * Math.PI;
                    double orbitR = coreScale * 1.65;
                    for (int k = 0; k < 14; k++) {
                        double kt = (k / 14.0 + animTime * 0.45) % 1.0;
                        double wy = by + kt * 42.0;
                        double localAng = orbitAng + kt * 5.2;
                        double wx = dx + bendX(kt * 0.3, animTime) + Math.cos(localAng) * orbitR * (1.0 - kt * 0.25);
                        double wz = dz + bendZ(kt * 0.3, animTime) + Math.sin(localAng) * orbitR * (1.0 - kt * 0.25);
                        float sz = (float) Math.max(1.5, coreScale * (0.34 + 0.22 * kt));
                        float a = (float) (0.70 * (1.0 - kt * 0.70) * distFade);
                        addPuff(wx, wy, wz, sz, (float) (animTime * 2.6 + k),
                            baseLight * 0.20f, baseLight * 0.22f, baseLight * 0.25f, a, (k + sv) % 4);
                    }
                }
            }

            // 4. Sculpted Rotating Supercell Mesocyclone Wall Cloud crowning the funnel (leaves open sky on left/right!)
            int wallCount = 54;
            double topX = dx + bendX(0.96, animTime);
            double topZ = dz + bendZ(0.96, animTime);
            for (int i = 0; i < wallCount; i++) {
                int tier = i % 3; // 0 = dark lowered collar, 1 = mid striated mesocyclone, 2 = upper shelf cap
                double frac = (i / 3) / (double) (wallCount / 3);
                double ang = frac * Math.PI * 2.0 + animTime * (1.15 - tier * 0.28) + tier * 1.05;
                double tierR = coreScale * (tier == 0 ? 3.2 : (tier == 1 ? 5.6 : 8.2)) * (0.88 + 0.24 * Field.unit(3311, i, tier));
                double wx = topX + Math.cos(ang) * tierR;
                double wz = topZ + Math.sin(ang) * tierR;
                double wy = by + height - 6.0 + tier * 9.5 + Field.unit(3313, i, tier) * 4.0;
                float size = (float) (coreScale * (tier == 0 ? 1.65 : (tier == 1 ? 2.25 : 2.95)));

                float shade = tier == 0 ? 0.16f : (tier == 1 ? 0.26f : 0.42f);
                float pr = Math.min(1f, baseLight * shade * 0.84f + boltLight * (tier == 0 ? 0.62f : 0.40f));
                float pg = Math.min(1f, baseLight * shade * 0.94f + boltLight * (tier == 0 ? 0.68f : 0.44f));
                float pb = Math.min(1f, baseLight * shade * 0.96f + boltLight * (tier == 0 ? 0.78f : 0.52f));
                float a = (tier == 2 ? 0.78f : 0.92f) * distFade;
                addPuff(wx, wy, wz, size, (float) (animTime * 0.45 + i), pr, pg, pb, a, i % 4);
            }
        }

        // Draw all volumetric puffs sorted back-to-front in a single batched draw call!
        // Push shader fog past the tornado distance while drawing volumetric puffs/debris so Iris/Vanilla fog
        // never washes soft feathered billboard edges into flat fog-colored rectangles!
        float prevFogStart = RenderSystem.getShaderFogStart();
        float prevFogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Math.max(prevFogStart, 360f));
        RenderSystem.setShaderFogEnd(Math.max(prevFogEnd, 820f));
        try {
        if (puffCount > 0) {
            Arrays.sort(ACTIVE, 0, puffCount, FAR_TO_NEAR);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
            RenderSystem.setShaderTexture(0, WEATHER_FX);
            try {
                var buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
                for (int i = 0; i < puffCount; i++) {
                    emitBillboard(buf, mat, ACTIVE[i], camRight, camUp);
                }
                var built = buf.endNullable();
                if (built != null) BufferRenderer.drawWithGlobalProgram(built);
            } finally {
                RenderSystem.depthMask(true);
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
            }
        }

        // Draw 3D tumbling flying voxel debris chunks + jagged branching tornado lightning bolts!
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        try {
            var debrisBuf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (var s : frame.storms()) {
                if (!s.isTornado()) continue;
                double dx = s.x() - eye.x, dz = s.z() - eye.z;
                double dist = Math.hypot(dx, dz);
                if (dist > 340.0) continue;
                double coreScale = Field.clamp(s.funnelRadius() * 0.32, 2.8, 6.2);
                double baseY = computeGroundedTouchdownY(client.world, s.x(), s.z(), coreScale * 1.5, eye.y);
                boolean waterspout = isOverWater(client.world, s.x(), s.z(), baseY);
                float distFade = (float) Field.clamp(1.0 - Math.max(0.0, dist - 220.0) / 140.0, 0.0, 1.0);
                float light = 0.32f + 0.65f * day;
                emitTumblingDebris(debrisBuf, mat, dx, baseY - eye.y, dz, coreScale, animTime, waterspout, light, distFade);
            }
            var builtDebris = debrisBuf.endNullable();
            if (builtDebris != null) BufferRenderer.drawWithGlobalProgram(builtDebris);

            // Additive 3D jagged lightning arcs flashing from the rotating wall cloud!
            RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            var boltBuf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (var s : frame.storms()) {
                if (!s.isTornado()) continue;
                double dx = s.x() - eye.x, dz = s.z() - eye.z;
                if (Math.hypot(dx, dz) > 650.0) continue;
                double boltWave = Math.sin(animTime * 3.8 + s.x() * 0.01) * Math.sin(animTime * 9.7 + s.z() * 0.01);
                if (boltWave <= 0.58) continue;
                float intensity = (float) Math.min(1.0, (boltWave - 0.58) / 0.30);
                double coreScale = Field.clamp(s.funnelRadius() * 0.32, 2.8, 6.2);
                double baseY = computeGroundedTouchdownY(client.world, s.x(), s.z(), coreScale * 1.5, eye.y);
                long boltSeed = (long) Math.floor(animTime * 2.2) * 31337L + (long) s.x();
                double ang = Field.unit(boltSeed, 1, 2) * Math.PI * 2.0;
                double bx = dx + Math.cos(ang) * coreScale * 4.5;
                double bz = dz + Math.sin(ang) * coreScale * 4.5;
                emitLightningBolt(boltBuf, mat, bx, baseY - eye.y + 132.0, bz,
                    dx + Math.cos(ang) * coreScale * 2.6, baseY - eye.y + 4.0, dz + Math.sin(ang) * coreScale * 2.6,
                    camRight, boltSeed, intensity);
            }
            var builtBolts = boltBuf.endNullable();
            if (builtBolts != null) BufferRenderer.drawWithGlobalProgram(builtBolts);
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
        } finally {
            RenderSystem.setShaderFogStart(prevFogStart);
            RenderSystem.setShaderFogEnd(prevFogEnd);
        }
    }

    private static void emitBillboard(BufferBuilder b, Matrix4f m, VortexPuff p, Vector3f camRight, Vector3f camUp) {
        float cos = (float) Math.cos(p.rollRad), sin = (float) Math.sin(p.rollRad);
        float rx = (camRight.x * cos - camUp.x * sin) * p.size;
        float ry = (camRight.y * cos - camUp.y * sin) * p.size;
        float rz = (camRight.z * cos - camUp.z * sin) * p.size;
        float ux = (camRight.x * sin + camUp.x * cos) * p.size;
        float uy = (camRight.y * sin + camUp.y * cos) * p.size;
        float uz = (camRight.z * sin + camUp.z * cos) * p.size;

        int col = p.sprite & 3;
        int row = (p.sprite >> 2) & 1;
        float u0 = (col + 0.004f) * 0.25f;
        float u1 = (col + 0.996f) * 0.25f;
        float v0 = (row + 0.004f) * 0.50f;
        float v1 = (row + 0.996f) * 0.50f;

        float x = (float) p.rx, y = (float) p.ry, z = (float) p.rz;
        b.vertex(m, x - rx + ux, y - ry + uy, z - rz + uz).texture(u0, v0).color(p.r, p.g, p.b, p.a);
        b.vertex(m, x + rx + ux, y + ry + uy, z + rz + uz).texture(u1, v0).color(p.r, p.g, p.b, p.a);
        b.vertex(m, x + rx - ux, y + ry - uy, z + rz - uz).texture(u1, v1).color(p.r, p.g, p.b, p.a);
        b.vertex(m, x - rx - ux, y - ry - uy, z - rz - uz).texture(u0, v1).color(p.r, p.g, p.b, p.a);
    }

    private static void emitTumblingDebris(BufferBuilder b, Matrix4f m, double cx, double by, double cz,
                                           double funnelR, double animTime, boolean waterspout, float light, float distFade) {
        float[][] palette = waterspout ? WATER_DEBRIS_COLORS : LAND_DEBRIS_COLORS;
        int count = 68;
        for (int i = 0; i < count; i++) {
            double u = Field.unit(7703, i, 1);
            double v = Field.unit(7717, i, 2);
            double climb = (u + animTime * (0.28 + 0.16 * v)) % 1.0;
            double t = climb * 0.56;
            double ang = v * Math.PI * 2.0 + animTime * (6.2 - 1.8 * climb) + climb * 11.0;
            double rad = profileRadius(t, funnelR) * (1.20 + 1.05 * Field.unit(7723, i, 3));
            double px = cx + bendX(t, animTime) + Math.cos(ang) * rad;
            double pz = cz + bendZ(t, animTime) + Math.sin(ang) * rad;
            double py = by + 3.5 + climb * 78.0;

            float half = (float) ((waterspout ? 0.38 : 0.48) + 0.52 * Field.unit(7727, i, 4));
            float[] rgb = palette[i % palette.length];
            float r = rgb[0] * light, g = rgb[1] * light, bl = rgb[2] * light;
            float alpha = (waterspout ? 0.72f : 0.94f) * (1.0f - (float) climb * 0.45f) * distFade;

            // Fast 3-axis tumbling orientation for realistic spinning planks/clods/leaves
            double rx = animTime * 5.2 + i * 1.1;
            double ry = animTime * 3.7 + i * 2.3;
            float cx1 = (float) Math.cos(rx), sx1 = (float) Math.sin(rx);
            float cy1 = (float) Math.cos(ry), sy1 = (float) Math.sin(ry);
            // Local rotated axes (half-extents)
            float ax = cy1 * half, ay = 0f, az = -sy1 * half;
            float bx = sx1 * sy1 * half, by1 = cx1 * half, bz = sx1 * cy1 * half;
            float gx = cx1 * sy1 * half, gy = -sx1 * half, gz = cx1 * cy1 * half;

            float x = (float) px, y = (float) py, z = (float) pz;
            // Emit 3 visible shaded cube faces (top, front, right) for rich 3D silhouettes at tiny vertex cost
            emitQuad(b, m, x + bx, y + by1, z + bz, ax, ay, az, gx, gy, gz, r * 1.05f, g * 1.05f, bl * 1.05f, alpha);
            emitQuad(b, m, x + gx, y + gy, z + gz, ax, ay, az, bx, by1, bz, r * 0.82f, g * 0.82f, bl * 0.82f, alpha);
            emitQuad(b, m, x + ax, y + ay, z + az, gx, gy, gz, bx, by1, bz, r * 0.66f, g * 0.66f, bl * 0.66f, alpha);
        }
    }

    private static void emitQuad(BufferBuilder b, Matrix4f m, float cx, float cy, float cz,
                                 float ux, float uy, float uz, float vx, float vy, float vz,
                                 float r, float g, float bl, float a) {
        b.vertex(m, cx - ux - vx, cy - uy - vy, cz - uz - vz).color(r, g, bl, a);
        b.vertex(m, cx + ux - vx, cy + uy - vy, cz + uz - vz).color(r, g, bl, a);
        b.vertex(m, cx + ux + vx, cy + uy + vy, cz + uz + vz).color(r, g, bl, a);
        b.vertex(m, cx - ux + vx, cy - uy + vy, cz - uz + vz).color(r, g, bl, a);
    }

    /** Renders a crisp jagged branching 3D lightning bolt with glowing electric outer halo + hot white core. */
    static void emitLightningBolt(BufferBuilder b, Matrix4f m, double x0, double y0, double z0,
                                  double x1, double y1, double z1, Vector3f camRight, long seed, float intensity) {
        int segs = 12;
        double px = x0, py = y0, pz = z0;
        for (int i = 1; i <= segs; i++) {
            double t = i / (double) segs;
            double jitter = (i < segs) ? (1.0 - Math.abs(t - 0.5) * 1.6) * 7.5 : 0.0;
            double nx = x0 + (x1 - x0) * t + (Field.unit(seed, i, 1) - 0.5) * 2.0 * jitter;
            double ny = y0 + (y1 - y0) * t;
            double nz = z0 + (z1 - z0) * t + (Field.unit(seed, i, 2) - 0.5) * 2.0 * jitter;
            emitBoltSegment(b, m, px, py, pz, nx, ny, nz, camRight, 1.45f, 0.42f, 0.72f, 1.0f, 0.36f * intensity);
            emitBoltSegment(b, m, px, py, pz, nx, ny, nz, camRight, 0.42f, 0.96f, 0.98f, 1.0f, 0.92f * intensity);

            // Forked side branches at mid-bolt joints
            if (i >= 3 && i <= 8 && Field.unit(seed, i, 7) < 0.42) {
                double bx = nx + (Field.unit(seed, i, 9) - 0.5) * 24.0;
                double by = ny - 12.0 - Field.unit(seed, i, 11) * 18.0;
                double bz = nz + (Field.unit(seed, i, 13) - 0.5) * 24.0;
                double mx = (nx + bx) * 0.5 + (Field.unit(seed, i, 15) - 0.5) * 5.0;
                double my = (ny + by) * 0.5;
                double mz = (nz + bz) * 0.5 + (Field.unit(seed, i, 17) - 0.5) * 5.0;
                emitBoltSegment(b, m, nx, ny, nz, mx, my, mz, camRight, 0.75f, 0.48f, 0.76f, 1.0f, 0.28f * intensity);
                emitBoltSegment(b, m, nx, ny, nz, mx, my, mz, camRight, 0.22f, 0.92f, 0.96f, 1.0f, 0.72f * intensity);
                emitBoltSegment(b, m, mx, my, mz, bx, by, bz, camRight, 0.45f, 0.48f, 0.76f, 1.0f, 0.18f * intensity);
            }
            px = nx; py = ny; pz = nz;
        }
    }

    private static void emitBoltSegment(BufferBuilder b, Matrix4f m, double x0, double y0, double z0,
                                        double x1, double y1, double z1, Vector3f camRight,
                                        float halfWidth, float r, float g, float bl, float a) {
        float wx = camRight.x * halfWidth, wy = camRight.y * halfWidth, wz = camRight.z * halfWidth;
        b.vertex(m, (float) x0 - wx, (float) y0 - wy, (float) z0 - wz).color(r, g, bl, a);
        b.vertex(m, (float) x0 + wx, (float) y0 + wy, (float) z0 + wz).color(r, g, bl, a);
        b.vertex(m, (float) x1 + wx, (float) y1 + wy, (float) z1 + wz).color(r, g, bl, a);
        b.vertex(m, (float) x1 - wx, (float) y1 - wy, (float) z1 - wz).color(r, g, bl, a);
    }

    private static double bendX(double t, double animTime) {
        // Sweeping sinuous S-curve twist so the funnel looks unmistakably alive from ground to wall cloud
        return Math.sin(t * 4.2 - animTime * 0.52) * (11.5 * t * (1.0 - 0.26 * t))
            + Math.cos(t * 2.0 + animTime * 0.24) * (6.5 * t);
    }

    private static double bendZ(double t, double animTime) {
        return Math.cos(t * 3.6 - animTime * 0.46) * (11.5 * t * (1.0 - 0.26 * t))
            + Math.sin(t * 2.3 - animTime * 0.22) * (6.5 * t);
    }

    private static double profileRadius(double t, double coreScale) {
        // Iconic sculpted stovepipe-to-trumpet tornado silhouette:
        // tight violent touchdown tip (~2.8b) -> taut twisting mid-funnel (~5-8b) -> dramatic flaring collar (~22b)
        double core = 0.45 + 0.65 * Math.pow(t, 1.30) + 2.75 * Math.pow(t, 3.6);
        double groundSkirt = 0.25 * Math.exp(-t * 14.0);
        return coreScale * (core + groundSkirt);
    }

    private TornadoRenderer() {}
}
