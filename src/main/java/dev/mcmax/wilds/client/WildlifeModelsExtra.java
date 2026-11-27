package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Wave-3 bespoke 3D entity models for Jaguar, Capybara, Caribou, Harbor Seal, Seagull, Reef Shark,
 * 5-segment sinusoidal Rattlesnake, Pronghorn, paddle-tail River Beaver, Great Horned Owl, and Wild Boar.
 */
public final class WildlifeModelsExtra {
    private WildlifeModelsExtra() {}

    // 13. Jaguar (64x64)
    public static final class JaguarModel extends SinglePartEntityModel<JaguarEntity> {
        private final ModelPart root, body, head, legFL, legFR, legBL, legBR, tailBase, tailTip;
        public JaguarModel(ModelPart root) {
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
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4.0f, -3.5f, -7.5f, 8, 7, 15),
                ModelTransform.pivot(0.0f, 13.5f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-3.0f, -3.0f, -5.5f, 6, 5, 6)
                .uv(26, 24).cuboid(-2.0f, -1.0f, -8.2f, 4, 3, 3)
                .uv(42, 24).cuboid(-3.2f, -4.5f, -2.5f, 2, 2, 1)
                .uv(42, 24).mirrored().cuboid(1.2f, -4.5f, -2.5f, 2, 2, 1),
                ModelTransform.pivot(0.0f, 12.2f, -7.5f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(48, 0).cuboid(-1.5f, 0.0f, -1.5f, 3, 9, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.5f, 15.0f, -5.2f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.5f, 15.0f, -5.2f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.5f, 15.0f, 5.2f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.5f, 15.0f, 5.2f));
            ModelPartData tb = root.addChild("tail_base", ModelPartBuilder.create().uv(0, 38).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 6),
                ModelTransform.pivot(0.0f, 12.8f, 7.2f));
            tb.addChild("tail_tip", ModelPartBuilder.create().uv(18, 38).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 6),
                ModelTransform.pivot(0.0f, 0.0f, 5.8f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(JaguarEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            body.pivotY += MathHelper.sin(age * 0.11f) * 0.14f;

            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 2.0f) * 0.38f * blend;
                head.roll = MathHelper.sin(age * 2.0f - 0.7f) * 0.48f * blend;
                return;
            }
            if (p == WildlifePosture.STALKING) {
                float crouch = blend * 3.0f;
                body.pivotY += crouch; head.pivotY += crouch + 1.1f * blend; tailBase.pivotY += crouch;
                float prowl = MathHelper.cos(limbAngle * 0.55f) * 0.72f * limbDistance;
                legFL.pitch = prowl - 0.25f * blend; legFR.pitch = -prowl - 0.25f * blend;
                legBL.pitch = -prowl + 0.25f * blend; legBR.pitch = prowl + 0.25f * blend;
                tailTip.yaw = MathHelper.sin(age * 0.5f) * 0.52f * blend;
                return;
            }
            if (p == WildlifePosture.POUNCING || p == WildlifePosture.ATTACKING) {
                float l = Math.max(blend, e.attackAnimProgress);
                body.pitch = -0.28f * l; legFL.pitch = -1.15f * l; legFR.pitch = -1.15f * l;
                legBL.pitch = 1.05f * l; legBR.pitch = 1.05f * l;
                return;
            }
            if (p == WildlifePosture.RESTING) {
                float d = blend * 5.2f;
                body.pivotY += d; head.pivotY += d + 0.8f; tailBase.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.35f * blend; legFR.pitch = -1.35f * blend;
                legBL.pitch = 1.35f * blend; legBR.pitch = 1.35f * blend;
                tailBase.yaw = 0.85f * blend; tailTip.yaw = 0.75f * blend;
                return;
            }
            if (p == WildlifePosture.SNIFFING) {
                head.pitch = 0.62f * blend; head.yaw = MathHelper.sin(age * 0.42f) * 0.40f * blend; head.pivotY += 1.8f * blend;
            } else if (p == WildlifePosture.GROOMING) {
                head.pitch = (0.52f + MathHelper.sin(age * 0.58f) * 0.22f) * blend; legFL.pitch = -1.1f * blend;
            } else if (p == WildlifePosture.CALLING) {
                head.pitch = -0.48f * blend;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * (e.isTouchingWater() ? 1.45f : 1.22f) * Math.max(limbDistance, e.isTouchingWater() ? 0.55f : 0f);
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tailBase.pitch = -0.4f; tailBase.yaw = MathHelper.sin(age * 0.18f) * 0.20f;
            tailTip.yaw = MathHelper.sin(age * 0.18f - 0.8f) * 0.28f;
        }
    }

    // 14. Capybara (64x64)
    public static final class CapybaraModel extends SinglePartEntityModel<CapybaraEntity> {
        private final ModelPart root, body, head, legFL, legFR, legBL, legBR;
        public CapybaraModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4.0f, -3.5f, -6.5f, 8, 7, 13),
                ModelTransform.pivot(0.0f, 16.0f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 22).cuboid(-3.0f, -3.5f, -7.2f, 6, 6, 8)
                .uv(30, 22).cuboid(-3.4f, -4.5f, -1.5f, 1, 2, 1)
                .uv(30, 22).mirrored().cuboid(2.4f, -4.5f, -1.5f, 1, 2, 1),
                ModelTransform.pivot(0.0f, 14.5f, -6.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(44, 0).cuboid(-1.0f, 0.0f, -1.0f, 2, 5, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.6f, 19.0f, -4.2f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.6f, 19.0f, -4.2f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.6f, 19.0f, 4.4f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.6f, 19.0f, 4.4f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(CapybaraEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            body.pivotY += MathHelper.sin(age * 0.1f) * 0.12f;
            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.34f * blend;
                head.roll = MathHelper.sin(age * 1.9f - 0.7f) * 0.40f * blend;
                return;
            }
            if (p == WildlifePosture.RESTING) {
                float d = blend * 3.4f;
                body.pivotY += d; head.pivotY += d + 0.4f;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.2f * blend; legFR.pitch = -1.2f * blend;
                legBL.pitch = 1.2f * blend; legBR.pitch = 1.2f * blend;
                return;
            }
            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = 0.72f * blend + MathHelper.sin(age * 0.45f) * 0.1f * blend;
            } else if (p == WildlifePosture.PLAYING) {
                head.roll = MathHelper.sin(age * 0.55f) * 0.22f;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.1f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
        }
    }

    // 15. Tundra Caribou (64x64) — sweeping palmate antlers!
    public static final class CaribouModel extends SinglePartEntityModel<CaribouEntity> {
        private final ModelPart root, body, head, antlers, legFL, legFR, legBL, legBR, tail;
        public CaribouModel(ModelPart root) {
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
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4.5f, -4.5f, -8.5f, 9, 9, 17),
                ModelTransform.pivot(0.0f, 10.5f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 27).cuboid(-2.5f, -7.0f, -2.5f, 5, 8, 5)
                .uv(22, 27).cuboid(-2.5f, -11.0f, -7.0f, 5, 5, 7)
                .uv(48, 27).cuboid(-1.5f, -9.2f, -10.0f, 3, 3, 3)
                .uv(48, 34).cuboid(-4.2f, -12.0f, -2.0f, 2, 3, 1)
                .uv(48, 34).mirrored().cuboid(2.2f, -12.0f, -2.0f, 2, 3, 1),
                ModelTransform.pivot(0.0f, 8.5f, -7.5f));
            head.addChild("antlers", ModelPartBuilder.create()
                // Left sweeping palmate caribou rack + brow shovel tine
                .uv(0, 42).cuboid(-4.5f, -17.0f, -3.0f, 1, 6, 2)
                .uv(0, 42).cuboid(-7.0f, -22.0f, -1.5f, 2, 6, 2)
                .uv(0, 42).cuboid(-8.5f, -23.0f, -3.5f, 2, 3, 2)
                .uv(0, 42).cuboid(-2.5f, -14.0f, -7.0f, 1, 2, 4) // brow tine
                // Right sweeping palmate rack
                .uv(0, 42).mirrored().cuboid(3.5f, -17.0f, -3.0f, 1, 6, 2)
                .uv(0, 42).mirrored().cuboid(5.0f, -22.0f, -1.5f, 2, 6, 2)
                .uv(0, 42).mirrored().cuboid(6.5f, -23.0f, -3.5f, 2, 3, 2)
                .uv(0, 42).mirrored().cuboid(1.5f, -14.0f, -7.0f, 1, 2, 4),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(52, 0).cuboid(-1.0f, 0.0f, -1.0f, 2, 11, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.8f, 13.0f, -6.0f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.8f, 13.0f, -6.0f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.8f, 13.0f, 6.0f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.8f, 13.0f, 6.0f));
            root.addChild("tail", ModelPartBuilder.create().uv(52, 15).cuboid(-1.5f, -1.0f, 0.0f, 3, 4, 2),
                ModelTransform.pivot(0.0f, 9.0f, 8.5f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(CaribouEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            antlers.visible = !e.isBaby();
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.34f * blend;
                head.roll = MathHelper.sin(age * 1.9f - 0.8f) * 0.42f * blend;
                return;
            }
            if (p == WildlifePosture.CALLING) {
                head.pitch = -0.52f * blend; tail.pitch = 0.75f * blend; return;
            }
            if (p == WildlifePosture.RESTING) {
                float d = blend * 6.4f;
                body.pivotY += d; head.pivotY += d + 0.5f; tail.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                return;
            }
            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = 0.96f * blend + MathHelper.sin(age * 0.45f) * 0.1f * blend;
                head.pivotY += 2.0f * blend;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.15f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.pitch = 0.25f + MathHelper.sin(age * 0.14f) * 0.08f;
        }
    }

    // 16. Harbor Seal (64x32)
    public static final class HarborSealModel extends SinglePartEntityModel<HarborSealEntity> {
        private final ModelPart root, body, head, flipperL, flipperR, tail, flukeL, flukeR;
        public HarborSealModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.flipperL = root.getChild("flipper_l");
            this.flipperR = root.getChild("flipper_r");
            this.tail = root.getChild("tail");
            this.flukeL = tail.getChild("fluke_l");
            this.flukeR = tail.getChild("fluke_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.5f, -3.0f, -6.0f, 7, 6, 12),
                ModelTransform.pivot(0.0f, 20.5f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 19).cuboid(-2.5f, -2.8f, -4.5f, 5, 5, 5)
                .uv(22, 19).cuboid(-1.5f, -0.8f, -6.2f, 3, 2, 2),
                ModelTransform.pivot(0.0f, 19.6f, -5.8f));
            root.addChild("flipper_l", ModelPartBuilder.create().uv(40, 0).cuboid(-4.0f, -0.5f, -1.5f, 4, 1, 3),
                ModelTransform.pivot(-3.4f, 22.0f, -3.2f));
            root.addChild("flipper_r", ModelPartBuilder.create().uv(40, 0).mirrored().cuboid(0.0f, -0.5f, -1.5f, 4, 1, 3),
                ModelTransform.pivot(3.4f, 22.0f, -3.2f));
            ModelPartData tail = root.addChild("tail", ModelPartBuilder.create().uv(40, 6).cuboid(-2.5f, -2.0f, 0.0f, 5, 4, 6),
                ModelTransform.pivot(0.0f, 21.0f, 5.8f));
            tail.addChild("fluke_l", ModelPartBuilder.create().uv(40, 18).cuboid(-2.6f, -0.5f, 0.0f, 3, 1, 5),
                ModelTransform.pivot(-0.6f, 0.5f, 5.6f));
            tail.addChild("fluke_r", ModelPartBuilder.create().uv(40, 18).mirrored().cuboid(-0.4f, -0.5f, 0.0f, 3, 1, 5),
                ModelTransform.pivot(0.6f, 0.5f, 5.6f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(HarborSealEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.8f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.8f;
            flukeL.yaw = -0.25f; flukeR.yaw = 0.25f;

            if (e.isTouchingWater()) {
                float swim = MathHelper.sin(age * 0.42f);
                body.yaw = swim * 0.12f;
                tail.yaw = -swim * 0.38f;
                flipperL.yaw = 0.55f + swim * 0.25f; flipperR.yaw = -0.55f - swim * 0.25f;
                return;
            }
            if (p == WildlifePosture.PLAYING || p == WildlifePosture.CALLING) {
                // Playful flipper wave & joyful bark!
                head.pitch = -0.45f * blend;
                flipperR.roll = -(0.75f + MathHelper.sin(age * 0.65f) * 0.5f) * blend;
                tail.pitch = 0.28f * blend;
                return;
            }
            if (p == WildlifePosture.RESTING) {
                // Classic seal "banana pose" sunbath on shingle!
                head.pitch = -0.22f * blend; head.yaw += 0.35f * blend;
                tail.pitch = 0.35f * blend;
                return;
            }
            // Charming onshore undulating inch-bounce
            float flop = MathHelper.sin(limbAngle * 0.85f) * limbDistance;
            body.pitch = flop * 0.18f;
            tail.pitch = -flop * 0.24f;
            flipperL.yaw = 0.25f + flop * 0.45f; flipperR.yaw = -0.25f - flop * 0.45f;
        }
    }

    // 17. Coastal Seagull (64x32)
    public static final class SeagullModel extends SinglePartEntityModel<SeagullEntity> {
        private final ModelPart root, body, head, wingL, wingTipL, wingR, wingTipR, tail, legL, legR;
        public SeagullModel(ModelPart root) {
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
            ModelPartData body = root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-2.5f, -2.0f, -4.5f, 5, 4, 9),
                ModelTransform.pivot(0.0f, 17.5f, 0.0f));
            body.addChild("head", ModelPartBuilder.create()
                .uv(30, 0).cuboid(-2.0f, -3.5f, -3.5f, 4, 4, 4)
                .uv(48, 0).cuboid(-1.0f, -1.6f, -6.2f, 2, 1.4f, 3),
                ModelTransform.pivot(0.0f, -1.4f, -4.2f));
            ModelPartData wl = body.addChild("wing_l", ModelPartBuilder.create().uv(0, 15).cuboid(-8.0f, -0.5f, -2.0f, 8, 1, 4),
                ModelTransform.pivot(-2.5f, -1.0f, -0.8f));
            wl.addChild("wing_tip_l", ModelPartBuilder.create().uv(26, 15).cuboid(-8.0f, -0.5f, -1.5f, 8, 1, 3),
                ModelTransform.pivot(-8.0f, 0.0f, 0.2f));
            ModelPartData wr = body.addChild("wing_r", ModelPartBuilder.create().uv(0, 15).mirrored().cuboid(0.0f, -0.5f, -2.0f, 8, 1, 4),
                ModelTransform.pivot(2.5f, -1.0f, -0.8f));
            wr.addChild("wing_tip_r", ModelPartBuilder.create().uv(26, 15).mirrored().cuboid(0.0f, -0.5f, -1.5f, 8, 1, 3),
                ModelTransform.pivot(8.0f, 0.0f, 0.2f));
            body.addChild("tail", ModelPartBuilder.create().uv(0, 22).cuboid(-2.5f, -0.5f, 0.0f, 5, 1, 5),
                ModelTransform.pivot(0.0f, -0.5f, 4.4f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(22, 22).cuboid(-0.5f, 0.0f, -0.5f, 1, 4, 1);
            body.addChild("leg_l", leg, ModelTransform.pivot(-1.2f, 2.0f, 0.5f));
            body.addChild("leg_r", leg, ModelTransform.pivot(1.2f, 2.0f, 0.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(SeagullEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            if (e.isOnGround() && p != WildlifePosture.SOARING) {
                wingL.roll = -1.25f; wingL.yaw = 0.2f; wingTipL.roll = -0.35f;
                wingR.roll = 1.25f; wingR.yaw = -0.2f; wingTipR.roll = 0.35f;
                float s = MathHelper.cos(limbAngle * 0.8f) * 1.1f * limbDistance;
                legL.pitch = s; legR.pitch = -s;
                if (p == WildlifePosture.BUILDING) head.pitch = 0.65f + MathHelper.sin(age * 0.8f) * 0.25f;
                else if (p == WildlifePosture.CALLING) head.pitch = -0.52f;
                return;
            }
            // Iconic coastal gull M-wing dihedral glide + occasional beat
            float flap = MathHelper.sin(age * 0.45f) * 0.22f;
            wingL.roll = -0.18f + flap; wingTipL.roll = 0.35f + flap * 0.5f;
            wingR.roll = 0.18f - flap; wingTipR.roll = -0.35f - flap * 0.5f;
            legL.pitch = 1.15f; legR.pitch = 1.15f;
        }
    }

    // 18. Reef Shark (64x64)
    public static final class ReefSharkModel extends SinglePartEntityModel<ReefSharkEntity> {
        private final ModelPart root, body, head, lowerJaw, tailBase, tailFin, pecL, pecR;
        public ReefSharkModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.lowerJaw = head.getChild("lower_jaw");
            this.tailBase = body.getChild("tail_base");
            this.tailFin = tailBase.getChild("tail_fin");
            this.pecL = body.getChild("pec_l");
            this.pecR = body.getChild("pec_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.0f, -3.5f, -8.0f, 8, 7, 16)
                .uv(50, 0).cuboid(-0.5f, -9.2f, -2.5f, 1, 6, 5), // iconic tall dorsal fin!
                ModelTransform.pivot(0.0f, 18.5f, 0.0f));
            ModelPartData head = body.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-3.5f, -2.8f, -6.8f, 7, 5, 7),
                ModelTransform.pivot(0.0f, -0.4f, -7.6f));
            head.addChild("lower_jaw", ModelPartBuilder.create()
                .uv(30, 24).cuboid(-2.5f, 0.0f, -5.6f, 5, 2, 6),
                ModelTransform.pivot(0.0f, 1.5f, -0.6f));
            body.addChild("pec_l", ModelPartBuilder.create().uv(0, 38).cuboid(-7.0f, -0.5f, -2.0f, 7, 1, 4),
                ModelTransform.pivot(-4.0f, 1.8f, -3.5f));
            body.addChild("pec_r", ModelPartBuilder.create().uv(0, 38).mirrored().cuboid(0.0f, -0.5f, -2.0f, 7, 1, 4),
                ModelTransform.pivot(4.0f, 1.8f, -3.5f));
            ModelPartData tb = body.addChild("tail_base", ModelPartBuilder.create()
                .uv(24, 38).cuboid(-2.5f, -2.5f, 0.0f, 5, 5, 8),
                ModelTransform.pivot(0.0f, 0.0f, 7.6f));
            tb.addChild("tail_fin", ModelPartBuilder.create()
                .uv(0, 46).cuboid(-0.5f, -5.0f, 0.0f, 1, 9, 6),
                ModelTransform.pivot(0.0f, 0.0f, 7.5f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(ReefSharkEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            float spd = (float) e.getVelocity().horizontalLength();
            float freq = 0.24f + spd * 0.9f;
            float amp = 0.22f + spd * 0.45f;
            body.yaw = MathHelper.sin(age * freq) * amp * 0.28f;
            tailBase.yaw = -MathHelper.sin(age * freq - 0.7f) * amp;
            tailFin.yaw = -MathHelper.sin(age * freq - 1.4f) * amp * 1.45f;
            pecL.roll = -0.25f; pecR.roll = 0.25f;
            pecL.yaw = 0.22f; pecR.yaw = -0.22f;
            if (e.biteAnimTicks > 0) {
                lowerJaw.pitch = 0.58f * MathHelper.sin((e.biteAnimTicks / 12.0f) * MathHelper.PI);
            }
        }
    }

    // 19. Desert Rattlesnake (64x32) — 5-segment sinusoidal serpent + upright vibrating COILING rattle!
    public static final class RattlesnakeModel extends SinglePartEntityModel<RattlesnakeEntity> {
        private final ModelPart root, head, seg1, seg2, seg3, rattle;
        public RattlesnakeModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.seg1 = head.getChild("seg1");
            this.seg2 = seg1.getChild("seg2");
            this.seg3 = seg2.getChild("seg3");
            this.rattle = seg3.getChild("rattle");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData head = root.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-2.0f, -1.0f, -4.0f, 4, 2, 4),
                ModelTransform.pivot(0.0f, 23.0f, -6.0f));
            ModelPartData s1 = head.addChild("seg1", ModelPartBuilder.create().uv(0, 8).cuboid(-1.5f, -1.0f, 0.0f, 3, 2, 7),
                ModelTransform.pivot(0.0f, 0.0f, -0.2f));
            ModelPartData s2 = s1.addChild("seg2", ModelPartBuilder.create().uv(22, 8).cuboid(-1.5f, -1.0f, 0.0f, 3, 2, 7),
                ModelTransform.pivot(0.0f, 0.0f, 6.6f));
            ModelPartData s3 = s2.addChild("seg3", ModelPartBuilder.create().uv(0, 19).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 7),
                ModelTransform.pivot(0.0f, 0.0f, 6.6f));
            s3.addChild("rattle", ModelPartBuilder.create().uv(20, 19).cuboid(-1.0f, -1.0f, 0.0f, 2, 2, 5),
                ModelTransform.pivot(0.0f, 0.0f, 6.6f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RattlesnakeEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            if (p == WildlifePosture.COILING) {
                // Coiled S-defense with raised striking head & ultra-fast buzzing tail rattle!
                head.pivotY -= 2.6f * blend;
                head.pitch = -0.28f * blend;
                seg1.pitch = 0.36f * blend; seg1.yaw = 0.95f * blend;
                seg2.yaw = -1.75f * blend;
                seg3.yaw = 1.65f * blend;
                rattle.pitch = 1.25f * blend;
                rattle.yaw = MathHelper.sin(age * 3.6f) * 0.45f * blend;
                return;
            }
            if (p == WildlifePosture.ATTACKING) {
                head.pivotZ -= 3.0f * e.attackAnimProgress;
                head.pivotY -= 1.6f * e.attackAnimProgress;
                return;
            }
            // Authentic traveling S-wave desert slither
            float phase = limbAngle * 0.95f + age * 0.14f;
            float amp = 0.22f + limbDistance * 0.65f;
            seg1.yaw = MathHelper.sin(phase) * amp;
            seg2.yaw = MathHelper.sin(phase - 1.3f) * amp * 1.35f;
            seg3.yaw = MathHelper.sin(phase - 2.6f) * amp * 1.45f;
            rattle.yaw = MathHelper.sin(phase - 3.8f) * amp * 1.2f;
            rattle.pitch = 0.18f;
        }
    }

    // 20. Steppe Pronghorn (64x64)
    public static final class PronghornModel extends SinglePartEntityModel<PronghornEntity> {
        private final ModelPart root, body, head, horns, legFL, legFR, legBL, legBR, tail;
        public PronghornModel(ModelPart root) {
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
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.5f, -3.5f, -7.5f, 7, 7, 15),
                ModelTransform.pivot(0.0f, 11.5f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 24).cuboid(-2.0f, -6.5f, -2.0f, 4, 7, 4)
                .uv(18, 24).cuboid(-2.5f, -10.0f, -6.2f, 5, 4, 6)
                .uv(42, 24).cuboid(-1.5f, -8.5f, -9.0f, 3, 3, 3)
                .uv(42, 31).cuboid(-3.8f, -11.5f, -1.8f, 2, 3, 1)
                .uv(42, 31).mirrored().cuboid(1.8f, -11.5f, -1.8f, 2, 3, 1),
                ModelTransform.pivot(0.0f, 9.5f, -6.8f));
            head.addChild("horns", ModelPartBuilder.create()
                .uv(0, 38).cuboid(-2.5f, -15.0f, -3.2f, 1, 5, 1)
                .uv(0, 38).cuboid(-2.5f, -13.0f, -4.5f, 1, 1, 2) // signature forward prong!
                .uv(0, 38).cuboid(1.5f, -15.0f, -3.2f, 1, 5, 1)
                .uv(0, 38).cuboid(1.5f, -13.0f, -4.5f, 1, 1, 2),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 0).cuboid(-1.0f, 0.0f, -1.0f, 2, 11, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.2f, 13.0f, -5.4f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.2f, 13.0f, -5.4f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.2f, 13.0f, 5.4f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.2f, 13.0f, 5.4f));
            root.addChild("tail", ModelPartBuilder.create().uv(46, 15).cuboid(-1.5f, -1.0f, 0.0f, 3, 3, 2),
                ModelTransform.pivot(0.0f, 10.0f, 7.5f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(PronghornEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            horns.visible = !e.isBaby();
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (p == WildlifePosture.RESTING) {
                float d = blend * 6.2f;
                body.pivotY += d; head.pivotY += d + 0.4f; tail.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                return;
            }
            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = 0.94f * blend + MathHelper.sin(age * 0.45f) * 0.1f * blend; head.pivotY += 2.0f * blend;
            }
            float stride = MathHelper.cos(limbAngle * 0.72f) * 1.28f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.pitch = (p == WildlifePosture.ALERT ? 0.95f : 0.25f) + limbDistance * 0.4f;
        }
    }

    // 21. River Beaver (64x32) — wide flat scaly paddle tail + SLAPPING alarm & BUILDING lodge animation!
    public static final class RiverBeaverModel extends SinglePartEntityModel<RiverBeaverEntity> {
        private final ModelPart root, body, head, tail, legFL, legFR, legBL, legBR;
        public RiverBeaverModel(ModelPart root) {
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
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.5f, -3.0f, -5.5f, 7, 6, 11),
                ModelTransform.pivot(0.0f, 18.2f, 0.0f));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 18).cuboid(-2.5f, -2.5f, -4.5f, 5, 5, 5)
                .uv(22, 18).cuboid(-1.0f, 1.8f, -4.8f, 2, 2, 1), // prominent orange-ivory buck teeth!
                ModelTransform.pivot(0.0f, 17.5f, -5.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(38, 0).cuboid(-2.5f, -0.5f, 0.0f, 5, 1, 8),
                ModelTransform.pivot(0.0f, 19.6f, 5.4f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(38, 11).cuboid(-1.0f, 0.0f, -1.0f, 2, 3, 2);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.4f, 21.0f, -3.5f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.4f, 21.0f, -3.5f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.4f, 21.0f, 3.8f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.4f, 21.0f, 3.8f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RiverBeaverEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.SLAPPING) {
                // Iconic beaver paddle-tail water slap alarm!
                tail.pitch = MathHelper.sin(age * 0.9f) * 0.95f * blend + 0.35f * blend;
                body.pitch = -0.18f * blend;
                return;
            }
            if (p == WildlifePosture.BUILDING) {
                head.pitch = 0.42f * blend + MathHelper.sin(age * 1.1f) * 0.25f;
                legFL.pitch = -0.65f + MathHelper.sin(age * 0.9f) * 0.35f;
                legFR.pitch = -0.65f - MathHelper.sin(age * 0.9f) * 0.35f;
                return;
            }
            if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.35f * blend; return;
            }
            if (p == WildlifePosture.RESTING) {
                body.pivotY += 1.8f * blend; head.pivotY += 2.0f * blend; tail.pivotY += 1.6f * blend;
                return;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.15f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.pitch = e.isTouchingWater() ? MathHelper.sin(age * 0.4f) * 0.28f : -0.18f;
        }
    }

    // 22. Great Horned Owl (64x32)
    public static final class GreatHornedOwlModel extends SinglePartEntityModel<GreatHornedOwlEntity> {
        private final ModelPart root, body, head, wingL, wingTipL, wingR, wingTipR, tail, legL, legR;
        public GreatHornedOwlModel(ModelPart root) {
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
            ModelPartData body = root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.0f, -3.0f, -4.0f, 6, 6, 8),
                ModelTransform.pivot(0.0f, 16.5f, 0.0f));
            body.addChild("head", ModelPartBuilder.create()
                .uv(30, 0).cuboid(-3.0f, -4.5f, -3.5f, 6, 5, 5)
                .uv(54, 0).cuboid(-3.8f, -7.0f, -2.5f, 2, 3, 1) // iconic left ear tuft
                .uv(54, 0).mirrored().cuboid(1.8f, -7.0f, -2.5f, 2, 3, 1), // right ear tuft
                ModelTransform.pivot(0.0f, -2.5f, -3.0f));
            ModelPartData wl = body.addChild("wing_l", ModelPartBuilder.create().uv(0, 16).cuboid(-8.0f, -0.5f, -3.0f, 8, 1, 6),
                ModelTransform.pivot(-3.0f, -1.5f, -0.5f));
            wl.addChild("wing_tip_l", ModelPartBuilder.create().uv(30, 16).cuboid(-8.0f, -0.5f, -2.5f, 8, 1, 5),
                ModelTransform.pivot(-8.0f, 0.0f, 0.2f));
            ModelPartData wr = body.addChild("wing_r", ModelPartBuilder.create().uv(0, 16).mirrored().cuboid(0.0f, -0.5f, -3.0f, 8, 1, 6),
                ModelTransform.pivot(3.0f, -1.5f, -0.5f));
            wr.addChild("wing_tip_r", ModelPartBuilder.create().uv(30, 16).mirrored().cuboid(0.0f, -0.5f, -2.5f, 8, 1, 5),
                ModelTransform.pivot(8.0f, 0.0f, 0.2f));
            body.addChild("tail", ModelPartBuilder.create().uv(0, 24).cuboid(-2.5f, -0.5f, 0.0f, 5, 1, 5),
                ModelTransform.pivot(0.0f, -0.5f, 4.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(22, 24).cuboid(-0.5f, 0.0f, -0.5f, 1, 4, 1);
            body.addChild("leg_l", leg, ModelTransform.pivot(-1.4f, 2.8f, 0.4f));
            body.addChild("leg_r", leg, ModelTransform.pivot(1.4f, 2.8f, 0.4f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(GreatHornedOwlEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            // Expressive wide owl head rotation!
            head.yaw = MathHelper.clamp(headYaw * MathHelper.RADIANS_PER_DEGREE, -2.1f, 2.1f);
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.8f;

            if (e.isOnGround() && p != WildlifePosture.SOARING && p != WildlifePosture.DIVING) {
                body.pitch = -0.65f; head.pitch += 0.60f;
                wingL.roll = -1.28f; wingL.yaw = 0.22f; wingTipL.roll = -0.35f;
                wingR.roll = 1.28f; wingR.yaw = -0.22f; wingTipR.roll = 0.35f;
                legL.pitch = 0.65f; legR.pitch = 0.65f;
                if (p == WildlifePosture.GROOMING) {
                    head.yaw = 1.35f; head.pitch += 0.35f + MathHelper.sin(age * 0.7f) * 0.18f;
                }
                return;
            }
            if (p == WildlifePosture.DIVING) {
                body.pitch = 0.48f; wingL.yaw = 0.68f; wingR.yaw = -0.68f;
                wingL.roll = -0.35f; wingR.roll = 0.35f;
                return;
            }
            // Muffled deep silent owl wingbeat
            float flap = MathHelper.sin(age * 0.32f) * 0.38f;
            wingL.roll = flap; wingTipL.roll = flap * 0.55f;
            wingR.roll = -flap; wingTipR.roll = -flap * 0.55f;
            legL.pitch = 1.0f; legR.pitch = 1.0f;
        }
    }

    // 23. Wild Boar (64x64)
    public static final class WildBoarModel extends SinglePartEntityModel<WildBoarEntity> {
        private final ModelPart root, body, head, tusks, legFL, legFR, legBL, legBR, tail;
        public WildBoarModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tusks = head.getChild("tusks");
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
                .uv(0, 0).cuboid(-4.5f, -4.0f, -7.0f, 9, 8, 14)
                .uv(0, 23).cuboid(-1.5f, -5.6f, -6.0f, 3, 2, 10), // bristly dorsal mane
                ModelTransform.pivot(0.0f, 14.5f, 0.0f));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(28, 23).cuboid(-3.5f, -3.5f, -5.5f, 7, 6, 6)
                .uv(0, 37).cuboid(-2.0f, -0.5f, -8.2f, 4, 3, 3)
                .uv(22, 37).cuboid(-4.2f, -4.5f, -2.0f, 2, 2, 1)
                .uv(22, 37).mirrored().cuboid(2.2f, -4.5f, -2.0f, 2, 2, 1),
                ModelTransform.pivot(0.0f, 13.8f, -6.5f));
            head.addChild("tusks", ModelPartBuilder.create()
                .uv(16, 37).cuboid(-2.8f, -1.8f, -7.8f, 1, 3, 1)
                .uv(16, 37).cuboid(1.8f, -1.8f, -7.8f, 1, 3, 1),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(48, 0).cuboid(-1.5f, 0.0f, -1.5f, 3, 6, 3);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-2.8f, 18.0f, -4.8f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(2.8f, 18.0f, -4.8f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-2.8f, 18.0f, 4.8f));
            root.addChild("leg_br", leg, ModelTransform.pivot(2.8f, 18.0f, 4.8f));
            root.addChild("tail", ModelPartBuilder.create().uv(48, 11).cuboid(-0.5f, 0.0f, 0.0f, 1, 4, 1),
                ModelTransform.pivot(0.0f, 12.5f, 7.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(WildBoarEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            tusks.visible = !e.isBaby();
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;

            if (p == WildlifePosture.GRAZING || p == WildlifePosture.BUILDING) {
                // Energetic truffle-rooting snout bob!
                head.pitch = 0.65f * blend + MathHelper.sin(age * 0.85f) * 0.22f * blend;
                head.yaw += MathHelper.sin(age * 0.45f) * 0.25f * blend;
            } else if (p == WildlifePosture.ATTACKING) {
                // Upward tusk gore slash!
                head.pitch = -0.45f * MathHelper.sin(e.attackAnimProgress * MathHelper.PI);
            } else if (p == WildlifePosture.SHAKING) {
                body.roll = MathHelper.sin(age * 1.9f) * 0.34f * blend; return;
            } else if (p == WildlifePosture.RESTING) {
                float d = blend * 4.2f;
                body.pivotY += d; head.pivotY += d + 0.5f; tail.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.2f * blend; legFR.pitch = -1.2f * blend;
                legBL.pitch = 1.2f * blend; legBR.pitch = 1.2f * blend;
                return;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.15f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.yaw = MathHelper.sin(age * 0.25f) * 0.22f;
        }
    }
}
