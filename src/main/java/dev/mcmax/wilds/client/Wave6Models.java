package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Wave 6 bespoke animated 3D models for all 12 new continental wildlife species:
 * Plains Bison, Bull Moose (with bull/cow antler dimorphism), Red Squirrel, Great Blue Heron,
 * Arctic Fox, Wolverine, Roadrunner, Desert Coyote, Jungle Tapir, Scarlet Toucan,
 * Emperor Penguin, and Shore Crab.
 */
public final class Wave6Models {
    private Wave6Models() {}

    // 1. PLAINS BISON (64x64) — Massive shaggy shoulder hump, bearded head, curved horns
    public static final class PlainsBisonModel extends SinglePartEntityModel<PlainsBisonEntity> {
        private final ModelPart root, body, head, legFL, legFR, legBL, legBR, tail;
        public PlainsBisonModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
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
                .uv(0, 0).cuboid(-5.5f, -5.0f, -9.0f, 11, 10, 18)    // Massive ribcage & rump
                .uv(0, 28).cuboid(-6.0f, -8.0f, -9.2f, 12, 6, 9),    // Shaggy shoulder hump
                ModelTransform.pivot(0, 11.0f, 0));
            root.addChild("head", ModelPartBuilder.create()
                .uv(34, 28).cuboid(-4.0f, -4.0f, -6.0f, 8, 8, 7)     // Broad shaggy skull
                .uv(0, 44).cuboid(-2.5f, 3.0f, -5.0f, 5, 4, 4)       // Thick beard
                .uv(20, 44).cuboid(-5.8f, -5.2f, -3.5f, 2, 3, 2)     // Left horn
                .uv(20, 44).mirrored().cuboid(3.8f, -5.2f, -3.5f, 2, 3, 2), // Right horn
                ModelTransform.pivot(0, 11.5f, -9.2f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 0).cuboid(-1.8f, 0, -1.8f, 3.6f, 9, 3.6f);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-3.4f, 15.0f, -6.2f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(3.4f, 15.0f, -6.2f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-3.2f, 15.0f, 6.2f));
            root.addChild("leg_br", leg, ModelTransform.pivot(3.2f, 15.0f, 6.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(46, 14).cuboid(-1.0f, 0, -0.5f, 2, 7, 1.5f),
                ModelTransform.pivot(0, 10.5f, 9.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(PlainsBisonEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            body.pivotY += MathHelper.sin(age * 0.09f) * 0.14f;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            if (p == WildlifePosture.RESTING) {
                float d = blend * 5.8f;
                body.pivotY += d; head.pivotY += d + 0.8f; tail.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                return;
            }
            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = 0.78f * blend + MathHelper.sin(age * 0.42f) * 0.1f * blend;
                head.pivotY += 2.2f * blend;
            } else if (p == WildlifePosture.ATTACKING) {
                head.pitch = 0.65f * Math.max(blend, e.attackAnimProgress);
                body.pitch = 0.12f * Math.max(blend, e.attackAnimProgress);
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 0.95f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
            tail.roll = MathHelper.sin(age * 0.18f) * 0.16f;
        }
    }

    // 2. BULL MOOSE (64x64) — Towering tall legs, dewlap bell, wide palmate antlers (bulls only!)
    public static final class MooseModel extends SinglePartEntityModel<MooseEntity> {
        private final ModelPart root, body, head, antlers, legFL, legFR, legBL, legBR, tail;
        public MooseModel(ModelPart root) {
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
            root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.5f, -4.5f, -9.0f, 9, 9, 18)
                .uv(0, 27).cuboid(-4.5f, -6.5f, -9.0f, 9, 3, 7),    // Tall moose shoulder withers
                ModelTransform.pivot(0, 7.5f, 0));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(36, 27).cuboid(-2.5f, -6.0f, -3.5f, 5, 7, 5)     // Thick neck
                .uv(0, 38).cuboid(-3.0f, -10.0f, -9.0f, 6, 5, 9)     // Long Roman muzzle
                .uv(30, 38).cuboid(-1.2f, -4.5f, -5.0f, 2.4f, 4, 2)  // Throat bell (dewlap)
                .uv(40, 38).cuboid(-4.8f, -11.5f, -3.0f, 2, 3, 1.5f)
                .uv(40, 38).mirrored().cuboid(2.8f, -11.5f, -3.0f, 2, 3, 1.5f),
                ModelTransform.pivot(0, 6.0f, -8.2f));
            head.addChild("antlers", ModelPartBuilder.create()
                .uv(0, 52).cuboid(-12.0f, -14.5f, -4.5f, 9, 2, 6)    // Wide palmate left paddle
                .uv(30, 52).cuboid(-12.5f, -17.0f, -3.0f, 2, 3, 2)
                .uv(0, 52).mirrored().cuboid(3.0f, -14.5f, -4.5f, 9, 2, 6) // Right paddle
                .uv(30, 52).mirrored().cuboid(10.5f, -17.0f, -3.0f, 2, 3, 2),
                ModelTransform.NONE);
            ModelPartBuilder leg = ModelPartBuilder.create().uv(52, 0).cuboid(-1.3f, 0, -1.3f, 2.6f, 13, 2.6f);
            root.addChild("leg_fl", leg, ModelTransform.pivot(-3.1f, 11.0f, -6.5f));
            root.addChild("leg_fr", leg, ModelTransform.pivot(3.1f, 11.0f, -6.5f));
            root.addChild("leg_bl", leg, ModelTransform.pivot(-3.1f, 11.0f, 6.5f));
            root.addChild("leg_br", leg, ModelTransform.pivot(3.1f, 11.0f, 6.5f));
            root.addChild("tail", ModelPartBuilder.create().uv(52, 16).cuboid(-1.5f, -1.0f, 0, 3, 3, 2),
                ModelTransform.pivot(0, 6.5f, 9.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(MooseEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            antlers.visible = e.hasAntlers();
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            body.pivotY += MathHelper.sin(age * 0.09f) * 0.14f;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.75f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.75f;
            if (p == WildlifePosture.RESTING) {
                float d = blend * 7.5f;
                body.pivotY += d; head.pivotY += d + 0.5f; tail.pivotY += d;
                legFL.pivotY += d; legFR.pivotY += d; legBL.pivotY += d; legBR.pivotY += d;
                legFL.pitch = -1.25f * blend; legFR.pitch = -1.25f * blend;
                legBL.pitch = 1.25f * blend; legBR.pitch = 1.25f * blend;
                return;
            }
            if (p == WildlifePosture.GRAZING || p == WildlifePosture.DRINKING) {
                head.pitch = 1.02f * blend + MathHelper.sin(age * 0.4f) * 0.1f * blend;
                head.pivotY += 2.6f * blend;
            } else if (p == WildlifePosture.ATTACKING) {
                head.pitch = 0.55f * Math.max(blend, e.attackAnimProgress);
            } else if (p == WildlifePosture.CALLING) {
                head.pitch = -0.45f * blend;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 1.05f * limbDistance;
            legFL.pitch = stride; legBR.pitch = stride; legFR.pitch = -stride; legBL.pitch = -stride;
        }
    }

    // 3. RED SQUIRREL (64x32) — Agile body, tufted ears, plush curled S-tail
    public static final class RedSquirrelModel extends SinglePartEntityModel<RedSquirrelEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public RedSquirrelModel(ModelPart root) {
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
                .uv(0, 0).cuboid(-2.2f, -2.5f, -3.5f, 4.4f, 4, 7),
                ModelTransform.pivot(0, 20.5f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(0, 12).cuboid(-2.0f, -2.5f, -3.5f, 4, 3.5f, 4)
                .uv(16, 12).cuboid(-2.2f, -4.5f, -1.0f, 1.2f, 2.2f, 1)  // Tufted ear L
                .uv(16, 12).mirrored().cuboid(1.0f, -4.5f, -1.0f, 1.2f, 2.2f, 1), // Ear R
                ModelTransform.pivot(0, -1.2f, -3.4f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(24, 0).cuboid(-1.8f, -6.0f, 0.0f, 3.6f, 6.5f, 3.5f)
                .uv(40, 0).cuboid(-1.8f, -8.0f, -2.5f, 3.6f, 3, 3.5f),  // Curled plume tip
                ModelTransform.pivot(0, -0.5f, 3.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(24, 14).cuboid(-0.7f, 0, -0.7f, 1.4f, 3, 1.4f);
            body.addChild("fl", leg, ModelTransform.pivot(-1.4f, 0.8f, -2.2f));
            body.addChild("fr", leg, ModelTransform.pivot(1.4f, 0.8f, -2.2f));
            body.addChild("bl", leg, ModelTransform.pivot(-1.5f, 0.8f, 2.2f));
            body.addChild("br", leg, ModelTransform.pivot(1.5f, 0.8f, 2.2f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RedSquirrelEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (e.posture() == WildlifePosture.GRAZING || e.posture() == WildlifePosture.GROOMING) {
                body.pitch = -0.55f * e.postureProgress;
                head.pitch = 0.45f * e.postureProgress + MathHelper.sin(age * 0.8f) * 0.14f;
                fl.pitch = -0.8f; fr.pitch = -0.8f;
            }
            float scurry = MathHelper.cos(limbAngle * 1.35f) * 1.15f * limbDistance;
            fl.pitch += scurry; br.pitch = scurry; fr.pitch -= scurry; bl.pitch = -scurry;
            tail.pitch = -0.18f + MathHelper.sin(age * 0.32f) * 0.16f + limbDistance * 0.25f;
        }
    }

    // 4. GREAT BLUE HERON (64x64) — Long stilted legs, S-neck, dagger spear beak & sweeping wings
    public static final class BlueHeronModel extends SinglePartEntityModel<BlueHeronEntity> {
        private final ModelPart root, body, neck, wingL, wingR, legL, legR;
        public BlueHeronModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.neck = body.getChild("neck");
            this.wingL = body.getChild("wing_l");
            this.wingR = body.getChild("wing_r");
            this.legL = root.getChild("leg_l");
            this.legR = root.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.0f, -3.0f, -5.5f, 6, 6, 11),
                ModelTransform.pivot(0, 10.5f, 0));
            body.addChild("neck", ModelPartBuilder.create()
                .uv(0, 18).cuboid(-1.2f, -10.5f, -1.5f, 2.4f, 11, 2.4f) // Graceful tall neck
                .uv(12, 18).cuboid(-1.8f, -13.0f, -3.0f, 3.6f, 3, 4.5f) // Head + dark plume
                .uv(30, 18).cuboid(-0.7f, -11.8f, -9.5f, 1.4f, 1.4f, 7) // Dagger spear bill
                .uv(12, 26).cuboid(-0.8f, -12.6f, 1.5f, 1.6f, 1.2f, 4), // Trailing crest plume
                ModelTransform.pivot(0, -1.5f, -5.0f));
            body.addChild("wing_l", ModelPartBuilder.create().uv(36, 0).cuboid(-1.0f, 0, -4.0f, 1.2f, 6, 10),
                ModelTransform.pivot(-3.0f, -2.0f, 0));
            body.addChild("wing_r", ModelPartBuilder.create().uv(36, 0).mirrored().cuboid(-0.2f, 0, -4.0f, 1.2f, 6, 10),
                ModelTransform.pivot(3.0f, -2.0f, 0));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(0, 34).cuboid(-0.6f, 0, -0.6f, 1.2f, 11, 1.2f);
            root.addChild("leg_l", leg, ModelTransform.pivot(-1.8f, 13.0f, 0.2f));
            root.addChild("leg_r", leg, ModelTransform.pivot(1.8f, 13.0f, 0.2f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(BlueHeronEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            neck.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            if (p == WildlifePosture.AMBUSH) {
                body.pitch = 0.25f * blend;
                neck.pitch = 0.42f * blend;
            } else if (p == WildlifePosture.ATTACKING) {
                float strike = Math.max(blend, e.attackAnimProgress);
                body.pitch = 0.42f * strike;
                neck.pitch = 1.05f * strike;
            } else if (p == WildlifePosture.RESTING) {
                body.pivotY += 3.0f * blend;
                neck.pitch = -0.15f;
            }
            if (!e.isOnGround() && !e.isTouchingWater()) {
                float flap = MathHelper.sin(age * 0.55f) * 0.75f;
                wingL.roll = 1.35f + flap; wingR.roll = -1.35f - flap;
            }
            float stride = MathHelper.cos(limbAngle * 0.6662f) * 0.95f * limbDistance;
            legL.pitch = stride; legR.pitch = -stride;
        }
    }

    // 5. ARCTIC FOX (64x32) — Sleek snow-white coat, pointed snout, thick brush tail
    public static final class ArcticFoxModel extends SinglePartEntityModel<ArcticFoxEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public ArcticFoxModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.fl = root.getChild("fl");
            this.fr = root.getChild("fr");
            this.bl = root.getChild("bl");
            this.br = root.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.0f, -2.5f, -5.5f, 6, 5, 11),
                ModelTransform.pivot(0, 16.5f, 0));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 16).cuboid(-2.8f, -2.8f, -4.5f, 5.6f, 4.5f, 5)
                .uv(22, 16).cuboid(-1.4f, -0.8f, -7.2f, 2.8f, 2.2f, 3)
                .uv(22, 22).cuboid(-2.8f, -4.6f, -1.5f, 1.8f, 2.0f, 1)
                .uv(22, 22).mirrored().cuboid(1.0f, -4.6f, -1.5f, 1.8f, 2.0f, 1),
                ModelTransform.pivot(0, 15.8f, -5.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(34, 0).cuboid(-2.0f, -2.0f, 0, 4, 4, 9),
                ModelTransform.pivot(0, 16.2f, 5.2f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(36, 16).cuboid(-1.0f, 0, -1.0f, 2, 6, 2);
            root.addChild("fl", leg, ModelTransform.pivot(-1.8f, 18.0f, -3.8f));
            root.addChild("fr", leg, ModelTransform.pivot(1.8f, 18.0f, -3.8f));
            root.addChild("bl", leg, ModelTransform.pivot(-1.8f, 18.0f, 3.8f));
            root.addChild("br", leg, ModelTransform.pivot(1.8f, 18.0f, 3.8f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(ArcticFoxEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (p == WildlifePosture.RESTING) {
                float d = blend * 4.2f;
                body.pivotY += d; head.pivotY += d + 0.6f; tail.pivotY += d;
                fl.pivotY += d; fr.pivotY += d; bl.pivotY += d; br.pivotY += d;
                tail.yaw = 1.1f * blend; head.yaw = 0.65f * blend;
                return;
            }
            if (p == WildlifePosture.STALKING) {
                body.pivotY += 2.2f * blend; head.pivotY += 2.6f * blend; tail.pivotY += 2.2f * blend;
            } else if (p == WildlifePosture.POUNCING) {
                body.pitch = -0.35f * blend; fl.pitch = -1.1f * blend; fr.pitch = -1.1f * blend;
            }
            float stride = MathHelper.cos(limbAngle * 0.72f) * 1.25f * limbDistance;
            fl.pitch = stride; br.pitch = stride; fr.pitch = -stride; bl.pitch = -stride;
            tail.yaw = MathHelper.sin(age * 0.22f) * 0.22f;
            tail.pitch = -0.15f;
        }
    }

    // 6. WOLVERINE (64x32) — Low broad muscular body, dark badger-like stripe, fierce head & brush tail
    public static final class WolverineModel extends SinglePartEntityModel<WolverineEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public WolverineModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.fl = root.getChild("fl");
            this.fr = root.getChild("fr");
            this.bl = root.getChild("bl");
            this.br = root.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-4.0f, -3.2f, -6.5f, 8, 6.5f, 13),
                ModelTransform.pivot(0, 16.5f, 0));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 20).cuboid(-3.0f, -2.5f, -4.5f, 6, 5, 5)
                .uv(22, 20).cuboid(-1.8f, -0.8f, -6.8f, 3.6f, 2.8f, 2.8f)
                .uv(36, 20).cuboid(-3.4f, -3.5f, -2.0f, 1.4f, 1.5f, 1)
                .uv(36, 20).mirrored().cuboid(2.0f, -3.5f, -2.0f, 1.4f, 1.5f, 1),
                ModelTransform.pivot(0, 16.5f, -6.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(42, 0).cuboid(-2.0f, -1.8f, 0, 4, 3.6f, 6),
                ModelTransform.pivot(0, 16.8f, 6.2f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(44, 14).cuboid(-1.3f, 0, -1.3f, 2.6f, 5, 2.6f);
            root.addChild("fl", leg, ModelTransform.pivot(-2.7f, 19.0f, -4.5f));
            root.addChild("fr", leg, ModelTransform.pivot(2.7f, 19.0f, -4.5f));
            root.addChild("bl", leg, ModelTransform.pivot(-2.7f, 19.0f, 4.5f));
            root.addChild("br", leg, ModelTransform.pivot(2.7f, 19.0f, 4.5f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(WolverineEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (e.posture() == WildlifePosture.ATTACKING) {
                body.pitch = -0.18f * Math.max(e.postureProgress, e.attackAnimProgress);
            } else if (e.posture() == WildlifePosture.SNIFFING) {
                head.pitch = 0.55f * e.postureProgress;
            }
            float stride = MathHelper.cos(limbAngle * 0.75f) * 1.15f * limbDistance;
            fl.pitch = stride; br.pitch = stride; fr.pitch = -stride; bl.pitch = -stride;
            tail.yaw = MathHelper.sin(age * 0.2f) * 0.16f;
        }
    }

    // 7. ROADRUNNER (64x32) — Sleek sprinting desert bird with feather crest & long rudder tail
    public static final class RoadrunnerModel extends SinglePartEntityModel<RoadrunnerEntity> {
        private final ModelPart root, body, head, tail, wingL, wingR, legL, legR;
        public RoadrunnerModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.tail = body.getChild("tail");
            this.wingL = body.getChild("wing_l");
            this.wingR = body.getChild("wing_r");
            this.legL = root.getChild("leg_l");
            this.legR = root.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.2f, -2.0f, -4.5f, 4.4f, 4, 9),
                ModelTransform.pivot(0, 15.8f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(0, 14).cuboid(-1.2f, -5.0f, -1.5f, 2.4f, 5.5f, 2.4f) // Slender neck
                .uv(12, 14).cuboid(-1.6f, -7.2f, -3.0f, 3.2f, 2.8f, 3.8f) // Head
                .uv(28, 14).cuboid(-0.7f, -6.0f, -6.5f, 1.4f, 1.2f, 3.8f) // Sharp snake-bill
                .uv(28, 20).cuboid(-0.6f, -9.2f, -1.2f, 1.2f, 2.4f, 2.8f), // Iconic crest!
                ModelTransform.pivot(0, -1.0f, -4.0f));
            body.addChild("tail", ModelPartBuilder.create().uv(28, 0).cuboid(-1.4f, -0.6f, 0, 2.8f, 1.2f, 10),
                ModelTransform.pivot(0, -0.8f, 4.4f));
            body.addChild("wing_l", ModelPartBuilder.create().uv(42, 14).cuboid(-0.8f, 0, -2.5f, 1, 3.5f, 6),
                ModelTransform.pivot(-2.3f, -1.2f, 0));
            body.addChild("wing_r", ModelPartBuilder.create().uv(42, 14).mirrored().cuboid(-0.2f, 0, -2.5f, 1, 3.5f, 6),
                ModelTransform.pivot(2.3f, -1.2f, 0));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(0, 24).cuboid(-0.6f, 0, -0.6f, 1.2f, 6.5f, 1.2f);
            root.addChild("leg_l", leg, ModelTransform.pivot(-1.4f, 17.5f, 0));
            root.addChild("leg_r", leg, ModelTransform.pivot(1.4f, 17.5f, 0));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RoadrunnerEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            // Sprinting roadrunners lean horizontal with tail streaming straight back!
            body.pitch = limbDistance * 0.25f;
            tail.pitch = 0.28f - limbDistance * 0.30f + MathHelper.sin(age * 0.3f) * 0.08f;
            float stride = MathHelper.cos(limbAngle * 1.15f) * 1.35f * limbDistance;
            legL.pitch = stride; legR.pitch = -stride;
        }
    }

    // 8. DESERT COYOTE (64x32) — Lean rangy canyon canine with tall ears & howling snout
    public static final class CoyoteModel extends SinglePartEntityModel<CoyoteEntity> {
        private final ModelPart root, body, head, tail, fl, fr, bl, br;
        public CoyoteModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.fl = root.getChild("fl");
            this.fr = root.getChild("fr");
            this.bl = root.getChild("bl");
            this.br = root.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.0f, -3.0f, -6.5f, 6, 6, 13),
                ModelTransform.pivot(0, 14.0f, 0));
            root.addChild("head", ModelPartBuilder.create()
                .uv(0, 19).cuboid(-2.6f, -2.8f, -4.5f, 5.2f, 5, 5)
                .uv(22, 19).cuboid(-1.4f, -0.6f, -8.2f, 2.8f, 2.6f, 4) // Narrow coyote snout
                .uv(36, 19).cuboid(-2.6f, -5.5f, -1.5f, 1.8f, 3.0f, 1) // Tall alert ears
                .uv(36, 19).mirrored().cuboid(0.8f, -5.5f, -1.5f, 1.8f, 3.0f, 1),
                ModelTransform.pivot(0, 13.0f, -6.2f));
            root.addChild("tail", ModelPartBuilder.create().uv(40, 0).cuboid(-1.5f, -1.5f, 0, 3, 3, 8),
                ModelTransform.pivot(0, 14.0f, 6.2f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 14).cuboid(-1.0f, 0, -1.0f, 2, 8, 2);
            root.addChild("fl", leg, ModelTransform.pivot(-1.9f, 16.0f, -4.6f));
            root.addChild("fr", leg, ModelTransform.pivot(1.9f, 16.0f, -4.6f));
            root.addChild("bl", leg, ModelTransform.pivot(-1.9f, 16.0f, 4.6f));
            root.addChild("br", leg, ModelTransform.pivot(1.9f, 16.0f, 4.6f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(CoyoteEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            WildlifePosture p = e.posture();
            float blend = e.postureProgress;
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
            if (p == WildlifePosture.CALLING) {
                head.pitch = -0.75f * blend;
            } else if (p == WildlifePosture.SNIFFING) {
                head.pitch = 0.62f * blend;
            } else if (p == WildlifePosture.RESTING) {
                float d = blend * 4.8f;
                body.pivotY += d; head.pivotY += d + 0.5f; tail.pivotY += d;
                fl.pivotY += d; fr.pivotY += d; bl.pivotY += d; br.pivotY += d;
                return;
            }
            float stride = MathHelper.cos(limbAngle * 0.68f) * 1.2f * limbDistance;
            fl.pitch = stride; br.pitch = stride; fr.pitch = -stride; bl.pitch = -stride;
            tail.pitch = -0.45f;
            tail.yaw = MathHelper.sin(age * 0.22f) * 0.18f;
        }
    }

    // 9. JUNGLE TAPIR (64x64) — Rounded saddle-banded body + expressive prehensile proboscis snout
    public static final class JungleTapirModel extends SinglePartEntityModel<JungleTapirEntity> {
        private final ModelPart root, body, head, snout, fl, fr, bl, br;
        public JungleTapirModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = root.getChild("head");
            this.snout = head.getChild("snout");
            this.fl = root.getChild("fl");
            this.fr = root.getChild("fr");
            this.bl = root.getChild("bl");
            this.br = root.getChild("br");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-5.0f, -4.5f, -8.5f, 10, 9, 17),
                ModelTransform.pivot(0, 13.0f, 0));
            ModelPartData head = root.addChild("head", ModelPartBuilder.create()
                .uv(0, 26).cuboid(-3.5f, -3.5f, -6.5f, 7, 6.5f, 7)
                .uv(30, 26).cuboid(-3.8f, -5.0f, -2.5f, 2, 2.2f, 1.2f)
                .uv(30, 26).mirrored().cuboid(1.8f, -5.0f, -2.5f, 2, 2.2f, 1.2f),
                ModelTransform.pivot(0, 12.2f, -8.0f));
            head.addChild("snout", ModelPartBuilder.create().uv(0, 42).cuboid(-1.8f, -1.0f, -5.0f, 3.6f, 3.2f, 5.5f),
                ModelTransform.pivot(0, 0.2f, -6.2f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(46, 26).cuboid(-1.6f, 0, -1.6f, 3.2f, 7.5f, 3.2f);
            root.addChild("fl", leg, ModelTransform.pivot(-3.2f, 16.5f, -5.6f));
            root.addChild("fr", leg, ModelTransform.pivot(3.2f, 16.5f, -5.6f));
            root.addChild("bl", leg, ModelTransform.pivot(-3.2f, 16.5f, 5.6f));
            root.addChild("br", leg, ModelTransform.pivot(3.2f, 16.5f, 5.6f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(JungleTapirEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.75f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.75f;
            snout.pitch = 0.28f + MathHelper.sin(age * 0.28f) * 0.12f;
            if (e.posture() == WildlifePosture.GRAZING || e.posture() == WildlifePosture.DRINKING) {
                head.pitch = 0.65f * e.postureProgress;
                snout.pitch = 0.45f + MathHelper.sin(age * 0.55f) * 0.18f;
            } else if (e.posture() == WildlifePosture.RESTING) {
                float d = e.postureProgress * 4.5f;
                body.pivotY += d; head.pivotY += d + 0.4f;
                fl.pivotY += d; fr.pivotY += d; bl.pivotY += d; br.pivotY += d;
                return;
            }
            float stride = MathHelper.cos(limbAngle * 0.68f) * 1.05f * limbDistance;
            fl.pitch = stride; br.pitch = stride; fr.pitch = -stride; bl.pitch = -stride;
        }
    }

    // 10. SCARLET TOUCAN (64x32) — Sleek glossy canopy bird with huge vivid arched bill
    public static final class ToucanModel extends SinglePartEntityModel<ToucanEntity> {
        private final ModelPart root, body, head, wingL, wingR, tail, legL, legR;
        public ToucanModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.wingL = body.getChild("wing_l");
            this.wingR = body.getChild("wing_r");
            this.tail = body.getChild("tail");
            this.legL = body.getChild("leg_l");
            this.legR = body.getChild("leg_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-2.5f, -2.5f, -4.0f, 5, 5, 8),
                ModelTransform.pivot(0, 17.5f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(28, 0).cuboid(-2.2f, -4.0f, -3.0f, 4.4f, 4.2f, 4.2f)
                .uv(0, 15).cuboid(-1.4f, -3.4f, -9.8f, 2.8f, 3.2f, 7.2f), // Iconic oversized arched toucan bill!
                ModelTransform.pivot(0, -1.6f, -3.6f));
            body.addChild("wing_l", ModelPartBuilder.create().uv(24, 15).cuboid(-6.5f, -0.5f, -2.0f, 6.5f, 1, 5),
                ModelTransform.pivot(-2.5f, -1.0f, -0.5f));
            body.addChild("wing_r", ModelPartBuilder.create().uv(24, 15).mirrored().cuboid(0, -0.5f, -2.0f, 6.5f, 1, 5),
                ModelTransform.pivot(2.5f, -1.0f, -0.5f));
            body.addChild("tail", ModelPartBuilder.create().uv(46, 0).cuboid(-1.8f, -0.5f, 0, 3.6f, 1, 6),
                ModelTransform.pivot(0, -0.5f, 4.0f));
            ModelPartBuilder leg = ModelPartBuilder.create().uv(48, 12).cuboid(-0.5f, 0, -0.5f, 1, 3.5f, 1);
            body.addChild("leg_l", leg, ModelTransform.pivot(-1.2f, 2.5f, 0.4f));
            body.addChild("leg_r", leg, ModelTransform.pivot(1.2f, 2.5f, 0.4f));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(ToucanEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            if (e.isOnGround() && e.posture() != WildlifePosture.SOARING) {
                body.pitch = -0.35f;
                head.pitch += 0.35f;
                wingL.roll = -1.35f; wingR.roll = 1.35f;
                tail.pitch = -0.25f;
                return;
            }
            float flap = MathHelper.sin(age * 0.72f) * 0.65f;
            wingL.roll = flap; wingR.roll = -flap;
        }
    }

    // 11. EMPEROR PENGUIN (64x32) — Upright tuxedo torso, golden neck patch, rowing flippers
    public static final class EmperorPenguinModel extends SinglePartEntityModel<EmperorPenguinEntity> {
        private final ModelPart root, body, head, flipL, flipR, footL, footR;
        public EmperorPenguinModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.flipL = body.getChild("flip_l");
            this.flipR = body.getChild("flip_r");
            this.footL = root.getChild("foot_l");
            this.footR = root.getChild("foot_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-3.8f, -11.5f, -3.2f, 7.6f, 12.5f, 6.4f),
                ModelTransform.pivot(0, 21.5f, 0));
            body.addChild("head", ModelPartBuilder.create()
                .uv(30, 0).cuboid(-2.8f, -4.5f, -2.8f, 5.6f, 4.8f, 5.6f)
                .uv(30, 12).cuboid(-1.0f, -2.4f, -6.0f, 2.0f, 1.5f, 3.5f),
                ModelTransform.pivot(0, -11.5f, 0));
            body.addChild("flip_l", ModelPartBuilder.create().uv(0, 20).cuboid(-1.2f, 0, -1.8f, 1.2f, 8.5f, 3.6f),
                ModelTransform.pivot(-3.8f, -9.5f, 0));
            body.addChild("flip_r", ModelPartBuilder.create().uv(0, 20).mirrored().cuboid(0, 0, -1.8f, 1.2f, 8.5f, 3.6f),
                ModelTransform.pivot(3.8f, -9.5f, 0));
            ModelPartBuilder foot = ModelPartBuilder.create().uv(16, 20).cuboid(-1.4f, 0, -2.6f, 2.8f, 1.5f, 4.0f);
            root.addChild("foot_l", foot, ModelTransform.pivot(-1.8f, 22.5f, 0));
            root.addChild("foot_r", foot, ModelTransform.pivot(1.8f, 22.5f, 0));
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(EmperorPenguinEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.7f;
            if (e.isTouchingWater()) {
                // Streamlined torpedo underwater swimming!
                body.pitch = 1.38f;
                head.pitch = -1.1f;
                float stroke = MathHelper.sin(age * 0.65f) * 0.85f;
                flipL.roll = 0.85f + stroke; flipR.roll = -0.85f - stroke;
                return;
            }
            float waddle = MathHelper.sin(limbAngle * 0.9f) * limbDistance;
            body.roll = waddle * 0.22f;
            footL.pitch = MathHelper.cos(limbAngle * 0.9f) * 0.8f * limbDistance;
            footR.pitch = -footL.pitch;
            flipL.roll = 0.14f + Math.abs(waddle) * 0.35f;
            flipR.roll = -0.14f - Math.abs(waddle) * 0.35f;
        }
    }

    // 12. SHORE CRAB (64x32) — Flattened scarlet carapace, stalked eyes, twin snapping claws & 6 scuttling legs
    public static final class ShoreCrabModel extends SinglePartEntityModel<ShoreCrabEntity> {
        private final ModelPart root, body, clawL, clawR;
        private final ModelPart[] legs = new ModelPart[6];
        public ShoreCrabModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.clawL = body.getChild("claw_l");
            this.clawR = body.getChild("claw_r");
            for (int i = 0; i < 6; i++) legs[i] = body.getChild("leg_" + i);
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.5f, -2.0f, -3.5f, 9, 3.2f, 7)        // Broad scarlet carapace
                .uv(0, 12).cuboid(-2.5f, -3.6f, -3.2f, 1.2f, 1.8f, 1.2f) // Eye stalk L
                .uv(0, 12).cuboid(1.3f, -3.6f, -3.2f, 1.2f, 1.8f, 1.2f), // Eye stalk R
                ModelTransform.pivot(0, 21.6f, 0));
            body.addChild("claw_l", ModelPartBuilder.create().uv(34, 0).cuboid(-1.5f, -1.2f, -4.5f, 3, 2.5f, 4.5f),
                ModelTransform.pivot(-4.2f, -0.2f, -3.0f));
            body.addChild("claw_r", ModelPartBuilder.create().uv(34, 0).mirrored().cuboid(-1.5f, -1.2f, -4.5f, 3, 2.5f, 4.5f),
                ModelTransform.pivot(4.2f, -0.2f, -3.0f));
            float[] zs = {-1.8f, 0.2f, 2.2f};
            for (int i = 0; i < 3; i++) {
                body.addChild("leg_" + i, ModelPartBuilder.create().uv(0, 18).cuboid(-4.5f, -0.5f, -0.5f, 4.5f, 1, 1),
                    ModelTransform.pivot(-4.2f, 0.6f, zs[i]));
                body.addChild("leg_" + (i + 3), ModelPartBuilder.create().uv(0, 18).mirrored().cuboid(0, -0.5f, -0.5f, 4.5f, 1, 1),
                    ModelTransform.pivot(4.2f, 0.6f, zs[i]));
            }
            return TexturedModelData.of(data, 64, 32);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(ShoreCrabEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            root.traverse().forEach(ModelPart::resetTransform);
            float snap = e.posture() == WildlifePosture.ATTACKING ? 0.65f : MathHelper.sin(age * 0.22f) * 0.12f;
            clawL.pitch = -0.25f - snap; clawL.yaw = 0.22f;
            clawR.pitch = -0.25f - snap; clawR.yaw = -0.22f;
            for (int i = 0; i < 3; i++) {
                float phase = MathHelper.sin(limbAngle * 1.6f + i * 1.4f) * 0.55f * limbDistance;
                legs[i].roll = -0.35f + phase;
                legs[i].yaw = phase * 0.5f;
                legs[i + 3].roll = 0.35f - phase;
                legs[i + 3].yaw = -phase * 0.5f;
            }
        }
    }
}
