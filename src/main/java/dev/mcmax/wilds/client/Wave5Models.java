package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Bespoke animated 3D models for Wave 5:
 * Bluefin Tuna, Emperor Angelfish, Northern Pike, Orca, Ocean Sunfish, Reef Octopus,
 * Field Mouse, and Woodland Raccoon.
 */
public final class Wave5Models {
    private Wave5Models() {}

    // 1. BLUEFIN TUNA (64x32) — Sleek metallic torpedo + crescent forked tail & finlets
    public static final class BluefinTunaModel extends SinglePartEntityModel<BluefinTunaEntity> {
        private final ModelPart root, body, tail, finL, finR;
        public BluefinTunaModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.tail = body.getChild("tail");
            this.finL = body.getChild("fin_l");
            this.finR = body.getChild("fin_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.5f, -3.0f, -6.0f, 5, 6, 12)
                .uv(24, 0).cuboid(-1.8f, -2.0f, -9.0f, 3.6f, 4, 3) // Tapered snout
                .uv(0, 18).cuboid(-0.5f, -6.0f, -2.0f, 1, 3, 6),  // Swept dorsal fin
                ModelTransform.pivot(0, 20.5f, 0));
            body.addChild("fin_l", ModelPartBuilder.create().uv(24, 10).cuboid(0.0f, -0.5f, -1.5f, 4, 1, 3),
                ModelTransform.pivot(2.5f, 0.8f, -2.0f));
            body.addChild("fin_r", ModelPartBuilder.create().uv(24, 15).cuboid(-4.0f, -0.5f, -1.5f, 4, 1, 3),
                ModelTransform.pivot(-2.5f, 0.8f, -2.0f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(38, 0).cuboid(-0.8f, -1.5f, 0.0f, 1.6f, 3, 4)
                .uv(38, 9).cuboid(-0.5f, -4.5f, 3.0f, 1, 9, 4),
                ModelTransform.pivot(0, 0, 6.0f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(BluefinTunaEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            body.yaw = MathHelper.sin(anim * 0.35f) * 0.08f;
            tail.yaw = -MathHelper.sin(anim * 0.35f - 0.6f) * 0.42f;
            finL.roll = 0.25f + MathHelper.sin(anim * 0.25f) * 0.14f;
            finR.roll = -0.25f - MathHelper.sin(anim * 0.25f) * 0.14f;
        }
    }

    // 2. EMPEROR ANGELFISH (32x32) — Tall jewel-striped disc body + trailing dorsal/anal fins
    public static final class EmperorAngelfishModel extends SinglePartEntityModel<EmperorAngelfishEntity> {
        private final ModelPart root, body, tail;
        public EmperorAngelfishModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.tail = body.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-1.2f, -4.0f, -4.5f, 2.4f, 8, 9)
                .uv(0, 18).cuboid(-0.5f, -6.5f, -1.5f, 1, 3, 7)
                .uv(16, 18).cuboid(-0.5f, 3.5f, -1.0f, 1, 3, 6),
                ModelTransform.pivot(0, 20.0f, 0));
            body.addChild("tail", ModelPartBuilder.create().uv(22, 0).cuboid(-0.4f, -2.5f, 0.0f, 0.8f, 5, 3),
                ModelTransform.pivot(0, 0, 4.5f));
            return TexturedModelData.of(data, 32, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(EmperorAngelfishEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            body.yaw = MathHelper.sin(anim * 0.28f) * 0.10f;
            tail.yaw = -MathHelper.sin(anim * 0.28f - 0.5f) * 0.45f;
        }
    }

    // 3. NORTHERN PIKE (64x32) — Long slender ambush freshwater hunter with duck-bill snout
    public static final class NorthernPikeModel extends SinglePartEntityModel<NorthernPikeEntity> {
        private final ModelPart root, body, tail;
        public NorthernPikeModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.tail = body.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.0f, -2.0f, -7.0f, 4, 4, 14)
                .uv(24, 0).cuboid(-1.5f, -1.2f, -12.0f, 3, 2.4f, 5) // Long pike snout
                .uv(0, 18).cuboid(-0.5f, -4.0f, 2.5f, 1, 2, 4),    // Rear dorsal fin
                ModelTransform.pivot(0, 21.5f, 0));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(36, 0).cuboid(-0.8f, -1.5f, 0.0f, 1.6f, 3, 5)
                .uv(36, 10).cuboid(-0.5f, -3.5f, 4.0f, 1, 7, 4),
                ModelTransform.pivot(0, 0, 7.0f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(NorthernPikeEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            body.yaw = MathHelper.sin(anim * 0.30f) * 0.08f;
            tail.yaw = -MathHelper.sin(anim * 0.30f - 0.6f) * 0.38f;
        }
    }

