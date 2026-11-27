package dev.mcmax.wilds.client;

import dev.mcmax.wilds.wildlife.*;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Registers custom 3D model layers, entity renderers, and bioluminescent emissive layers for all 30 McMax 2 wildlife & boss species. */
public final class WildlifeClient {
    public static final EntityModelLayer RED_DEER_LAYER = layer("red_deer");
    public static final EntityModelLayer MALLARD_DUCK_LAYER = layer("mallard_duck");
    public static final EntityModelLayer RIVER_OTTER_LAYER = layer("river_otter");
    public static final EntityModelLayer PTARMIGAN_LAYER = layer("ptarmigan");
    public static final EntityModelLayer FENNEC_FOX_LAYER = layer("fennec_fox");
    public static final EntityModelLayer RIVER_TROUT_LAYER = layer("river_trout");
    public static final EntityModelLayer COUGAR_LAYER = layer("cougar");
    public static final EntityModelLayer GRIZZLY_BEAR_LAYER = layer("grizzly_bear");
    public static final EntityModelLayer SNOW_LEOPARD_LAYER = layer("snow_leopard");
    public static final EntityModelLayer MARSH_CROCODILE_LAYER = layer("marsh_crocodile");
    public static final EntityModelLayer GOLDEN_EAGLE_LAYER = layer("golden_eagle");
    public static final EntityModelLayer BIGHORN_SHEEP_LAYER = layer("bighorn_sheep");

    public static final EntityModelLayer JAGUAR_LAYER = layer("jaguar");
    public static final EntityModelLayer CAPYBARA_LAYER = layer("capybara");
    public static final EntityModelLayer CARIBOU_LAYER = layer("caribou");
    public static final EntityModelLayer HARBOR_SEAL_LAYER = layer("harbor_seal");
    public static final EntityModelLayer SEAGULL_LAYER = layer("seagull");
    public static final EntityModelLayer REEF_SHARK_LAYER = layer("reef_shark");
    public static final EntityModelLayer RATTLESNAKE_LAYER = layer("rattlesnake");
    public static final EntityModelLayer PRONGHORN_LAYER = layer("pronghorn");
    public static final EntityModelLayer RIVER_BEAVER_LAYER = layer("river_beaver");
    public static final EntityModelLayer GREAT_HORNED_OWL_LAYER = layer("great_horned_owl");
    public static final EntityModelLayer WILD_BOAR_LAYER = layer("wild_boar");

    public static final EntityModelLayer RIVER_STURGEON_LAYER = layer("river_sturgeon");
    public static final EntityModelLayer MANTA_RAY_LAYER = layer("manta_ray");
    public static final EntityModelLayer ABYSSAL_JELLYFISH_LAYER = layer("abyssal_jellyfish");
    public static final EntityModelLayer ABYSSAL_ANGLERFISH_LAYER = layer("abyssal_anglerfish");
    public static final EntityModelLayer GIANT_NAUTILUS_LAYER = layer("giant_nautilus");
    public static final EntityModelLayer ABYSSAL_LEVIATHAN_LAYER = layer("abyssal_leviathan");
    public static final EntityModelLayer ABYSSAL_KRAKEN_LAYER = layer("abyssal_kraken");

    public static final EntityModelLayer BLUEFIN_TUNA_LAYER = layer("bluefin_tuna");
    public static final EntityModelLayer EMPEROR_ANGELFISH_LAYER = layer("emperor_angelfish");
    public static final EntityModelLayer NORTHERN_PIKE_LAYER = layer("northern_pike");
    public static final EntityModelLayer ORCA_LAYER = layer("orca");
    public static final EntityModelLayer OCEAN_SUNFISH_LAYER = layer("ocean_sunfish");
    public static final EntityModelLayer REEF_OCTOPUS_LAYER = layer("reef_octopus");
    public static final EntityModelLayer FIELD_MOUSE_LAYER = layer("field_mouse");
    public static final EntityModelLayer RACCOON_LAYER = layer("raccoon");

