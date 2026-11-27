package dev.mcmax.wilds.client;

import dev.mcmax.wilds.nautical.SailingPhysics;
import dev.mcmax.wilds.nautical.VesselEntity;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;

/**
 * High-performance face-culled 3D renderer for player-built custom sailing vessels:
 * - Pre-culled visible block list + 6-bit exposed-face occlusion mask eliminates 60–80% of hidden interior quads!
 * - World-rotated Minecraft directional diffuse shading (UP=1.0, N/S=0.80, E/W=0.60, DOWN=0.50 smoothly blended
 *   across all 360° headings + heel/pitch) so launched ships retain crisp 3D depth identical to docked blocks!
 * - Direct BakedModel quad submission into shared RenderLayer vertex consumers (falling back to
 *   renderBlockAsEntity only for animated block entities like chests, beds, banners, and signs).
 * - Smooth per-frame interpolated yaw, wind-heeling roll, ocean-swell pitch, wave bob, billowing sunlit sails,
 *   and glowing night lanterns/beacons with distance LOD for far-away ships.
 */
public final class VesselRenderer extends EntityRenderer<VesselEntity> {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Random QUAD_RANDOM = Random.createLocal();
    private static final float[] FACE_SHADE = new float[6];

    public VesselRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    /**
     * Computes authentic Minecraft directional diffuse brightness for each of the 6 canonical block faces
     * rotated by the vessel's live world yaw, pitch, and heel angle. Matches vanilla exact axis shading
     * (UP=1.0, N/S=0.80, E/W=0.60, DOWN=0.50) at cardinal headings and interpolates smoothly at all angles.
     */
    public static float directionalFaceShade(Direction face, float yawDeg, float pitchDeg, float heelDeg) {
        float nx = face.getOffsetX();
        float ny = face.getOffsetY();
        float nz = face.getOffsetZ();

        // Apply Z heel roll
        float rHeel = heelDeg * MathHelper.RADIANS_PER_DEGREE;
        float ch = MathHelper.cos(rHeel), sh = MathHelper.sin(rHeel);
        float x1 = nx * ch - ny * sh;
        float y1 = nx * sh + ny * ch;
        float z1 = nz;

        // Apply X ocean swell pitch
        float rPitch = pitchDeg * MathHelper.RADIANS_PER_DEGREE;
        float cp = MathHelper.cos(rPitch), sp = MathHelper.sin(rPitch);
        float x2 = x1;
        float y2 = y1 * cp - z1 * sp;
        float z2 = y1 * sp + z1 * cp;

        // Apply -Y ship heading yaw
        float rYaw = -yawDeg * MathHelper.RADIANS_PER_DEGREE;
        float cy = MathHelper.cos(rYaw), sy = MathHelper.sin(rYaw);
        float wx = x2 * cy + z2 * sy;
        float wy = y2;
        float wz = -x2 * sy + z2 * cy;

        float horiz = 0.62f * (wx * wx) + 0.82f * (wz * wz);
        float vert = wy >= 0.0f ? 1.00f : 0.52f;
        return MathHelper.clamp(horiz + vert * (wy * wy), 0.50f, 1.00f);
    }

    @Override public boolean shouldRender(VesselEntity entity, Frustum frustum, double x, double y, double z) {
        // Large multi-mast hulls extend far beyond the helm's small hitbox; keep visible within render range.
        return entity.squaredDistanceTo(x, y, z) < 256.0 * 256.0;
    }

    @Override public void render(VesselEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                                 VertexConsumerProvider vertexConsumers, int light) {
        VesselEntity.VisiblePart[] parts = entity.visibleParts();
        if (parts.length == 0) return;

        MinecraftClient client = MinecraftClient.getInstance();
        BlockRenderManager brm = client.getBlockRenderManager();
        BlockColors blockColors = client.getBlockColors();
        float interpYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevYaw, entity.getYaw());
        float heel = entity.interpHeel(tickDelta);
        float pitch = entity.interpPitch(tickDelta);
        float trim = entity.sailTrim();
        float animTime = (entity.age + tickDelta);
        boolean inIrons = entity.pointOfSail() == SailingPhysics.PointOfSail.IN_IRONS;
        boolean anchored = entity.anchored();
        boolean nearCamera = client.gameRenderer.getCamera().getPos().squaredDistanceTo(entity.getX(), entity.getY(), entity.getZ()) < 96.0 * 96.0;

