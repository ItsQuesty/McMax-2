package dev.mcmax.wilds;

import com.google.gson.*;
import dev.mcmax.wilds.wildlife.WildlifePosture;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EcologyAndAssetsTest {
    private static JsonObject readJson(String resourcePath) throws IOException {
        try (var stream = EcologyAndAssetsTest.class.getResourceAsStream(resourcePath)) {
            assertNotNull(stream, "Missing resource: " + resourcePath);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static void assertResourceExists(String resourcePath) {
        assertNotNull(EcologyAndAssetsTest.class.getResource(resourcePath), "Missing asset: " + resourcePath);
    }

    private static void assertCrispCutout(InputStream stream, String label, boolean require32) throws IOException {
        assertNotNull(stream, "Missing texture: " + label);
        BufferedImage img = ImageIO.read(stream);
        assertNotNull(img, "Unreadable PNG: " + label);
        if (require32) {
            assertEquals(32, img.getWidth(), "Expected 32px Watershed-32 width for " + label);
            assertEquals(32, img.getHeight(), "Expected 32px Watershed-32 height for " + label);
        } else {
            assertTrue((img.getWidth() == 16 || img.getWidth() == 32) && img.getWidth() == img.getHeight(),
                "Expected 16x16 or 32x32 square texture for " + label);
        }
        int opaque = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
                assertTrue(alpha == 0 || alpha == 255,
                    "Semi-transparent pixel (" + x + "," + y + ") alpha=" + alpha + " in " + label);
                if (alpha == 255) opaque++;
            }
        }
        assertTrue(opaque >= 25, "Texture unexpectedly sparse (" + opaque + " px): " + label);
    }

    private static void assertWatershed32CrispCutout(String texturePath, boolean require32) throws IOException {
        try (var stream = EcologyAndAssetsTest.class.getResourceAsStream(texturePath)) {
            assertCrispCutout(stream, texturePath, require32);
        }
    }

    @Test void allPlantsHomesFoodsAnd23WildlifeHaveCompleteAssetsRecipesAndUnifiedArt() throws IOException {
        var lang = readJson("/assets/mcmax2/lang/en_us.json");

        List<String> ornamental = List.of(
            "little_bluestem", "cottongrass", "heather", "wild_oats",
            "woodland_bluebell", "marsh_marigold", "fireweed", "tufted_saxifrage",
            "prairie_sage", "desert_marigold", "sea_thrift", "cattail", "alpine_edelweiss", "arctic_poppy",
            "silver_lupine", "meadowsweet", "bog_myrtle", "sword_fern", "desert_agave", "rock_lichen",
            "red_heliconia", "cloud_orchid", "arctic_willow", "sea_oats", "blooming_yucca", "foxglove",
            "wild_lavender", "alpine_gentian", "golden_goldenrod", "desert_ocotillo", "lady_slipper_orchid", "glacier_lily"
        );
        for (String plant : ornamental) {
            assertTrue(lang.has("block.mcmax2." + plant), "Missing lang for " + plant);
            assertWatershed32CrispCutout("/assets/mcmax2/textures/block/" + plant + ".png", true);
            assertResourceExists("/assets/mcmax2/blockstates/" + plant + ".json");
            assertResourceExists("/assets/mcmax2/models/block/" + plant + ".json");
            assertResourceExists("/assets/mcmax2/models/item/" + plant + ".json");
            assertResourceExists("/data/mcmax2/loot_table/blocks/" + plant + ".json");
        }

        // Water Lotus, Duckweed, Marine/Abyssal Flora, Volcanic/Geological Blocks & 3 physical animal shelter blocks
        assertTrue(lang.has("block.mcmax2.water_lotus"));
        assertWatershed32CrispCutout("/assets/mcmax2/textures/block/water_lotus_pad.png", true);
        assertWatershed32CrispCutout("/assets/mcmax2/textures/block/water_lotus_flower.png", true);
        assertResourceExists("/assets/mcmax2/models/block/water_lotus.json");
        assertTrue(lang.has("block.mcmax2.water_hyacinth"));
        assertWatershed32CrispCutout("/assets/mcmax2/textures/block/water_hyacinth_pad.png", true);
        assertWatershed32CrispCutout("/assets/mcmax2/textures/block/water_hyacinth_flower.png", true);
        for (String extraBlock : List.of(
            "bird_nest", "beaver_lodge", "animal_burrow",
            "duckweed", "river_pondweed", "river_moss_mat", "sea_anemone", "red_kelp",
            "starfish_cluster", "brain_sponge", "glowing_sea_pen",
            "luminous_sea_fan", "abyssal_tube_worm", "abyssal_kelp",
            "hydrothermal_vent", "volcanic_fumarole", "salt_crust", "volcanic_ash"
        )) {
            assertTrue(lang.has("block.mcmax2." + extraBlock), "Missing lang for " + extraBlock);
            assertWatershed32CrispCutout("/assets/mcmax2/textures/block/" + extraBlock + ".png", true);
            assertResourceExists("/assets/mcmax2/blockstates/" + extraBlock + ".json");
            assertResourceExists("/assets/mcmax2/models/item/" + extraBlock + ".json");
            assertResourceExists("/data/mcmax2/loot_table/blocks/" + extraBlock + ".json");
        }

        List<String> forages = List.of(
            "golden_chanterelle", "morel_mushroom", "porcini_mushroom", "wild_ginger",
            "wild_leek", "wild_taro", "wild_garlic", "wild_onion", "wild_mint", "fiddlehead_fern", "sea_lettuce"
        );
        for (String forage : forages) {
            assertTrue(lang.has("block.mcmax2." + forage), "Missing lang for " + forage);
            assertWatershed32CrispCutout("/assets/mcmax2/textures/block/" + forage + ".png", true);
            assertResourceExists("/assets/mcmax2/blockstates/" + forage + ".json");
            assertResourceExists("/assets/mcmax2/models/block/" + forage + ".json");
            assertResourceExists("/data/mcmax2/loot_table/blocks/" + forage + ".json");
        }

        List<String> bushes = List.of(
            "cloudberry_bush", "bilberry_bush", "prickly_pear", "wild_fig_bush",
            "wild_blackberry_bush", "crowberry_bush", "elderberry_bush", "cranberry_bush"
        );
        for (String bush : bushes) {
            assertTrue(lang.has("block.mcmax2." + bush), "Missing lang for " + bush);
            assertResourceExists("/assets/mcmax2/blockstates/" + bush + ".json");
            assertResourceExists("/data/mcmax2/loot_table/blocks/" + bush + ".json");
            for (int stage = 0; stage < 4; stage++) {
                assertWatershed32CrispCutout("/assets/mcmax2/textures/block/" + bush + "_stage" + stage + ".png", true);
                assertResourceExists("/assets/mcmax2/models/block/" + bush + "_stage" + stage + ".json");
            }
        }

        List<String> foodItems = List.of(
            "cloudberry", "bilberry", "prickly_pear_fruit", "wild_fig", "blackberry", "crowberry", "elderberry", "cranberry",
            "chanterelle", "morel", "porcini", "wild_leek", "wild_garlic", "wild_onion", "wild_mint", "fiddlehead",
            "ginger_root", "taro_root", "sea_lettuce",
            "forage_fodder", "wild_egg", "fried_wild_egg",
            "raw_venison", "cooked_venison", "raw_caribou", "cooked_caribou",
            "raw_boar_meat", "cooked_boar_meat", "raw_pronghorn", "cooked_pronghorn",
            "raw_prime_cut", "cooked_prime_cut", "raw_fowl", "cooked_fowl",
            "raw_trout", "cooked_trout", "raw_sturgeon", "cooked_sturgeon",
            "raw_tuna", "cooked_tuna", "raw_pike", "cooked_pike", "raw_calamari", "cooked_calamari",
            "salted_fish", "salted_game", "saltwater_bottle", "sea_salt",
            "roasted_chanterelle", "roasted_morel", "roasted_porcini", "sauteed_fiddleheads", "roasted_taro", "dried_sea_lettuce",
            "herb_flatbread", "spiced_fig_pastry", "sailors_fish_pie", "cranberry_glaze_fowl",
            "elderberry_cordial", "mint_herbal_tea", "porcini_garlic_risotto", "woodland_harvest_platter",
            "honey_berry_tart", "wild_berry_medley", "forager_stew", "spiced_venison_stew",
            "truffle_boar_roast", "hunter_feast", "abyssal_chowder",
            "leviathan_scale", "kraken_eye", "leviathan_fang", "eye_of_the_abyss",
            "river_trout_bucket", "bluefin_tuna_bucket", "emperor_angelfish_bucket"
        );
        for (String food : foodItems) {
            assertTrue(lang.has("item.mcmax2." + food), "Missing lang for item " + food);
            assertWatershed32CrispCutout("/assets/mcmax2/textures/item/" + food + ".png", true);
            assertResourceExists("/assets/mcmax2/models/item/" + food + ".json");
        }

        List<String> allFauna = List.of(
            "red_deer", "mallard_duck", "river_otter", "ptarmigan", "fennec_fox", "river_trout",
            "cougar", "grizzly_bear", "snow_leopard", "marsh_crocodile", "golden_eagle", "bighorn_sheep",
            "jaguar", "capybara", "caribou", "harbor_seal", "seagull", "reef_shark",
            "rattlesnake", "pronghorn", "river_beaver", "great_horned_owl", "wild_boar",
            "river_sturgeon", "manta_ray", "abyssal_jellyfish", "abyssal_anglerfish",
            "giant_nautilus", "abyssal_leviathan", "abyssal_kraken",
            "bluefin_tuna", "emperor_angelfish", "northern_pike", "orca",
            "ocean_sunfish", "reef_octopus", "field_mouse", "raccoon",
            "plains_bison", "moose", "red_squirrel", "blue_heron",
            "arctic_fox", "wolverine", "roadrunner", "coyote",
            "jungle_tapir", "toucan", "emperor_penguin", "shore_crab"
        );
        for (String fauna : allFauna) {
            assertTrue(lang.has("entity.mcmax2." + fauna), "Missing lang for entity " + fauna);
            assertTrue(lang.has("item.mcmax2." + fauna + "_spawn_egg"), "Missing lang for egg " + fauna);
            assertResourceExists("/assets/mcmax2/textures/entity/" + fauna + ".png");
            assertResourceExists("/assets/mcmax2/models/item/" + fauna + "_spawn_egg.json");
            assertResourceExists("/data/mcmax2/loot_table/entities/" + fauna + ".json");
        }
        for (String glow : List.of("abyssal_jellyfish", "abyssal_anglerfish", "abyssal_leviathan", "abyssal_kraken")) {
            assertResourceExists("/assets/mcmax2/textures/entity/" + glow + "_glow.png");
        }

        for (String recipe : List.of(
            "cooked_venison", "cooked_caribou", "cooked_boar_meat", "cooked_pronghorn", "cooked_prime_cut",
            "cooked_fowl", "cooked_trout", "cooked_sturgeon", "cooked_calamari", "sea_salt",
            "fried_wild_egg", "roasted_chanterelle", "roasted_morel", "roasted_porcini", "sauteed_fiddleheads",
            "roasted_taro", "dried_sea_lettuce", "forage_fodder", "honey_berry_tart",
            "wild_berry_medley", "forager_stew", "spiced_venison_stew", "truffle_boar_roast", "hunter_feast",
            "herb_flatbread", "spiced_fig_pastry", "sailors_fish_pie", "cranberry_glaze_fowl",
            "elderberry_cordial", "mint_herbal_tea", "porcini_garlic_risotto", "woodland_harvest_platter",
            "salted_fish", "salted_game", "abyssal_chowder", "leviathan_fang", "eye_of_the_abyss"
        )) {
            var json = readJson("/data/mcmax2/recipe/" + recipe + ".json");
            assertTrue(json.has("result"), "Invalid recipe " + recipe);
        }

        // Verify Watershed 32 resource pack carries all unified plants, homes, and 32x32 food icons
        Path watershedPack = Path.of("pack/overrides/resourcepacks/McMax-Watershed-32.zip");
        if (Files.exists(watershedPack)) {
            try (ZipFile zip = new ZipFile(watershedPack.toFile())) {
                for (String plant : ornamental) {
                    var entry = zip.getEntry("assets/mcmax2/textures/block/" + plant + ".png");
                    assertNotNull(entry, "Watershed 32 pack missing " + plant);
                    try (var in = zip.getInputStream(entry)) { assertCrispCutout(in, "Watershed-32:" + plant, true); }
                }
                for (String food : foodItems) {
                    var entry = zip.getEntry("assets/mcmax2/textures/item/" + food + ".png");
                    assertNotNull(entry, "Watershed 32 pack missing 32x32 food icon " + food);
                    try (var in = zip.getInputStream(entry)) { assertCrispCutout(in, "Watershed-32:item/" + food, true); }
                }
            }
        }
    }

    @Test void biomesAssignAll23WildlifeAnd32NewFloraAcrossRegions() throws IOException {
        Map<String, Integer> faunaBiomes = new HashMap<>();
        Set<String> seenFlora = new HashSet<>();
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream("/mcmax-biomes.tsv"));
             var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String id = line.split("\\|")[0];
                var biome = readJson("/data/mcmax2/worldgen/biome/" + id + ".json");
                var spawners = biome.getAsJsonObject("spawners");
                for (String pool : List.of("creature", "water_ambient", "water_creature")) {
                    for (var entry : spawners.getAsJsonArray(pool)) {
                        String type = entry.getAsJsonObject().get("type").getAsString();
                        if (type.startsWith("mcmax2:")) {
                            faunaBiomes.merge(type, 1, Integer::sum);
                            if (type.equals("mcmax2:river_trout") || type.equals("mcmax2:river_sturgeon")
                                || type.equals("mcmax2:abyssal_jellyfish") || type.equals("mcmax2:bluefin_tuna")
                                || type.equals("mcmax2:emperor_angelfish") || type.equals("mcmax2:northern_pike")) {
                                assertEquals("water_ambient", pool, type + " must spawn in water_ambient");
                            } else if (type.equals("mcmax2:reef_shark") || type.equals("mcmax2:manta_ray")
                                || type.equals("mcmax2:abyssal_anglerfish") || type.equals("mcmax2:giant_nautilus")
                                || type.equals("mcmax2:abyssal_leviathan") || type.equals("mcmax2:abyssal_kraken")
                                || type.equals("mcmax2:orca") || type.equals("mcmax2:ocean_sunfish")
                                || type.equals("mcmax2:reef_octopus")) {
                                assertEquals("water_creature", pool, type + " must spawn in water_creature");
                            } else {
                                assertEquals("creature", pool, type + " must spawn in creature pool");
                            }
                        }
                    }
                }
                var patch = readJson("/data/mcmax2/worldgen/configured_feature/habitat_" + id + ".json");
                for (var block : patch.getAsJsonObject("config").getAsJsonArray("palette")) {
                    seenFlora.add(block.getAsJsonObject().get("Name").getAsString());
                }
            }
        }
        for (String expectedFauna : List.of(
            "mcmax2:red_deer", "mcmax2:mallard_duck", "mcmax2:river_otter",
            "mcmax2:ptarmigan", "mcmax2:fennec_fox", "mcmax2:river_trout",
            "mcmax2:cougar", "mcmax2:grizzly_bear", "mcmax2:snow_leopard",
            "mcmax2:marsh_crocodile", "mcmax2:golden_eagle", "mcmax2:bighorn_sheep",
            "mcmax2:jaguar", "mcmax2:capybara", "mcmax2:caribou", "mcmax2:harbor_seal",
            "mcmax2:seagull", "mcmax2:reef_shark", "mcmax2:rattlesnake", "mcmax2:pronghorn",
            "mcmax2:river_beaver", "mcmax2:great_horned_owl", "mcmax2:wild_boar",
            "mcmax2:river_sturgeon", "mcmax2:manta_ray", "mcmax2:abyssal_jellyfish", "mcmax2:giant_nautilus",
            "mcmax2:bluefin_tuna", "mcmax2:northern_pike", "mcmax2:orca", "mcmax2:ocean_sunfish",
            "mcmax2:reef_octopus", "mcmax2:field_mouse", "mcmax2:raccoon",
            "mcmax2:plains_bison", "mcmax2:moose", "mcmax2:red_squirrel", "mcmax2:blue_heron",
            "mcmax2:arctic_fox", "mcmax2:wolverine", "mcmax2:roadrunner", "mcmax2:coyote",
            "mcmax2:jungle_tapir", "mcmax2:toucan", "mcmax2:emperor_penguin", "mcmax2:shore_crab"
        )) {
            assertTrue(faunaBiomes.getOrDefault(expectedFauna, 0) >= 5,
                "Expected " + expectedFauna + " across >= 5 biomes, got " + faunaBiomes.getOrDefault(expectedFauna, 0));
        }
        assertTrue(faunaBiomes.getOrDefault("mcmax2:emperor_angelfish", 0) >= 4);
        assertTrue(faunaBiomes.getOrDefault("mcmax2:abyssal_anglerfish", 0) >= 3);
        assertEquals(2, faunaBiomes.getOrDefault("mcmax2:abyssal_leviathan", 0), "Leviathan must reign in the 2 abyssal biomes");
        assertEquals(2, faunaBiomes.getOrDefault("mcmax2:abyssal_kraken", 0), "Kraken must reign in the 2 abyssal biomes");

        for (String tag : List.of("saltwater_biomes", "abyssal_biomes", "volcanic_biomes")) {
            var tagJson = readJson("/data/mcmax2/tags/worldgen/biome/" + tag + ".json");
            assertTrue(tagJson.getAsJsonArray("values").size() >= 2, "Expected non-empty biome tag: " + tag);
        }

        // Verify vanilla Minecraft pollination, berry-growth, tree-replacement & fox-foraging tags!
        var beeFlowers = readJson("/data/minecraft/tags/block/small_flowers.json").getAsJsonArray("values");
        assertTrue(beeFlowers.size() >= 21, "Expected >= 21 bee-pollinatable wildflowers in minecraft:small_flowers");
        var beeGrowables = readJson("/data/minecraft/tags/block/bee_growables.json").getAsJsonArray("values");
        assertEquals(8, beeGrowables.size(), "Expected all 8 WildBerryBush shrubs in minecraft:bee_growables");
        var treeReplaceable = readJson("/data/minecraft/tags/block/replaceable_by_trees.json").getAsJsonArray("values");
        assertTrue(treeReplaceable.size() >= 40, "Expected groundcover plants in minecraft:replaceable_by_trees");
        var foxFood = readJson("/data/minecraft/tags/item/fox_food.json").getAsJsonArray("values");
        assertEquals(8, foxFood.size(), "Expected all 8 wild berries/fruits in minecraft:fox_food");

        for (String expectedFlora : List.of(
            "mcmax2:prairie_sage", "mcmax2:desert_marigold", "mcmax2:sea_thrift", "mcmax2:cattail",
            "mcmax2:alpine_edelweiss", "mcmax2:arctic_poppy", "mcmax2:golden_chanterelle",
            "mcmax2:wild_ginger", "mcmax2:wild_leek", "mcmax2:sea_lettuce",
            "mcmax2:cloudberry_bush", "mcmax2:bilberry_bush", "mcmax2:prickly_pear", "mcmax2:wild_fig_bush",
            "mcmax2:silver_lupine", "mcmax2:meadowsweet", "mcmax2:bog_myrtle", "mcmax2:sword_fern",
            "mcmax2:desert_agave", "mcmax2:rock_lichen", "mcmax2:morel_mushroom", "mcmax2:wild_blackberry_bush",
            "mcmax2:red_heliconia", "mcmax2:cloud_orchid", "mcmax2:wild_taro", "mcmax2:crowberry_bush",
            "mcmax2:arctic_willow", "mcmax2:sea_oats", "mcmax2:blooming_yucca", "mcmax2:foxglove",
            "mcmax2:water_lotus", "mcmax2:wild_garlic",
            "mcmax2:wild_lavender", "mcmax2:alpine_gentian", "mcmax2:golden_goldenrod",
            "mcmax2:desert_ocotillo", "mcmax2:lady_slipper_orchid", "mcmax2:glacier_lily",
            "mcmax2:porcini_mushroom", "mcmax2:wild_onion", "mcmax2:wild_mint", "mcmax2:fiddlehead_fern",
            "mcmax2:elderberry_bush", "mcmax2:cranberry_bush",
            "mcmax2:river_pondweed", "mcmax2:river_moss_mat", "mcmax2:duckweed", "mcmax2:water_hyacinth",
            "mcmax2:sea_anemone", "mcmax2:red_kelp", "mcmax2:starfish_cluster", "mcmax2:brain_sponge",
            "mcmax2:glowing_sea_pen", "mcmax2:luminous_sea_fan", "mcmax2:abyssal_tube_worm", "mcmax2:abyssal_kelp"
        )) {
            assertTrue(seenFlora.contains(expectedFlora), "Expected flora in biome habitats: " + expectedFlora);
        }
    }

    @Test void volcanoAndAbyssalBathymetryFieldsSculptSmoothlyAcrossWorld() {
        long seed = 424242L;
        boolean foundCaldera = false, foundCrater = false, foundLavaFlank = false, foundAsh = false;
        boolean foundPelagic = false, foundSeamount = false, foundTrench = false, foundVents = false;
        for (int z = -2400; z <= 2400; z += 24) {
            for (int x = -2400; x <= 2400; x += 24) {
                var v = VolcanoField.sampleVolcano(seed, x, z);
                if (v.active()) {
                    assertTrue(VolcanoField.chunkHasVolcano(seed, x & -16, z & -16),
                        "chunkHasVolcano missed active volcano at " + x + "," + z);
                }
                if (v.zone() == VolcanoField.VolcanoZone.CALDERA) foundCaldera = true;
                if (v.inCrater()) foundCrater = true;
                if (v.zone() == VolcanoField.VolcanoZone.LAVA_FIELDS) foundLavaFlank = true;
                if (v.zone() == VolcanoField.VolcanoZone.ASH_SLOPES) foundAsh = true;

                var b = VolcanoField.sampleBathymetry(seed, x, z, 30);
                switch (b.zone()) {
                    case TWILIGHT_PELAGIC -> foundPelagic = true;
                    case SUNKEN_SEAMOUNT -> foundSeamount = true;
                    case ABYSSAL_TRENCH -> foundTrench = true;
                    case HYDROTHERMAL_VENTS -> foundVents = true;
                    default -> {}
                }
            }
        }
        assertTrue(foundCaldera && foundCrater && foundLavaFlank && foundAsh, "Expected full stratovolcano zonation with crater");
        assertTrue(foundPelagic && foundSeamount && foundTrench && foundVents, "Expected full deep-sea & abyssal zonation");
        // Verify smooth chunk-boundary continuity (no vertical shear cliffs across x=15 -> x=16)
        for (int z = -512; z <= 512; z += 16) {
            int a = VolcanoField.sampleBathymetry(seed, 15, z, 30).floorOffset();
            int b = VolcanoField.sampleBathymetry(seed, 16, z, 30).floorOffset();
            assertTrue(Math.abs(a - b) <= 3, "Bathymetry discontinuous across chunk border: " + a + " vs " + b);
        }
    }

    @Test void ecosystemPostureIdsRoundTripCleanly() {
        assertEquals(21, WildlifePosture.values().length, "Expected all 21 expressive postures");
        Set<Byte> ids = new HashSet<>();
        for (WildlifePosture posture : WildlifePosture.values()) {
            assertTrue(ids.add(posture.id()), "Duplicate posture id: " + posture);
            assertEquals(posture, WildlifePosture.byId(posture.id()));
        }
        assertEquals(WildlifePosture.IDLE, WildlifePosture.byId((byte) 99));
    }

    @Test void wildlifeNaturalVariationAndEcologyInvariantsHold() {
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < 512; i++) {
            var id = java.util.UUID.nameUUIDFromBytes(("herd-member-" + i).getBytes());
            float s = dev.mcmax.wilds.wildlife.LivingWorldEcology.naturalIndividualScale(
                id.getLeastSignificantBits(), id.getMostSignificantBits());
            assertTrue(s >= 0.91f && s <= 1.090001f, "Scale out of natural bounds: " + s);
            assertEquals(s, dev.mcmax.wilds.wildlife.LivingWorldEcology.naturalIndividualScale(
                id.getLeastSignificantBits(), id.getMostSignificantBits()), "Scale must be deterministic");
            if (s < min) min = s;
            if (s > max) max = s;
        }
        assertTrue(min < 0.93f && max > 1.07f, "Expected full natural herd variation spread, got " + min + ".." + max);
    }

    @Test void customSoundsJsonAndOggVorbisFilesAreValidWithSubtitles() throws IOException {
        var sounds = readJson("/assets/mcmax2/sounds.json");
        var lang = readJson("/assets/mcmax2/lang/en_us.json");
        assertTrue(sounds.size() >= 24, "Expected at least 24 custom sound events, got " + sounds.size());
        for (var entry : sounds.entrySet()) {
            String key = entry.getKey();
            var obj = entry.getValue().getAsJsonObject();
            String subtitle = obj.get("subtitle").getAsString();
            assertTrue(lang.has(subtitle), "Missing subtitle translation: " + subtitle);
            var list = obj.getAsJsonArray("sounds");
            assertTrue(list.size() >= 1, "Empty sound clip list for " + key);
            for (var clip : list) {
                String id = clip.getAsString();
                assertTrue(id.startsWith("mcmax2:"), "Unexpected sound namespace: " + id);
                String rel = id.substring("mcmax2:".length());
                try (var stream = EcologyAndAssetsTest.class.getResourceAsStream("/assets/mcmax2/sounds/" + rel + ".ogg")) {
                    assertNotNull(stream, "Missing OGG file for sound " + id);
                    byte[] header = stream.readNBytes(4);
                    assertEquals(4, header.length, "Truncated OGG file: " + id);
                    assertEquals("OggS", new String(header, StandardCharsets.US_ASCII), "Invalid OGG header: " + id);
                }
            }
        }
    }

    @Test void watershedLightShaderUsesCameraSkylightOnlyForDhFade() throws IOException {
        Path shaderZip = Path.of("pack/overrides/shaderpacks/McMax-Watershed-Light.zip");
        assertTrue(Files.exists(shaderZip), "Missing Watershed Light shader pack: " + shaderZip);
        try (ZipFile zip = new ZipFile(shaderZip.toFile())) {
            var entry = zip.getEntry("shaders/src/fog_vertex.glsl");
            assertNotNull(entry, "Missing shaders/src/fog_vertex.glsl in shader zip");
            String glsl = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(glsl.contains("min(visibleSky, eyeBrightSmoothFloat.y"),
                "Per-vertex visibleSky in watershedOutdoorFade causes dark underground caves to X-ray through DH terrain");
            assertTrue(glsl.contains("watershedOutdoorFade = smoothstep(0.20, 0.70, eyeBrightSmoothFloat.y / 240.0);"),
                "Expected camera-skylight-only DH fade in fog_vertex.glsl");
        }
    }

    @Test void biomesCarryTailoredAtmosphericsAndAmbientParticles() throws IOException {
        var volcano = readJson("/data/mcmax2/worldgen/biome/volcanic_caldera.json").getAsJsonObject("effects");
        assertTrue(volcano.has("particle"), "Volcanic caldera should emit ambient ash particles");
        assertEquals("minecraft:ash", volcano.getAsJsonObject("particle").getAsJsonObject("options").get("type").getAsString());

        var cloud = readJson("/data/mcmax2/worldgen/biome/cloud_forest.json").getAsJsonObject("effects");
        assertTrue(cloud.has("particle"), "Cloud forest should emit subtle spore/pollen mist");
        assertEquals(0xc2dad4, cloud.get("fog_color").getAsInt());

        var desert = readJson("/data/mcmax2/worldgen/biome/painted_canyonlands.json").getAsJsonObject("effects");
        assertEquals(0xe3caa8, desert.get("fog_color").getAsInt(), "Desert canyons should carry warm horizon haze");

        var aspen = readJson("/data/mcmax2/worldgen/biome/aspen_parkland.json").getAsJsonObject("effects");
        assertEquals(0xdfc446, aspen.get("foliage_color").getAsInt(), "Aspen parkland should have luminous golden foliage");
        assertEquals(0xd8ccb4, aspen.get("fog_color").getAsInt(), "Autumn groves should carry warm golden haze");

        // Verify all 6 newly added iconic biomes generate cleanly with custom atmospherics & habitat colonies.
        for (String added : List.of(
            "giant_redwood_groves", "geothermal_geyser_basin", "mediterranean_maquis",
            "baobab_thornveld", "oasis_palm_wadi", "tidal_estuary_flats"
        )) {
            var b = readJson("/data/mcmax2/worldgen/biome/" + added + ".json").getAsJsonObject("effects");
            assertTrue(b.has("fog_color") && b.has("sky_color"), "Missing atmospherics for " + added);
            var h = readJson("/data/mcmax2/worldgen/configured_feature/habitat_" + added + ".json");
            assertTrue(h.getAsJsonObject("config").getAsJsonArray("palette").size() >= 4, "Missing habitat palette for " + added);
        }
    }

    @Test void graphicsPassShadersTexturesAndVesselShadingHold() throws IOException {
        // 1. Watershed Light shaderpack: Aurora R=76 shell, Wave-6 flora, emissive abyssal blocks, nautical PBR, caustics
        Path shaderZip = Path.of("pack/overrides/shaderpacks/McMax-Watershed-Light.zip");
        try (ZipFile zip = new ZipFile(shaderZip.toFile())) {
            String skyVert = new String(zip.getInputStream(zip.getEntry("shaders/common/skybasic_vertex.glsl")).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(skyVert.contains("abs(shellRadius - 76.0) < 0.8"), "Aurora Borealis R=76 shell must pass through Watershed Light");

            String blockProps = new String(zip.getInputStream(zip.getEntry("shaders/block.properties")).readAllBytes(), StandardCharsets.UTF_8);
            for (String required : List.of(
                "mcmax2:wild_lavender", "mcmax2:fiddlehead_fern", "mcmax2:porcini_mushroom",
                "mcmax2:water_lotus", "mcmax2:duckweed", "mcmax2:hydrothermal_vent",
                "mcmax2:luminous_sea_fan", "mcmax2:ship_anchor", "mcmax2:salt_crust", "mcmax2:canvas_sail"
            )) {
                assertTrue(blockProps.contains(required), "Missing shader material assignment for " + required);
            }

            String waterGlsl = new String(zip.getInputStream(zip.getEntry("shaders/lib/water.glsl")).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(waterGlsl.contains("causticFade") && waterGlsl.contains("shoreFoam"),
                "Expected sunlit shallow-water caustics and shoreline lap foam in water.glsl");
        }

        // 2. Harmonized 32x32 dolomite textures + sedimentary bedding variants in mod JAR
        for (String tex : List.of("dolomite", "dolomite_top", "dolomite_bed_1", "dolomite_bed_2")) {
            assertWatershed32CrispCutout("/assets/mcmax2/textures/block/" + tex + ".png", true);
        }
        assertResourceExists("/assets/mcmax2/blockstates/dolomite.json");
        assertResourceExists("/assets/mcmax2/models/block/dolomite_bed_1.json");
        assertResourceExists("/assets/mcmax2/models/block/dolomite_bed_2.json");

        // 3. Vessel directional face shading matches vanilla Minecraft axis brightness & stays smoothly bounded
        assertEquals(1.00f, dev.mcmax.wilds.client.VesselRenderer.directionalFaceShade(net.minecraft.util.math.Direction.UP, 0f, 0f, 0f), 0.01f);
        assertEquals(0.52f, dev.mcmax.wilds.client.VesselRenderer.directionalFaceShade(net.minecraft.util.math.Direction.DOWN, 0f, 0f, 0f), 0.01f);
        assertEquals(0.82f, dev.mcmax.wilds.client.VesselRenderer.directionalFaceShade(net.minecraft.util.math.Direction.NORTH, 0f, 0f, 0f), 0.01f);
        assertEquals(0.62f, dev.mcmax.wilds.client.VesselRenderer.directionalFaceShade(net.minecraft.util.math.Direction.EAST, 0f, 0f, 0f), 0.01f);
        for (float yaw = 0f; yaw < 360f; yaw += 22.5f) {
            for (var dir : net.minecraft.util.math.Direction.values()) {
                float s = dev.mcmax.wilds.client.VesselRenderer.directionalFaceShade(dir, yaw, 4.5f, -7.0f);
                assertTrue(s >= 0.50f && s <= 1.00f, "Out-of-range face shade " + s + " for " + dir + " at yaw " + yaw);
            }
        }

        // 4. High-res volumetric weather_fx.png sprite atlas exists in mod JAR & McMax-Watershed-32.zip
        try (var stream = EcologyAndAssetsTest.class.getResourceAsStream("/assets/mcmax2/textures/environment/weather_fx.png")) {
            assertNotNull(stream, "Missing volumetric weather_fx.png atlas");
            BufferedImage fx = ImageIO.read(stream);
            assertNotNull(fx, "Unreadable weather_fx.png");
            assertEquals(512, fx.getWidth(), "Expected 512px width for 4x2 weather_fx atlas");
            assertEquals(256, fx.getHeight(), "Expected 256px height for 4x2 weather_fx atlas");
        }
        try (ZipFile packZip = new ZipFile(Path.of("pack/overrides/resourcepacks/McMax-Watershed-32.zip").toFile())) {
            assertNotNull(packZip.getEntry("assets/mcmax2/textures/environment/weather_fx.png"),
                "weather_fx.png must be synced into McMax-Watershed-32.zip");
        }

        // 5. Fabric / Alpha emblem icon exists and is valid 256x256 RGBA PNG
        try (var iconStream = EcologyAndAssetsTest.class.getResourceAsStream("/assets/mcmax2/icon.png")) {
            assertNotNull(iconStream, "Missing mod icon /assets/mcmax2/icon.png");
            BufferedImage icon = ImageIO.read(iconStream);
            assertNotNull(icon, "Unreadable /assets/mcmax2/icon.png");
            assertEquals(256, icon.getWidth());
            assertEquals(256, icon.getHeight());
        }
    }
}
