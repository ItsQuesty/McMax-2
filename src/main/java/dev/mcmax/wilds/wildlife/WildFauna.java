package dev.mcmax.wilds.wildlife;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.*;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;

/** Native biome wildlife species — 23 bespoke animated animals spanning every land, sky, river, coast, and reef biome. */
public final class WildFauna {
    // Wave 1
    public static final EntityType<RedDeerEntity> RED_DEER = register("red_deer",
        EntityType.Builder.create(RedDeerEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.95f, 1.38f).eyeHeight(1.22f).maxTrackingRange(10));
    public static final EntityType<MallardDuckEntity> MALLARD_DUCK = register("mallard_duck",
        EntityType.Builder.create(MallardDuckEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.52f, 0.62f).eyeHeight(0.52f).maxTrackingRange(8));
    public static final EntityType<RiverOtterEntity> RIVER_OTTER = register("river_otter",
        EntityType.Builder.create(RiverOtterEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.68f, 0.52f).eyeHeight(0.38f).maxTrackingRange(8));
    public static final EntityType<PtarmiganEntity> PTARMIGAN = register("ptarmigan",
        EntityType.Builder.create(PtarmiganEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.48f, 0.54f).eyeHeight(0.44f).maxTrackingRange(8));
    public static final EntityType<FennecFoxEntity> FENNEC_FOX = register("fennec_fox",
        EntityType.Builder.create(FennecFoxEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.58f, 0.56f).eyeHeight(0.42f).maxTrackingRange(8));
    public static final EntityType<RiverTroutEntity> RIVER_TROUT = register("river_trout",
        EntityType.Builder.create(RiverTroutEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(0.55f, 0.34f).eyeHeight(0.22f).maxTrackingRange(6));

    // Wave 2
    public static final EntityType<CougarEntity> COUGAR = register("cougar",
        EntityType.Builder.create(CougarEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.95f, 0.88f).eyeHeight(0.72f).maxTrackingRange(10));
    public static final EntityType<GrizzlyBearEntity> GRIZZLY_BEAR = register("grizzly_bear",
        EntityType.Builder.create(GrizzlyBearEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.38f, 1.42f).eyeHeight(1.18f).maxTrackingRange(10));
    public static final EntityType<SnowLeopardEntity> SNOW_LEOPARD = register("snow_leopard",
        EntityType.Builder.create(SnowLeopardEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.92f, 0.84f).eyeHeight(0.68f).maxTrackingRange(10));
    public static final EntityType<MarshCrocodileEntity> MARSH_CROCODILE = register("marsh_crocodile",
        EntityType.Builder.create(MarshCrocodileEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.25f, 0.62f).eyeHeight(0.42f).maxTrackingRange(10));
    public static final EntityType<GoldenEagleEntity> GOLDEN_EAGLE = register("golden_eagle",
        EntityType.Builder.create(GoldenEagleEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.76f, 0.68f).eyeHeight(0.54f).maxTrackingRange(12));
    public static final EntityType<BighornSheepEntity> BIGHORN_SHEEP = register("bighorn_sheep",
        EntityType.Builder.create(BighornSheepEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.92f, 1.18f).eyeHeight(0.96f).maxTrackingRange(10));

    // Wave 3: Full continental ecosystem completion (Jungle, Tundra, Coast, Reef, Desert, Steppe, River, Night Skies)
    public static final EntityType<JaguarEntity> JAGUAR = register("jaguar",
        EntityType.Builder.create(JaguarEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.98f, 0.88f).eyeHeight(0.72f).maxTrackingRange(10));
    public static final EntityType<CapybaraEntity> CAPYBARA = register("capybara",
        EntityType.Builder.create(CapybaraEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.86f, 0.78f).eyeHeight(0.62f).maxTrackingRange(9));
    public static final EntityType<CaribouEntity> CARIBOU = register("caribou",
        EntityType.Builder.create(CaribouEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.08f, 1.52f).eyeHeight(1.32f).maxTrackingRange(10));
    public static final EntityType<HarborSealEntity> HARBOR_SEAL = register("harbor_seal",
        EntityType.Builder.create(HarborSealEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.92f, 0.56f).eyeHeight(0.42f).maxTrackingRange(9));
    public static final EntityType<SeagullEntity> SEAGULL = register("seagull",
        EntityType.Builder.create(SeagullEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.55f, 0.52f).eyeHeight(0.42f).maxTrackingRange(12));
    public static final EntityType<ReefSharkEntity> REEF_SHARK = register("reef_shark",
        EntityType.Builder.create(ReefSharkEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(1.35f, 0.68f).eyeHeight(0.38f).maxTrackingRange(10));
    public static final EntityType<RattlesnakeEntity> RATTLESNAKE = register("rattlesnake",
        EntityType.Builder.create(RattlesnakeEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.62f, 0.34f).eyeHeight(0.22f).maxTrackingRange(8));
    public static final EntityType<PronghornEntity> PRONGHORN = register("pronghorn",
        EntityType.Builder.create(PronghornEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.88f, 1.24f).eyeHeight(1.08f).maxTrackingRange(10));
    public static final EntityType<RiverBeaverEntity> RIVER_BEAVER = register("river_beaver",
        EntityType.Builder.create(RiverBeaverEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.76f, 0.56f).eyeHeight(0.42f).maxTrackingRange(9));
    public static final EntityType<GreatHornedOwlEntity> GREAT_HORNED_OWL = register("great_horned_owl",
        EntityType.Builder.create(GreatHornedOwlEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.62f, 0.68f).eyeHeight(0.56f).maxTrackingRange(12));
    public static final EntityType<WildBoarEntity> WILD_BOAR = register("wild_boar",
        EntityType.Builder.create(WildBoarEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.94f, 0.88f).eyeHeight(0.66f).maxTrackingRange(9));

    // Wave 4: Living Rivers, Deep Ocean, Abyssal Depths & Colossal Abyssal Bosses
    public static final EntityType<RiverSturgeonEntity> RIVER_STURGEON = register("river_sturgeon",
        EntityType.Builder.create(RiverSturgeonEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(1.22f, 0.48f).eyeHeight(0.28f).maxTrackingRange(8));
    public static final EntityType<MantaRayEntity> MANTA_RAY = register("manta_ray",
        EntityType.Builder.create(MantaRayEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(1.85f, 0.46f).eyeHeight(0.26f).maxTrackingRange(12));
    public static final EntityType<AbyssalJellyfishEntity> ABYSSAL_JELLYFISH = register("abyssal_jellyfish",
        EntityType.Builder.create(AbyssalJellyfishEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(0.78f, 0.96f).eyeHeight(0.55f).maxTrackingRange(10));
    public static final EntityType<AbyssalAnglerfishEntity> ABYSSAL_ANGLERFISH = register("abyssal_anglerfish",
        EntityType.Builder.create(AbyssalAnglerfishEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(1.12f, 0.86f).eyeHeight(0.46f).maxTrackingRange(10));
    public static final EntityType<GiantNautilusEntity> GIANT_NAUTILUS = register("giant_nautilus",
        EntityType.Builder.create(GiantNautilusEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(0.95f, 0.95f).eyeHeight(0.48f).maxTrackingRange(9));
    public static final EntityType<AbyssalLeviathanEntity> ABYSSAL_LEVIATHAN = register("abyssal_leviathan",
        EntityType.Builder.create(AbyssalLeviathanEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(3.2f, 2.2f).eyeHeight(1.35f).maxTrackingRange(14).makeFireImmune());
    public static final EntityType<AbyssalKrakenEntity> ABYSSAL_KRAKEN = register("abyssal_kraken",
        EntityType.Builder.create(AbyssalKrakenEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(3.0f, 3.4f).eyeHeight(1.9f).maxTrackingRange(14).makeFireImmune());

    // Wave 5: Richer Ocean/Freshwater Life + Exposed-Storage Raiders (Mouse & Raccoon)
    public static final EntityType<BluefinTunaEntity> BLUEFIN_TUNA = register("bluefin_tuna",
        EntityType.Builder.create(BluefinTunaEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(0.75f, 0.42f).eyeHeight(0.24f).maxTrackingRange(8));
    public static final EntityType<EmperorAngelfishEntity> EMPEROR_ANGELFISH = register("emperor_angelfish",
        EntityType.Builder.create(EmperorAngelfishEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(0.48f, 0.44f).eyeHeight(0.22f).maxTrackingRange(7));
    public static final EntityType<NorthernPikeEntity> NORTHERN_PIKE = register("northern_pike",
        EntityType.Builder.create(NorthernPikeEntity::new, SpawnGroup.WATER_AMBIENT)
            .dimensions(0.88f, 0.34f).eyeHeight(0.18f).maxTrackingRange(8));
    public static final EntityType<OrcaEntity> ORCA = register("orca",
        EntityType.Builder.create(OrcaEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(2.15f, 1.35f).eyeHeight(0.85f).maxTrackingRange(12));
    public static final EntityType<OceanSunfishEntity> OCEAN_SUNFISH = register("ocean_sunfish",
        EntityType.Builder.create(OceanSunfishEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(1.25f, 1.65f).eyeHeight(0.9f).maxTrackingRange(10));
    public static final EntityType<ReefOctopusEntity> REEF_OCTOPUS = register("reef_octopus",
        EntityType.Builder.create(ReefOctopusEntity::new, SpawnGroup.WATER_CREATURE)
            .dimensions(0.85f, 0.62f).eyeHeight(0.36f).maxTrackingRange(9));
    public static final EntityType<FieldMouseEntity> FIELD_MOUSE = register("field_mouse",
        EntityType.Builder.create(FieldMouseEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.38f, 0.30f).eyeHeight(0.20f).maxTrackingRange(7));
    public static final EntityType<RaccoonEntity> RACCOON = register("raccoon",
        EntityType.Builder.create(RaccoonEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.68f, 0.56f).eyeHeight(0.42f).maxTrackingRange(9));

    // Wave 6: Thickening Every Continental Food Web (50 Total Bespoke Wildlife Species)
    public static final EntityType<PlainsBisonEntity> PLAINS_BISON = register("plains_bison",
        EntityType.Builder.create(PlainsBisonEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.48f, 1.56f).eyeHeight(1.24f).maxTrackingRange(11));
    public static final EntityType<MooseEntity> MOOSE = register("moose",
        EntityType.Builder.create(MooseEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.38f, 1.92f).eyeHeight(1.64f).maxTrackingRange(11));
    public static final EntityType<RedSquirrelEntity> RED_SQUIRREL = register("red_squirrel",
        EntityType.Builder.create(RedSquirrelEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.44f, 0.42f).eyeHeight(0.30f).maxTrackingRange(8));
    public static final EntityType<BlueHeronEntity> BLUE_HERON = register("blue_heron",
        EntityType.Builder.create(BlueHeronEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.65f, 1.32f).eyeHeight(1.16f).maxTrackingRange(10));
    public static final EntityType<ArcticFoxEntity> ARCTIC_FOX = register("arctic_fox",
        EntityType.Builder.create(ArcticFoxEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.66f, 0.60f).eyeHeight(0.46f).maxTrackingRange(9));
    public static final EntityType<WolverineEntity> WOLVERINE = register("wolverine",
        EntityType.Builder.create(WolverineEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.84f, 0.66f).eyeHeight(0.48f).maxTrackingRange(9));
    public static final EntityType<RoadrunnerEntity> ROADRUNNER = register("roadrunner",
        EntityType.Builder.create(RoadrunnerEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.54f, 0.62f).eyeHeight(0.50f).maxTrackingRange(9));
    public static final EntityType<CoyoteEntity> COYOTE = register("coyote",
        EntityType.Builder.create(CoyoteEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.76f, 0.80f).eyeHeight(0.66f).maxTrackingRange(10));
    public static final EntityType<JungleTapirEntity> JUNGLE_TAPIR = register("jungle_tapir",
        EntityType.Builder.create(JungleTapirEntity::new, SpawnGroup.CREATURE)
            .dimensions(1.15f, 1.02f).eyeHeight(0.76f).maxTrackingRange(10));
    public static final EntityType<ToucanEntity> TOUCAN = register("toucan",
        EntityType.Builder.create(ToucanEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.54f, 0.56f).eyeHeight(0.44f).maxTrackingRange(10));
    public static final EntityType<EmperorPenguinEntity> EMPEROR_PENGUIN = register("emperor_penguin",
        EntityType.Builder.create(EmperorPenguinEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.62f, 1.08f).eyeHeight(0.92f).maxTrackingRange(9));
    public static final EntityType<ShoreCrabEntity> SHORE_CRAB = register("shore_crab",
        EntityType.Builder.create(ShoreCrabEntity::new, SpawnGroup.CREATURE)
            .dimensions(0.52f, 0.30f).eyeHeight(0.20f).maxTrackingRange(7));

    public static final Item RED_DEER_SPAWN_EGG = registerEgg("red_deer_spawn_egg", RED_DEER, 0x7A4B2A, 0xD8C3A0);
    public static final Item MALLARD_DUCK_SPAWN_EGG = registerEgg("mallard_duck_spawn_egg", MALLARD_DUCK, 0x1E6B47, 0x9E7B5B);
    public static final Item RIVER_OTTER_SPAWN_EGG = registerEgg("river_otter_spawn_egg", RIVER_OTTER, 0x5B3E2B, 0xC9B49B);
    public static final Item PTARMIGAN_SPAWN_EGG = registerEgg("ptarmigan_spawn_egg", PTARMIGAN, 0x8F7659, 0xE8E6E0);
    public static final Item FENNEC_FOX_SPAWN_EGG = registerEgg("fennec_fox_spawn_egg", FENNEC_FOX, 0xDFB985, 0xF5E7CE);
    public static final Item RIVER_TROUT_SPAWN_EGG = registerEgg("river_trout_spawn_egg", RIVER_TROUT, 0x4E6E64, 0xD2858B);
    public static final Item COUGAR_SPAWN_EGG = registerEgg("cougar_spawn_egg", COUGAR, 0xB88B58, 0x5E432A);
    public static final Item GRIZZLY_BEAR_SPAWN_EGG = registerEgg("grizzly_bear_spawn_egg", GRIZZLY_BEAR, 0x5B3C26, 0x8F6B4E);
    public static final Item SNOW_LEOPARD_SPAWN_EGG = registerEgg("snow_leopard_spawn_egg", SNOW_LEOPARD, 0xD2D5D8, 0x494F54);
    public static final Item MARSH_CROCODILE_SPAWN_EGG = registerEgg("marsh_crocodile_spawn_egg", MARSH_CROCODILE, 0x475A3C, 0x9FA37A);
    public static final Item GOLDEN_EAGLE_SPAWN_EGG = registerEgg("golden_eagle_spawn_egg", GOLDEN_EAGLE, 0x533B27, 0xC69C4B);
    public static final Item BIGHORN_SHEEP_SPAWN_EGG = registerEgg("bighorn_sheep_spawn_egg", BIGHORN_SHEEP, 0x7C6B5C, 0xD4C2A6);

    public static final Item JAGUAR_SPAWN_EGG = registerEgg("jaguar_spawn_egg", JAGUAR, 0xC98D34, 0x292018);
    public static final Item CAPYBARA_SPAWN_EGG = registerEgg("capybara_spawn_egg", CAPYBARA, 0x7A573B, 0xB08E6B);
    public static final Item CARIBOU_SPAWN_EGG = registerEgg("caribou_spawn_egg", CARIBOU, 0x6E5D50, 0xE3DDD2);
    public static final Item HARBOR_SEAL_SPAWN_EGG = registerEgg("harbor_seal_spawn_egg", HARBOR_SEAL, 0x7E878C, 0x3D4447);
    public static final Item SEAGULL_SPAWN_EGG = registerEgg("seagull_spawn_egg", SEAGULL, 0xEBEEF0, 0x6A7A87);
    public static final Item REEF_SHARK_SPAWN_EGG = registerEgg("reef_shark_spawn_egg", REEF_SHARK, 0x4C5C66, 0xCED6DB);
    public static final Item RATTLESNAKE_SPAWN_EGG = registerEgg("rattlesnake_spawn_egg", RATTLESNAKE, 0x9E8058, 0x4D3924);
    public static final Item PRONGHORN_SPAWN_EGG = registerEgg("pronghorn_spawn_egg", PRONGHORN, 0xB86D3B, 0xF2EDE4);
    public static final Item RIVER_BEAVER_SPAWN_EGG = registerEgg("river_beaver_spawn_egg", RIVER_BEAVER, 0x5E3A22, 0x3A2C24);
    public static final Item GREAT_HORNED_OWL_SPAWN_EGG = registerEgg("great_horned_owl_spawn_egg", GREAT_HORNED_OWL, 0x634C38, 0xD4B36A);
    public static final Item WILD_BOAR_SPAWN_EGG = registerEgg("wild_boar_spawn_egg", WILD_BOAR, 0x4A3327, 0xE6DFC8);
    public static final Item RIVER_STURGEON_SPAWN_EGG = registerEgg("river_sturgeon_spawn_egg", RIVER_STURGEON, 0x4E5C57, 0xBCC4BC);
    public static final Item MANTA_RAY_SPAWN_EGG = registerEgg("manta_ray_spawn_egg", MANTA_RAY, 0x263B54, 0xDCE6EE);
    public static final Item ABYSSAL_JELLYFISH_SPAWN_EGG = registerEgg("abyssal_jellyfish_spawn_egg", ABYSSAL_JELLYFISH, 0x24306E, 0x45F2FF);
    public static final Item ABYSSAL_ANGLERFISH_SPAWN_EGG = registerEgg("abyssal_anglerfish_spawn_egg", ABYSSAL_ANGLERFISH, 0x261E2B, 0x7DF9FF);
    public static final Item GIANT_NAUTILUS_SPAWN_EGG = registerEgg("giant_nautilus_spawn_egg", GIANT_NAUTILUS, 0xC79B74, 0x7A3A2E);
    public static final Item ABYSSAL_LEVIATHAN_SPAWN_EGG = registerEgg("abyssal_leviathan_spawn_egg", ABYSSAL_LEVIATHAN, 0x0F223D, 0x2DF2E0);
    public static final Item ABYSSAL_KRAKEN_SPAWN_EGG = registerEgg("abyssal_kraken_spawn_egg", ABYSSAL_KRAKEN, 0x2E1638, 0xFF9933);
    public static final Item BLUEFIN_TUNA_SPAWN_EGG = registerEgg("bluefin_tuna_spawn_egg", BLUEFIN_TUNA, 0x1A3D6E, 0xC8D8E6);
    public static final Item EMPEROR_ANGELFISH_SPAWN_EGG = registerEgg("emperor_angelfish_spawn_egg", EMPEROR_ANGELFISH, 0x164AA8, 0xF5D033);
    public static final Item NORTHERN_PIKE_SPAWN_EGG = registerEgg("northern_pike_spawn_egg", NORTHERN_PIKE, 0x395434, 0xA8BA82);
    public static final Item ORCA_SPAWN_EGG = registerEgg("orca_spawn_egg", ORCA, 0x14171C, 0xF2F5F7);
    public static final Item OCEAN_SUNFISH_SPAWN_EGG = registerEgg("ocean_sunfish_spawn_egg", OCEAN_SUNFISH, 0x627380, 0xBAC8D1);
    public static final Item REEF_OCTOPUS_SPAWN_EGG = registerEgg("reef_octopus_spawn_egg", REEF_OCTOPUS, 0xB8472A, 0xF0A868);
    public static final Item FIELD_MOUSE_SPAWN_EGG = registerEgg("field_mouse_spawn_egg", FIELD_MOUSE, 0x7A624B, 0xD9C8B4);
    public static final Item RACCOON_SPAWN_EGG = registerEgg("raccoon_spawn_egg", RACCOON, 0x5C5E61, 0x1F2024);
    public static final Item PLAINS_BISON_SPAWN_EGG = registerEgg("plains_bison_spawn_egg", PLAINS_BISON, 0x4A311E, 0x291B11);
    public static final Item MOOSE_SPAWN_EGG = registerEgg("moose_spawn_egg", MOOSE, 0x453122, 0xC4B499);
    public static final Item RED_SQUIRREL_SPAWN_EGG = registerEgg("red_squirrel_spawn_egg", RED_SQUIRREL, 0xB85121, 0xF0DFC8);
    public static final Item BLUE_HERON_SPAWN_EGG = registerEgg("blue_heron_spawn_egg", BLUE_HERON, 0x677D94, 0xE6ECEF);
    public static final Item ARCTIC_FOX_SPAWN_EGG = registerEgg("arctic_fox_spawn_egg", ARCTIC_FOX, 0xEEF3F7, 0xB8C7D4);
    public static final Item WOLVERINE_SPAWN_EGG = registerEgg("wolverine_spawn_egg", WOLVERINE, 0x3A291E, 0xB88C54);
    public static final Item ROADRUNNER_SPAWN_EGG = registerEgg("roadrunner_spawn_egg", ROADRUNNER, 0x8F7558, 0x3B4D54);
    public static final Item COYOTE_SPAWN_EGG = registerEgg("coyote_spawn_egg", COYOTE, 0x9C8362, 0xD9CCB4);
    public static final Item JUNGLE_TAPIR_SPAWN_EGG = registerEgg("jungle_tapir_spawn_egg", JUNGLE_TAPIR, 0x3D3936, 0xE0DDD5);
    public static final Item TOUCAN_SPAWN_EGG = registerEgg("toucan_spawn_egg", TOUCAN, 0x181A1F, 0xFF8C1A);
    public static final Item EMPEROR_PENGUIN_SPAWN_EGG = registerEgg("emperor_penguin_spawn_egg", EMPEROR_PENGUIN, 0x1A2029, 0xF7C948);
    public static final Item SHORE_CRAB_SPAWN_EGG = registerEgg("shore_crab_spawn_egg", SHORE_CRAB, 0xC43927, 0xF29C50);

    public static final Item RIVER_TROUT_BUCKET = Registry.register(
        Registries.ITEM,
        Identifier.of("mcmax2", "river_trout_bucket"),
        new EntityBucketItem(RIVER_TROUT, Fluids.WATER, SoundEvents.ITEM_BUCKET_EMPTY_FISH, new Item.Settings().maxCount(1))
    );
    public static final Item BLUEFIN_TUNA_BUCKET = Registry.register(
        Registries.ITEM,
        Identifier.of("mcmax2", "bluefin_tuna_bucket"),
        new EntityBucketItem(BLUEFIN_TUNA, Fluids.WATER, SoundEvents.ITEM_BUCKET_EMPTY_FISH, new Item.Settings().maxCount(1))
    );
    public static final Item EMPEROR_ANGELFISH_BUCKET = Registry.register(
        Registries.ITEM,
        Identifier.of("mcmax2", "emperor_angelfish_bucket"),
        new EntityBucketItem(EMPEROR_ANGELFISH, Fluids.WATER, SoundEvents.ITEM_BUCKET_EMPTY_FISH, new Item.Settings().maxCount(1))
    );

    public static final List<Item> SPAWN_EGGS = List.of(
        RED_DEER_SPAWN_EGG, MALLARD_DUCK_SPAWN_EGG, RIVER_OTTER_SPAWN_EGG,
        PTARMIGAN_SPAWN_EGG, FENNEC_FOX_SPAWN_EGG, RIVER_TROUT_SPAWN_EGG,
        COUGAR_SPAWN_EGG, GRIZZLY_BEAR_SPAWN_EGG, SNOW_LEOPARD_SPAWN_EGG,
        MARSH_CROCODILE_SPAWN_EGG, GOLDEN_EAGLE_SPAWN_EGG, BIGHORN_SHEEP_SPAWN_EGG,
        JAGUAR_SPAWN_EGG, CAPYBARA_SPAWN_EGG, CARIBOU_SPAWN_EGG, HARBOR_SEAL_SPAWN_EGG,
        SEAGULL_SPAWN_EGG, REEF_SHARK_SPAWN_EGG, RATTLESNAKE_SPAWN_EGG, PRONGHORN_SPAWN_EGG,
        RIVER_BEAVER_SPAWN_EGG, GREAT_HORNED_OWL_SPAWN_EGG, WILD_BOAR_SPAWN_EGG,
        RIVER_STURGEON_SPAWN_EGG, MANTA_RAY_SPAWN_EGG, ABYSSAL_JELLYFISH_SPAWN_EGG,
        ABYSSAL_ANGLERFISH_SPAWN_EGG, GIANT_NAUTILUS_SPAWN_EGG, ABYSSAL_LEVIATHAN_SPAWN_EGG, ABYSSAL_KRAKEN_SPAWN_EGG,
        BLUEFIN_TUNA_SPAWN_EGG, EMPEROR_ANGELFISH_SPAWN_EGG, NORTHERN_PIKE_SPAWN_EGG,
        ORCA_SPAWN_EGG, OCEAN_SUNFISH_SPAWN_EGG, REEF_OCTOPUS_SPAWN_EGG, FIELD_MOUSE_SPAWN_EGG, RACCOON_SPAWN_EGG,
        PLAINS_BISON_SPAWN_EGG, MOOSE_SPAWN_EGG, RED_SQUIRREL_SPAWN_EGG, BLUE_HERON_SPAWN_EGG,
        ARCTIC_FOX_SPAWN_EGG, WOLVERINE_SPAWN_EGG, ROADRUNNER_SPAWN_EGG, COYOTE_SPAWN_EGG,
        JUNGLE_TAPIR_SPAWN_EGG, TOUCAN_SPAWN_EGG, EMPEROR_PENGUIN_SPAWN_EGG, SHORE_CRAB_SPAWN_EGG
    );

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        return Registry.register(Registries.ENTITY_TYPE, Identifier.of("mcmax2", name), builder.build());
    }

    private static Item registerEgg(String name, EntityType<? extends net.minecraft.entity.mob.MobEntity> type, int primary, int secondary) {
        return Registry.register(Registries.ITEM, Identifier.of("mcmax2", name),
            new SpawnEggItem(type, primary, secondary, new Item.Settings()));
    }

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(RED_DEER, RedDeerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MALLARD_DUCK, MallardDuckEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RIVER_OTTER, RiverOtterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PTARMIGAN, PtarmiganEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(FENNEC_FOX, FennecFoxEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RIVER_TROUT, RiverTroutEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(COUGAR, CougarEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GRIZZLY_BEAR, GrizzlyBearEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SNOW_LEOPARD, SnowLeopardEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MARSH_CROCODILE, MarshCrocodileEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLDEN_EAGLE, GoldenEagleEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BIGHORN_SHEEP, BighornSheepEntity.createAttributes());

        FabricDefaultAttributeRegistry.register(JAGUAR, JaguarEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CAPYBARA, CapybaraEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CARIBOU, CaribouEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(HARBOR_SEAL, HarborSealEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SEAGULL, SeagullEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(REEF_SHARK, ReefSharkEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RATTLESNAKE, RattlesnakeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PRONGHORN, PronghornEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RIVER_BEAVER, RiverBeaverEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GREAT_HORNED_OWL, GreatHornedOwlEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WILD_BOAR, WildBoarEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RIVER_STURGEON, RiverSturgeonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MANTA_RAY, MantaRayEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ABYSSAL_JELLYFISH, AbyssalJellyfishEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ABYSSAL_ANGLERFISH, AbyssalAnglerfishEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GIANT_NAUTILUS, GiantNautilusEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ABYSSAL_LEVIATHAN, AbyssalLeviathanEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ABYSSAL_KRAKEN, AbyssalKrakenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BLUEFIN_TUNA, BluefinTunaEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(EMPEROR_ANGELFISH, EmperorAngelfishEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(NORTHERN_PIKE, NorthernPikeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ORCA, OrcaEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(OCEAN_SUNFISH, OceanSunfishEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(REEF_OCTOPUS, ReefOctopusEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(FIELD_MOUSE, FieldMouseEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RACCOON, RaccoonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PLAINS_BISON, PlainsBisonEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MOOSE, MooseEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RED_SQUIRREL, RedSquirrelEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BLUE_HERON, BlueHeronEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ARCTIC_FOX, ArcticFoxEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WOLVERINE, WolverineEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ROADRUNNER, RoadrunnerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(COYOTE, CoyoteEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(JUNGLE_TAPIR, JungleTapirEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TOUCAN, ToucanEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(EMPEROR_PENGUIN, EmperorPenguinEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SHORE_CRAB, ShoreCrabEntity.createAttributes());

        SpawnRestriction.register(RED_DEER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RedDeerEntity::canSpawn);
        SpawnRestriction.register(MALLARD_DUCK, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MallardDuckEntity::canSpawn);
        SpawnRestriction.register(RIVER_OTTER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RiverOtterEntity::canSpawn);
        SpawnRestriction.register(PTARMIGAN, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, PtarmiganEntity::canSpawn);
        SpawnRestriction.register(FENNEC_FOX, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, FennecFoxEntity::canSpawn);
        SpawnRestriction.register(RIVER_TROUT, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RiverTroutEntity::canSpawnInFreshwater);
        SpawnRestriction.register(COUGAR, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, CougarEntity::canSpawn);
        SpawnRestriction.register(GRIZZLY_BEAR, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, GrizzlyBearEntity::canSpawn);
        SpawnRestriction.register(SNOW_LEOPARD, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, SnowLeopardEntity::canSpawn);
        SpawnRestriction.register(MARSH_CROCODILE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MarshCrocodileEntity::canSpawn);
        SpawnRestriction.register(GOLDEN_EAGLE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, GoldenEagleEntity::canSpawn);
        SpawnRestriction.register(BIGHORN_SHEEP, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, BighornSheepEntity::canSpawn);

        SpawnRestriction.register(JAGUAR, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, JaguarEntity::canSpawn);
        SpawnRestriction.register(CAPYBARA, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, CapybaraEntity::canSpawn);
        SpawnRestriction.register(CARIBOU, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, CaribouEntity::canSpawn);
        SpawnRestriction.register(HARBOR_SEAL, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HarborSealEntity::canSpawn);
        SpawnRestriction.register(SEAGULL, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, SeagullEntity::canSpawn);
        SpawnRestriction.register(REEF_SHARK, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ReefSharkEntity::canSpawnInOcean);
        SpawnRestriction.register(RATTLESNAKE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RattlesnakeEntity::canSpawn);
        SpawnRestriction.register(PRONGHORN, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, PronghornEntity::canSpawn);
        SpawnRestriction.register(RIVER_BEAVER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RiverBeaverEntity::canSpawn);
        SpawnRestriction.register(GREAT_HORNED_OWL, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, GreatHornedOwlEntity::canSpawn);
        SpawnRestriction.register(WILD_BOAR, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, WildBoarEntity::canSpawn);
        SpawnRestriction.register(RIVER_STURGEON, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RiverSturgeonEntity::canSpawnInFreshwater);
        SpawnRestriction.register(MANTA_RAY, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MantaRayEntity::canSpawnInOcean);
        SpawnRestriction.register(ABYSSAL_JELLYFISH, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, AbyssalJellyfishEntity::canSpawnInDeepOcean);
        SpawnRestriction.register(ABYSSAL_ANGLERFISH, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, AbyssalAnglerfishEntity::canSpawnInAbyss);
        SpawnRestriction.register(GIANT_NAUTILUS, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, GiantNautilusEntity::canSpawnInOcean);
        SpawnRestriction.register(ABYSSAL_LEVIATHAN, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, AbyssalLeviathanEntity::canSpawnInAbyss);
        SpawnRestriction.register(ABYSSAL_KRAKEN, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, AbyssalKrakenEntity::canSpawnInAbyss);
        SpawnRestriction.register(BLUEFIN_TUNA, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, BluefinTunaEntity::canSpawnInOcean);
        SpawnRestriction.register(EMPEROR_ANGELFISH, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, EmperorAngelfishEntity::canSpawnInOcean);
        SpawnRestriction.register(NORTHERN_PIKE, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, NorthernPikeEntity::canSpawnInFreshwater);
        SpawnRestriction.register(ORCA, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, OrcaEntity::canSpawnInOcean);
        SpawnRestriction.register(OCEAN_SUNFISH, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, OceanSunfishEntity::canSpawnInOcean);
        SpawnRestriction.register(REEF_OCTOPUS, SpawnLocationTypes.IN_WATER, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ReefOctopusEntity::canSpawnInOcean);
        SpawnRestriction.register(FIELD_MOUSE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, FieldMouseEntity::canSpawn);
        SpawnRestriction.register(RACCOON, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RaccoonEntity::canSpawn);
        SpawnRestriction.register(PLAINS_BISON, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, PlainsBisonEntity::canSpawn);
        SpawnRestriction.register(MOOSE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MooseEntity::canSpawn);
        SpawnRestriction.register(RED_SQUIRREL, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RedSquirrelEntity::canSpawn);
        SpawnRestriction.register(BLUE_HERON, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, BlueHeronEntity::canSpawn);
        SpawnRestriction.register(ARCTIC_FOX, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ArcticFoxEntity::canSpawn);
        SpawnRestriction.register(WOLVERINE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, WolverineEntity::canSpawn);
        SpawnRestriction.register(ROADRUNNER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, RoadrunnerEntity::canSpawn);
        SpawnRestriction.register(COYOTE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, CoyoteEntity::canSpawn);
        SpawnRestriction.register(JUNGLE_TAPIR, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, JungleTapirEntity::canSpawn);
        SpawnRestriction.register(TOUCAN, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ToucanEntity::canSpawn);
        SpawnRestriction.register(EMPEROR_PENGUIN, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, EmperorPenguinEntity::canSpawn);
        SpawnRestriction.register(SHORE_CRAB, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ShoreCrabEntity::canSpawn);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(group -> SPAWN_EGGS.forEach(group::add));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(group -> {
            group.add(RIVER_TROUT_BUCKET);
            group.add(BLUEFIN_TUNA_BUCKET);
            group.add(EMPEROR_ANGELFISH_BUCKET);
        });
        LivingWorldEcology.register();
        dev.mcmax.wilds.AbyssalAtmosphere.register();
    }

    private WildFauna() {}
}
