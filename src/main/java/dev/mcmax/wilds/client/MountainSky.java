package dev.mcmax.wilds.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.mcmax.wilds.SkylineMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * 3-tier parallax distant terrain backdrop with aerial perspective, alpine snowcap radiance,
 * and directional golden-hour alpenglow. Near chunks and Distant Horizons meshes render over it.
 */
final class MountainSky {
    private static SkylineMap map;
    private static ClientWorld world;
    private static Vec3d lastEye;
    private static int lastRange;
    private static final int BANDS = 3;
    private static final int STEPS = 180;
    private static final float[] BAND_RADIUS = {81.5f, 83.5f, 85.5f}; // Inside Watershed Light [79.9, 96.0) shell
    private static final float[][] slopes = new float[BANDS][STEPS];
    private static final float[][] prominence = new float[BANDS][STEPS];
    private static final float[][] snowcap = new float[BANDS][STEPS];

    static void set(SkylineMap incoming, ClientWorld dimension) {
        map = incoming;
        world = dimension;
        lastEye = null;
    }

    /** Samples distant terrain elevation for grounding far-away weather funnels in unloaded chunks. */
    static double sampleGroundY(double x, double z) {
        return map != null ? map.height(x, z) : Double.NaN;
    }

    static void draw(Matrix4f matrix, Camera camera, float delta, float visibility) {
        var client = MinecraftClient.getInstance();
        int range = Math.min(WildernessClient.sight(client), (int) visibility);
        if (map == null || world != client.world || range < 900) return;

        Vec3d eye = camera.getPos();
        if (lastEye == null || eye.squaredDistanceTo(lastEye) > 64 || Math.abs(lastRange - range) > 96) {
            lastEye = eye;
            lastRange = range;
            int splitNear = Math.max(920, (int) (range * 0.42));
            int splitMid = Math.max(splitNear + 240, (int) (range * 0.72));
            int[] dStart = {splitMid, splitNear, 740};
            int[] dEnd = {range, splitMid, splitNear};
            int[] dStep = {120, 96, 80};

            for (int band = 0; band < BANDS; band++) {
                for (int i = 0; i < STEPS; i++) {
                    double angle = 2.0 * Math.PI * i / STEPS;
                    double dx = Math.cos(angle), dz = Math.sin(angle);
                    double highest = -0.18;
                    double relief = 0.0;
                    for (int d = dStart[band]; d <= dEnd[band]; d += dStep[band]) {
                        double elevation = map.height(eye.x + dx * d, eye.z + dz * d);
                        double slope = (elevation - eye.y - 12.0) / d;
                        if (slope > highest) {
                            highest = slope;
                            relief = elevation - 63.0;
                        }
                    }
                    slopes[band][i] = (float) highest;
                    prominence[band][i] = (float) Math.clamp((relief - 22.0) / 130.0, 0.0, 1.0);
                    snowcap[band][i] = (float) Math.clamp((relief - 102.0) / 72.0, 0.0, 1.0);
                }
            }
        }

        float[] fog = RenderSystem.getShaderFogColor();
        float light = world.getSkyBrightness(delta);
        float rain = world.getRainGradient(delta);
        double sunAngle = world.getSkyAngle(delta) * 2.0 * Math.PI;
        double sunDirX = -Math.sin(sunAngle); // +X East at sunrise, -X West at sunset
        float dusk = (float) Math.pow(1.0 - Math.min(1.0, Math.abs(Math.cos(sunAngle)) * 3.0), 2.0) * (1.0f - rain * 0.75f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        try {
            var buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (int band = 0; band < BANDS; band++) {
                float rad = BAND_RADIUS[band];
                float baseShade = band == 0 ? 0.87f : (band == 1 ? 0.76f : 0.65f);
                float hazeBlue = (band == 0 ? 0.036f : (band == 1 ? 0.022f : 0.010f)) * light;
                float topAlphaScale = band == 0 ? 0.46f : (band == 1 ? 0.54f : 0.62f);

                for (int i = 0; i < STEPS; i++) {
                    for (int k = 0; k < 4; k++) {
                        int n = (i + (k == 1 || k == 2 ? 1 : 0)) % STEPS;
                        double a = n * 2.0 * Math.PI / STEPS;
                        boolean top = k >= 2;
                        double cosA = Math.cos(a), sinA = Math.sin(a);
                        float sunFacing = (float) Math.max(0.0, cosA * sunDirX);
                        float shade = baseShade + (float) (0.045 * cosA * sunDirX) + (top ? 0.03f : -0.02f);

                        // Snowcap radiance on high alpine crests + warm rose-gold alpenglow at dawn/dusk
                        float snow = top ? snowcap[band][n] : 0.0f;
                        float alpenglow = top ? dusk * (0.28f + 0.72f * sunFacing) * (0.35f + 0.65f * snow) : 0.0f;
                        float snowLift = snow * light * (0.14f - band * 0.02f) * (1.0f - rain * 0.55f);

                        float r = Math.min(1.0f, fog[0] * shade + snowLift * 0.98f + alpenglow * 0.24f);
                        float g = Math.min(1.0f, fog[1] * shade + snowLift * 1.00f + alpenglow * 0.09f);
                        float b = Math.min(1.0f, fog[2] * shade + hazeBlue + snowLift * 1.06f + alpenglow * 0.04f);
                        float alpha = Math.min(0.95f, (top ? topAlphaScale : 0.22f) * prominence[band][n]);

                        buffer.vertex(matrix, (float) (rad * cosA), rad * (top ? slopes[band][n] : -0.22f), (float) (rad * sinA))
                            .color(r, g, b, alpha);
                    }
                }
            }
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}