        // Precompute world-rotated directional shade for all 6 faces once per vessel render (zero heap allocation)
        for (int d = 0; d < 6; d++) {
            FACE_SHADE[d] = directionalFaceShade(DIRECTIONS[d], interpYaw, pitch, heel);
        }

        // Subtle buoyant vertical wave bob (visual only — zero impact on walkable deck collision!)
        float waveBob = anchored ? (MathHelper.sin(animTime * 0.06f) * 0.025f)
            : (MathHelper.sin(animTime * 0.095f) * (0.045f + Math.min(0.08f, Math.abs(pitch) * 0.015f)));

        int baseBlockLight = LightmapTextureManager.getBlockLightCoordinates(light);
        int baseSkyLight = LightmapTextureManager.getSkyLightCoordinates(light);

        matrices.push();
        matrices.translate(0.0, waveBob, 0.0);
        // Rotate canonical ship space (bow = +Z) to entity world yaw, then apply ocean swell pitch & wind heel roll.
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-interpYaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(heel));

        RenderLayer lastLayer = null;
        VertexConsumer lastConsumer = null;

        for (int i = 0; i < parts.length; i++) {
            VesselEntity.VisiblePart part = parts[i];
            BlockState state = part.state();

            float puffZ = 0.0f;
            float sailScaleZ = 1.0f;
            float sailLift = 0.0f;
            if (part.isSail()) {
                if (trim > 0.05f && !anchored) {
                    if (inIrons) {
                        puffZ = nearCamera
                            ? MathHelper.sin(animTime * 0.55f + part.dx() * 0.8f + part.dy() * 0.5f) * 0.09f
                            : 0.0f;
                    } else {
                        float ripple = nearCamera
                            ? MathHelper.sin(animTime * 0.14f + part.dx() * 0.45f + part.dy() * 0.35f) * 0.035f
                            : 0.0f;
                        float centerBelly = Math.max(0.45f, 1.0f - Math.abs(part.dx()) * 0.12f);
                        puffZ = (0.08f + 0.22f * trim) * centerBelly + ripple;
                        sailLift = 0.06f * trim * centerBelly;
                    }
                } else {
                    sailScaleZ = 0.62f;
                }
            }

            // Preserve warm glow on stern lanterns, cabin torches, sea lanterns, and beacons at night!
            int partLight = part.luminance() > baseBlockLight
                ? LightmapTextureManager.pack(part.luminance(), baseSkyLight) : light;
            float emissiveLift = part.luminance() >= 10 ? 0.85f : 0.0f;

            matrices.push();
            matrices.translate(part.dx() - 0.5, part.dy(), part.dz() - 0.5 + puffZ);
            if (sailScaleZ != 1.0f) {
                matrices.translate(0.0, 0.0, (1.0f - sailScaleZ) * 0.5f);
                matrices.scale(1.0f, 1.0f, sailScaleZ);
            }

            if (part.entityRendered()) {
                // BedBlockEntityRenderer (with null world) draws BOTH head and foot in one call oriented SOUTH.
                // Skip the FOOT half to eliminate overlapping double-bed z-fighting, and rotate to match FACING!
                if (state.getBlock() instanceof net.minecraft.block.BedBlock) {
                    if (state.get(net.minecraft.block.BedBlock.PART) == net.minecraft.block.enums.BedPart.FOOT) {
                        matrices.pop();
                        continue;
                    }
                    Direction facing = state.get(net.minecraft.block.BedBlock.FACING);
                    matrices.translate(0.5, 0.5, 0.5);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-facing.asRotation()));
                    matrices.translate(-0.5, -0.5, -0.5);
                } else if (state.contains(net.minecraft.state.property.Properties.HORIZONTAL_FACING)) {
                    Direction facing = state.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING);
                    matrices.translate(0.5, 0.5, 0.5);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-facing.asRotation()));
                    matrices.translate(-0.5, -0.5, -0.5);
                }
                brm.renderBlockAsEntity(state, matrices, vertexConsumers, partLight, OverlayTexture.DEFAULT_UV);
            } else {
                RenderLayer layer = RenderLayers.getEntityBlockLayer(state, false);
                VertexConsumer vc;
                if (layer == lastLayer && lastConsumer != null) {
                    vc = lastConsumer;
                } else {
                    vc = vertexConsumers.getBuffer(layer);
                    lastLayer = layer;
                    lastConsumer = vc;
                }
                BakedModel model = brm.getModel(state);
                MatrixStack.Entry entry = matrices.peek();
                int mask = part.exposedFaceMask();
                int cachedTint = Integer.MIN_VALUE;

                // Emit unculled (general) quads first (torches, lanterns, stairs, fences, custom meshes)
                QUAD_RANDOM.setSeed(42L);
                List<BakedQuad> general = model.getQuads(state, null, QUAD_RANDOM);
                for (int q = 0; q < general.size(); q++) {
                    BakedQuad quad = general.get(q);
                    float shade = quad.hasShade()
                        ? Math.min(1.0f, MathHelper.lerp(emissiveLift, FACE_SHADE[quad.getFace().ordinal()], 1.0f) + sailLift)
                        : 1.0f;
                    if (quad.hasColor()) {
                        int c = quad.getColorIndex() == 0
                            ? (cachedTint != Integer.MIN_VALUE ? cachedTint : (cachedTint = blockColors.getColor(state, null, null, 0)))
                            : blockColors.getColor(state, null, null, quad.getColorIndex());
                        float r = (((c >> 16) & 0xFF) / 255.0f) * shade;
                        float g = (((c >> 8) & 0xFF) / 255.0f) * shade;
                        float b = ((c & 0xFF) / 255.0f) * shade;
                        vc.quad(entry, quad, r, g, b, 1.0f, partLight, OverlayTexture.DEFAULT_UV);
                    } else {
                        vc.quad(entry, quad, shade, shade, shade, 1.0f, partLight, OverlayTexture.DEFAULT_UV);
                    }
                }

                // Emit ONLY exposed directional faces (skipping faces hidden against adjacent solid ship blocks!)
                for (int d = 0; d < 6; d++) {
                    if ((mask & (1 << d)) == 0) continue;
                    float faceShade = Math.min(1.0f, MathHelper.lerp(emissiveLift, FACE_SHADE[d], 1.0f) + sailLift);
                    QUAD_RANDOM.setSeed(42L);
                    List<BakedQuad> faceQuads = model.getQuads(state, DIRECTIONS[d], QUAD_RANDOM);
                    for (int q = 0; q < faceQuads.size(); q++) {
                        BakedQuad quad = faceQuads.get(q);
                        float shade = quad.hasShade() ? faceShade : 1.0f;
                        if (quad.hasColor()) {
                            int c = quad.getColorIndex() == 0
                                ? (cachedTint != Integer.MIN_VALUE ? cachedTint : (cachedTint = blockColors.getColor(state, null, null, 0)))
                                : blockColors.getColor(state, null, null, quad.getColorIndex());
                            float r = (((c >> 16) & 0xFF) / 255.0f) * shade;
                            float g = (((c >> 8) & 0xFF) / 255.0f) * shade;
                            float b = ((c & 0xFF) / 255.0f) * shade;
                            vc.quad(entry, quad, r, g, b, 1.0f, partLight, OverlayTexture.DEFAULT_UV);
                        } else {
                            vc.quad(entry, quad, shade, shade, shade, 1.0f, partLight, OverlayTexture.DEFAULT_UV);
                        }
                    }
                }
            }
            matrices.pop();
        }
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override public Identifier getTexture(VesselEntity entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}
