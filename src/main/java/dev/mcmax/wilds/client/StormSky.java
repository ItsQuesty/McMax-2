package dev.mcmax.wilds.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.mcmax.water.Field;
import dev.mcmax.wilds.weather.Atmosphere;
import java.util.*;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/**
 * Renders atmospheric sky volumes: sun-lit cumulus with golden-hour silver linings, towering hurricane
 * stadium eyewalls & spiral rainbands, brooding green-slate supercell anvils, haboob dust walls,
 * sheet-lightning flashes, horizon twilight glow, and shader-compatible Aurora Borealis curtains.
 */
public final class StormSky {
    private static final Identifier ATLAS = Identifier.of("mcmax2", "textures/environment/cloud_volumes.png");
    private static final int[] CORNER_X = {-1, 1, 1, -1}, CORNER_Y = {1, 1, -1, -1};
    // Static cloud tint constants — zero per-frame float[] heap allocations!
    private static final float[] TINT_DEFAULT = {1.0f, 1.0f, 1.0f};
    private static final float[] TINT_SUPERCELL = {0.76f, 0.94f, 0.84f};
    private static final float[] TINT_HABOOB = {1.12f, 0.84f, 0.56f};
    private static final float[] TINT_BLIZZARD = {0.96f, 0.99f, 1.06f};
    private static final float[] TINT_ASH = {0.72f, 0.68f, 0.66f};
    private static final float[] TINT_HURRICANE = {0.84f, 0.90f, 0.98f};
    private static final float[] TINT_HEATWAVE = {1.06f, 0.96f, 0.84f};
    private static final float[] TINT_BLIZZARD_FRONT = {0.94f, 0.98f, 1.06f};
    private static final float[] TINT_CYCLONE = {0.92f, 0.95f, 1.0f};

    private static final class Puff {
        double x, y, z, width, height, opacity, shade, distSq;
        int sprite;
        float tintR, tintG, tintB;

        void set(double x, double y, double z, double width, double height, double opacity, double shade,
                 int sprite, float tintR, float tintG, float tintB) {
            this.x = x; this.y = y; this.z = z;
            this.width = width; this.height = height;
            this.opacity = opacity; this.shade = shade;
            this.sprite = sprite;
            this.tintR = tintR; this.tintG = tintG; this.tintB = tintB;
            this.distSq = x * x + y * y + z * z;
        }
    }

    private static final int MAX_POOL = 1024;
    private static final Puff[] PUFF_POOL = new Puff[MAX_POOL];
    private static final Puff[] PUFF_ACTIVE = new Puff[MAX_POOL];
    private static int puffCount = 0;

    static {
        for (int i = 0; i < MAX_POOL; i++) PUFF_POOL[i] = new Puff();
    }

    private static void addPuff(double x, double y, double z, double width, double height, double opacity, double shade,
                                int sprite, float tintR, float tintG, float tintB) {
        if (puffCount >= MAX_POOL) return;
        Puff p = PUFF_POOL[puffCount];
        p.set(x, y, z, width, height, opacity, shade, sprite, tintR, tintG, tintB);
        PUFF_ACTIVE[puffCount++] = p;
    }

    private static final Comparator<Puff> BY_DIST_DESC = (a, b) -> Double.compare(b.distSq, a.distSq);

