package dev.mcmax.wilds.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.mcmax.water.Field;
import dev.mcmax.wilds.weather.Atmosphere;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Next-gen 3D wind-slanted volumetric precipitation & severe-weather renderer:
 * - Replaces vanilla's stiff vertical rain columns with true 3D velocity-tilted rain sheets driven by
 *   the live local wind vector (gentle slant in drizzle -> roaring 60-degree horizontal sheets in Hurricanes!).
 * - Strictly roof- and cabin-aware (trims/skips every column against the local MOTION_BLOCKING heightmap so
 *   weather NEVER clips indoors, underground, or inside ship cabins!).
 * - Renders swirling blizzard snow curtains & whiteout spindrift, falling hailstones, horizontal ochre
 *   haboob sand walls, low-altitude hurricane rain-mist gusts, ground splash rings, and 3D forked lightning bolts.
 */
public final class WeatherEffectsRenderer {
    private static final Identifier WEATHER_FX = Identifier.of("mcmax2", "textures/environment/weather_fx.png");

    // Active client-side 3D world-space forked lightning bolts (zero heap churn)
    private static final int MAX_BOLTS = 4;
    private static final double[] BOLT_X0 = new double[MAX_BOLTS];
    private static final double[] BOLT_Y0 = new double[MAX_BOLTS];
    private static final double[] BOLT_Z0 = new double[MAX_BOLTS];
    private static final double[] BOLT_X1 = new double[MAX_BOLTS];
    private static final double[] BOLT_Y1 = new double[MAX_BOLTS];
    private static final double[] BOLT_Z1 = new double[MAX_BOLTS];
    private static final long[] BOLT_SEED = new long[MAX_BOLTS];
    private static final float[] BOLT_LIFE = new float[MAX_BOLTS];
    private static final float[] BOLT_MAX_LIFE = new float[MAX_BOLTS];
    private static long lastBoltSpawnTick = Long.MIN_VALUE;

    private WeatherEffectsRenderer() {}

    static void reset() {
        for (int i = 0; i < MAX_BOLTS; i++) BOLT_LIFE[i] = 0f;
        lastBoltSpawnTick = Long.MIN_VALUE;
    }

    /** Spawns a dramatic 3D forked lightning bolt in world space during thunderstorms, supercells, and hurricanes. */
    static void tickLightning(ClientWorld world, Vec3d playerPos, Atmosphere.Air air) {
        for (int i = 0; i < MAX_BOLTS; i++) {
            if (BOLT_LIFE[i] > 0f) BOLT_LIFE[i] = Math.max(0f, BOLT_LIFE[i] - 1.0f);
        }
        if (air.thunder() < 0.30) return;
        long now = world.getTime();
        var weather = air.weather();
        boolean extreme = weather == Atmosphere.Weather.HURRICANE || weather == Atmosphere.Weather.SUPERCELL
            || weather == Atmosphere.Weather.TORNADO || weather == Atmosphere.Weather.DERECHO;
        int minGap = extreme ? 24 : 55;
        if (now - lastBoltSpawnTick < minGap) return;
        double chance = air.thunder() * (extreme ? 0.10 : 0.032);
        if (world.random.nextDouble() >= chance) return;

        int slot = -1;
        for (int i = 0; i < MAX_BOLTS; i++) {
            if (BOLT_LIFE[i] <= 0f) { slot = i; break; }
        }
        if (slot < 0) return;

        double ang = world.random.nextDouble() * Math.PI * 2.0;
        double dist = 48.0 + world.random.nextDouble() * 145.0;
        double bx = playerPos.x + Math.cos(ang) * dist;
        double bz = playerPos.z + Math.sin(ang) * dist;
        int gx = (int) Math.floor(bx), gz = (int) Math.floor(bz);
        double groundY;
        if (world.getChunkManager().isChunkLoaded(gx >> 4, gz >> 4)) {
            groundY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, gx, gz);
        } else {
            double skyY = MountainSky.sampleGroundY(bx, bz);
            groundY = Double.isNaN(skyY) ? Math.max(63.0, playerPos.y - 4.0) : skyY;
        }
        double topY = groundY + 115.0 + world.random.nextDouble() * 45.0;
        BOLT_X0[slot] = bx + (world.random.nextDouble() - 0.5) * 24.0;
        BOLT_Y0[slot] = topY;
        BOLT_Z0[slot] = bz + (world.random.nextDouble() - 0.5) * 24.0;
        BOLT_X1[slot] = bx;
        BOLT_Y1[slot] = groundY;
        BOLT_Z1[slot] = bz;
        BOLT_SEED[slot] = now * 9187L + slot * 4099L;
        BOLT_MAX_LIFE[slot] = 6.0f + world.random.nextFloat() * 4.0f;
        BOLT_LIFE[slot] = BOLT_MAX_LIFE[slot];
        lastBoltSpawnTick = now;

