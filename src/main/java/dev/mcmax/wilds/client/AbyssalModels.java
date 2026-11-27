package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Animated 3D models for all 7 Wave 4 aquatic & abyssal species:
 * River Sturgeon, Manta Ray, Abyssal Jellyfish, Abyssal Anglerfish, Giant Nautilus,
 * and the two colossal Abyssal Depths bosses: The Abyssal Leviathan and The Abyssal Kraken.
 */
public final class AbyssalModels {
    private AbyssalModels() {}

    // ------------------------------------------------------------------
    // 1. RIVER STURGEON (64x64) — Armored freshwater giant with dorsal scutes & barbels
    // ------------------------------------------------------------------
    public static final class RiverSturgeonModel extends SinglePartEntityModel<RiverSturgeonEntity> {
        private final ModelPart root, body, tail, finL, finR;
        public RiverSturgeonModel(ModelPart root) {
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
                .uv(0, 0).cuboid(-3.0f, -2.5f, -8.0f, 6, 5, 16)
                .uv(0, 22).cuboid(-1.0f, -4.0f, -7.0f, 2, 2, 14) // Dorsal scutes
                .uv(30, 0).cuboid(-2.0f, -1.5f, -14.0f, 4, 3, 6) // Tapered snout
                .uv(30, 10).cuboid(-2.5f, 1.0f, -12.5f, 5, 2, 1), // Barbels
                ModelTransform.pivot(0, 20.5f, 0));
            body.addChild("fin_l", ModelPartBuilder.create().uv(30, 14).cuboid(0.0f, -0.5f, -2.0f, 5, 1, 4),
                ModelTransform.pivot(3.0f, 1.2f, -3.5f));
            body.addChild("fin_r", ModelPartBuilder.create().uv(30, 20).cuboid(-5.0f, -0.5f, -2.0f, 5, 1, 4),
                ModelTransform.pivot(-3.0f, 1.2f, -3.5f));
            ModelPartData tail = body.addChild("tail", ModelPartBuilder.create()
                .uv(0, 40).cuboid(-1.0f, -2.0f, 0.0f, 2, 4, 7),
                ModelTransform.pivot(0, 0, 8.0f));
            tail.addChild("fluke_top", ModelPartBuilder.create().uv(20, 40).cuboid(-0.5f, -5.5f, 4.5f, 1, 6, 5),
                ModelTransform.rotation(-0.35f, 0, 0));
            tail.addChild("fluke_bot", ModelPartBuilder.create().uv(34, 40).cuboid(-0.5f, 0.5f, 4.5f, 1, 3, 4),
                ModelTransform.rotation(0.28f, 0, 0));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(RiverSturgeonEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float swim = MathHelper.sin(anim * 0.24f);
            body.yaw = swim * 0.08f;
            tail.yaw = -MathHelper.sin(anim * 0.24f - 0.7f) * 0.36f;
            finL.roll = 0.18f + MathHelper.sin(anim * 0.18f) * 0.14f;
            finR.roll = -0.18f - MathHelper.sin(anim * 0.18f) * 0.14f;
        }
    }