    public static void render(Matrix4f view, Camera camera, float delta) {
        var f = WildernessClient.frame();
        var client = MinecraftClient.getInstance();
        if (f == null || client.world == null || camera.getSubmersionType() != CameraSubmersionType.NONE) return;

        var air = f.air();
        float day = client.world.getSkyBrightness(delta);
        float nightFactor = (float) Field.clamp((0.44 - day) / 0.30, 0.0, 1.0);
        float flash = WildernessClient.lightningFlash();
        double sunAngle = client.world.getSkyAngle(delta) * 2.0 * Math.PI;
        double sunDirX = -Math.sin(sunAngle); // +X East at sunrise, -X West at sunset
        double sunDirY = Math.cos(sunAngle);
        double dusk = Math.pow(1.0 - Math.min(1.0, Math.abs(sunDirY) * 3.0), 2.0) * (1.0 - air.rain() * 0.65);

        // 1. Aurora Borealis on clear cold nights or forced AURORA state (projected onto R=76 shell for Iris compatibility)
        if (nightFactor > 0.12f && (air.weather() == Atmosphere.Weather.AURORA
            || (air.temperature() <= 3.5 && air.cloud() < 0.38 && air.rain() < 0.05))) {
            float auroraStrength = air.weather() == Atmosphere.Weather.AURORA
                ? Math.max(0.78f, nightFactor)
                : nightFactor * (float) Field.clamp((3.5 - air.temperature()) / 6.5, 0.28, 1.0) * (float) (1.0 - air.cloud() * 1.8);
            drawAurora(view, (client.world.getTime() + delta) * 0.035, auroraStrength);
        }

        MountainSky.draw(view, camera, delta, air.visibilityBlocks());

        double haze = air.fog();
        if (haze > .28 || flash > 0.04f || dusk > 0.06) {
            drawHaze(view, haze, air.rain(), flash, dusk, sunDirX);
        }

        if (client.options.getCloudRenderMode().getValue() == CloudRenderMode.OFF) return;

        int sight = WildernessClient.sight(client);
        var eye = camera.getPos();
        puffCount = 0;
        double drift = f.time() * .018;
        int cx = (int) Math.floor((eye.x - drift) / 312), cz = (int) Math.floor((eye.z - drift * .38) / 312);
        int reach = client.options.getCloudRenderMode().getValue() == CloudRenderMode.FAST ? 2 : 3;
        float[] envTint = weatherCloudTint(air.weather());

        // Ambient regional cloud deck (clear polar skies during Aurora Borealis so curtains shine unobstructed!)
        double deckCover = air.weather() == Atmosphere.Weather.AURORA ? 0.0 : air.cloud();
        for (int i = cx - reach; i <= cx + reach; i++) {
            for (int j = cz - reach; j <= cz + reach; j++) {
                double chance = Field.unit(8491, i, j), cover = deckCover;
                if (deckCover <= 0.01 || chance > cover * .76 + .09) continue;
                double x = (i + Field.unit(1441, i, j)) * 312 + drift - eye.x;
                double z = (j + Field.unit(2333, i, j)) * 312 + drift * .38 - eye.z;
                double edge = Field.clamp(1 - Math.hypot(x, z) / ((reach + .7) * 312), 0, 1);
                double y = 238 + Field.unit(612, i, j) * 73 - eye.y;
                for (int l = 0; l < 3; l++) {
                    double shape = Field.unit(900 + l, i, j);
                    addPuff(x + l * 36, y + l * 9, z + l * 14, 57 + shape * 54, 34 + shape * 49,
                        (.43 + .36 * cover) * Math.min(1, edge * 2), 1 - cover * .15, (int) (shape * 7),
                        envTint[0], envTint[1], envTint[2]);
                }
            }
        }

        // Storm systems: Hurricanes (stadium eyewall + 4 spiral bands), Supercells/Tornadoes (green-black anvil + wall cloud), Haboobs
        for (var s : f.storms()) {
            double x = s.x() - eye.x, z = s.z() - eye.z, d = Math.hypot(x, z), r = s.radius();
            double alpha = Math.min(1, s.strength()) * Field.clamp((sight + r - d) / Math.max(70, r * .55), 0, 1);
            if (alpha < .04) continue;

            if (s.isHurricane()) {
                // Monumental 4-tier 40-pillar 360-degree Stadium Eyewall ringing the clear sunlit Eye!
                int wallPillars = 40;
                double eyeOrbit = r * 0.165;
                for (int k = 0; k < wallPillars; k++) {
                    double ang = s.spin() * 1.45 + (2.0 * Math.PI * k) / wallPillars;
                    double wx = x + Math.cos(ang) * eyeOrbit;
                    double wz = z + Math.sin(ang) * eyeOrbit;
                    double lump = Field.unit(5113, k, 1);
                    double pw = r * 0.132;
                    // Low dark steel-blue scud -> dense mid convective wall -> tall stadium rim -> sunlit cirrus crown
                    addPuff(wx * 0.98, 128 - eye.y + lump * 12, wz * 0.98, pw * 1.15, 62 + lump * 18, alpha * 0.98, 0.46, k % 7, 0.78f, 0.86f, 0.96f);
                    addPuff(wx * 1.03, 198 - eye.y + lump * 16, wz * 1.03, pw * 1.28, 82 + lump * 26, alpha * 0.97, 0.68, (k + 2) % 7, 0.86f, 0.92f, 1.0f);
                    addPuff(wx * 1.09, 272 - eye.y + lump * 20, wz * 1.09, pw * 1.38, 76 + lump * 24, alpha * 0.92, 0.88, (k + 4) % 7, 0.94f, 0.97f, 1.0f);
                    if (k % 2 == 0) {
                        addPuff(wx * 1.15, 336 - eye.y + lump * 18, wz * 1.15, pw * 1.45, 58 + lump * 18, alpha * 0.80, 0.98, (k + 5) % 7, 0.98f, 0.99f, 1.0f);
                        // Torrential eyewall rain curtains dropping to the sea
                        addPuff(wx, 96 - eye.y, wz, pw * 1.10, 155, alpha * 0.58, 0.52, 7, 0.78f, 0.85f, 0.95f);
                    }
                }
                // 5 sweeping logarithmic spiral rainbands radiating outward from the stadium eyewall
                int bandCount = 135;
                double base = 180 - eye.y;
                for (int i = 0; i < bandCount; i++) {
                    int arm = i % 5;
                    double t = (i / 5) / (double) Math.max(1, bandCount / 5 - 1);
                    double phase = s.spin() + arm * (2.0 * Math.PI / 5.0) + t * 5.6;
                    double orbit = r * (0.22 + 0.82 * t);
                    double xx = x + Math.cos(phase) * orbit, zz = z + Math.sin(phase) * orbit;
                    double lump = Field.unit(7581, i, arm);
                    double w = r * 0.23 * (1.04 - 0.34 * t);
                    double h = (58 + lump * 56) * (1.30 - 0.42 * t);
                    double y = base + (1 - t) * 72 + lump * 18;
                    addPuff(xx, y, zz, w, h, alpha * (0.96 - 0.20 * t), 0.72 - 0.26 * s.strength() + 0.20 * t, i % 7, 0.82f, 0.89f, 0.98f);
                    if (i % 4 == 0) addPuff(xx + 9, base - 52, zz, w * 0.98, 144, alpha * 0.52, 0.54, 7, 0.78f, 0.86f, 0.96f);
                }
            } else if (s.isSupercell()) {
                // Towering ominous bruised teal-green Supercell mesocyclone + overshooting anvil high overhead
                // (keep air below Y=235 clean during active Tornadoes so the sculpted 3D funnel & debris bowl stand out!)
                double base = (s.isTornado() ? 248 : 176) - eye.y;
                int rings = s.isTornado() ? 48 : 64;
                for (int i = 0; i < rings; i++) {
                    int arm = i % 2;
                    double t = (i / 2) / (double) Math.max(1, rings / 2 - 1);
                    double phase = s.spin() * 0.7 + arm * Math.PI + t * 4.2;
                    double orbit = r * (0.10 + 0.72 * t);
                    double xx = x + Math.cos(phase) * orbit, zz = z + Math.sin(phase) * orbit;
                    double lump = Field.unit(9127, i, arm);
                    double w = r * (s.isTornado() ? 0.24 : 0.30) * (1.06 - 0.30 * t);
                    double h = (44 + lump * 38) * (1.30 - 0.36 * t);
                    double y = base + (1 - t) * 72 + lump * 14;
                    addPuff(xx, y, zz, w, h, alpha * 0.94, 0.44 + 0.22 * t, i % 7, 0.70f, 0.88f, 0.80f);
                    if (!s.isTornado() && i % 3 == 0) addPuff(xx, base - 38, zz, w * 0.92, 134, alpha * 0.52, 0.42, 7, 0.64f, 0.82f, 0.76f);
                }
            } else if (s.kind() == Atmosphere.StormKind.SANDSTORM) {
                double base = 104 - eye.y;
                for (int i = 0; i < 36; i++) {
                    double t = i / 35.0;
                    double phase = s.spin() + (t - 0.5) * 2.4;
                    double orbit = r * (0.12 + 0.55 * Field.unit(3301, i, 2));
                    double xx = x + Math.cos(phase) * orbit, zz = z + Math.sin(phase) * orbit;
                    double lump = Field.unit(3307, i, 1);
                    addPuff(xx, base + lump * 38, zz, r * 0.26, 56 + lump * 36, alpha * 0.86, 0.86, i % 7, 1.12f, 0.82f, 0.52f);
                }
            } else {
                double base = 179 - eye.y;
                int n = 28;
                float[] stTint = s.kind() == Atmosphere.StormKind.BLIZZARD_FRONT ? TINT_BLIZZARD_FRONT : TINT_CYCLONE;
                for (int i = 0; i < n; i++) {
                    int arm = i % 3;
                    double t = (i / 3) / (double) Math.max(1, n / 3 - 1);
                    double phase = s.spin() + arm * 2 * Math.PI / 3 + t * 2.6;
                    double orbit = r * (.03 + .56 * t);
                    double xx = x + Math.cos(phase) * orbit, zz = z + Math.sin(phase) * orbit;
                    double lump = Field.unit(7581, i, arm);
                    double w = r * .36 * (.97 - .34 * t);
                    double h = (52 + lump * 55) * (1.25 - .45 * t);
                    double y = base + (1 - t) * 56 + lump * 17;
                    addPuff(xx, y, zz, w, h, alpha * (.94 - .20 * t), .86 - .22 * s.strength() + .16 * t, i % 7, stTint[0], stTint[1], stTint[2]);
                    if (i % 6 == 0) addPuff(xx + 9, base - 40, zz, w * 1.02, 132, alpha * .42, .64, 7, stTint[0], stTint[1], stTint[2]);
                }
            }
        }

        if (puffCount == 0) return;
        Arrays.sort(PUFF_ACTIVE, 0, puffCount, BY_DIST_DESC);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, ATLAS);
        try {
            var b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            // Towering sky clouds (hurricane eyewalls, supercell anvils, spiral bands) rise above low ground mist —
            // keep cloud atmospheric visibility >= 1150 blocks so distant storms are never erased to alpha=0 by rain fog!
            float visibility = Math.max(air.visibilityBlocks(), 1150f);
            float hazeStart = Math.min(visibility * 0.68f, Math.max(air.hazeStartBlocks(), 420f));
            for (int i = 0; i < puffCount; i++) {
                draw(b, view, PUFF_ACTIVE[i], day, dusk, flash, sunDirX, sunDirY, hazeStart, visibility);
            }
            BufferRenderer.drawWithGlobalProgram(b.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static float[] weatherCloudTint(Atmosphere.Weather weather) {
        return switch (weather) {
            case TORNADO, SUPERCELL -> TINT_SUPERCELL;
            case HABOOB, DUST -> TINT_HABOOB;
            case BLIZZARD, BLOWING_SNOW -> TINT_BLIZZARD;
            case ASHFALL -> TINT_ASH;
            case HURRICANE, TROPICAL_STORM, DERECHO -> TINT_HURRICANE;
            case HEATWAVE -> TINT_HEATWAVE;
            default -> TINT_DEFAULT;
        };
    }

    /**
     * Renders 4 undulating, ray-striated Aurora Borealis curtains projected onto a fixed R=76.0 celestial shell
     * so they render at full luminous intensity in BOTH vanilla and Iris Watershed Light shaders.
     */
    private static void drawAurora(Matrix4f view, double animTime, float strength) {
        if (strength <= 0.02f) return;
        final double shellR = 76.0;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA,
            com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE); // Additive luminous curtains
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        try {
            var b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            int steps = 54;
            for (int ribbon = 0; ribbon < 4; ribbon++) {
                double baseZ = -58.0 + ribbon * 26.0;
                double baseY = 26.0 + ribbon * 6.5;
                double ribbonH = 24.0 + ribbon * 4.0;
                float rAlpha = strength * (ribbon == 1 || ribbon == 2 ? 0.44f : 0.30f);
                for (int i = 0; i < steps; i++) {
                    double u0 = (i / (double) steps) * 2.0 - 1.0;
                    double u1 = ((i + 1) / (double) steps) * 2.0 - 1.0;
                    double x0 = u0 * 84.0, x1 = u1 * 84.0;
                    double z0 = baseZ + Math.sin(u0 * 3.8 + animTime * 0.45 + ribbon * 1.7) * 15.0
                        + Math.cos(u0 * 7.4 - animTime * 0.30 + ribbon) * 5.5;
                    double z1 = baseZ + Math.sin(u1 * 3.8 + animTime * 0.45 + ribbon * 1.7) * 15.0
                        + Math.cos(u1 * 7.4 - animTime * 0.30 + ribbon) * 5.5;
                    double yBot0 = baseY + Math.sin(u0 * 2.6 + animTime * 0.22 + ribbon) * 4.5;
                    double yBot1 = baseY + Math.sin(u1 * 2.6 + animTime * 0.22 + ribbon) * 4.5;

                    // Vertical magnetic field-line ray striations + gentle curtain wave shimmer
                    double rays0 = 0.60 + 0.40 * Math.sin(u0 * 24.0 + animTime * 1.65 + ribbon * 2.7)
                        * Math.cos(u0 * 11.0 - animTime * 0.9);
                    double rays1 = 0.60 + 0.40 * Math.sin(u1 * 24.0 + animTime * 1.65 + ribbon * 2.7)
                        * Math.cos(u1 * 11.0 - animTime * 0.9);
                    float edge0 = (float) Math.sin(Math.PI * (i / (double) steps));
                    float edge1 = (float) Math.sin(Math.PI * ((i + 1) / (double) steps));
                    float aBot0 = rAlpha * edge0 * (float) rays0;
                    float aBot1 = rAlpha * edge1 * (float) rays1;
                    float aMid0 = aBot0 * 0.68f;
                    float aMid1 = aBot1 * 0.68f;

                    double yMid0 = yBot0 + ribbonH * 0.46, yMid1 = yBot1 + ribbonH * 0.46;
                    double yTop0 = yBot0 + ribbonH, yTop1 = yBot1 + ribbonH;

                    // Project all vertices onto exact R=76.0 dome shell
                    emitShellVertex(b, view, x0, yBot0, z0, shellR, 0.14f, 0.98f, 0.56f, aBot0);
                    emitShellVertex(b, view, x1, yBot1, z1, shellR, 0.14f, 0.98f, 0.56f, aBot1);
                    emitShellVertex(b, view, x1, yMid1, z1 * 0.93, shellR, 0.16f, 0.78f, 0.96f, aMid1);
                    emitShellVertex(b, view, x0, yMid0, z0 * 0.93, shellR, 0.16f, 0.78f, 0.96f, aMid0);

                    emitShellVertex(b, view, x0, yMid0, z0 * 0.93, shellR, 0.16f, 0.78f, 0.96f, aMid0);
                    emitShellVertex(b, view, x1, yMid1, z1 * 0.93, shellR, 0.16f, 0.78f, 0.96f, aMid1);
                    emitShellVertex(b, view, x1, yTop1, z1 * 0.86, shellR, 0.72f, 0.22f, 0.88f, 0.0f);
                    emitShellVertex(b, view, x0, yTop0, z0 * 0.86, shellR, 0.72f, 0.22f, 0.88f, 0.0f);
                }
            }
            BufferRenderer.drawWithGlobalProgram(b.end());
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void emitShellVertex(BufferBuilder b, Matrix4f view, double x, double y, double z,
                                        double shellR, float r, float g, float bl, float a) {
        double inv = shellR / Math.max(1e-4, Math.sqrt(x * x + y * y + z * z));
        b.vertex(view, (float) (x * inv), (float) (y * inv), (float) (z * inv)).color(r, g, bl, a);
    }

    private static final float[] SKY_HEIGHT = {-1, -.35f, 0, .23f, .62f, 1};

    private static void drawHaze(Matrix4f view, double haze, double rain, float flash, double dusk, double sunDirX) {
        // FogMixin already applies atmospheric weather color grading to ShaderFogColor; avoid double-tinting the horizon.
        float[] color = RenderSystem.getShaderFogColor();
        float hr = Math.min(1f, color[0] + flash * 0.42f);
        float hg = Math.min(1f, color[1] + flash * 0.46f);
        float hb = Math.min(1f, color[2] + flash * 0.54f);
        double cover = Math.max(Field.smooth(Field.clamp((haze - .28) / .42, 0, 1)), flash * 0.32);
        double twilightBand = dusk * 0.32;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        try {
            var vertices = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (int ring = 0; ring < SKY_HEIGHT.length - 1; ring++) {
                for (int side = 0; side < 32; side++) {
                    for (int corner = 0; corner < 4; corner++) {
                        float up = SKY_HEIGHT[ring + (corner >= 2 ? 1 : 0)];
                        double angle = (side + (corner == 1 || corner == 2 ? 1 : 0)) * Math.PI / 16;
                        double cosA = Math.cos(angle), sinA = Math.sin(angle);
                        double arc = 72 * Math.sqrt(Math.max(0, 1 - up * up));
                        float horizonWarmth = (float) (twilightBand * Math.max(0.0, cosA * sunDirX)
                            * Math.max(0.0, 1.0 - Math.abs(up) * 2.8));
                        float r = Math.min(1f, hr + horizonWarmth * 0.65f);
                        float g = Math.min(1f, hg + horizonWarmth * 0.24f);
                        float bl = Math.min(1f, hb + horizonWarmth * 0.06f);
                        float baseAlpha = (float) (cover * (1 - Math.max(0, up) * (.80 - .42 * rain)));
                        float alpha = Math.min(0.96f, Math.max(baseAlpha, horizonWarmth * 0.62f));
                        vertices.vertex(view, (float) (cosA * arc), 72 * up, (float) (sinA * arc))
                            .color(r, g, bl, alpha);
                    }
                }
            }
            BufferRenderer.drawWithGlobalProgram(vertices.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void draw(BufferBuilder b, Matrix4f m, Puff p, double day, double dusk, float flash,
                             double sunDirX, double sunDirY, float hazeStart, float visibility) {
        double horizontal = Math.max(.01, Math.hypot(p.x, p.z)), length = Math.max(.01, Math.sqrt(p.distSq));
        double nearFace = Math.max(0, length - .8 * Math.max(p.width, p.height));
        double air = 1 - Field.smooth(Field.clamp((nearFace - hazeStart) / (visibility - hazeStart), 0, 1));
        double rx = p.z / horizontal, rz = -p.x / horizontal;
        double ux = -p.x * p.y / (horizontal * length), uy = horizontal / length, uz = -p.z * p.y / (horizontal * length);
        double scale = Math.min(1, 84 / (length + p.width + p.height));

        // Directional Henyey-Greenstein-inspired sun scattering: silver-gold rims toward sun, cool twilight shadows opposite
        double sunDot = (p.x * sunDirX + p.y * sunDirY) / length;
        double sunSide = Math.max(0.0, sunDot);
        double silverRim = Math.pow(sunSide, 3.6) * (0.18 + 0.34 * dusk) * day;
        double twilightShade = (1.0 - sunSide) * dusk * 0.14;

        float light = (float) Math.min(1.08, p.shade * (.29 + .71 * day) + flash * 0.42 + silverRim * 0.55);
        float cr = (float) Math.min(1.0, light * p.tintR * (1.0 + dusk * (0.16 + 0.24 * sunSide)) + silverRim * 0.22);
        float cg = (float) Math.min(1.0, light * p.tintG * (1.0 + dusk * (-0.06 + 0.10 * sunSide)) + silverRim * 0.14);
        float cb = (float) Math.min(1.0, light * p.tintB * (1.0 - dusk * (0.16 - 0.08 * sunSide) + twilightShade) + flash * 0.14 + silverRim * 0.08);

        for (int i = 0; i < 4; i++) {
            int a = CORNER_X[i], c = CORNER_Y[i];
            double hw = a * p.width, hh = c * p.height;
            float u = (float) ((p.sprite % 4 + (a < 0 ? .004 : .996)) / 4);
            float v = (float) ((p.sprite / 4 + (c > 0 ? .004 : .996)) / 2);
            b.vertex(m, (float) ((p.x + hw * rx + hh * ux) * scale), (float) ((p.y + hh * uy) * scale),
                (float) ((p.z + hw * rz + hh * uz) * scale))
                .texture(u, v).color(cr, cg, cb, (float) (p.opacity * air));
        }
    }

    private StormSky() {}
}
