package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Bespoke 3D entity models for all 12 McMax 2 native wildlife species with rich procedural posture animations:
 * breathing, grazing, drinking, alert scanning, resting curl, feline stalking & leaping pounce, grizzly rearing
 * & river fishing, crocodile jaw snap & ambush float, eagle thermal soaring & stoop dives, ram horn duels,
 * scent-trail sniffing, grooming/preening, wet-fur shake-offs, playful play-bows, and golden-hour calling!
 */
public final class WildlifeModels {
    private WildlifeModels() {}

    // 1. Red Deer (64x64)
    public static final class RedDeerModel extends SinglePartEntityModel<RedDeerEntity> {
        private final ModelPart root, body, head, antlers, legFL, legFR, legBL, legBR, tail;
        public RedDeerModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.antlers = head.getChild("antlers");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tail = root.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4.0f, -4.0f, -8.0f, 8, 8, 16),
                ModelTransform.pivot(0.0f, 11.0f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-2.0f, -7.0f, -2.5f, 4, 8, 4)
                .uv(16, 24).cuboid(-2.5f, -11.0f, -6.5f, 5, 5, 6)
                .uv(38, 24).cuboid(-1.5f, -9.0f, -9.5f, 3, 3, 3)
                .uv(38, 30).cuboid(-4.0f, -12.5f, -2.0f, 2, 3, 1)
                .uv(44, 30).cuboid(2.0f, -12.5f, -2.0f, 2, 3, 1),
                ModelTransform.pivot(0.0f, 9.0f, -7.0f));
            head.addChild("antlers", ModelPartBuilder.create()
                .uv(0, 38).cuboid(-4.5f, -17.0f, -3.5f, 1, 6, 1)
                .uv(4, 38).cuboid(-6.5f, -16.0f, -4.5f, 2, 1, 1)
                .uv(4, 40).cuboid(-5.5f, -19.0f, -3.5f, 1, 3, 1)
                .uv(0, 38).cuboid(3.5f, -17.0f, -3.5f, 1, 6, 1)
                .uv(4, 38).cuboid(4.5f, -16.0f, -4.5f, 2, 1, 1)
                .uv(4, 40).cuboid(4.5f, -19.0f, -3.5f, 1, 3, 1),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(48, 0).cuboid(-1.0f, 0.0f, -1.0f, 2, 11, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.6f, 13.0f, -5.5f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.6f, 13.0f, -5.5f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.6f, 13.0f, 5.5f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.6f, 13.0f, 5.5f));
            root.addChild("tail", ModelPartBuilder.create().uv(48, 14).cuboid(-1.5f, -1.0f, 0.0f, 3, 4, 2),
                ModelTransform.pivot(0.0f, 9.5f, 8.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RedDeerEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            antlers.visible = e.hasAntlers();
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            float breath = MathHelper.sin(age * 0.1f) * 0.12f;

            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            body.pivotY += breath;
            head.pivotY += breath;

            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.34f * blend;
                head.roll = MathHelper.sin(age * 1.9f - 0.8f) * 0.45f * blend;
                tail.yaw = MathHelper.sin(age * 1.9f + 0.6f) * 0.45f * blend;
                return;
            } else if (p == WildlifePosture.CALLING) {
                // Majestic dusk stag rutting bugle — neck lifted skyward!
                head.pitch = -0.58f * blend + MathHelper.sin(age * 0.3f) * 0.06f;
                head.pivotY -= 0.8f * blend;
                body.pitch = -0.06f * blend;
                tail.pitch = 0.72f * blend;
                return;
            } else if (p == WildlifePosture.PLAYING) {
                float hop = Math.abs(MathHelper.sin(age * 0.55f));
                body.pitch = -0.14f * hop;
                head.pitch = -0.25f + hop * 0.25f;
                tail.pitch = 0.85f;
                tail.yaw = MathHelper.sin(age * 0.85f) * 0.45f;
                legFL.pitch = -0.6f * hop; legFR.pitch = -0.45f * hop;
                legBL.pitch = 0.5f * hop; legBR.pitch = 0.4f * hop;
                return;
            } else if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                float dip = blend * (p == WildlifePosture.DRINKING ? 1.05f : 0.92f);
                head.pitch = dip + MathHelper.sin(age * 0.45f) * 0.10f * blend;
                head.pivotY += blend * 2.2f;
                body.pitch = blend * 0.08f;
            } else if (p == WildlifePosture.ALERT) {
                head.pitch = -0.22f * blend;
                head.yaw += MathHelper.sin(age * 0.35f) * 0.25f * blend;
                tail.pitch = 0.85f * blend;
            } else if (p == WildlifePosture.RESTING) {
                float drop = blend * 6.5f;
                body.pivotY += drop;
                head.pivotY += drop + 0.5f;
                tail.pivotY += drop;
                legFL.pivotY += drop; legFR.pivotY += drop; legBL.pivotY += drop; legBR.pivotY += drop;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                head.yaw += 0.32f * blend;
                head.pitch = 0.22f * blend;
                return;
            }

            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.15f * limbDistance;
            legFL.pitch = stride;
            legBR.pitch = stride;
            legFR.pitch = -stride;
            legBL.pitch = -stride;
            if (p != WildlifePosture.ALERT) {
                tail.pitch = 0.25f + MathHelper.sin(age * 0.14f) * 0.10f + limbDistance * 0.35f;
            }
        }
    }

    // 2. Mallard Duck (64x32)
    public static final class MallardDuckModel extends SinglePartEntityModel<MallardDuckEntity> {
        private final ModelPart root, body, head, wingL, wingR, legL, legR;
        public MallardDuckModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.wingL = root.getChild("wing_l");
            this.wingR = root.getChild("wing_r");
            this.legL = root.getChild("leg_l");
            this.legR = root.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0f, -2.5f, -4.5f, 6, 5, 9)
                .uv(30, 0).cuboid(-2.0f, -2.0f, 4.5f, 4, 2, 3),
                ModelTransform.pivot(0.0f, 18.0f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 14).cuboid(-1.5f, -5.0f, -1.5f, 3, 5, 3)
                .uv(12, 14).cuboid(-2.0f, -8.5f, -2.5f, 4, 4, 4)
                .uv(28, 14).cuboid(-1.5f, -6.5f, -5.5f, 3, 1.5f, 3),
                ModelTransform.pivot(0.0f, 17.0f, -3.5f));
            root.addChild("wing_l", ModelPartBuilder.create().uv(40, 10).cuboid(-1.0f, 0.0f, -3.0f, 1, 4, 7),
                ModelTransform.pivot(-3.0f, 16.0f, 0.0f));
            root.addChild("wing_r", ModelPartBuilder.create().uv(40, 10).mirrored().cuboid(0.0f, 0.0f, -3.0f, 1, 4, 7),
                ModelTransform.pivot(3.0f, 16.0f, 0.0f));
            ModelPartBuilder leg = ModelPartBuilder.create()
                .uv(0, 24).cuboid(-0.5f, 0.0f, -0.5f, 1, 3, 1)
                .uv(4, 24).cuboid(-1.5f, 3.0f, -2.0f, 3, 0.5f, 3);
            root.addChild("leg_l", leg, ModelTransform.pivot(-1.5f, 20.5f, 0.5f));
            root.addChild("leg_r", leg, ModelTransform.pivot(1.5f, 20.5f, 0.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(MallardDuckEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.GROOMING) {
                // Feather preening: duck tucks bill back into wing feathers with gentle nibbling bob!
                head.yaw = 1.25f * blend;
                head.pitch = (0.55f + MathHelper.sin(age * 0.72f) * 0.20f) * blend;
                wingR.roll = -(0.22f + Math.abs(MathHelper.sin(age * 0.45f)) * 0.25f) * blend;
                return;
            } else if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.35f * blend;
                wingL.roll = 0.55f * blend + MathHelper.sin(age * 1.4f) * 0.35f;
                wingR.roll = -0.55f * blend - MathHelper.sin(age * 1.4f) * 0.35f;
                return;
            }

            if (e.isTouchingWater()) {
                float bob = MathHelper.sin(age * 0.22f) * 0.35f;
                body.pivotY += bob; head.pivotY += bob; wingL.pivotY += bob; wingR.pivotY += bob;
                legL.pitch = 0.6f + MathHelper.sin(age * 0.55f) * 0.45f;
                legR.pitch = 0.6f - MathHelper.sin(age * 0.55f) * 0.45f;
            } else {
                float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.2f * limbDistance;
                legL.pitch = stride; legR.pitch = -stride;
                body.roll = MathHelper.sin(limbAngle * 0.6662f) * 0.08f * limbDistance;
            }

            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = blend * 0.95f + MathHelper.sin(age * 0.5f) * 0.14f * blend;
                body.pitch = blend * 0.24f;
            } else if (p == WildlifePosture.RESTING) {
                float drop = blend * 2.2f;
                body.pivotY += drop; head.pivotY += drop + 0.6f;
                wingL.pivotY += drop; wingR.pivotY += drop;
                head.yaw += 0.9f * blend; head.pitch = 0.35f * blend;
            }
            float flap = (MathHelper.sin(age * 0.8f) + 1.0f) * e.maxWingDeviation * 0.65f;
            wingL.roll = flap; wingR.roll = -flap;
        }
    }

    // 3. River Otter (64x32)
    public static final class RiverOtterModel extends SinglePartEntityModel<RiverOtterEntity> {
        private final ModelPart root, body, head, tail, legFL, legFR, legBL, legBR;
        public RiverOtterModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.0f, -2.5f, -6.0f, 6, 5, 12),
                ModelTransform.pivot(0.0f, 19.0f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 17).cuboid(-2.5f, -2.5f, -4.5f, 5, 4, 5)
                .uv(20, 17).cuboid(-1.5f, -1.0f, -6.0f, 3, 2, 2)
                .uv(30, 17).cuboid(-3.0f, -3.0f, -1.5f, 1, 1.5f, 1)
                .uv(34, 17).cuboid(2.0f, -3.0f, -1.5f, 1, 1.5f, 1),
                ModelTransform.pivot(0.0f, 18.5f, -5.5f));
            root.addChild("tail", ModelPartBuilder.create()
                .uv(36, 0).cuboid(-1.5f, -1.5f, 0.0f, 3, 3, 8),
                ModelTransform.pivot(0.0f, 19.5f, 6.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(36, 12).cuboid(-1.0f, 0.0f, -1.0f, 2, 3, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.2f, 21.0f, -4.0f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.2f, 21.0f, -4.0f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.2f, 21.0f, 4.0f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.2f, 21.0f, 4.0f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RiverOtterEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 2.0f) * 0.42f * blend;
                head.roll = MathHelper.sin(age * 2.0f - 0.7f) * 0.50f * blend;
                tail.yaw = MathHelper.sin(age * 2.0f + 0.5f) * 0.55f * blend;
                return;
            } else if (p == WildlifePosture.GROOMING) {
                body.pitch = -0.18f * blend;
                head.pitch = (0.45f + MathHelper.sin(age * 0.65f) * 0.18f) * blend;
                head.yaw = 0.42f * blend;
                legFL.pitch = -0.95f * blend;
                return;
            } else if (p == WildlifePosture.PLAYING) {
                float bounce = MathHelper.sin(age * 0.65f);
                body.roll = bounce * 0.28f;
                tail.yaw = bounce * 0.55f;
                head.roll = -bounce * 0.30f;
                return;
            }

            if (e.isTouchingWater()) {
                float wave = MathHelper.sin(age * 0.42f);
                body.pitch = wave * 0.14f;
                tail.pitch = -0.05f - wave * 0.28f;
                tail.yaw = MathHelper.cos(age * 0.35f) * 0.32f;
                legFL.pitch = 0.8f; legFR.pitch = 0.8f;
                legBL.pitch = 1.0f + wave * 0.35f; legBR.pitch = 1.0f - wave * 0.35f;
                return;
            }
            if (p == WildlifePosture.RESTING) {
                float drop = blend * 1.8f;
                body.pivotY += drop; head.pivotY += drop + 0.4f; tail.pivotY += drop;
                head.yaw += 0.55f * blend; tail.yaw = 0.85f * blend;
                return;
            } else if (p == WildlifePosture.ALERT) {
                body.pitch = -0.22f * blend; head.pivotY -= 1.2f * blend;
            }

            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.25f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.yaw = MathHelper.sin(age * 0.15f) * 0.18f;
            tail.pitch = -0.18f;
        }
    }

    // 4. Alpine Ptarmigan (64x32)
    public static final class PtarmiganModel extends SinglePartEntityModel<PtarmiganEntity> {
        private final ModelPart root, body, head, wingL, wingR, legL, legR;
        public PtarmiganModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.wingL = root.getChild("wing_l");
            this.wingR = root.getChild("wing_r");
            this.legL = root.getChild("leg_l");
            this.legR = root.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0f, -3.0f, -4.0f, 6, 5, 8)
                .uv(28, 0).cuboid(-2.0f, -2.5f, 4.0f, 4, 2, 3),
                ModelTransform.pivot(0.0f, 18.5f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 14).cuboid(-2.0f, -5.0f, -2.0f, 4, 5, 4)
                .uv(16, 14).cuboid(-1.0f, -3.2f, -3.6f, 2, 1.5f, 2)
                .uv(24, 14).cuboid(-2.1f, -4.8f, -1.5f, 4.2f, 1.0f, 1.5f),
                ModelTransform.pivot(0.0f, 17.5f, -3.0f));
            root.addChild("wing_l", ModelPartBuilder.create().uv(40, 10).cuboid(-1.0f, 0.0f, -3.0f, 1, 4, 6),
                ModelTransform.pivot(-3.0f, 16.5f, 0.0f));
            root.addChild("wing_r", ModelPartBuilder.create().uv(40, 10).mirrored().cuboid(0.0f, 0.0f, -3.0f, 1, 4, 6),
                ModelTransform.pivot(3.0f, 16.5f, 0.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(0, 24).cuboid(-0.5f, 0.0f, -0.5f, 1, 3.5f, 1);
            root.addChild("leg_l", leg, ModelTransform.pivot(-1.4f, 20.5f, 0.5f));
            root.addChild("leg_r", leg, ModelTransform.pivot(1.4f, 20.5f, 0.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(PtarmiganEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.GROOMING) {
                head.yaw = -1.15f * blend;
                head.pitch = (0.50f + MathHelper.sin(age * 0.78f) * 0.22f) * blend;
                wingL.roll = (0.20f + Math.abs(MathHelper.sin(age * 0.5f)) * 0.25f) * blend;
                return;
            } else if (p == WildlifePosture.CALLING) {
                head.pitch = -0.45f * blend;
                body.pitch = -0.18f * blend;
                wingL.roll = 0.28f * blend; wingR.roll = -0.28f * blend;
                return;
            } else if (p == WildlifePosture.GRAZING) {
                float peck = Math.max(0f, MathHelper.sin(age * 0.75f));
                head.pitch = blend * (0.55f + peck * 0.65f);
                body.pitch = blend * 0.25f;
            } else if (p == WildlifePosture.RESTING) {
                float drop = blend * 2.2f;
                body.pivotY += drop; head.pivotY += drop + 0.5f;
                wingL.pivotY += drop; wingR.pivotY += drop;
                head.pitch = 0.25f * blend;
            } else if (p == WildlifePosture.ALERT) {
                head.pivotY -= 0.7f * blend;
                head.yaw += MathHelper.sin(age * 0.5f) * 0.4f * blend;
            }

            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.25f * limbDistance;
            legL.pitch = stride; legR.pitch = -stride;
            float flap = (MathHelper.sin(age * 0.85f) + 1.0f) * e.maxWingDeviation * 0.7f;
            wingL.roll = flap; wingR.roll = -flap;
        }
    }

    // 5. Fennec Fox (64x32)
    public static final class FennecFoxModel extends SinglePartEntityModel<FennecFoxEntity> {
        private final ModelPart root, body, head, tail, legFL, legFR, legBL, legBR;
        public FennecFoxModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-2.5f, -2.5f, -5.0f, 5, 5, 10),
                ModelTransform.pivot(0.0f, 17.5f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 15).cuboid(-2.5f, -2.5f, -4.5f, 5, 4, 5)
                .uv(20, 15).cuboid(-1.2f, -0.8f, -7.0f, 2.4f, 2.0f, 2.8f)
                .uv(30, 14).cuboid(-4.0f, -8.0f, -2.0f, 2.5f, 6.0f, 1.0f)
                .uv(38, 14).cuboid(1.5f, -8.0f, -2.0f, 2.5f, 6.0f, 1.0f),
                ModelTransform.pivot(0.0f, 16.5f, -4.5f));
            root.addChild("tail", ModelPartBuilder.create().uv(32, 0).cuboid(-1.5f, -1.5f, 0.0f, 3, 3, 8),
                ModelTransform.pivot(0.0f, 17.0f, 5.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(54, 0).cuboid(-0.8f, 0.0f, -0.8f, 1.6f, 4.5f, 1.6f);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-1.8f, 19.5f, -3.5f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(1.8f, 19.5f, -3.5f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-1.8f, 19.5f, 3.5f));
            root.addChild("leg_br", leg, ModelTransform.pivot(1.8f, 19.5f, 3.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(FennecFoxEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 2.1f) * 0.44f * blend;
                head.roll = MathHelper.sin(age * 2.1f - 0.7f) * 0.55f * blend;
                tail.yaw = MathHelper.sin(age * 2.1f + 0.5f) * 0.60f * blend;
                return;
            } else if (p == WildlifePosture.PLAYING) {
                // Playful desert fox play-bow with rapid wagging brush tail!
                body.pitch = 0.25f * blend;
                head.pivotY += 1.4f * blend;
                head.pitch = -0.35f * blend;
                head.roll = MathHelper.sin(age * 0.45f) * 0.28f;
                tail.pitch = 0.45f * blend;
                tail.yaw = MathHelper.sin(age * 0.95f) * 0.60f;
                legFL.pitch = -0.65f * blend; legFR.pitch = -0.65f * blend;
                return;
            } else if (p == WildlifePosture.GROOMING) {
                head.pitch = (0.55f + MathHelper.sin(age * 0.65f) * 0.2f) * blend;
                head.yaw = 0.45f * blend;
                legFL.pitch = -0.9f * blend;
                return;
            } else if (p == WildlifePosture.SNIFFING) {
                head.pitch = 0.58f * blend;
                head.yaw += MathHelper.sin(age * 0.6f) * 0.35f * blend;
            } else if (p == WildlifePosture.RESTING) {
                float drop = blend * 3.2f;
                body.pivotY += drop; head.pivotY += drop + 0.6f; tail.pivotY += drop;
                legFL.pivotY += drop; legFR.pivotY += drop; legBL.pivotY += drop; legBR.pivotY += drop;
                legFL.pitch = -1.2f * blend; legFR.pitch = -1.2f * blend;
                legBL.pitch = 1.2f * blend; legBR.pitch = 1.2f * blend;
                head.yaw += 0.65f * blend; head.roll = 0.25f * blend; tail.yaw = -0.9f * blend;
                return;
            } else if (p == WildlifePosture.ALERT) {
                head.roll = MathHelper.sin(age * 0.25f) * 0.28f * blend;
                head.pitch -= 0.15f * blend;
            } else if (p == WildlifePosture.DRINKING) {
                head.pitch = 0.72f * blend + MathHelper.sin(age * 0.45f) * 0.08f * blend;
            }

            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.3f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.yaw = MathHelper.sin(age * 0.16f) * 0.18f;
            tail.pitch = -0.2f + limbDistance * 0.25f;
        }
    }

    // 6. River Trout (32x32)
    public static final class RiverTroutModel extends SinglePartEntityModel<RiverTroutEntity> {
        private final ModelPart root, body, tail;
        public RiverTroutModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.tail = root.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-1.5f, -2.0f, -4.5f, 3, 4, 9)
                .uv(0, 14).cuboid(0.0f, -3.5f, -1.5f, 0, 2, 4),
                ModelTransform.pivot(0.0f, 21.0f, 0.0f));
            root.addChild("tail", ModelPartBuilder.create()
                .uv(16, 14).cuboid(0.0f, -2.0f, 0.0f, 0, 4, 4),
                ModelTransform.pivot(0.0f, 21.0f, 4.5f));
            return TexturedModelData.of(data, 32, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RiverTroutEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            float speed = (float) e.getVelocity().horizontalLength();
            float freq = e.isTouchingWater() ? (0.55f + speed * 2.2f) : 1.15f;
            float amp = e.isTouchingWater() ? (0.38f + speed * 0.9f) : 0.75f;
            body.yaw = MathHelper.sin(freq * age) * amp * 0.16f;
            tail.yaw = -amp * MathHelper.sin(freq * age - 0.5f);
        }
    }

    // 7. Mountain Cougar (64x64)
    public static final class CougarModel extends SinglePartEntityModel<CougarEntity> {
        private final ModelPart root, body, head, legFL, legFR, legBL, legBR, tailBase, tailTip;
        public CougarModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tailBase = root.getChild("tail_base");
            this.tailTip = tailBase.getChild("tail_tip");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.5f, -3.5f, -7.5f, 7, 7, 15),
                ModelTransform.pivot(0.0f, 13.5f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-3.0f, -3.0f, -5.5f, 6, 5, 6)
                .uv(26, 24).cuboid(-2.0f, -1.0f, -8.2f, 4, 3, 3)
                .uv(42, 24).cuboid(-3.2f, -4.6f, -2.5f, 2, 2, 1)
                .uv(42, 28).cuboid(1.2f, -4.6f, -2.5f, 2, 2, 1),
                ModelTransform.pivot(0.0f, 12.2f, -7.5f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 0).cuboid(-1.5f, 0.0f, -1.5f, 3, 9, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.3f, 15.0f, -5.2f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.3f, 15.0f, -5.2f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.3f, 15.0f, 5.2f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.3f, 15.0f, 5.2f));
            ModelPartData tailBase = root.addChild("tail_base", ModelPartBuilder.create()
                .uv(0, 38).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 7),
                ModelTransform.pivot(0.0f, 12.8f, 7.2f));
            tailBase.addChild("tail_tip", ModelPartBuilder.create()
                .uv(20, 38).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 7),
                ModelTransform.pivot(0.0f, 0.0f, 6.8f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(CougarEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            animateBigCat(root, body, head, legFL, legFR, legBL, legBR, tailBase, tailTip,
                e, limbAngle, limbDistance, age, headYaw, headPitch);
        }
    }

    // 8. Snow Leopard (64x64)
    public static final class SnowLeopardModel extends SinglePartEntityModel<SnowLeopardEntity> {
        private final ModelPart root, body, head, legFL, legFR, legBL, legBR, tailBase, tailTip;
        public SnowLeopardModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tailBase = root.getChild("tail_base");
            this.tailTip = tailBase.getChild("tail_tip");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.5f, -3.0f, -7.0f, 7, 6, 14),
                ModelTransform.pivot(0.0f, 14.2f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 22).cuboid(-3.0f, -3.0f, -5.5f, 6, 5, 6)
                .uv(26, 22).cuboid(-2.0f, -1.0f, -8.0f, 4, 3, 3)
                .uv(42, 22).cuboid(-3.2f, -4.4f, -2.5f, 2, 2, 1)
                .uv(42, 22).mirrored().cuboid(1.2f, -4.4f, -2.5f, 2, 2, 1),
                ModelTransform.pivot(0.0f, 13.0f, -7.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 0).cuboid(-1.5f, 0.0f, -1.5f, 3, 8, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.3f, 16.0f, -4.8f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.3f, 16.0f, -4.8f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.3f, 16.0f, 4.8f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.3f, 16.0f, 4.8f));
            ModelPartData tailBase = root.addChild("tail_base", ModelPartBuilder.create()
                .uv(0, 36).cuboid(-1.5f, -1.5f, 0.0f, 3, 3, 8),
                ModelTransform.pivot(0.0f, 13.6f, 6.8f));
            tailBase.addChild("tail_tip", ModelPartBuilder.create()
                .uv(24, 36).cuboid(-1.5f, -1.5f, 0.0f, 3, 3, 8),
                ModelTransform.pivot(0.0f, 0.0f, 7.6f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(SnowLeopardEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            animateBigCat(root, body, head, legFL, legFR, legBL, legBR, tailBase, tailTip,
                e, limbAngle, limbDistance, age, headYaw, headPitch);
        }
    }

    private static void animateBigCat(ModelPart root, ModelPart body, ModelPart head,
                                      ModelPart legFL, ModelPart legFR, ModelPart legBL, ModelPart legBR,
                                      ModelPart tailBase, ModelPart tailTip,
                                      EcosystemAnimal e, float limbAngle, float limbDistance, float age,
                                      float headYaw, float headPitch) {
        root.traverse().forEach(ModelPart::resetTransform);
        WildlifePosture p = e.posture();
        float blend = e.postureProgress;
        float breath = MathHelper.sin(age * 0.11f) * 0.14f;

        head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
        head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
        body.pivotY += breath;
        head.pivotY += breath;

        if (p == WildlifePosture.SHAKING) {
            body.roll = MathHelper.sin(age * 2.0f) * 0.38f * blend;
            head.roll = MathHelper.sin(age * 2.0f - 0.7f) * 0.48f * blend;
            tailBase.yaw = MathHelper.sin(age * 2.0f + 0.5f) * 0.55f * blend;
            tailTip.yaw = MathHelper.sin(age * 2.0f + 1.0f) * 0.65f * blend;
            return;
        }
        if (p == WildlifePosture.GROOMING) {
            // Classic big-cat paw licking & flank grooming
            float drop = blend * 2.8f;
            body.pivotY += drop; head.pivotY += drop + 0.4f; tailBase.pivotY += drop;
            body.pitch = -0.15f * blend;
            legFL.pitch = -1.15f * blend;
            head.pitch = (0.52f + MathHelper.sin(age * 0.58f) * 0.22f) * blend;
            head.yaw = -0.35f * blend;
            tailBase.yaw = 0.45f * blend + MathHelper.sin(age * 0.14f) * 0.12f;
            tailTip.yaw = 0.55f * blend;
            return;
        }
        if (p == WildlifePosture.CALLING) {
            head.pitch = -0.48f * blend;
            head.pivotY -= 0.7f * blend;
            tailBase.pitch = 0.28f * blend;
            tailTip.pitch = 0.35f * blend;
            return;
        }
        if (p == WildlifePosture.PLAYING) {
            // Playful snow-leopard/feline play-bow & tail-swish
            body.pitch = 0.24f * blend;
            head.pivotY += 1.6f * blend;
            head.pitch = -0.30f * blend;
            legFL.pitch = -0.75f * blend; legFR.pitch = -0.75f * blend;
            tailBase.pitch = 0.55f * blend;
            tailBase.yaw = MathHelper.sin(age * 0.65f) * 0.55f;
            tailTip.yaw = MathHelper.sin(age * 0.65f - 0.7f) * 0.65f;
            return;
        }
        if (p == WildlifePosture.RESTING) {
            float drop = blend * 5.2f;
            body.pivotY += drop; head.pivotY += drop + 0.8f; tailBase.pivotY += drop;
            legFL.pivotY += drop; legFR.pivotY += drop; legBL.pivotY += drop; legBR.pivotY += drop;
            legFL.pitch = -1.35f * blend; legFR.pitch = -1.35f * blend;
            legBL.pitch = 1.35f * blend; legBR.pitch = 1.35f * blend;
            head.yaw += 0.45f * blend; head.pitch = 0.28f * blend;
            tailBase.yaw = 0.85f * blend; tailTip.yaw = 0.75f * blend;
            return;
        }
        if (p == WildlifePosture.STALKING) {
            float crouch = blend * 3.0f;
            body.pivotY += crouch; head.pivotY += crouch + 1.2f * blend; tailBase.pivotY += crouch;
            body.pitch = 0.08f * blend; head.pitch = -0.10f * blend;
            float prowl = MathHelper.cos(limbAngle * 0.55f) * 0.72f * limbDistance;
            legFL.pitch = prowl - 0.25f * blend; legFR.pitch = -prowl - 0.25f * blend;
            legBL.pitch = -prowl + 0.25f * blend; legBR.pitch = prowl + 0.25f * blend;
            tailBase.pitch = -0.35f * blend;
            tailBase.yaw = MathHelper.sin(age * 0.26f) * 0.22f;
            tailTip.yaw = MathHelper.sin(age * 0.48f) * 0.52f * blend;
            tailTip.pitch = 0.28f * blend;
            return;
        }
        if (p == WildlifePosture.POUNCING || p == WildlifePosture.ATTACKING) {
            float lunge = Math.max(blend, e.attackAnimProgress);
            body.pitch = -0.28f * lunge; head.pitch = 0.12f * lunge;
            legFL.pitch = -1.15f * lunge; legFR.pitch = -1.15f * lunge;
            legBL.pitch = 1.05f * lunge; legBR.pitch = 1.05f * lunge;
            tailBase.pitch = 0.25f * lunge; tailTip.pitch = 0.20f * lunge;
            return;
        }
        if (p == WildlifePosture.SNIFFING) {
            // Tracking prey scent trail — nose low, sweeping side to side!
            head.pitch = 0.62f * blend + MathHelper.sin(age * 0.85f) * 0.06f;
            head.yaw = MathHelper.sin(age * 0.42f) * 0.42f * blend;
            head.pivotY += 1.9f * blend;
        } else if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
            head.pitch = blend * 0.85f + MathHelper.sin(age * 0.45f) * 0.1f * blend;
            head.pivotY += blend * 1.8f;
        }

        float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.22f * limbDistance;
        legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
        tailBase.pitch = -0.45f + limbDistance * 0.35f;
        tailBase.yaw = MathHelper.sin(age * 0.15f) * 0.18f;
        tailTip.pitch = 0.35f + MathHelper.sin(age * 0.18f) * 0.12f;
        tailTip.yaw = MathHelper.sin(age * 0.15f - 0.8f) * 0.25f;
    }

    // 9. Grizzly Bear (64x64) — SLEEK muscular broad-shouldered physique (no boxy back lump!),
    //    articulated hip-pivoted torso for dramatic REARING warnings, river FISHING paw-scoops, SHAKING & SNIFFING!
    public static final class GrizzlyBearModel extends SinglePartEntityModel<GrizzlyBearEntity> {
        private final ModelPart root, torso, head, legFL, legFR, legBL, legBR, tail;
        public GrizzlyBearModel(ModelPart root) {
            this.root = root;
            this.torso = root.getChild("torso");
            this.head = torso.getChild("head");
            this.legFL = torso.getChild("leg_fl");
            this.legFR = torso.getChild("leg_fr");
            this.tail = torso.getChild("tail");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            // Pivot torso at hips (0, 14, 5); seamless barrel + slightly broader muscular fore-chest/shoulders
            ModelPartData torso = root.addChild("torso", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-5.5f, -8.0f, -12.5f, 11, 10, 15)    // deep barrel hindquarters
                .uv(0, 26).cuboid(-6.0f, -8.4f, -13.2f, 12, 10, 7),   // seamless muscular chest & shoulders
                ModelTransform.pivot(0.0f, 14.0f, 5.0f));
            torso.addChild("head", ModelPartBuilder.create()
                .uv(0, 44).cuboid(-4.0f, -4.0f, -6.5f, 8, 7, 7)
                .uv(32, 44).cuboid(-2.0f, -1.0f, -10.2f, 4, 4, 4)
                .uv(40, 26).cuboid(-4.5f, -5.2f, -3.5f, 2, 2, 1)
                .uv(40, 26).mirrored().cuboid(2.5f, -5.2f, -3.5f, 2, 2, 1),
                ModelTransform.pivot(0.0f, -4.4f, -13.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(40, 30).cuboid(-2.0f, 0.0f, -2.0f, 4, 9, 4);
            torso.addChild("leg_fl", leg, ModelTransform.pivot(-3.8f, 1.0f, -10.0f));
            torso.addChild("leg_fr", leg, ModelTransform.pivot(3.8f, 1.0f, -10.0f));
            torso.addChild("tail", ModelPartBuilder.create().uv(50, 44).cuboid(-1.5f, -1.5f, 0.0f, 3, 3, 2),
                ModelTransform.pivot(0.0f, -5.2f, 2.3f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-3.8f, 15.0f, 5.2f));
            root.addChild("leg_br", leg, ModelTransform.pivot(3.8f, 15.0f, 5.2f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(GrizzlyBearEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            float breath = MathHelper.sin(age * 0.09f) * 0.16f;
            torso.pivotY += breath;

            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.85f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.85f;

            if (p == WildlifePosture.SHAKING) {
                torso.roll = MathHelper.sin(age * 1.85f) * 0.34f * blend;
                head.roll = MathHelper.sin(age * 1.85f - 0.8f) * 0.45f * blend;
                return;
            }
            if (p == WildlifePosture.FISHING) {
                // Iconic river-fishing crouch: bear leans intently over current with right paw poised to scoop trout!
                torso.pitch = 0.24f * blend;
                head.pitch = 0.62f * blend + MathHelper.sin(age * 0.25f) * 0.08f;
                head.yaw += MathHelper.sin(age * 0.18f) * 0.25f * blend;
                legFR.pitch = -0.82f * blend;
                legFR.roll = -0.18f * blend;
                return;
            }
            if (p == WildlifePosture.REARING) {
                torso.pitch = -1.08f * blend;
                torso.roll = MathHelper.sin(age * 0.18f) * 0.08f * blend;
                head.pitch = 0.72f * blend;
                head.yaw += MathHelper.sin(age * 0.25f) * 0.20f * blend;
                legFL.pitch = 0.55f * blend + MathHelper.sin(age * 0.35f) * 0.25f * blend;
                legFR.pitch = 0.55f * blend - MathHelper.sin(age * 0.35f) * 0.25f * blend;
                legFL.roll = 0.22f * blend; legFR.roll = -0.22f * blend;
                return;
            }
            if (p == WildlifePosture.CALLING) {
                torso.pitch = -0.22f * blend;
                head.pitch = -0.45f * blend;
                return;
            }
            if (p == WildlifePosture.GROOMING) {
                head.pitch = (0.45f + MathHelper.sin(age * 0.5f) * 0.18f) * blend;
                head.yaw = 0.55f * blend;
                legFL.pitch = -0.78f * blend;
                return;
            }
            if (p == WildlifePosture.ATTACKING) {
                float swipe = e.attackAnimProgress;
                torso.pitch = -0.35f * swipe;
                legFL.pitch = -1.35f * MathHelper.sin(swipe * MathHelper.PI);
                legFR.pitch = -0.75f * swipe;
                head.pitch = 0.25f * swipe;
                return;
            }
            if (p == WildlifePosture.RESTING) {
                float drop = blend * 6.0f;
                torso.pivotY += drop; legBL.pivotY += drop; legBR.pivotY += drop;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                head.pitch = 0.32f * blend; head.yaw += 0.35f * blend;
                return;
            }
            if (p == WildlifePosture.SNIFFING) {
                torso.pitch = 0.14f * blend;
                head.pitch = 0.58f * blend;
                head.yaw = MathHelper.sin(age * 0.38f) * 0.38f * blend;
            } else if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                torso.pitch = 0.18f * blend;
                head.pitch = 0.75f * blend + MathHelper.sin(age * 0.42f) * 0.10f * blend;
            }

            float stride = MathHelper.cos(limbAngle * 0.55f) * 0.95f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            torso.roll = MathHelper.sin(limbAngle * 0.55f) * 0.06f * limbDistance;
        }
    }

    // 10. Marsh Crocodile (64x64)
    public static final class MarshCrocodileModel extends SinglePartEntityModel<MarshCrocodileEntity> {
        private final ModelPart root, body, head, lowerJaw, legFL, legFR, legBL, legBR, tailBase, tailTip;
        public MarshCrocodileModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.lowerJaw = head.getChild("lower_jaw");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tailBase = root.getChild("tail_base");
            this.tailTip = tailBase.getChild("tail_tip");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-5.0f, -2.5f, -8.0f, 10, 5, 16)
                .uv(48, 47).cuboid(-3.0f, -3.5f, -6.0f, 2, 1, 3)
                .uv(48, 47).cuboid(1.0f, -3.5f, -6.0f, 2, 1, 3)
                .uv(48, 47).cuboid(-3.0f, -3.5f, -1.0f, 2, 1, 3)
                .uv(48, 47).cuboid(1.0f, -3.5f, -1.0f, 2, 1, 3)
                .uv(48, 47).cuboid(-3.0f, -3.5f, 4.0f, 2, 1, 3)
                .uv(48, 47).cuboid(1.0f, -3.5f, 4.0f, 2, 1, 3),
                ModelTransform.pivot(0.0f, 19.5f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 35).cuboid(-4.0f, -3.0f, -5.5f, 8, 4, 6)
                .uv(30, 35).cuboid(-3.0f, -1.8f, -13.5f, 6, 2, 8),
                ModelTransform.pivot(0.0f, 19.2f, -8.0f));
            head.addChild("lower_jaw", ModelPartBuilder.create()
                .uv(0, 47).cuboid(-3.0f, 0.0f, -9.0f, 6, 2, 9),
                ModelTransform.pivot(0.0f, 0.2f, -4.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(34, 47).cuboid(-1.5f, 0.0f, -1.5f, 3, 4, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-5.2f, 20.0f, -5.0f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(5.2f, 20.0f, -5.0f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-5.2f, 20.0f, 5.5f));
            root.addChild("leg_br", leg, ModelTransform.pivot(5.2f, 20.0f, 5.5f));
            ModelPartData tailBase = root.addChild("tail_base", ModelPartBuilder.create()
                .uv(0, 22).cuboid(-3.0f, -2.0f, 0.0f, 6, 4, 8),
                ModelTransform.pivot(0.0f, 19.8f, 8.0f));
            tailBase.addChild("tail_tip", ModelPartBuilder.create()
                .uv(30, 22).cuboid(-2.0f, -1.5f, 0.0f, 4, 3, 9),
                ModelTransform.pivot(0.0f, 0.3f, 7.8f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(MarshCrocodileEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = MathHelper.clamp(headYaw * MathHelper.RADIANS_PER_DEGREE, -0.55f, 0.55f);
            head.pitch = MathHelper.clamp(headPitch * MathHelper.RADIANS_PER_DEGREE, -0.3f, 0.3f);

            if (p == WildlifePosture.ATTACKING) {
                float snap = MathHelper.sin(e.attackAnimProgress * MathHelper.PI);
                lowerJaw.pitch = 0.62f * snap;
                head.pitch -= 0.22f * snap;
            } else if (p == WildlifePosture.RESTING) {
                lowerJaw.pitch = 0.26f * blend;
            } else if (p == WildlifePosture.GRAZING) {
                lowerJaw.pitch = Math.abs(MathHelper.sin(age * 0.4f)) * 0.32f * blend;
            }

            if (p == WildlifePosture.AMBUSH || e.isTouchingWater()) {
                float swim = MathHelper.sin(age * (p == WildlifePosture.AMBUSH ? 0.10f : 0.28f));
                legFL.pitch = 1.15f; legFR.pitch = 1.15f; legBL.pitch = 1.25f; legBR.pitch = 1.25f;
                legFL.roll = 0.45f; legFR.roll = -0.45f; legBL.roll = 0.45f; legBR.roll = -0.45f;
                tailBase.yaw = swim * (p == WildlifePosture.AMBUSH ? 0.14f : 0.36f);
                tailTip.yaw = MathHelper.sin(age * (p == WildlifePosture.AMBUSH ? 0.10f : 0.28f) - 0.9f)
                    * (p == WildlifePosture.AMBUSH ? 0.20f : 0.48f);
                return;
            }

            float stride = MathHelper.cos(limbAngle * 0.65f) * 0.85f * limbDistance;
            legFL.roll = 0.32f; legFR.roll = -0.32f; legBL.roll = 0.32f; legBR.roll = -0.32f;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            body.yaw = MathHelper.sin(limbAngle * 0.65f) * 0.08f * limbDistance;
            tailBase.yaw = -body.yaw * 1.8f + MathHelper.sin(age * 0.12f) * 0.08f;
            tailTip.yaw = -body.yaw * 2.2f + MathHelper.sin(age * 0.12f - 0.8f) * 0.12f;
        }
    }

    // 11. Golden Eagle (64x32)
    public static final class GoldenEagleModel extends SinglePartEntityModel<GoldenEagleEntity> {
        private final ModelPart root, body, head, wingL, wingTipL, wingR, wingTipR, tail, legL, legR;
        public GoldenEagleModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.wingL = body.getChild("wing_l");
            this.wingTipL = wingL.getChild("wing_tip_l");
            this.wingR = body.getChild("wing_r");
            this.wingTipR = wingR.getChild("wing_tip_r");
            this.tail = body.getChild("tail");
            this.legL = body.getChild("leg_l");
            this.legR = body.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0f, -2.5f, -5.0f, 6, 5, 10),
                ModelTransform.pivot(0.0f, 16.5f, 0.0f));
            body.addChild("head", ModelPartBuilder.create()
                .uv(34, 0).cuboid(-2.0f, -3.0f, -4.5f, 4, 4, 5)
                .uv(54, 0).cuboid(-1.0f, -1.5f, -7.2f, 2, 2, 3),
                ModelTransform.pivot(0.0f, -1.5f, -4.8f));
            ModelPartData wingL = body.addChild("wing_l", ModelPartBuilder.create()
                .uv(0, 16).cuboid(-9.0f, -0.5f, -3.0f, 9, 1, 6),
                ModelTransform.pivot(-3.0f, -1.2f, -1.0f));
            wingL.addChild("wing_tip_l", ModelPartBuilder.create()
                .uv(32, 16).cuboid(-9.0f, -0.5f, -2.5f, 9, 1, 5),
                ModelTransform.pivot(-9.0f, 0.0f, 0.3f));
            ModelPartData wingR = body.addChild("wing_r", ModelPartBuilder.create()
                .uv(0, 16).mirrored().cuboid(0.0f, -0.5f, -3.0f, 9, 1, 6),
                ModelTransform.pivot(3.0f, -1.2f, -1.0f));
            wingR.addChild("wing_tip_r", ModelPartBuilder.create()
                .uv(32, 16).mirrored().cuboid(0.0f, -0.5f, -2.5f, 9, 1, 5),
                ModelTransform.pivot(9.0f, 0.0f, 0.3f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-3.0f, -0.5f, 0.0f, 6, 1, 6),
                ModelTransform.pivot(0.0f, -0.6f, 5.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(26, 24).cuboid(-0.5f, 0.0f, -0.5f, 1, 4, 1);
            body.addChild("leg_l", leg, ModelTransform.pivot(-1.6f, 2.2f, 0.5f));
            body.addChild("leg_r", leg, ModelTransform.pivot(1.6f, 2.2f, 0.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(GoldenEagleEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;

            if (e.isOnGround() && p != WildlifePosture.SOARING && p != WildlifePosture.DIVING) {
                body.pitch = p == WildlifePosture.RESTING ? -0.32f : -0.45f;
                head.pitch += p == WildlifePosture.GROOMING ? 0.82f + MathHelper.sin(age * 0.65f) * 0.16f : 0.42f;
                if (p == WildlifePosture.GROOMING) head.yaw = 0.95f;
                wingL.roll = -1.22f; wingL.yaw = 0.25f; wingTipL.roll = -0.35f;
                wingR.roll = 1.22f; wingR.yaw = -0.25f; wingTipR.roll = 0.35f;
                legL.pitch = 0.45f; legR.pitch = 0.45f;
                tail.pitch = -0.2f;
                return;
            }
            if (p == WildlifePosture.DIVING) {
                body.pitch = 0.55f; head.pitch = -0.35f;
                wingL.yaw = 0.78f; wingL.roll = -0.45f; wingTipL.yaw = 0.45f;
                wingR.yaw = -0.78f; wingR.roll = 0.45f; wingTipR.yaw = -0.45f;
                legL.pitch = 0.85f; legR.pitch = 0.85f; tail.pitch = 0.15f;
                return;
            }

            float cycle = (age * 0.08f) % MathHelper.TAU;
            float beatStrength = Math.max(0f, MathHelper.sin(cycle) - 0.35f) * 1.5f;
            float flap = MathHelper.sin(age * 0.42f) * (0.12f + beatStrength * 0.45f);
            wingL.roll = flap + 0.06f; wingTipL.roll = flap * 0.65f - 0.12f;
            wingR.roll = -flap - 0.06f; wingTipR.roll = -flap * 0.65f + 0.12f;
            body.roll = MathHelper.sin(age * 0.06f) * 0.14f;
            legL.pitch = 1.05f; legR.pitch = 1.05f;
            tail.pitch = -0.06f + MathHelper.sin(age * 0.12f) * 0.05f;
        }
    }

    // 12. Alpine Bighorn Sheep (64x64)
    public static final class BighornSheepModel extends SinglePartEntityModel<BighornSheepEntity> {
        private final ModelPart root, body, head, horns, legFL, legFR, legBL, legBR, tail;
        public BighornSheepModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.horns = head.getChild("horns");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tail = root.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.5f, -4.0f, -7.5f, 9, 8, 15),
                ModelTransform.pivot(0.0f, 12.5f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-2.5f, -5.0f, -2.5f, 5, 6, 5)
                .uv(22, 24).cuboid(-3.0f, -8.2f, -6.5f, 6, 5, 7)
                .uv(50, 24).cuboid(-4.8f, -7.2f, -2.0f, 2, 1, 1)
                .uv(50, 24).mirrored().cuboid(2.8f, -7.2f, -2.0f, 2, 1, 1),
                ModelTransform.pivot(0.0f, 10.5f, -7.0f));
            head.addChild("horns", ModelPartBuilder.create()
                .uv(0, 38).cuboid(-4.5f, -10.5f, -3.5f, 2, 3, 3)
                .uv(12, 38).cuboid(-5.5f, -9.5f, -1.0f, 2, 4, 3)
                .uv(24, 38).cuboid(-5.0f, -6.2f, -4.2f, 2, 2, 4)
                .uv(0, 38).mirrored().cuboid(2.5f, -10.5f, -3.5f, 2, 3, 3)
                .uv(12, 38).mirrored().cuboid(3.5f, -9.5f, -1.0f, 2, 4, 3)
                .uv(24, 38).mirrored().cuboid(3.0f, -6.2f, -4.2f, 2, 2, 4),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(50, 0).cuboid(-1.5f, 0.0f, -1.5f, 3, 9, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.8f, 15.0f, -5.2f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.8f, 15.0f, -5.2f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.8f, 15.0f, 5.2f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.8f, 15.0f, 5.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(50, 14).cuboid(-1.5f, -1.0f, 0.0f, 3, 3, 2),
                ModelTransform.pivot(0.0f, 10.8f, 7.3f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(BighornSheepEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            horns.visible = !e.isBaby();
            if (e.isSheared()) {
                body.xScale = 0.84f;
                body.yScale = 0.86f;
            }
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            float breath = MathHelper.sin(age * 0.1f) * 0.12f;
            body.pivotY += breath; head.pivotY += breath;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.34f * blend;
                head.roll = MathHelper.sin(age * 1.9f - 0.7f) * 0.42f * blend;
                return;
            } else if (p == WildlifePosture.CALLING) {
                // Ram rearing wind-up / ridge crest call!
                body.pitch = -0.26f * blend;
                head.pitch = -0.35f * blend;
                legFL.pitch = -0.55f * blend; legFR.pitch = -0.55f * blend;
                return;
            } else if (p == WildlifePosture.PLAYING) {
                float hop = Math.abs(MathHelper.sin(age * 0.6f));
                body.pitch = -0.18f * hop;
                head.pitch = 0.28f * hop;
                legFL.pitch = -0.7f * hop; legFR.pitch = -0.5f * hop;
                return;
            } else if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = blend * 0.96f + MathHelper.sin(age * 0.45f) * 0.12f * blend;
                head.pivotY += blend * 1.8f;
            } else if (p == WildlifePosture.ATTACKING) {
                head.pitch = 0.72f * Math.max(blend, e.attackAnimProgress);
                body.pitch = 0.14f * Math.max(blend, e.attackAnimProgress);
            } else if (p == WildlifePosture.RESTING) {
                float drop = blend * 5.6f;
                body.pivotY += drop; head.pivotY += drop + 0.5f; tail.pivotY += drop;
                legFL.pivotY += drop; legFR.pivotY += drop; legBL.pivotY += drop; legBR.pivotY += drop;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                head.yaw += 0.28f * blend;
                return;
            }

            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.1f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.pitch = 0.2f + MathHelper.sin(age * 0.16f) * 0.09f;
        }
    }
}
