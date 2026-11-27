package dev.mcmax.wilds;

import dev.mcmax.water.RiverNetwork;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HabitatEdgesTest {
    private final RiverNetwork.Ground ground=new RiverNetwork.Ground(72,8);

    @Test void landmarkPoolsGenerateARootAndLandingsUseWaterBiomes() throws java.io.IOException {
        for(String id:java.util.List.of("fell_bothy","reed_landing","sunworn_aqueduct","woodcutters_kiln","headland_beacon")) {
            String path="/data/mcmax2/worldgen/structure/"+id+".json";
            try(var stream=java.util.Objects.requireNonNull(getClass().getResourceAsStream(path));
                var reader=new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)) {
                var structure=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals(1,structure.get("size").getAsInt(),id);
                if(id.equals("reed_landing")) {
                    var allowed=java.util.Set.of("mcmax2:glacial_tarn","mcmax2:reed_fringe_lake","mcmax2:alder_riverlands","mcmax2:gravel_braidplain");
                    assertTrue(structure.getAsJsonArray("biomes").size()>0);
                    for(var entry:structure.getAsJsonArray("biomes"))assertTrue(allowed.contains(entry.getAsString()));
                }
            }
        }
    }

    @Test void woodlandLakesidesAndWetlandsNeedTheRightWaterBody() {
        assertNull(BiomeAtlas.wetMargin(8,RiverNetwork.Kind.RIVER));
        assertEquals("silver_birch_lakeside",BiomeAtlas.wetMargin(8,RiverNetwork.Kind.LAKE));
        assertNull(BiomeAtlas.wetMargin(16,RiverNetwork.Kind.DRY));
        assertEquals("black_spruce_bog",BiomeAtlas.wetMargin(16,RiverNetwork.Kind.STREAM));
        assertNull(BiomeAtlas.wetMargin(26,RiverNetwork.Kind.LAKE));
    }

    @Test void compatibleNeighboursShareAnEdgeAndKeepTheirInteriors() {
        var edge=new HabitatEdges("wood","grass","wood","grass");
        assertNull(edge.transition("wood",ground,RiverNetwork.DRY,0,.3));
        assertEquals("wood_pasture",edge.transition("wood",ground,RiverNetwork.DRY,.4,.3));
        assertEquals("wood_pasture",edge.transition("grass",ground,RiverNetwork.DRY,.6,.3));
        assertNull(edge.transition("grass",ground,RiverNetwork.DRY,1,.3));
        var forest=new HabitatEdges("boreal","grass","boreal","grass");
        assertEquals("fireweed_glades",forest.transition("grass",ground,RiverNetwork.DRY,.6,.5));
        var slope=new HabitatEdges("coldwood","alpine","coldwood","alpine");
        assertEquals("alpine_treeline",slope.transition("alpine",ground,RiverNetwork.DRY,.6,.5));
    }

    @Test void riparianPlantsRequireADryBankNearWaterLevel() {
        var plain=new HabitatEdges("grass","grass","grass","grass");
        var bank=new RiverNetwork.Water(RiverNetwork.Kind.RIVER,1,72,72,1,0,6,8);
        assertEquals("sedge_carr",plain.transition("grass",ground,bank,.5,.5));
        assertNull(plain.transition("grass",new RiverNetwork.Ground(83,8),bank,.5,.5));
        var channel=new RiverNetwork.Water(RiverNetwork.Kind.RIVER,1,72,69,1,0,6,3);
        assertNull(plain.transition("grass",ground,channel,.5,.5));
    }

    @Test void thermalReconciliationPreventsHotBiomesAdjacentToCold() {
        int[] rawClimates = {3, 5, 6, 8, 15, 16, 17, 23, 26, 31, 32, 33, 35, 41, 48, 108, 115, 116};
        // Hot raw climates (desert 5/26, jungle 23, warm sea 41) in cold air must never stay hot.
        for (int hot : new int[]{5, 26, 23, 41}) {
            for (double temp = -15; temp <= 10; temp += 2.5) {
                int c = BiomeAtlas.reconcileThermalClimate(hot, 80, temp);
                assertTrue(c != 5 && c != 26 && c != 23 && c != 41,
                    "Hot raw climate " + hot + " stayed hot (" + c + ") at " + temp + " C");
            }
        }
        // Cold raw climates (glacier 32/33, tundra 3, snowy coldwood 16/31/116, polar sea 48) in hot air must never stay cold.
        for (int cold : new int[]{3, 16, 31, 32, 33, 48, 116}) {
            for (double temp = 15; temp <= 35; temp += 2.5) {
                int c = BiomeAtlas.reconcileThermalClimate(cold, 80, temp);
                assertTrue(c != 3 && c != 16 && c != 31 && c != 32 && c != 33 && c != 48 && c != 116,
                    "Cold raw climate " + cold + " stayed cold (" + c + ") at " + temp + " C");
            }
        }
        // Across every continuous temperature band, no raw climate pair can ever jump directly between hot (+2) and cold (-1/-2).
        for (double temp = -20; temp <= 35; temp += 1.0) {
            boolean anyHot = false, anyCold = false;
            for (int raw : rawClimates) {
                int c = BiomeAtlas.reconcileThermalClimate(raw, 80, temp);
                String group = switch (c) {
                    case 3 -> "tundra";
                    case 5, 26 -> "arid";
                    case 16, 31, 116 -> "coldwood";
                    case 23 -> "jungle";
                    case 32, 33 -> "ice";
                    case 41 -> "warmsea";
                    case 48 -> "polarsea";
                    default -> "wood";
                };
                int band = BiomeAtlas.thermalBand(group);
                if (band >= 2) anyHot = true;
                if (band <= -1) anyCold = true;
            }
            assertFalse(anyHot && anyCold, "Hot and cold biomes overlapped at temperature " + temp + " C");
        }
    }

    @Test void scale3TerrainPreservesTrueOneToOneTerrainDiffusionProportions() throws java.io.IOException {
        // Continents world preset uses scale-3 dimension type (1136 vertical blocks) for unclipped mountain headroom.
        try (var stream = java.util.Objects.requireNonNull(getClass().getResourceAsStream("/data/mcmax2/worldgen/world_preset/continents.json"));
             var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
            var preset = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            String dimType = preset.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").get("type").getAsString();
            assertEquals("terrain-diffusion-mc:terrain_diffusion_scale_3", dimType);
        }

        // True 1:1 Terrain Diffusion across coasts, plains, hills, and valleys up to Y=165 (zero artificial vertical stretch).
        for (int baseY = 62; baseY <= 165; baseY++) {
            assertEquals(baseY, LocalRelief.sculptLandY(3, baseY), "Expected true 1:1 height at baseY=" + baseY);
        }

        // Strictly monotonic with only a subtle summit polish on towering alpine peaks.
        int prev = LocalRelief.sculptLandY(3, 62);
        for (int baseY = 63; baseY <= 700; baseY++) {
            int cur = LocalRelief.sculptLandY(3, baseY);
            assertTrue(cur >= prev, "Height curve must be monotonic at baseY=" + baseY);
            prev = cur;
        }
        assertEquals(24, LocalRelief.mountainLift(500), "Alpine summit polish caps gently at +24");
        assertTrue(LocalRelief.sculptLandY(2, 370) <= 385, "Scale 2 stays below legacy ceiling");
        assertEquals(574, LocalRelief.sculptLandY(3, 550), "Scale 3 utilizes expanded world height cleanly");
    }
}