    public static final EntityModelLayer PLAINS_BISON_LAYER = layer("plains_bison");
    public static final EntityModelLayer MOOSE_LAYER = layer("moose");
    public static final EntityModelLayer RED_SQUIRREL_LAYER = layer("red_squirrel");
    public static final EntityModelLayer BLUE_HERON_LAYER = layer("blue_heron");
    public static final EntityModelLayer ARCTIC_FOX_LAYER = layer("arctic_fox");
    public static final EntityModelLayer WOLVERINE_LAYER = layer("wolverine");
    public static final EntityModelLayer ROADRUNNER_LAYER = layer("roadrunner");
    public static final EntityModelLayer COYOTE_LAYER = layer("coyote");
    public static final EntityModelLayer JUNGLE_TAPIR_LAYER = layer("jungle_tapir");
    public static final EntityModelLayer TOUCAN_LAYER = layer("toucan");
    public static final EntityModelLayer EMPEROR_PENGUIN_LAYER = layer("emperor_penguin");
    public static final EntityModelLayer SHORE_CRAB_LAYER = layer("shore_crab");

    private static EntityModelLayer layer(String name) {
        return new EntityModelLayer(Identifier.of("mcmax2", name), "main");
    }

    public static void register() {
        EntityModelLayerRegistry.registerModelLayer(RED_DEER_LAYER, WildlifeModels.RedDeerModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(MALLARD_DUCK_LAYER, WildlifeModels.MallardDuckModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RIVER_OTTER_LAYER, WildlifeModels.RiverOtterModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(PTARMIGAN_LAYER, WildlifeModels.PtarmiganModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(FENNEC_FOX_LAYER, WildlifeModels.FennecFoxModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RIVER_TROUT_LAYER, WildlifeModels.RiverTroutModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(COUGAR_LAYER, WildlifeModels.CougarModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(GRIZZLY_BEAR_LAYER, WildlifeModels.GrizzlyBearModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(SNOW_LEOPARD_LAYER, WildlifeModels.SnowLeopardModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(MARSH_CROCODILE_LAYER, WildlifeModels.MarshCrocodileModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(GOLDEN_EAGLE_LAYER, WildlifeModels.GoldenEagleModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(BIGHORN_SHEEP_LAYER, WildlifeModels.BighornSheepModel::getTexturedModelData);

        EntityModelLayerRegistry.registerModelLayer(JAGUAR_LAYER, WildlifeModelsExtra.JaguarModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(CAPYBARA_LAYER, WildlifeModelsExtra.CapybaraModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(CARIBOU_LAYER, WildlifeModelsExtra.CaribouModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(HARBOR_SEAL_LAYER, WildlifeModelsExtra.HarborSealModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(SEAGULL_LAYER, WildlifeModelsExtra.SeagullModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(REEF_SHARK_LAYER, WildlifeModelsExtra.ReefSharkModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RATTLESNAKE_LAYER, WildlifeModelsExtra.RattlesnakeModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(PRONGHORN_LAYER, WildlifeModelsExtra.PronghornModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RIVER_BEAVER_LAYER, WildlifeModelsExtra.RiverBeaverModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(GREAT_HORNED_OWL_LAYER, WildlifeModelsExtra.GreatHornedOwlModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(WILD_BOAR_LAYER, WildlifeModelsExtra.WildBoarModel::getTexturedModelData);

        EntityModelLayerRegistry.registerModelLayer(RIVER_STURGEON_LAYER, AbyssalModels.RiverSturgeonModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(MANTA_RAY_LAYER, AbyssalModels.MantaRayModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ABYSSAL_JELLYFISH_LAYER, AbyssalModels.AbyssalJellyfishModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ABYSSAL_ANGLERFISH_LAYER, AbyssalModels.AbyssalAnglerfishModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(GIANT_NAUTILUS_LAYER, AbyssalModels.GiantNautilusModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ABYSSAL_LEVIATHAN_LAYER, AbyssalModels.LeviathanModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ABYSSAL_KRAKEN_LAYER, AbyssalModels.KrakenModel::getTexturedModelData);

        EntityModelLayerRegistry.registerModelLayer(BLUEFIN_TUNA_LAYER, Wave5Models.BluefinTunaModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(EMPEROR_ANGELFISH_LAYER, Wave5Models.EmperorAngelfishModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(NORTHERN_PIKE_LAYER, Wave5Models.NorthernPikeModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ORCA_LAYER, Wave5Models.OrcaModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(OCEAN_SUNFISH_LAYER, Wave5Models.OceanSunfishModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(REEF_OCTOPUS_LAYER, Wave5Models.ReefOctopusModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(FIELD_MOUSE_LAYER, Wave5Models.FieldMouseModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RACCOON_LAYER, Wave5Models.RaccoonModel::getTexturedModelData);

        EntityModelLayerRegistry.registerModelLayer(PLAINS_BISON_LAYER, Wave6Models.PlainsBisonModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(MOOSE_LAYER, Wave6Models.MooseModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(RED_SQUIRREL_LAYER, Wave6Models.RedSquirrelModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(BLUE_HERON_LAYER, Wave6Models.BlueHeronModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ARCTIC_FOX_LAYER, Wave6Models.ArcticFoxModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(WOLVERINE_LAYER, Wave6Models.WolverineModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(ROADRUNNER_LAYER, Wave6Models.RoadrunnerModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(COYOTE_LAYER, Wave6Models.CoyoteModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(JUNGLE_TAPIR_LAYER, Wave6Models.JungleTapirModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(TOUCAN_LAYER, Wave6Models.ToucanModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(EMPEROR_PENGUIN_LAYER, Wave6Models.EmperorPenguinModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(SHORE_CRAB_LAYER, Wave6Models.ShoreCrabModel::getTexturedModelData);

        EntityRendererRegistry.register(WildFauna.RED_DEER, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.RedDeerModel(ctx.getPart(RED_DEER_LAYER)), 0.55f, tex("red_deer")));
        EntityRendererRegistry.register(WildFauna.MALLARD_DUCK, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.MallardDuckModel(ctx.getPart(MALLARD_DUCK_LAYER)), 0.32f, tex("mallard_duck")));
        EntityRendererRegistry.register(WildFauna.RIVER_OTTER, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.RiverOtterModel(ctx.getPart(RIVER_OTTER_LAYER)), 0.36f, tex("river_otter")));
        EntityRendererRegistry.register(WildFauna.PTARMIGAN, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.PtarmiganModel(ctx.getPart(PTARMIGAN_LAYER)), 0.28f, tex("ptarmigan")));
        EntityRendererRegistry.register(WildFauna.FENNEC_FOX, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.FennecFoxModel(ctx.getPart(FENNEC_FOX_LAYER)), 0.34f, tex("fennec_fox")));
        EntityRendererRegistry.register(WildFauna.RIVER_TROUT, ctx ->
            new TroutRenderer(ctx, new WildlifeModels.RiverTroutModel(ctx.getPart(RIVER_TROUT_LAYER))));
        EntityRendererRegistry.register(WildFauna.COUGAR, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.CougarModel(ctx.getPart(COUGAR_LAYER)), 0.52f, tex("cougar")));
        EntityRendererRegistry.register(WildFauna.GRIZZLY_BEAR, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.GrizzlyBearModel(ctx.getPart(GRIZZLY_BEAR_LAYER)), 0.78f, tex("grizzly_bear"), 1.08f));
        EntityRendererRegistry.register(WildFauna.SNOW_LEOPARD, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.SnowLeopardModel(ctx.getPart(SNOW_LEOPARD_LAYER)), 0.50f, tex("snow_leopard")));
        EntityRendererRegistry.register(WildFauna.MARSH_CROCODILE, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.MarshCrocodileModel(ctx.getPart(MARSH_CROCODILE_LAYER)), 0.65f, tex("marsh_crocodile")));
        EntityRendererRegistry.register(WildFauna.GOLDEN_EAGLE, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.GoldenEagleModel(ctx.getPart(GOLDEN_EAGLE_LAYER)), 0.42f, tex("golden_eagle"), 1.05f));
        EntityRendererRegistry.register(WildFauna.BIGHORN_SHEEP, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModels.BighornSheepModel(ctx.getPart(BIGHORN_SHEEP_LAYER)), 0.52f, tex("bighorn_sheep")));

        EntityRendererRegistry.register(WildFauna.JAGUAR, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.JaguarModel(ctx.getPart(JAGUAR_LAYER)), 0.54f, tex("jaguar")));
        EntityRendererRegistry.register(WildFauna.CAPYBARA, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.CapybaraModel(ctx.getPart(CAPYBARA_LAYER)), 0.46f, tex("capybara")));
        EntityRendererRegistry.register(WildFauna.CARIBOU, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.CaribouModel(ctx.getPart(CARIBOU_LAYER)), 0.62f, tex("caribou"), 1.06f));
        EntityRendererRegistry.register(WildFauna.HARBOR_SEAL, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.HarborSealModel(ctx.getPart(HARBOR_SEAL_LAYER)), 0.46f, tex("harbor_seal")));
        EntityRendererRegistry.register(WildFauna.SEAGULL, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.SeagullModel(ctx.getPart(SEAGULL_LAYER)), 0.30f, tex("seagull")));
        EntityRendererRegistry.register(WildFauna.REEF_SHARK, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.ReefSharkModel(ctx.getPart(REEF_SHARK_LAYER)), 0.68f, tex("reef_shark"), 1.08f));
        EntityRendererRegistry.register(WildFauna.RATTLESNAKE, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.RattlesnakeModel(ctx.getPart(RATTLESNAKE_LAYER)), 0.28f, tex("rattlesnake")));
        EntityRendererRegistry.register(WildFauna.PRONGHORN, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.PronghornModel(ctx.getPart(PRONGHORN_LAYER)), 0.48f, tex("pronghorn")));
        EntityRendererRegistry.register(WildFauna.RIVER_BEAVER, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.RiverBeaverModel(ctx.getPart(RIVER_BEAVER_LAYER)), 0.40f, tex("river_beaver")));
        EntityRendererRegistry.register(WildFauna.GREAT_HORNED_OWL, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.GreatHornedOwlModel(ctx.getPart(GREAT_HORNED_OWL_LAYER)), 0.36f, tex("great_horned_owl")));
        EntityRendererRegistry.register(WildFauna.WILD_BOAR, ctx ->
            new WildlifeRenderer<>(ctx, new WildlifeModelsExtra.WildBoarModel(ctx.getPart(WILD_BOAR_LAYER)), 0.50f, tex("wild_boar")));

        EntityRendererRegistry.register(WildFauna.RIVER_STURGEON, ctx ->
            new WildlifeRenderer<>(ctx, new AbyssalModels.RiverSturgeonModel(ctx.getPart(RIVER_STURGEON_LAYER)), 0.55f, tex("river_sturgeon"), 1.08f));
        EntityRendererRegistry.register(WildFauna.MANTA_RAY, ctx ->
            new WildlifeRenderer<>(ctx, new AbyssalModels.MantaRayModel(ctx.getPart(MANTA_RAY_LAYER)), 0.90f, tex("manta_ray"), 1.25f));
        EntityRendererRegistry.register(WildFauna.ABYSSAL_JELLYFISH, ctx ->
            new BioluminescentRenderer<>(ctx, new AbyssalModels.AbyssalJellyfishModel(ctx.getPart(ABYSSAL_JELLYFISH_LAYER)), 0.40f, tex("abyssal_jellyfish"), tex("abyssal_jellyfish_glow"), 1.05f));
        EntityRendererRegistry.register(WildFauna.ABYSSAL_ANGLERFISH, ctx ->
            new BioluminescentRenderer<>(ctx, new AbyssalModels.AbyssalAnglerfishModel(ctx.getPart(ABYSSAL_ANGLERFISH_LAYER)), 0.58f, tex("abyssal_anglerfish"), tex("abyssal_anglerfish_glow"), 1.15f));
        EntityRendererRegistry.register(WildFauna.GIANT_NAUTILUS, ctx ->
            new WildlifeRenderer<>(ctx, new AbyssalModels.GiantNautilusModel(ctx.getPart(GIANT_NAUTILUS_LAYER)), 0.48f, tex("giant_nautilus"), 1.05f));
        EntityRendererRegistry.register(WildFauna.ABYSSAL_LEVIATHAN, ctx ->
            new BioluminescentRenderer<>(ctx, new AbyssalModels.LeviathanModel(ctx.getPart(ABYSSAL_LEVIATHAN_LAYER)), 1.65f, tex("abyssal_leviathan"), tex("abyssal_leviathan_glow"), 2.25f));
        EntityRendererRegistry.register(WildFauna.ABYSSAL_KRAKEN, ctx ->
            new BioluminescentRenderer<>(ctx, new AbyssalModels.KrakenModel(ctx.getPart(ABYSSAL_KRAKEN_LAYER)), 1.60f, tex("abyssal_kraken"), tex("abyssal_kraken_glow"), 2.15f));

        EntityRendererRegistry.register(WildFauna.BLUEFIN_TUNA, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.BluefinTunaModel(ctx.getPart(BLUEFIN_TUNA_LAYER)), 0.36f, tex("bluefin_tuna")));
        EntityRendererRegistry.register(WildFauna.EMPEROR_ANGELFISH, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.EmperorAngelfishModel(ctx.getPart(EMPEROR_ANGELFISH_LAYER)), 0.24f, tex("emperor_angelfish")));
        EntityRendererRegistry.register(WildFauna.NORTHERN_PIKE, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.NorthernPikeModel(ctx.getPart(NORTHERN_PIKE_LAYER)), 0.38f, tex("northern_pike")));
        EntityRendererRegistry.register(WildFauna.ORCA, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.OrcaModel(ctx.getPart(ORCA_LAYER)), 1.10f, tex("orca"), 1.35f));
        EntityRendererRegistry.register(WildFauna.OCEAN_SUNFISH, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.OceanSunfishModel(ctx.getPart(OCEAN_SUNFISH_LAYER)), 0.72f, tex("ocean_sunfish"), 1.15f));
        EntityRendererRegistry.register(WildFauna.REEF_OCTOPUS, ctx ->
            new WildlifeRenderer<>(ctx, new Wave5Models.ReefOctopusModel(ctx.getPart(REEF_OCTOPUS_LAYER)), 0.44f, tex("reef_octopus")));
        EntityRendererRegistry.register(WildFauna.FIELD_MOUSE, ctx ->
            new RaiderRenderer<>(ctx, new Wave5Models.FieldMouseModel(ctx.getPart(FIELD_MOUSE_LAYER)), 0.20f, tex("field_mouse"), 0.88f, -0.32f, 1.30f));
        EntityRendererRegistry.register(WildFauna.RACCOON, ctx ->
            new RaiderRenderer<>(ctx, new Wave5Models.RaccoonModel(ctx.getPart(RACCOON_LAYER)), 0.38f, tex("raccoon"), 1.0f, -0.52f, 1.02f));

        EntityRendererRegistry.register(WildFauna.PLAINS_BISON, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.PlainsBisonModel(ctx.getPart(PLAINS_BISON_LAYER)), 0.82f, tex("plains_bison"), 1.18f));
        EntityRendererRegistry.register(WildFauna.MOOSE, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.MooseModel(ctx.getPart(MOOSE_LAYER)), 0.78f, tex("moose"), 1.22f));
        EntityRendererRegistry.register(WildFauna.RED_SQUIRREL, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.RedSquirrelModel(ctx.getPart(RED_SQUIRREL_LAYER)), 0.22f, tex("red_squirrel"), 0.85f));
        EntityRendererRegistry.register(WildFauna.BLUE_HERON, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.BlueHeronModel(ctx.getPart(BLUE_HERON_LAYER)), 0.38f, tex("blue_heron"), 1.05f));
        EntityRendererRegistry.register(WildFauna.ARCTIC_FOX, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.ArcticFoxModel(ctx.getPart(ARCTIC_FOX_LAYER)), 0.36f, tex("arctic_fox"), 0.96f));
        EntityRendererRegistry.register(WildFauna.WOLVERINE, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.WolverineModel(ctx.getPart(WOLVERINE_LAYER)), 0.44f, tex("wolverine"), 0.96f));
        EntityRendererRegistry.register(WildFauna.ROADRUNNER, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.RoadrunnerModel(ctx.getPart(ROADRUNNER_LAYER)), 0.28f, tex("roadrunner"), 0.92f));
        EntityRendererRegistry.register(WildFauna.COYOTE, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.CoyoteModel(ctx.getPart(COYOTE_LAYER)), 0.42f, tex("coyote"), 1.0f));
        EntityRendererRegistry.register(WildFauna.JUNGLE_TAPIR, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.JungleTapirModel(ctx.getPart(JUNGLE_TAPIR_LAYER)), 0.62f, tex("jungle_tapir"), 1.08f));
        EntityRendererRegistry.register(WildFauna.TOUCAN, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.ToucanModel(ctx.getPart(TOUCAN_LAYER)), 0.28f, tex("toucan"), 0.95f));
        EntityRendererRegistry.register(WildFauna.EMPEROR_PENGUIN, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.EmperorPenguinModel(ctx.getPart(EMPEROR_PENGUIN_LAYER)), 0.36f, tex("emperor_penguin"), 1.02f));
        EntityRendererRegistry.register(WildFauna.SHORE_CRAB, ctx ->
            new WildlifeRenderer<>(ctx, new Wave6Models.ShoreCrabModel(ctx.getPart(SHORE_CRAB_LAYER)), 0.24f, tex("shore_crab"), 0.85f));
    }

    private static Identifier tex(String name) {
        return Identifier.of("mcmax2", "textures/entity/" + name + ".png");
    }

    /** Subtle deterministic per-individual size variation (0.91x..1.09x) so herds and flocks never look cloned. */
    private static float naturalVariation(MobEntity entity) {
        if (entity.isBaby()) return 1.0f;
        var uuid = entity.getUuid();
        return LivingWorldEcology.naturalIndividualScale(uuid.getLeastSignificantBits(), uuid.getMostSignificantBits());
    }

    private static final class WildlifeRenderer<T extends MobEntity, M extends EntityModel<T>> extends MobEntityRenderer<T, M> {
        private final Identifier texture;
        private final float adultScale;
        WildlifeRenderer(EntityRendererFactory.Context ctx, M model, float shadow, Identifier texture) {
            this(ctx, model, shadow, texture, 1.0f);
        }
        WildlifeRenderer(EntityRendererFactory.Context ctx, M model, float shadow, Identifier texture, float adultScale) {
            super(ctx, model, shadow);
            this.texture = texture;
            this.adultScale = adultScale;
        }
        @Override public Identifier getTexture(T entity) { return texture; }
        @Override protected void scale(T entity, MatrixStack matrices, float amount) {
            float s = entity.isBaby() ? adultScale * 0.56f : adultScale * naturalVariation(entity);
            if (s != 1.0f) matrices.scale(s, s, s);
        }
        @Override protected void setupTransforms(T entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
            super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
            applyDynamicBanking(entity, matrices, tickDelta);
        }
    }

    /**
     * Smooth aerodynamic/hydrodynamic turn banking and vertical climb/dive pitch on soaring birds
     * and agile marine swimmers so turning eagles lean into turns and diving sharks/orcas pitch cleanly.
     */
    private static void applyDynamicBanking(MobEntity entity, MatrixStack matrices, float tickDelta) {
        boolean flier = entity instanceof GoldenEagleEntity || entity instanceof SeagullEntity
            || entity instanceof GreatHornedOwlEntity || entity instanceof ToucanEntity;
        boolean swimmer = entity instanceof OrcaEntity || entity instanceof MantaRayEntity
            || entity instanceof ReefSharkEntity || entity instanceof BluefinTunaEntity
            || entity instanceof RiverSturgeonEntity || entity instanceof NorthernPikeEntity
            || entity instanceof OceanSunfishEntity || entity instanceof EmperorAngelfishEntity;
        if (!flier && !swimmer) return;
        if (flier && entity.isOnGround()) return;
        if (swimmer && !entity.isTouchingWater()) return;

        float turnDelta = MathHelper.wrapDegrees(entity.bodyYaw - entity.prevBodyYaw);
        float maxRoll = flier ? 28.0f : 18.0f;
        float roll = MathHelper.clamp(-turnDelta * (flier ? 2.4f : 1.6f), -maxRoll, maxRoll);
        if (Math.abs(roll) > 0.25f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        }

        double vy = entity.getVelocity().y;
        double hSpeed = Math.hypot(entity.getVelocity().x, entity.getVelocity().z);
        if (hSpeed > 0.03 || Math.abs(vy) > 0.04) {
            float targetPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(vy, Math.max(0.08, hSpeed))) * 0.55, -24.0, 24.0);
            if (Math.abs(targetPitch) > 0.35f) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(targetPitch));
            }
        }
    }

    /** Renders stolen food visibly held in front of a Field Mouse's mouth or Woodland Raccoon's paws! */
    private static final class RaiderRenderer<T extends MobEntity, M extends EntityModel<T>> extends MobEntityRenderer<T, M> {
        private final Identifier texture;
        private final float adultScale;
        RaiderRenderer(EntityRendererFactory.Context ctx, M model, float shadow, Identifier texture, float adultScale, float zOff, float yOff) {
            super(ctx, model, shadow);
            this.texture = texture;
            this.adultScale = adultScale;
            this.addFeature(new FeatureRenderer<>(this) {
                @Override public void render(MatrixStack matrices, VertexConsumerProvider vcs, int light, T entity,
                                             float limbAngle, float limbDistance, float tickDelta, float anim, float headYaw, float headPitch) {
                    var stack = entity.getMainHandStack();
                    if (stack.isEmpty()) return;
                    matrices.push();
                    matrices.translate(0.0f, yOff, zOff);
                    matrices.scale(0.45f, 0.45f, 0.45f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f));
                    ctx.getHeldItemRenderer().renderItem(entity, stack,
                        net.minecraft.client.render.model.json.ModelTransformationMode.GROUND, false, matrices, vcs, light);
                    matrices.pop();
                }
            });
        }
        @Override public Identifier getTexture(T entity) { return texture; }
        @Override protected void scale(T entity, MatrixStack matrices, float amount) {
            float s = entity.isBaby() ? adultScale * 0.56f : adultScale * naturalVariation(entity);
            if (s != 1.0f) matrices.scale(s, s, s);
        }
    }

    private static final class BioluminescentRenderer<T extends MobEntity, M extends EntityModel<T>> extends MobEntityRenderer<T, M> {
        private final Identifier texture;
        private final float scale;
        BioluminescentRenderer(EntityRendererFactory.Context ctx, M model, float shadow, Identifier texture, Identifier glowTexture, float scale) {
            super(ctx, model, shadow);
            this.texture = texture;
            this.scale = scale;
            this.addFeature(new EmissiveFeatureRenderer<>(this, glowTexture));
        }
        @Override public Identifier getTexture(T entity) { return texture; }
        @Override protected void scale(T entity, MatrixStack matrices, float amount) {
            float varScale = scale > 1.8f ? (0.95f + 0.10f * ((naturalVariation(entity) - 0.91f) / 0.18f)) : naturalVariation(entity);
            float s = scale * varScale;
            if (s != 1.0f) matrices.scale(s, s, s);
        }
        @Override protected void setupTransforms(T entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
            super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
            if (entity.isTouchingWater()) {
                float turnDelta = MathHelper.wrapDegrees(entity.bodyYaw - entity.prevBodyYaw);
                float roll = MathHelper.clamp(-turnDelta * 1.4f, -15.0f, 15.0f);
                if (Math.abs(roll) > 0.25f) {
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
                }
            }
        }
    }

    private static final class EmissiveFeatureRenderer<T extends MobEntity, M extends EntityModel<T>> extends FeatureRenderer<T, M> {
        private final RenderLayer layer;
        EmissiveFeatureRenderer(FeatureRendererContext<T, M> context, Identifier glowTexture) {
            super(context);
            this.layer = RenderLayer.getEyes(glowTexture);
        }
        @Override public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, T entity,
                                     float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
            // Organic bioluminescent breathing pulse in the abyssal depths
            float pulse = 0.72f + 0.28f * MathHelper.sin(animationProgress * 0.11f + (entity.getId() * 1.37f));
            int channel = Math.clamp(Math.round(pulse * 255.0f), 140, 255);
            int argb = (0xFF << 24) | (channel << 16) | (channel << 8) | channel;
            VertexConsumer vc = vertexConsumers.getBuffer(layer);
            getContextModel().render(matrices, vc, 15728880, OverlayTexture.DEFAULT_UV, argb);
        }
    }

    private static final class TroutRenderer extends MobEntityRenderer<RiverTroutEntity, WildlifeModels.RiverTroutModel> {
        private static final Identifier TEXTURE = tex("river_trout");
        TroutRenderer(EntityRendererFactory.Context ctx, WildlifeModels.RiverTroutModel model) {
            super(ctx, model, 0.28f);
        }
        @Override public Identifier getTexture(RiverTroutEntity entity) { return TEXTURE; }
        @Override protected void setupTransforms(RiverTroutEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
            super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
            float yawWiggle = 4.2f * MathHelper.sin(0.6f * animationProgress);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawWiggle));
            if (!entity.isTouchingWater()) {
                matrices.translate(0.1f, 0.1f, -0.1f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90.0f));
            }
        }
    }

    private WildlifeClient() {}
}