    // 4. ORCA / KILLER WHALE (128x64) — Iconic tall curved dorsal fin, bold eyepatch & horizontal flukes
    public static final class OrcaModel extends SinglePartEntityModel<OrcaEntity> {
        private final ModelPart root, body, tail, fluke, flipL, flipR;
        public OrcaModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.tail = body.getChild("tail");
            this.fluke = tail.getChild("fluke");
            this.flipL = body.getChild("flip_l");
            this.flipR = body.getChild("flip_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-6.5f, -6.0f, -12.0f, 13, 12, 24)
                .uv(52, 0).cuboid(-5.0f, -4.5f, -20.0f, 10, 9, 8)   // Blunt killer-whale head
                .uv(0, 38).cuboid(-1.0f, -16.5f, -2.0f, 2, 11, 7),  // Iconic tall dorsal fin!
                ModelTransform.pivot(0, 17.5f, 0));
            body.addChild("flip_l", ModelPartBuilder.create().uv(52, 20).cuboid(0.0f, -1.0f, -3.5f, 9, 2, 7),
                ModelTransform.pivot(6.5f, 3.0f, -5.0f));
            body.addChild("flip_r", ModelPartBuilder.create().uv(52, 32).cuboid(-9.0f, -1.0f, -3.5f, 9, 2, 7),
                ModelTransform.pivot(-6.5f, 3.0f, -5.0f));
            ModelPartData tail = body.addChild("tail", ModelPartBuilder.create()
                .uv(86, 0).cuboid(-4.0f, -4.0f, 0.0f, 8, 8, 12),
                ModelTransform.pivot(0, 0.5f, 12.0f));
            tail.addChild("fluke", ModelPartBuilder.create().uv(86, 22).cuboid(-10.0f, -1.0f, 0.0f, 20, 2, 8),
                ModelTransform.pivot(0, 0.5f, 11.5f));
            return TexturedModelData.of(data, 128, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(OrcaEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float t = anim * 0.22f;
            // Cetaceans swim with vertical tail-fluke strokes!
            body.pitch = MathHelper.sin(t) * 0.07f;
            tail.pitch = MathHelper.sin(t - 0.7f) * 0.28f;
            fluke.pitch = MathHelper.sin(t - 1.3f) * 0.38f;
            flipL.roll = 0.22f + MathHelper.sin(t) * 0.12f;
            flipR.roll = -0.22f - MathHelper.sin(t) * 0.12f;
        }
    }