    // ------------------------------------------------------------------
    // 2. GIANT MANTA RAY (128x64) — Two-stage sweeping oceanic wings & whip tail
    // ------------------------------------------------------------------
    public static final class MantaRayModel extends SinglePartEntityModel<MantaRayEntity> {
        private final ModelPart root, body, wingLIn, wingLOut, wingRIn, wingROut, tail;
        public MantaRayModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.wingLIn = body.getChild("wing_l_in");
            this.wingLOut = wingLIn.getChild("wing_l_out");
            this.wingRIn = body.getChild("wing_r_in");
            this.wingROut = wingRIn.getChild("wing_r_out");
            this.tail = body.getChild("tail");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-7.0f, -2.0f, -7.0f, 14, 4, 14)
                .uv(0, 20).cuboid(4.0f, -1.0f, -12.0f, 3, 2, 5)   // Left cephalic horn
                .uv(18, 20).cuboid(-7.0f, -1.0f, -12.0f, 3, 2, 5), // Right cephalic horn
                ModelTransform.pivot(0, 20.5f, 0));
            ModelPartData wli = body.addChild("wing_l_in", ModelPartBuilder.create()
                .uv(44, 0).cuboid(0.0f, -1.0f, -6.0f, 12, 2, 12), ModelTransform.pivot(7.0f, 0, 0));
            wli.addChild("wing_l_out", ModelPartBuilder.create()
                .uv(44, 16).cuboid(0.0f, -0.5f, -4.0f, 11, 1, 8), ModelTransform.pivot(12.0f, 0, 0.5f));
            ModelPartData wri = body.addChild("wing_r_in", ModelPartBuilder.create()
                .uv(44, 28).cuboid(-12.0f, -1.0f, -6.0f, 12, 2, 12), ModelTransform.pivot(-7.0f, 0, 0));
            wri.addChild("wing_r_out", ModelPartBuilder.create()
                .uv(44, 44).cuboid(-11.0f, -0.5f, -4.0f, 11, 1, 8), ModelTransform.pivot(-12.0f, 0, 0.5f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(0, 30).cuboid(-0.5f, -0.5f, 0.0f, 1, 1, 16), ModelTransform.pivot(0, 0, 7.0f));
            return TexturedModelData.of(data, 128, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(MantaRayEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float t = anim * 0.14f;
            float inner = MathHelper.sin(t) * 0.28f;
            float outer = MathHelper.sin(t - 0.85f) * 0.36f;
            wingLIn.roll = inner;
            wingLOut.roll = outer;
            wingRIn.roll = -inner;
            wingROut.roll = -outer;
            body.pivotY = 20.5f + MathHelper.sin(t - 0.4f) * 1.1f;
            tail.pitch = MathHelper.sin(t - 1.2f) * 0.14f;
        }
    }

    // ------------------------------------------------------------------
    // 3. ABYSSAL JELLYFISH (64x64) — Pulsing bioluminescent medusa + 4 tentacles
    // ------------------------------------------------------------------
    public static final class AbyssalJellyfishModel extends SinglePartEntityModel<AbyssalJellyfishEntity> {
        private final ModelPart root, bell;
        private final ModelPart[] tentacles = new ModelPart[4];
        public AbyssalJellyfishModel(ModelPart root) {
            this.root = root;
            this.bell = root.getChild("bell");
            for (int i = 0; i < 4; i++) tentacles[i] = bell.getChild("t" + i);
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData bell = root.addChild("bell", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-5.0f, -7.0f, -5.0f, 10, 7, 10)
                .uv(0, 18).cuboid(-6.0f, -1.5f, -6.0f, 12, 3, 12)
                .uv(0, 34).cuboid(-3.0f, -5.5f, -3.0f, 6, 5, 6),
                ModelTransform.pivot(0, 13.0f, 0));
            float[][] pos = {{2.6f, 2.6f}, {-2.6f, 2.6f}, {2.6f, -2.6f}, {-2.6f, -2.6f}};
            for (int i = 0; i < 4; i++) {
                bell.addChild("t" + i, ModelPartBuilder.create()
                    .uv(44, 0).cuboid(-1.0f, 0.0f, -1.0f, 2, 12, 2),
                    ModelTransform.pivot(pos[i][0], 1.0f, pos[i][1]));
            }
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(AbyssalJellyfishEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float pulse = MathHelper.sin(anim * 0.14f);
            bell.pivotY = 13.0f - pulse * 1.4f;
            bell.xScale = 1.0f + pulse * 0.12f;
            bell.zScale = 1.0f + pulse * 0.12f;
            bell.yScale = 1.0f - pulse * 0.10f;
            for (int i = 0; i < 4; i++) {
                float p = anim * 0.18f + i * 1.4f;
                tentacles[i].pitch = 0.12f + MathHelper.sin(p) * 0.28f;
                tentacles[i].roll = MathHelper.cos(p * 0.85f) * 0.24f;
            }
        }
    }

    // ------------------------------------------------------------------
    // 4. ABYSSAL ANGLERFISH (64x64) — Hinged fang-jaw & dangling glowing esca lure
    // ------------------------------------------------------------------
    public static final class AbyssalAnglerfishModel extends SinglePartEntityModel<AbyssalAnglerfishEntity> {
        private final ModelPart root, body, jaw, lureRod, lureBulb, tail, finL, finR;
        public AbyssalAnglerfishModel(ModelPart root) {
            this.root = root;
            this.body = root.getChild("body");
            this.jaw = body.getChild("jaw");
            this.lureRod = body.getChild("lure_rod");
            this.lureBulb = lureRod.getChild("lure_bulb");
            this.tail = body.getChild("tail");
            this.finL = body.getChild("fin_l");
            this.finR = body.getChild("fin_r");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData body = root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-5.0f, -5.0f, -6.0f, 10, 9, 12)
                .uv(34, 14).cuboid(-0.5f, -8.0f, -1.0f, 1, 4, 6), // Spiny dorsal fin
                ModelTransform.pivot(0, 18.0f, 0));
            body.addChild("jaw", ModelPartBuilder.create()
                .uv(0, 22).cuboid(-5.0f, 0.0f, -9.0f, 10, 4, 9),
                ModelTransform.pivot(0, 2.5f, 1.5f));
            ModelPartData rod = body.addChild("lure_rod", ModelPartBuilder.create()
                .uv(36, 36).cuboid(-0.5f, -7.0f, -0.5f, 1, 7, 1)
                .uv(40, 36).cuboid(-0.5f, -7.0f, -6.5f, 1, 1, 6),
                ModelTransform.pivot(0, -4.5f, -4.5f));
            rod.addChild("lure_bulb", ModelPartBuilder.create()
                .uv(44, 44).cuboid(-1.5f, -1.5f, -1.5f, 3, 3, 3),
                ModelTransform.pivot(0, -5.5f, -6.5f));
            body.addChild("tail", ModelPartBuilder.create()
                .uv(44, 0).cuboid(-1.0f, -3.5f, 0.0f, 2, 7, 6), ModelTransform.pivot(0, -0.5f, 6.0f));
            body.addChild("fin_l", ModelPartBuilder.create().uv(0, 38).cuboid(0.0f, -1.0f, -2.0f, 4, 2, 4),
                ModelTransform.pivot(5.0f, 0.5f, 0.0f));
            body.addChild("fin_r", ModelPartBuilder.create().uv(18, 38).cuboid(-4.0f, -1.0f, -2.0f, 4, 2, 4),
                ModelTransform.pivot(-5.0f, 0.5f, 0.0f));
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(AbyssalAnglerfishEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            float bite = e.getBiteTicks() > 0 ? MathHelper.sin((e.getBiteTicks() / 14.0f) * MathHelper.PI) * 0.72f : 0.14f + MathHelper.sin(anim * 0.16f) * 0.07f;
            jaw.pitch = bite;
            lureRod.pitch = MathHelper.sin(anim * 0.15f) * 0.16f;
            lureRod.roll = MathHelper.cos(anim * 0.12f) * 0.18f;
            lureBulb.yaw = anim * 0.08f;
            tail.yaw = MathHelper.sin(anim * 0.25f) * 0.35f;
            finL.yaw = -0.25f + MathHelper.sin(anim * 0.22f) * 0.22f;
            finR.yaw = 0.25f - MathHelper.sin(anim * 0.22f) * 0.22f;
        }
    }

    // ------------------------------------------------------------------
    // 5. GIANT NAUTILUS (64x64) — Chambered spiral shell + 6 fluttering tentacles
    // ------------------------------------------------------------------
    public static final class GiantNautilusModel extends SinglePartEntityModel<GiantNautilusEntity> {
        private final ModelPart root, shell;
        private final ModelPart[] arms = new ModelPart[6];
        public GiantNautilusModel(ModelPart root) {
            this.root = root;
            this.shell = root.getChild("shell");
            for (int i = 0; i < 6; i++) arms[i] = shell.getChild("arm" + i);
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData shell = root.addChild("shell", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-4.0f, -6.0f, -4.0f, 8, 12, 12)
                .uv(0, 26).cuboid(-4.5f, -5.5f, -8.0f, 9, 6, 7) // Protective shell hood
                .uv(38, 0).cuboid(-3.0f, -1.0f, -7.5f, 6, 5, 5), // Head & eyes
                ModelTransform.pivot(0, 17.0f, 0));
            for (int i = 0; i < 6; i++) {
                float ox = ((i % 3) - 1) * 2.1f;
                float oy = (i < 3 ? 0.5f : 2.6f);
                shell.addChild("arm" + i, ModelPartBuilder.create()
                    .uv(38, 14).cuboid(-0.5f, -0.5f, -6.0f, 1, 1, 6),
                    ModelTransform.pivot(ox, oy, -7.5f));
            }
            return TexturedModelData.of(data, 64, 64);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(GiantNautilusEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            shell.pitch = MathHelper.sin(anim * 0.14f) * 0.10f;
            for (int i = 0; i < 6; i++) {
                arms[i].pitch = MathHelper.sin(anim * 0.28f + i * 0.9f) * 0.22f;
                arms[i].yaw = MathHelper.cos(anim * 0.24f + i * 1.1f) * 0.18f;
            }
        }
    }

    // ------------------------------------------------------------------
    // 6. THE ABYSSAL LEVIATHAN BOSS (256x128) — Articulated 6-segment bioluminescent sea serpent!
    // ------------------------------------------------------------------
    public static final class LeviathanModel extends SinglePartEntityModel<AbyssalLeviathanEntity> {
        private final ModelPart root, head, jaw, frillL, frillR, seg1, seg2, seg3, seg4, fluke, finL, finR;
        public LeviathanModel(ModelPart root) {
            this.root = root;
            this.seg1 = root.getChild("seg1");
            this.head = seg1.getChild("head");
            this.jaw = head.getChild("jaw");
            this.frillL = head.getChild("frill_l");
            this.frillR = head.getChild("frill_r");
            this.finL = seg1.getChild("fin_l");
            this.finR = seg1.getChild("fin_r");
            this.seg2 = seg1.getChild("seg2");
            this.seg3 = seg2.getChild("seg3");
            this.seg4 = seg3.getChild("seg4");
            this.fluke = seg4.getChild("fluke");
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData seg1 = root.addChild("seg1", ModelPartBuilder.create()
                .uv(0, 54).cuboid(-7.5f, -6.0f, -8.0f, 15, 12, 16)
                .uv(64, 54).cuboid(-1.0f, -12.0f, -6.0f, 2, 6, 12), // Dorsal crest
                ModelTransform.pivot(0, 14.0f, -6.0f));
            seg1.addChild("fin_l", ModelPartBuilder.create().uv(96, 54).cuboid(0.0f, -1.0f, -4.0f, 14, 2, 8),
                ModelTransform.pivot(7.5f, 2.5f, -2.0f));
            seg1.addChild("fin_r", ModelPartBuilder.create().uv(96, 66).cuboid(-14.0f, -1.0f, -4.0f, 14, 2, 8),
                ModelTransform.pivot(-7.5f, 2.5f, -2.0f));

            ModelPartData head = seg1.addChild("head", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-7.0f, -5.0f, -18.0f, 14, 10, 18)
                .uv(66, 0).cuboid(4.5f, -7.5f, -8.0f, 3, 3, 12)   // Left horn crest
                .uv(98, 0).cuboid(-7.5f, -7.5f, -8.0f, 3, 3, 12), // Right horn crest
                ModelTransform.pivot(0, -0.5f, -8.0f));
            head.addChild("jaw", ModelPartBuilder.create()
                .uv(0, 30).cuboid(-6.0f, 0.0f, -16.0f, 12, 5, 16),
                ModelTransform.pivot(0, 3.5f, -1.0f));
            head.addChild("frill_l", ModelPartBuilder.create().uv(66, 18).cuboid(0.0f, -4.5f, -2.0f, 8, 9, 2),
                ModelTransform.pivot(7.0f, 0, -2.0f));
            head.addChild("frill_r", ModelPartBuilder.create().uv(88, 18).cuboid(-8.0f, -4.5f, -2.0f, 8, 9, 2),
                ModelTransform.pivot(-7.0f, 0, -2.0f));

            ModelPartData seg2 = seg1.addChild("seg2", ModelPartBuilder.create()
                .uv(0, 84).cuboid(-6.5f, -5.5f, 0.0f, 13, 11, 16)
                .uv(64, 54).cuboid(-1.0f, -11.0f, 2.0f, 2, 6, 12),
                ModelTransform.pivot(0, 0.2f, 8.0f));
            ModelPartData seg3 = seg2.addChild("seg3", ModelPartBuilder.create()
                .uv(64, 84).cuboid(-5.5f, -4.5f, 0.0f, 11, 9, 15)
                .uv(64, 54).cuboid(-1.0f, -9.5f, 2.0f, 2, 5, 11),
                ModelTransform.pivot(0, 0.3f, 16.0f));
            ModelPartData seg4 = seg3.addChild("seg4", ModelPartBuilder.create()
                .uv(120, 84).cuboid(-4.0f, -3.5f, 0.0f, 8, 7, 14),
                ModelTransform.pivot(0, 0.2f, 15.0f));
            seg4.addChild("fluke", ModelPartBuilder.create()
                .uv(170, 84).cuboid(-1.0f, -8.0f, 0.0f, 2, 16, 16),
                ModelTransform.pivot(0, 0, 14.0f));
            return TexturedModelData.of(data, 256, 128);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(AbyssalLeviathanEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            int state = e.getAttackState();
            float speed = e.isEnraged() ? 0.24f : 0.17f;
            float amp = state == AbyssalLeviathanEntity.STATE_TAIL_SWEEP ? 0.55f
                : state == AbyssalLeviathanEntity.STATE_COIL_TELEGRAPH ? 0.42f : 0.24f;
            float t = anim * speed;

            seg1.yaw = MathHelper.sin(t) * amp * 0.45f;
            seg2.yaw = MathHelper.sin(t - 0.7f) * amp;
            seg3.yaw = MathHelper.sin(t - 1.4f) * amp * 1.15f;
            seg4.yaw = MathHelper.sin(t - 2.1f) * amp * 1.3f;
            fluke.yaw = MathHelper.sin(t - 2.8f) * amp * 1.45f;

            head.yaw = MathHelper.clamp(yaw * 0.01745f, -0.55f, 0.55f) - seg1.yaw * 0.5f;
            head.pitch = MathHelper.clamp(pitch * 0.01745f, -0.45f, 0.45f);

            float jawOpen = switch (state) {
                case AbyssalLeviathanEntity.STATE_JAW_LUNGE -> 0.72f;
                case AbyssalLeviathanEntity.STATE_SONIC_SHOCKWAVE -> 0.62f + MathHelper.sin(anim * 0.7f) * 0.14f;
                case AbyssalLeviathanEntity.STATE_COIL_TELEGRAPH -> 0.44f;
                default -> 0.10f + MathHelper.sin(t * 0.7f) * 0.06f;
            };
            jaw.pitch = jawOpen;

            float flare = (state == AbyssalLeviathanEntity.STATE_SONIC_SHOCKWAVE || state == AbyssalLeviathanEntity.STATE_COIL_TELEGRAPH || e.isEnraged())
                ? 0.52f + MathHelper.sin(anim * 0.45f) * 0.16f : 0.22f + MathHelper.sin(t) * 0.08f;
            frillL.yaw = -flare;
            frillR.yaw = flare;
            finL.roll = 0.20f + MathHelper.sin(t - 0.3f) * 0.24f;
            finR.roll = -0.20f - MathHelper.sin(t - 0.3f) * 0.24f;
        }
    }

    // ------------------------------------------------------------------
    // 7. THE ABYSSAL KRAKEN BOSS (256x128) — Towering mantle + 8 articulated 2-joint tentacles!
    // ------------------------------------------------------------------
    public static final class KrakenModel extends SinglePartEntityModel<AbyssalKrakenEntity> {
        private final ModelPart root, mantle, finL, finR;
        private final ModelPart[] upper = new ModelPart[8];
        private final ModelPart[] lower = new ModelPart[8];
        public KrakenModel(ModelPart root) {
            this.root = root;
            this.mantle = root.getChild("mantle");
            this.finL = mantle.getChild("fin_l");
            this.finR = mantle.getChild("fin_r");
            ModelPart head = mantle.getChild("head");
            for (int i = 0; i < 8; i++) {
                upper[i] = head.getChild("t_up_" + i);
                lower[i] = upper[i].getChild("t_lo_" + i);
            }
        }
        public static TexturedModelData getTexturedModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            ModelPartData mantle = root.addChild("mantle", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-9.0f, -24.0f, -9.0f, 18, 24, 18)
                .uv(74, 16).cuboid(-6.0f, -31.0f, -6.0f, 12, 7, 12), // Crown crest
                ModelTransform.pivot(0, 6.0f, 0));
            mantle.addChild("fin_l", ModelPartBuilder.create().uv(74, 0).cuboid(0.0f, -2.0f, -5.0f, 14, 3, 10),
                ModelTransform.pivot(9.0f, -20.0f, 0));
            mantle.addChild("fin_r", ModelPartBuilder.create().uv(124, 0).cuboid(-14.0f, -2.0f, -5.0f, 14, 3, 10),
                ModelTransform.pivot(-9.0f, -20.0f, 0));

            ModelPartData head = mantle.addChild("head", ModelPartBuilder.create()
                .uv(0, 44).cuboid(-8.0f, 0.0f, -8.0f, 16, 10, 16)
                .uv(66, 44).cuboid(6.5f, 2.0f, -5.0f, 4, 4, 4)   // Left colossal eye
                .uv(84, 44).cuboid(-10.5f, 2.0f, -5.0f, 4, 4, 4) // Right colossal eye
                .uv(66, 54).cuboid(-3.0f, 8.5f, -3.0f, 6, 4, 6), // Central beak
                ModelTransform.pivot(0, 0.0f, 0));

            for (int i = 0; i < 8; i++) {
                float angle = (float) (i * Math.PI * 0.25);
                float px = MathHelper.sin(angle) * 6.5f;
                float pz = MathHelper.cos(angle) * 6.5f;
                ModelPartData up = head.addChild("t_up_" + i, ModelPartBuilder.create()
                    .uv(0, 74).cuboid(-2.0f, 0.0f, -2.0f, 4, 18, 4),
                    ModelTransform.of(px, 9.5f, pz, 0, angle, 0));
                up.addChild("t_lo_" + i, ModelPartBuilder.create()
                    .uv(20, 74).cuboid(-1.5f, 0.0f, -1.5f, 3, 16, 3),
                    ModelTransform.pivot(0, 17.5f, 0));
            }
            return TexturedModelData.of(data, 256, 128);
        }
        @Override public ModelPart getPart() { return root; }
        @Override public void setAngles(AbyssalKrakenEntity e, float limbAngle, float limbDistance, float anim, float yaw, float pitch) {
            int state = e.getAttackState();
            float speed = e.isEnraged() ? 0.22f : 0.15f;
            float t = anim * speed;

            mantle.pivotY = 6.0f + MathHelper.sin(t) * 1.8f;
            finL.roll = 0.20f + MathHelper.sin(t * 1.4f) * 0.35f;
            finR.roll = -0.20f - MathHelper.sin(t * 1.4f) * 0.35f;

            for (int i = 0; i < 8; i++) {
                float phase = t + i * 0.78f;
                if (state == AbyssalKrakenEntity.STATE_MAELSTROM) {
                    // Spread into a spinning funnel vortex!
                    upper[i].pitch = 1.15f + MathHelper.sin(phase * 1.8f) * 0.25f;
                    lower[i].pitch = -0.55f + MathHelper.cos(phase * 1.8f) * 0.30f;
                    upper[i].yaw = (float) (i * Math.PI * 0.25) + anim * 0.16f;
                } else if (state == AbyssalKrakenEntity.STATE_SLAM_WINDUP) {
                    // Rear all 8 tentacles dramatically overhead!
                    upper[i].pitch = 2.05f + MathHelper.sin(phase) * 0.12f;
                    lower[i].pitch = -0.65f;
                    upper[i].yaw = (float) (i * Math.PI * 0.25);
                } else if (state == AbyssalKrakenEntity.STATE_SLAM_STRIKE) {
                    // Smash tentacles straight down!
                    upper[i].pitch = 0.28f;
                    lower[i].pitch = 0.22f;
                    upper[i].yaw = (float) (i * Math.PI * 0.25);
                } else if (state == AbyssalKrakenEntity.STATE_JET_DASH || state == AbyssalKrakenEntity.STATE_INK_BARRAGE) {
                    // Streamline tightly during jet propulsion
                    upper[i].pitch = 0.14f + MathHelper.sin(phase * 2.0f) * 0.10f;
                    lower[i].pitch = 0.10f + MathHelper.cos(phase * 2.0f) * 0.12f;
                    upper[i].yaw = (float) (i * Math.PI * 0.25);
                } else {
                    upper[i].pitch = 0.42f + MathHelper.sin(phase) * 0.32f;
                    lower[i].pitch = 0.26f + MathHelper.sin(phase - 0.9f) * 0.36f;
                    upper[i].yaw = (float) (i * Math.PI * 0.25);
                }
            }
        }
    }
}