        float proximity = (float) Field.clamp(1.0 - dist / 210.0, 0.20, 1.0);
        WildernessClient.triggerLightningFlash(proximity * (extreme ? 0.92f : 0.65f));
    }

    public static void render(WorldRenderContext context) {
        var frame = WildernessClient.frame();
        var client = MinecraftClient.getInstance();
        if (frame == null || client.world == null) return;
        Camera camera = context.camera();
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;

        ClientWorld world = client.world;
        Vec3d eye = camera.getPos();
        float delta = context.tickCounter().getTickDelta(false);
        double timeSec = (world.getTime() + delta) * 0.05;
        var air = frame.air();
        var weather = air.weather();
        float day = world.getSkyBrightness(delta);
        float flash = WildernessClient.lightningFlash();
        float light = Math.min(1.0f, 0.30f + 0.68f * day + flash * 0.45f);

        Quaternionf camRot = camera.getRotation();
        Vector3f camRight = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f camUp = new Vector3f(0, 1, 0).rotate(camRot);
        Matrix4f mat = context.matrixStack().peek().getPositionMatrix();

        // Determine active precipitation / dust mode
        boolean isHaboob = weather == Atmosphere.Weather.HABOOB || weather == Atmosphere.Weather.DUST;
        boolean isSnow = weather == Atmosphere.Weather.SNOW || weather == Atmosphere.Weather.BLOWING_SNOW
            || weather == Atmosphere.Weather.BLIZZARD || (air.rain() > 0.10 && air.temperature() < 0.8 && !isHaboob);
        boolean isHail = weather == Atmosphere.Weather.HAIL || weather == Atmosphere.Weather.SUPERCELL;
        boolean isRain = !isHaboob && !isSnow && air.rain() > 0.08;
        boolean isAsh = weather == Atmosphere.Weather.ASHFALL;
        boolean hasBolts = false;
        for (int i = 0; i < MAX_BOLTS; i++) {
            if (BOLT_LIFE[i] > 0f) { hasBolts = true; break; }
        }

        if (!isHaboob && !isSnow && !isRain && !isHail && !isAsh && !hasBolts) return;

        ParticlesMode pMode = client.options.getParticles().getValue();
        float densityScale = pMode == ParticlesMode.MINIMAL ? 0.38f : (pMode == ParticlesMode.DECREASED ? 0.68f : 1.0f);

        // 1. Textured 3D wind-slanted rain sheets, snow curtains, haboob dust walls, splashes & storm mist
        float prevFogStart = RenderSystem.getShaderFogStart();
        float prevFogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Math.max(prevFogStart, 220f));
        RenderSystem.setShaderFogEnd(Math.max(prevFogEnd, 520f));
        try {
        if (isRain || isSnow || isHaboob || isHail || isAsh) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
            RenderSystem.setShaderTexture(0, WEATHER_FX);
            try {
                var buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

                if (isRain || isHail) {
                    emitWindSlantedRain(buf, mat, world, eye, air, timeSec, light, densityScale, isHail, camRight, camUp);
                }
                if (isSnow) {
                    emitBlizzardSnow(buf, mat, world, eye, air, timeSec, light, densityScale, camRight, camUp);
                }
                if (isHaboob) {
                    emitHaboobSandWall(buf, mat, world, eye, air, timeSec, light, densityScale, camRight, camUp);
                }
                if (isAsh) {
                    emitAshVeil(buf, mat, world, eye, air, timeSec, light, densityScale, camRight, camUp);
                }

                var built = buf.endNullable();
                if (built != null) BufferRenderer.drawWithGlobalProgram(built);
            } finally {
                RenderSystem.depthMask(true);
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
            }
        }

        // 2. Additive 3D Forked World-Space Storm Lightning Bolts!
        if (hasBolts) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            try {
                var boltBuf = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
                for (int i = 0; i < MAX_BOLTS; i++) {
                    if (BOLT_LIFE[i] <= 0f) continue;
                    float frac = BOLT_LIFE[i] / Math.max(1f, BOLT_MAX_LIFE[i]);
                    // Realistic double-flicker lightning decay
                    float flicker = 0.65f + 0.35f * (float) Math.sin(frac * 18.0);
                    float intensity = Math.min(1.0f, frac * 1.4f * flicker);
                    TornadoRenderer.emitLightningBolt(boltBuf, mat,
                        BOLT_X0[i] - eye.x, BOLT_Y0[i] - eye.y, BOLT_Z0[i] - eye.z,
                        BOLT_X1[i] - eye.x, BOLT_Y1[i] - eye.y, BOLT_Z1[i] - eye.z,
                        camRight, BOLT_SEED[i], intensity);
                }
                var built = boltBuf.endNullable();
                if (built != null) BufferRenderer.drawWithGlobalProgram(built);
            } finally {
                RenderSystem.defaultBlendFunc();
                RenderSystem.depthMask(true);
                RenderSystem.enableCull();
                RenderSystem.disableBlend();
            }
        }
        } finally {
            RenderSystem.setShaderFogStart(prevFogStart);
            RenderSystem.setShaderFogEnd(prevFogEnd);
        }
    }

    /**
     * Renders wind-slanted 3D rain curtains, ground splash rings, and low-altitude storm mist gusts.
     * Rain tilt angle responds continuously to the exact wind vector (windX, windZ)!
     */
    private static void emitWindSlantedRain(BufferBuilder b, Matrix4f mat, ClientWorld world, Vec3d eye,
                                            Atmosphere.Air air, double timeSec, float light,
                                            float densityScale, boolean withHail,
                                            Vector3f camRight, Vector3f camUp) {
        double rain = Math.max(withHail ? 0.55 : 0.0, air.rain());
        double wind = air.wind();
        boolean violent = air.weather() == Atmosphere.Weather.HURRICANE || air.weather() == Atmosphere.Weather.DERECHO
            || air.weather() == Atmosphere.Weather.TORNADO || air.weather() == Atmosphere.Weather.SUPERCELL
            || air.weather() == Atmosphere.Weather.MONSOON;

        // 3D velocity vector of falling raindrop (m/s scaled to Minecraft world units)
        double vx = air.windX() * 0.42;
        double vz = air.windZ() * 0.42;
        double vy = -(15.5 + rain * 7.5 + (violent ? 4.0 : 0.0));
        double vLen = Math.sqrt(vx * vx + vy * vy + vz * vz);
        // Unit axis along the slanted rain streak (pointing down-wind)
        double dirX = vx / vLen, dirY = vy / vLen, dirZ = vz / vLen;

        // Realistic supercell dry-inflow slot: when observing a tornado from outside its rain-wrapped core (>85 blocks),
        // thin local rain curtains so the sculpted funnel & lightning stay crystal-clear instead of washed out!
        boolean tornadoInflow = air.weather() == Atmosphere.Weather.TORNADO;
        double rainScale = tornadoInflow ? 0.35 : 1.0;

        int sheets = (int) ((54 + rain * 84 + (violent ? 28 : 0)) * densityScale * rainScale);
        double maxDist = violent ? 25.0 : 22.0;
        double boxH = 22.0;

        // Delicate cool silver-blue translucent rain (cinematic storm atmosphere without laser bars!)
        float cr = Math.min(1f, light * (withHail ? 0.90f : 0.76f));
        float cg = Math.min(1f, light * (withHail ? 0.95f : 0.85f));
        float cb = Math.min(1f, light * 0.98f);
        float baseAlpha = (float) (Math.clamp(0.14 + rain * 0.16 + (violent ? 0.04 : 0.0), 0.12, 0.32) * (tornadoInflow ? 0.65 : 1.0));

        // Tile 3D scrolling wind-advected lattice anchored to world coordinates so sheets don't swim with camera turns!
        double scrollX = vx * timeSec * 1.15;
        double scrollY = vy * timeSec * 1.15;
        double scrollZ = vz * timeSec * 1.15;

        for (int i = 0; i < sheets; i++) {
            double h1 = Field.unit(4111, i, 1);
            double h2 = Field.unit(4117, i, 2);
            double h3 = Field.unit(4127, i, 3);
            double rad = 4.2 + Math.pow(h1, 0.72) * (maxDist - 4.2);
            double ang = h2 * Math.PI * 2.0 + (i * 0.6180339);

            // Wrap seamlessly around the camera in a world-locked 3D torus
            double wx = eye.x + Math.cos(ang) * rad;
            double wz = eye.z + Math.sin(ang) * rad;
            int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
            if (!world.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) continue;
            int roofY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);

            // Falling phase wraps smoothly along the slanted rain trajectory
            double phase = (h3 + timeSec * (1.25 + 0.55 * rain + 0.35 * Field.unit(4133, i, 4))) % 1.0;
            double topY = eye.y + 13.0 - phase * boxH;
            double streakLen = (withHail && i % 4 == 0) ? 2.4 : (3.6 + rain * 2.4 + Math.min(2.8, wind * 0.05));
            double botY = topY + dirY * streakLen;
            // Strict roof & cabin occlusion: clip streak cleanly above roofY!
            if (topY <= roofY + 0.15) continue;
            if (botY < roofY) {
                double clipFrac = (topY - roofY) / Math.max(0.1, topY - botY);
                streakLen *= clipFrac;
                botY = roofY;
            }
            if (streakLen < 0.35) continue;

            // Slight world-locked drift offset for natural non-static rain curtains
            double rx = (wx + ((scrollX + h1 * 10.0) % 2.5 - 1.25)) - eye.x;
            double ry = topY - eye.y;
            double rz = (wz + ((scrollZ + h2 * 10.0) % 2.5 - 1.25)) - eye.z;

            // Cross-product with camera ray so each rain sheet faces the viewer along its slanted fall axis!
            double viewDist = Math.max(0.5, Math.sqrt(rx * rx + ry * ry + rz * rz));
            double sideX = dirY * rz - dirZ * ry;
            double sideY = dirZ * rx - dirX * rz;
            double sideZ = dirX * ry - dirY * rx;
            double sideLen = Math.max(1e-4, Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ));
            float halfW = (float) ((withHail && i % 4 == 0) ? 0.14 : (0.44 + 0.30 * Field.unit(4139, i, 5)));
            float sx = (float) (sideX / sideLen) * halfW;
            float sy = (float) (sideY / sideLen) * halfW;
            float sz = (float) (sideZ / sideLen) * halfW;

            float ex = (float) (rx + dirX * streakLen);
            float ey = (float) (ry + dirY * streakLen);
            float ez = (float) (rz + dirZ * streakLen);

            float distFade = (float) (1.0 - Field.clamp((viewDist - 12.0) / (maxDist - 10.0), 0.0, 0.85));
            float nearFade = (float) Field.clamp((viewDist - 1.8) / 2.2, 0.0, 1.0);
            float a = baseAlpha * distFade * nearFade;
            if (a <= 0.02f) continue;

            // Sprite 4 = crisp multi-streak rain curtain (col=0, row=1)
            float u0 = 0.004f, u1 = 0.246f, v0 = 0.504f, v1 = 0.996f;
            b.vertex(mat, (float) rx - sx, (float) ry - sy, (float) rz - sz).texture(u0, v0).color(cr, cg, cb, a);
            b.vertex(mat, (float) rx + sx, (float) ry + sy, (float) rz + sz).texture(u1, v0).color(cr, cg, cb, a);
            b.vertex(mat, ex + sx, ey + sy, ez + sz).texture(u1, v1).color(cr, cg, cb, a);
            b.vertex(mat, ex - sx, ey - sy, ez - sz).texture(u0, v1).color(cr, cg, cb, a);

            // Crisp rain-splash ring right where heavy rain strikes exposed ground/water!
            if (i % 3 == 0 && Math.abs(botY - roofY) < 0.8 && viewDist < 16.0) {
                float splR = (float) (0.28 + 0.22 * ((timeSec * 4.0 + h1 * 10.0) % 1.0));
                float splA = a * 0.65f * (1.0f - (float) ((timeSec * 4.0 + h1 * 10.0) % 1.0));
                float gy = (float) (roofY + 0.04 - eye.y);
                float gx = (float) (wx - eye.x), gz = (float) (wz - eye.z);
                // Sprite 7 = splash burst (col=3, row=1)
                b.vertex(mat, gx - splR, gy, gz - splR).texture(0.754f, 0.504f).color(cr, cg, cb, splA);
                b.vertex(mat, gx + splR, gy, gz - splR).texture(0.996f, 0.504f).color(cr, cg, cb, splA);
                b.vertex(mat, gx + splR, gy, gz + splR).texture(0.996f, 0.996f).color(cr, cg, cb, splA);
                b.vertex(mat, gx - splR, gy, gz + splR).texture(0.754f, 0.996f).color(cr, cg, cb, splA);
            }
        }

        // Low-altitude driving storm-mist gusts tearing horizontally past trees & rooftops in Hurricanes/Supercells/Monsoons!
        if (violent && wind > 18.0) {
            int mistCount = (int) (36 * densityScale);
            for (int i = 0; i < mistCount; i++) {
                double u = Field.unit(5201, i, 1);
                double v = Field.unit(5209, i, 2);
                double span = 34.0;
                double rawX = (u * span + air.windX() * timeSec * 0.42) % span;
                double rawZ = (v * span + air.windZ() * timeSec * 0.42) % span;
                if (rawX < 0) rawX += span;
                if (rawZ < 0) rawZ += span;
                double rx = rawX - span * 0.5;
                double rz = rawZ - span * 0.5;
                double d = Math.hypot(rx, rz);
                if (d < 4.5 || d > 17.0) continue;
                int bx = (int) Math.floor(eye.x + rx), bz = (int) Math.floor(eye.z + rz);
                if (!world.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) continue;
                int roofY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
                double ry = Math.max(roofY + 1.8, eye.y - 1.5 + Field.unit(5213, i, 3) * 7.0) - eye.y;
                if (eye.y + ry <= roofY + 0.5) continue;

                float sz = (float) (2.6 + 2.2 * u);
                float a = (float) (0.20 * (1.0 - d / 17.5) * Field.clamp((d - 4.5) / 3.0, 0.0, 1.0));
                int sprite = i % 4;
                emitBasisPuff(b, mat, rx, ry, rz, sz, (float) (timeSec * 0.6 + i),
                    cr * 0.92f, cg * 0.95f, cb, a, sprite, camRight, camUp);
            }
        }
    }

    /** Renders swirling wind-whipped 3D snow curtains and blinding horizontal Blizzard spindrift! */
    private static void emitBlizzardSnow(BufferBuilder b, Matrix4f mat, ClientWorld world, Vec3d eye,
                                         Atmosphere.Air air, double timeSec, float light, float densityScale,
                                         Vector3f camRight, Vector3f camUp) {
        boolean blizzard = air.weather() == Atmosphere.Weather.BLIZZARD;
        boolean blowing = blizzard || air.weather() == Atmosphere.Weather.BLOWING_SNOW;
        int count = (int) ((blizzard ? 210 : (blowing ? 145 : 95)) * densityScale);
        double maxDist = blizzard ? 22.0 : 20.0;
        double span = maxDist * 2.0;
        // Snow reflects ambient sky light brightly — never render as dark charcoal silhouettes at dusk/sunrise!
        float snowLight = Math.max(0.66f, Math.min(1.0f, light * 1.15f + 0.18f));
        float cr = Math.min(1f, snowLight * 0.96f);
        float cg = Math.min(1f, snowLight * 0.98f);
        float cb = Math.min(1f, snowLight * 1.02f);

        for (int i = 0; i < count; i++) {
            double h1 = Field.unit(6101, i, 1);
            double h2 = Field.unit(6113, i, 2);
            double h3 = Field.unit(6121, i, 3);
            double speed = blizzard ? 0.52 : 0.24;
            double rawX = (h1 * span + air.windX() * timeSec * speed + Math.sin(timeSec * 1.6 + i) * 1.4) % span;
            double rawZ = (h2 * span + air.windZ() * timeSec * speed + Math.cos(timeSec * 1.3 + i) * 1.4) % span;
            double rawY = (h3 * 18.0 - timeSec * (blizzard ? 4.8 : 2.6)) % 18.0;
            if (rawX < 0) rawX += span;
            if (rawZ < 0) rawZ += span;
            if (rawY < 0) rawY += 18.0;

            double rx = rawX - maxDist;
            double rz = rawZ - maxDist;
            double ry = rawY - 6.0;
            double d = Math.hypot(rx, rz);
            if (d < 2.8 || d > maxDist) continue;

            int bx = (int) Math.floor(eye.x + rx), bz = (int) Math.floor(eye.z + rz);
            if (!world.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) continue;
            int roofY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
            if (eye.y + ry <= roofY + 0.35) continue;

            // Keep spindrift mist soft and well back from the lens so it never creates giant near-field circles
            boolean isSpindrift = blizzard && i % 6 == 0 && d >= 6.5;
            int sprite = isSpindrift ? (i % 4) : 5;
            float size = isSpindrift
                ? (float) (2.1 + 1.1 * h1)
                : (float) ((blizzard ? 0.95 : 0.72) + 0.42 * h1);
            float nearFade = (float) Field.clamp((d - 2.8) / 2.5, 0.0, 1.0);
            float distFade = (float) (1.0 - Field.clamp((d - 11.0) / (maxDist - 10.0), 0.0, 0.9));
            float a = (isSpindrift ? 0.16f : (blizzard ? 0.72f : 0.56f)) * distFade * nearFade;
            if (a <= 0.02f) continue;
            float roll = (float) (timeSec * (i % 2 == 0 ? 1.1 : -0.9) + i * 0.7);
            emitBasisPuff(b, mat, rx, ry, rz, size, roll, cr, cg, cb, a, sprite, camRight, camUp);
        }
    }

    /** Renders sweeping horizontal ochre-amber Haboob dust walls & swirling desert sand ribbons! */
    private static void emitHaboobSandWall(BufferBuilder b, Matrix4f mat, ClientWorld world, Vec3d eye,
                                           Atmosphere.Air air, double timeSec, float light, float densityScale,
                                           Vector3f camRight, Vector3f camUp) {
        boolean haboob = air.weather() == Atmosphere.Weather.HABOOB;
        int count = (int) ((haboob ? 135 : 58) * densityScale);
        double maxDist = 24.0;
        double span = maxDist * 2.0;
        float cr = Math.min(1f, light * 0.92f);
        float cg = Math.min(1f, light * 0.68f);
        float cb = Math.min(1f, light * 0.42f);

        for (int i = 0; i < count; i++) {
            double h1 = Field.unit(7307, i, 1);
            double h2 = Field.unit(7309, i, 2);
            double h3 = Field.unit(7321, i, 3);
            double speed = haboob ? 0.56 : 0.30;
            double rawX = (h1 * span + air.windX() * timeSec * speed) % span;
            double rawZ = (h2 * span + air.windZ() * timeSec * speed) % span;
            if (rawX < 0) rawX += span;
            if (rawZ < 0) rawZ += span;

            double rx = rawX - maxDist;
            double rz = rawZ - maxDist;
            double d = Math.hypot(rx, rz);
            if (d < 3.4 || d > maxDist) continue;

            int bx = (int) Math.floor(eye.x + rx), bz = (int) Math.floor(eye.z + rz);
            if (!world.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) continue;
            int roofY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
            double wy = Math.max(roofY + 0.9, eye.y - 2.5 + h3 * 10.5);
            if (wy <= roofY + 0.4) continue;
            double ry = wy - eye.y;

            float size = (float) ((haboob ? 3.2 : 2.1) + 2.6 * h1);
            float distFade = (float) (1.0 - Field.clamp((d - 12.0) / (maxDist - 11.0), 0.0, 0.85));
            float nearFade = (float) Field.clamp((d - 3.4) / 2.6, 0.0, 1.0);
            float a = (haboob ? 0.44f : 0.24f) * distFade * nearFade;
            float roll = (float) (timeSec * (i % 2 == 0 ? 0.75 : -0.65) + i);
            emitBasisPuff(b, mat, rx, ry, rz, size, roll, cr, cg, cb, a, (i % 3 == 0) ? (i % 4) : 6, camRight, camUp);
        }
    }

    /** Renders drifting volcanic ash clouds in volcanic calderas. */
    private static void emitAshVeil(BufferBuilder b, Matrix4f mat, ClientWorld world, Vec3d eye,
                                    Atmosphere.Air air, double timeSec, float light, float densityScale,
                                    Vector3f camRight, Vector3f camUp) {
        int count = (int) (72 * densityScale);
        double maxDist = 20.0, span = maxDist * 2.0;
        float cr = light * 0.42f, cg = light * 0.40f, cb = light * 0.40f;
        for (int i = 0; i < count; i++) {
            double h1 = Field.unit(8111, i, 1), h2 = Field.unit(8117, i, 2), h3 = Field.unit(8123, i, 3);
            double rawX = (h1 * span + air.windX() * timeSec * 0.16) % span;
            double rawZ = (h2 * span + air.windZ() * timeSec * 0.16) % span;
            double rawY = (h3 * 16.0 - timeSec * 1.5) % 16.0;
            if (rawX < 0) rawX += span;
            if (rawZ < 0) rawZ += span;
            if (rawY < 0) rawY += 16.0;
            double rx = rawX - maxDist, rz = rawZ - maxDist, ry = rawY - 5.0;
            double d = Math.hypot(rx, rz);
            if (d < 2.8 || d > maxDist) continue;
            int bx = (int) Math.floor(eye.x + rx), bz = (int) Math.floor(eye.z + rz);
            if (!world.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) continue;
            if (eye.y + ry <= world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) + 0.4) continue;
            emitBasisPuff(b, mat, rx, ry, rz, (float) (1.2 + 0.8 * h1), (float) (timeSec * 0.5 + i),
                cr, cg, cb, 0.40f * (1.0f - (float) (d / maxDist)), 5, camRight, camUp);
        }
    }

    private static void emitBasisPuff(BufferBuilder b, Matrix4f m, double x, double y, double z,
                                      float size, float roll, float r, float g, float bl, float a,
                                      int sprite, Vector3f camRight, Vector3f camUp) {
        if (a <= 0.01f) return;
        float cos = (float) Math.cos(roll), sin = (float) Math.sin(roll);
        float rx = (camRight.x * cos - camUp.x * sin) * size;
        float ry = (camRight.y * cos - camUp.y * sin) * size;
        float rz = (camRight.z * cos - camUp.z * sin) * size;
        float ux = (camRight.x * sin + camUp.x * cos) * size;
        float uy = (camRight.y * sin + camUp.y * cos) * size;
        float uz = (camRight.z * sin + camUp.z * cos) * size;

        int col = sprite & 3;
        int row = (sprite >> 2) & 1;
        float u0 = (col + 0.004f) * 0.25f;
        float u1 = (col + 0.996f) * 0.25f;
        float v0 = (row + 0.004f) * 0.50f;
        float v1 = (row + 0.996f) * 0.50f;

        float fx = (float) x, fy = (float) y, fz = (float) z;
        b.vertex(m, fx - rx + ux, fy - ry + uy, fz - rz + uz).texture(u0, v0).color(r, g, bl, a);
        b.vertex(m, fx + rx + ux, fy + ry + uy, fz + rz + uz).texture(u1, v0).color(r, g, bl, a);
        b.vertex(m, fx + rx - ux, fy + ry - uy, fz + rz - uz).texture(u1, v1).color(r, g, bl, a);
        b.vertex(m, fx - rx - ux, fy - ry - uy, fz - rz - uz).texture(u0, v1).color(r, g, bl, a);
    }
}