    // 5. OCEAN SUNFISH / MOLA MOLA (64x64) — Towering compressed disc + waving tall dorsal/anal fins
    public static final class OceanSunfishModel extends SinglePartEntityModel<OceanSunfishEntity> {
        private final ModelPart root, body, topFin, botFin;
        public OceanSunfishModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.topFin = body.getChild("top_fin");
            this.botFin = body.getChild("bot_fin");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0f, -9.0f, -8.0f, 6, 18, 16)
                .uv(0, 36).cuboid(-2.0f, -7.0f, 8.0f, 4, 14, 4), // Frilled clavus rear edge
                ModelTransform.pivot(0, 14.0f, 0));
            body.addChild("top_fin", ModelPartBuilder.create().uv(36, 36).cuboid(-1.0f, -12.0f, -2.5f, 2, 12, 5),
                ModelTransform.pivot(0, -8.5f, 3.0f));
            body.addChild("bot_fin", ModelPartBuilder.create().uv(50, 36).cuboid(-1.0f, 0.0f, -2.5f, 2, 12, 5),
                ModelTransform.pivot(0, 8.5f, 3.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(OceanSunfishEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float wave = MathHelper.sin(anim * 0.16f) * 0.45f;
            topFin.roll = wave;
            botFin.roll = -wave;
            body.roll = MathHelper.sin(anim * 0.12f) * 0.08f;
        }
    }

    // 6. REEF OCTOPUS (64x64) — Rounded expressive head + 8 compact curling arms
    public static final class ReefOctopusModel extends SinglePartEntityModel<ReefOctopusEntity> {
        private final ModelPart root, head;
        private final ModelPart[] arms = new ModelPart[8];
        public ReefOctopusModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            for (int i = 0; i < 8; i++) arms[i] = head.getChild("arm_" + i);
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.5f, -6.5f, -4.5f, 9, 7, 9)
                .uv(0, 18).cuboid(-3.5f, -1.0f, -3.5f, 7, 4, 7),
                ModelTransform.pivot(0, 18.0f, 0));
            for (int i = 0; i < 8; i++) {
                float ang = (float) (i * Math.PI * 0.25);
                head.addChild("arm_" + i, ModelPartBuilder.create()
                    .uv(36, 0).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 10),
                    ModelTransform.of(MathHelper.sin(ang) * 3.0f, 2.2f, MathHelper.cos(ang) * 3.0f, 0, ang, 0));
            }
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(ReefOctopusEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            head.pivotY = 18.0f + MathHelper.sin(anim * 0.18f) * 0.7f;
            for (int i = 0; i < 8; i++) {
                arms[i].pitch = -0.22f + MathHelper.sin(anim * 0.24f + i * 0.85f) * 0.34f;
            }
        }
    }

    // 7. FIELD MOUSE (32x32) — Tiny round whiskered woodland mouse + twitching ears & long tail
    public static final class FieldMouseModel extends SinglePartEntityModel<FieldMouseEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public FieldMouseModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.tail = body.getChild("tail");
            this.fl = body.getChild("fl");
            this.fr = body.getChild("fr");
            this.bl = body.getChild("bl");
            this.br = body.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.0f, -2.5f, -3.0f, 4, 3.5f, 6),
                ModelTransform.pivot(0, 22.0f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(0, 12).cuboid(-1.5f, -1.5f, -3.5f, 3, 2.5f, 3.5f)
                .uv(14, 12).cuboid(1.0f, -2.6f, -1.2f, 1.5f, 1.8f, 0.8f)   // Round ears
                .uv(19, 12).cuboid(-2.5f, -2.6f, -1.2f, 1.5f, 1.8f, 0.8f),
                ModelTransform.pivot(0, -0.5f, -3.0f));
            body.addChild("tail", ModelPartBuilder.create().uv(0, 20).cuboid(-0.4f, -0.4f, 0.0f, 0.8f, 0.8f, 7),
                ModelTransform.pivot(0, 0.0f, 3.0f));
            body.addChild("fl", ModelPartBuilder.create().uv(22, 0).cuboid(-0.5f, 0, -0.5f, 1, 1.8f, 1), ModelTransform.pivot(1.2f, 0.5f, -1.8f));
            body.addChild("fr", ModelPartBuilder.create().uv(22, 0).cuboid(-0.5f, 0, -0.5f, 1, 1.8f, 1), ModelTransform.pivot(-1.2f, 0.5f, -1.8f));
            body.addChild("bl", ModelPartBuilder.create().uv(22, 4).cuboid(-0.5f, 0, -0.5f, 1, 1.8f, 1), ModelTransform.pivot(1.2f, 0.5f, 1.8f));
            body.addChild("br", ModelPartBuilder.create().uv(22, 4).cuboid(-0.5f, 0, -0.5f, 1, 1.8f, 1), ModelTransform.pivot(-1.2f, 0.5f, 1.8f));
            return TexturedModelData.of(data, 32, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(FieldMouseEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float scurry = MathHelper.cos(limbAngle * 1.4f) * 1.1f * limbDistance;
            fl.pitch = scurry; br.pitch = scurry;
            fr.pitch = -scurry; bl.pitch = -scurry;
            head.yaw = MathHelper.clamp(yaw * 0.01745f, -0.6f, 0.6f);
            head.pitch = MathHelper.clamp(pitch * 0.01745f, -0.4f, 0.4f) + MathHelper.sin(anim * 0.55f) * 0.05f;
            tail.yaw = MathHelper.sin(anim * 0.35f) * 0.25f;
            boolean upright = e.posture() == WildlifePosture.BUILDING || e.posture() == WildlifePosture.GRAZING;
            body.pitch = upright ? -0.45f : 0f;
        }
    }

    // 8. WOODLAND RACCOON (64x64) — Bandit eye-mask, ringed bushy tail & sneaky raiding paws!
    public static final class RaccoonModel extends SinglePartEntityModel<RaccoonEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public RaccoonModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.tail = body.getChild("tail");
            this.fl = body.getChild("fl");
            this.fr = body.getChild("fr");
            this.bl = body.getChild("bl");
            this.br = body.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.0f, -3.5f, -5.5f, 8, 7, 11),
                ModelTransform.pivot(0, 17.5f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(0, 20).cuboid(-3.5f, -3.0f, -5.5f, 7, 5.5f, 6)
                .uv(28, 20).cuboid(-1.8f, -0.6f, -8.0f, 3.6f, 2.6f, 3)   // Pointed bandit snout
                .uv(28, 28).cuboid(2.0f, -4.8f, -2.5f, 1.8f, 2.2f, 1.2f) // Rounded ears
                .uv(36, 28).cuboid(-3.8f, -4.8f, -2.5f, 1.8f, 2.2f, 1.2f),
                ModelTransform.pivot(0, -1.0f, -5.2f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(0, 36).cuboid(-2.2f, -2.2f, 0.0f, 4.4f, 4.4f, 11),   // Iconic ringed bushy tail!
                ModelTransform.pivot(0, -0.5f, 5.5f));
            body.addChild("fl", ModelPartBuilder.create().uv(40, 0).cuboid(-1.2f, 0, -1.2f, 2.4f, 5.5f, 2.4f), ModelTransform.pivot(2.4f, 1.0f, -3.5f));
            body.addChild("fr", ModelPartBuilder.create().uv(40, 0).cuboid(-1.2f, 0, -1.2f, 2.4f, 5.5f, 2.4f), ModelTransform.pivot(-2.4f, 1.0f, -3.5f));
            body.addChild("bl", ModelPartBuilder.create().uv(40, 10).cuboid(-1.3f, 0, -1.3f, 2.6f, 5.5f, 2.6f), ModelTransform.pivot(2.4f, 1.0f, 3.5f));
            body.addChild("br", ModelPartBuilder.create().uv(40, 10).cuboid(-1.3f, 0, -1.3f, 2.6f, 5.5f, 2.6f), ModelTransform.pivot(-2.4f, 1.0f, 3.5f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RaccoonEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float walk = MathHelper.cos(limbAngle * 0.85f) * 1.1f * limbDistance;
            fl.pitch = walk; br.pitch = walk;
            fr.pitch = -walk; bl.pitch = -walk;
            head.yaw = MathHelper.clamp(yaw * 0.01745f, -0.7f, 0.7f);
            head.pitch = MathHelper.clamp(pitch * 0.01745f, -0.5f, 0.5f);
            tail.pitch = -0.18f + MathHelper.sin(anim * 0.16f) * 0.12f;
            tail.yaw = MathHelper.sin(anim * 0.12f) * 0.20f;
            WildlifePosture p = e.posture();
            if (p == WildlifePosture.BUILDING || p == WildlifePosture.GRAZING) {
                // Sitting up on haunches with busy dexterous paws prying chests / washing food!
                body.pitch = -0.52f;
                body.pivotY = 16.5f;
                fl.pitch = -0.95f + MathHelper.sin(anim * 0.65f) * 0.28f;
                fr.pitch = -0.95f - MathHelper.sin(anim * 0.65f) * 0.28f;
            } else if (p == WildlifePosture.STALKING) {
                body.pitch = 0.08f;
                body.pivotY = 18.8f;
            } else {
                body.pitch = 0f;
                body.pivotY = 17.5f;
            }
        }
    }
}
