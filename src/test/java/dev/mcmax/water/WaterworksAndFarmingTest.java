package dev.mcmax.water;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterworksAndFarmingTest {
    @Test void elevatedAqueductPreservesHeadAcrossDeepValleyAndDivertsWater() {
        // High river draining east into cell (0,0) around Y~120, deep gorge at cx=1..2 (Y=66),
        // and a lower river draining west from cx=7..4 into cell (3,0) around Y~92.
        RiverNetwork.Terrain valleyTerrain = (x, z) -> {
            int cx = Math.floorDiv(x, RiverNetwork.CELL);
            int y;
            if (cx <= 0) y = 122 - Math.floorDiv(x, 24) + Math.abs(z) / 16;
            else if (cx <= 2) y = 66; // Deep valley floor far below the aqueduct!
            else y = 88 + Math.floorDiv(x - 192, 24) + Math.abs(z) / 16;
            return new RiverNetwork.Ground(y, 8);
        };
        var net = new RiverNetwork(42, valleyTerrain);
        var source = net.node(Field.key(0, 0));
        var target = net.node(Field.key(3, 0));
        var srcWater = Hydraulics.supply(net, source.x(), source.z());
        var dstWater = Hydraulics.supply(net, target.x(), target.z());
        assertTrue(srcWater.wet() && dstWater.wet(), "Expected wet source and target reaches: " + srcWater + " / " + dstWater);
        assertTrue(srcWater.level() > dstWater.level() + 10, "Source must sit above target across the valley");

        // Build a stone aqueduct spanning the deep valley at Y = srcWater.level() - 1 with 1-block walls (rim = srcWater.level()).
        int aqFloor = srcWater.level() - 1;
        int aqRim = srcWater.level();
        Map<Long, Hydraulics.Conduit> aqueduct = new LinkedHashMap<>();
        int x0 = Math.min(source.x(), target.x()), x1 = Math.max(source.x(), target.x());
        for (int x = x0; x <= x1; x++) {
            aqueduct.put(Field.key(x, source.z()), new Hydraulics.Conduit(aqFloor, aqRim));
        }
        int z0 = Math.min(source.z(), target.z()), z1 = Math.max(source.z(), target.z());
        for (int z = z0; z <= z1; z++) {
            aqueduct.put(Field.key(target.x(), z), new Hydraulics.Conduit(aqFloor, aqRim));
        }

        var plan = Hydraulics.surveyCanals(net, Map.of(), aqueduct, Map.of(), Map.of());
        // Over the deep valley (x = 96, terrain Y = 66), the elevated aqueduct MUST keep full head = aqRim!
        assertEquals(aqRim, plan.levels().get(Field.key(96, source.z())),
            "Elevated aqueduct must retain full hydraulic head across deep valley");
        assertTrue(plan.diversions().stream().anyMatch(d -> d.to() == dstWater.reach()),
            "Aqueduct spanning valley must register a hydraulic diversion to " + dstWater.reach() + ", got " + plan.diversions());

        // Removing a mid-valley column (simulating a broken aqueduct arch) stops downstream head beyond the breach!
        aqueduct.remove(Field.key(96, source.z()));
        var breached = Hydraulics.surveyCanals(net, Map.of(), aqueduct, Map.of(), Map.of());
        assertFalse(breached.diversions().stream().anyMatch(d -> d.to() == dstWater.reach()),
            "Breached aqueduct must stop diverting flow");
    }

    @Test void damReservoirFeedsHighLevelAqueductAboveNaturalRiver() {
        RiverNetwork.Terrain slope = (x, z) -> new RiverNetwork.Ground(
            Math.max(59, 132 - Math.floorDiv(x, 24) + Math.abs(Math.floorMod(z + 110, 220) - 110) / 18), 8
        );
        var net = new RiverNetwork(147, slope);
        RiverNetwork.Node node = null;
        RiverNetwork.Water natural = RiverNetwork.DRY;
        for (int cx = 0; cx <= 3 && !natural.wet(); cx++) {
            for (int cz = -2; cz <= 2 && !natural.wet(); cz++) {
                var cand = net.node(Field.key(cx, cz));
                var w = net.sample(cand.x(), cand.z(), cand.y());
                if (w.wet() && w.kind() == RiverNetwork.Kind.RIVER) {
                    node = cand;
                    natural = w;
                }
            }
        }
        assertTrue(natural.wet(), "Expected wet natural river reach: " + natural);

        // High aqueduct intake built 2 blocks ABOVE natural river waterline.
        int highFloor = natural.level() + 2;
        int highRim = natural.level() + 4;
        Map<Long, Hydraulics.Conduit> highAqueduct = new LinkedHashMap<>();
        for (int dx = 0; dx <= 8; dx++) {
            highAqueduct.put(Field.key(node.x() + dx, node.z()), new Hydraulics.Conduit(highFloor, highRim));
        }

        // Without a dam, natural waterline cannot reach the elevated aqueduct intake.
        var dryPlan = Hydraulics.surveyCanals(net, Map.of(), highAqueduct, Map.of(), Map.of());
        assertTrue(dryPlan.levels().isEmpty(), "High aqueduct must stay dry without dam impoundment");

        // Build a dam raising the crest 4 blocks above natural level and advance time until full.
        var dam = new Hydraulics.Dam(natural.reach(), natural.level(), natural.level() + 4, 100, 0);
        var routed = Hydraulics.route(net, List.of(dam), List.of(), 99_000);
        assertEquals(natural.level() + 4, routed.pools().get(natural.reach()));

        // With the dam reservoir filled, the high aqueduct fills at the impounded reservoir head!
        var wetPlan = Hydraulics.surveyCanals(net, Map.of(), highAqueduct, Map.of(), routed.pools());
        assertEquals(natural.level() + 4, wetPlan.levels().get(Field.key(node.x(), node.z())));
        assertEquals(natural.level() + 4, wetPlan.levels().get(Field.key(node.x() + 8, node.z())));
    }

    @Test void conduitPackingRoundTripsAcrossFullWorldHeightRange() {
        for (int floor : new int[]{-64, 0, 62, 128, 315}) {
            for (int depth = 0; depth <= 4; depth++) {
                int rim = floor + depth;
                int packed = WaterworksState.packConduit(floor, rim);
                assertEquals(floor, WaterworksState.conduitFloor(packed));
                assertEquals(rim, WaterworksState.conduitRim(packed));
            }
        }
    }

    @Test void finiteWaterIrrigationScalesWithDepthDistanceAndSustainedSupply() {
        // Sustained river/canal/aqueduct water hydrates full 4-block radius to moisture 7 even at shallow depth.
        assertEquals(7, Irrigation.moistureFromCell(1, 4, true));
        assertEquals(7, Irrigation.moistureFromCell(8, 4, true));
        assertEquals(0, Irrigation.moistureFromCell(8, 5, true));

        // Deep isolated farm basin (>=4 units) hydrates full 4-block radius to 7.
        assertEquals(7, Irrigation.moistureFromCell(4, 4, false));
        assertEquals(7, Irrigation.moistureFromCell(8, 4, false));

        // Thin isolated puddles (1..3 units) hydrate only within 2 blocks proportional to depth.
        assertEquals(3, Irrigation.moistureFromCell(1, 1, false));
        assertEquals(4, Irrigation.moistureFromCell(2, 2, false));
        assertEquals(5, Irrigation.moistureFromCell(3, 2, false));
        assertEquals(0, Irrigation.moistureFromCell(2, 3, false));
        assertEquals(0, Irrigation.moistureFromCell(0, 1, true));

        // Marine saltwater NEVER hydrates farmland; brackish estuaries cap at moisture 3.
        assertEquals(0, Irrigation.moistureFromCell(8, 1, true, Salinity.WaterType.SALTWATER));
        assertEquals(0, Irrigation.moistureFromCell(8, 1, false, Salinity.WaterType.SALTWATER));
        assertEquals(3, Irrigation.moistureFromCell(8, 1, true, Salinity.WaterType.BRACKISH));
        assertEquals(7, Irrigation.moistureFromCell(8, 1, true, Salinity.WaterType.FRESHWATER));
        assertEquals("Abyssal Trench", Salinity.depthZone(-14));
        assertEquals("Twilight Mesopelagic", Salinity.depthZone(24));
    }

    @Test void multiBlockWideAqueductsCornersAndCaveRejectionWorkIntuitively() {
        Set<Long> solid = new HashSet<>();
        Set<Long> knownConduits = new HashSet<>();
        Set<Long> openSky = new HashSet<>();
        java.util.function.BiFunction<Integer, Integer, java.util.function.Function<Integer, Long>> p3 =
            (x, y) -> z -> (((long) (x + 1024) & 0xFFFFF) << 40) | (((long) (y + 512) & 0xFFFFF) << 20) | ((long) (z + 1024) & 0xFFFFF);

        Hydraulics.ConduitProbe probe = new Hydraulics.ConduitProbe() {
            @Override public boolean openForWater(int x, int y, int z) { return !solid.contains(p3.apply(x, y).apply(z)); }
            @Override public boolean blocksWater(int x, int y, int z) { return solid.contains(p3.apply(x, y).apply(z)); }
            @Override public boolean isChannelOrWater(int x, int y, int z) { return knownConduits.contains(p3.apply(x, y).apply(z)); }
            @Override public boolean isOpenSkyOrCulvert(int x, int y, int z) { return openSky.contains(p3.apply(x, y).apply(z)); }
            @Override public boolean hasNearbyConduit(int x, int y, int z) {
                for (int d = 0; d < 4; d++) {
                    if (knownConduits.contains(p3.apply(x + Hydraulics.EAST[d], y).apply(z + Hydraulics.SOUTH[d]))) return true;
                }
                return false;
            }
        };

        // 1. Build a 3-block-wide elevated Roman stone aqueduct (lanes x = 10, 11, 12; walls at x = 9 and x = 13 up to Y=102)
        // turning 90 degrees East at z = 20..22 (lanes z = 20, 21, 22; walls at z = 19 and z = 23).
        int floorBedY = 99, channelY = 100;
        for (int z = 10; z <= 22; z++) {
            for (int x = 9; x <= 13; x++) {
                solid.add(p3.apply(x, floorBedY).apply(z));
            }
            // West wall (x=9) all the way to z=23; East wall (x=13) stops at z=19 so z=20..22 turns East!
            for (int wy = channelY; wy <= channelY + 2; wy++) {
                solid.add(p3.apply(9, wy).apply(z));
                if (z <= 19) solid.add(p3.apply(13, wy).apply(z));
            }
        }
        // South outer wall closing the bend at z = 23 for x = 9..22, and North wall at z = 19 for x = 13..22.
        for (int x = 9; x <= 22; x++) {
            for (int z = 19; z <= 23; z++) {
                if (x >= 13 || z == 23) solid.add(p3.apply(x, floorBedY).apply(z));
            }
            for (int wy = channelY; wy <= channelY + 2; wy++) {
                solid.add(p3.apply(x, wy).apply(23));
                if (x >= 13) solid.add(p3.apply(x, wy).apply(19));
            }
        }

        // Straight 3-wide North arm (z = 12, x = 10..12) detects all 3 lanes with rim = 102!
        for (int x = 10; x <= 12; x++) {
            var c = Hydraulics.detectConduit(x, 15, channelY, 70, 60, 130, probe);
            assertNotNull(c, "Expected 3-wide aqueduct lane x=" + x + " to register");
            assertEquals(channelY, c.floor());
            assertEquals(channelY + 2, c.rim());
            knownConduits.add(p3.apply(x, channelY).apply(19));
        }
        // Straight 3-wide East arm (x = 14..18, z = 20..22) detects all 3 lanes!
        for (int z = 20; z <= 22; z++) {
            var c = Hydraulics.detectConduit(15, z, channelY, 70, 60, 130, probe);
            assertNotNull(c, "Expected 3-wide east aqueduct lane z=" + z + " to register");
            knownConduits.add(p3.apply(13, channelY).apply(z));
        }
        // Every cell of the 3x3 90-degree bend (x = 10..12, z = 20..22) connects cleanly!
        for (int x = 10; x <= 12; x++) {
            for (int z = 20; z <= 22; z++) {
                var corner = Hydraulics.detectConduit(x, z, channelY, 70, 60, 130, probe);
                assertNotNull(corner, "Expected 3x3 bend cell (" + x + "," + z + ") to register as conduit");
                assertEquals(channelY, corner.floor());
                assertEquals(channelY + 2, corner.rim());
            }
        }

        // 2. Wide 10x10 house floor (x = 100..111, z = 100..111) MUST NOT register as a conduit anywhere (even at corners!).
        for (int x = 100; x <= 111; x++) {
            for (int z = 100; z <= 111; z++) {
                solid.add(p3.apply(x, 79).apply(z));
                if (x == 100 || x == 111 || z == 100 || z == 111) {
                    solid.add(p3.apply(x, 80).apply(z));
                    solid.add(p3.apply(x, 81).apply(z));
                }
            }
        }
        assertNull(Hydraulics.detectConduit(105, 105, 80, 79, 60, 120, probe), "Wide house interior must not be a conduit");
        assertNull(Hydraulics.detectConduit(101, 101, 80, 79, 60, 120, probe), "Wide house corner must not be a conduit");

        // 3. Natural underground 2-wide cave tunnel (y = 40 <= ground 85, not open sky) MUST NOT register as a conduit,
        // while an open-sky sunken 2-wide stone canal (y = 84 <= ground 85, openSky = true) DOES register!
        for (int z = 200; z <= 206; z++) {
            for (int x = 49; x <= 52; x++) {
                solid.add(p3.apply(x, 39).apply(z));
                solid.add(p3.apply(x, 83).apply(z));
                if (x == 49 || x == 52) {
                    solid.add(p3.apply(x, 40).apply(z));
                    solid.add(p3.apply(x, 84).apply(z));
                } else {
                    openSky.add(p3.apply(x, 84).apply(z));
                }
            }
        }
        assertNull(Hydraulics.detectConduit(50, 203, 40, 85, 20, 120, probe),
            "Natural underground 2-wide cave passage must be ignored");
        assertNotNull(Hydraulics.detectConduit(50, 203, 84, 85, 20, 120, probe),
            "Open-sky sunken 2-wide stone canal must be detected");
    }

    @Test void horizontalFirstBucketBasinDistributionPreventsPrematureOverflow() {
        // 1. Pouring a 2nd bucket (+8) into a 2x1 stone trough holding [4, 4] fills both cells to [8, 8] with 0 vertical overflow!
        int[][] trough2x1 = new int[7][7];
        for (int[] row : trough2x1) Arrays.fill(row, -1);
        trough2x1[3][3] = 4;
        trough2x1[4][3] = 4;
        int overflow1 = FiniteWater.distributeHorizontalBasin(trough2x1, 8);
        assertEquals(0, overflow1, "2nd bucket in 2x1 trough must not spill over walls");
        assertEquals(8, trough2x1[3][3]);
        assertEquals(8, trough2x1[4][3]);

        // 2. Pouring a 4th bucket (+8) into any corner of a 2x2 stone basin holding [6, 6, 6, 6] yields four 8/8 still blocks!
        int[][] basin2x2 = new int[7][7];
        for (int[] row : basin2x2) Arrays.fill(row, -1);
        basin2x2[3][3] = 6;
        basin2x2[4][3] = 6;
        basin2x2[3][4] = 6;
        basin2x2[4][4] = 6;
        int overflow2 = FiniteWater.distributeHorizontalBasin(basin2x2, 8);
        assertEquals(0, overflow2, "4th bucket in 2x2 basin must fill all four tiles to 8/8 without vertical overflow");
        assertEquals(8, basin2x2[3][3]);
        assertEquals(8, basin2x2[4][3]);
        assertEquals(8, basin2x2[3][4]);
        assertEquals(8, basin2x2[4][4]);

        // 3. Pouring an extra bucket into an already full [8, 8] basin cleanly returns all 8 units as upward rise.
        int overflow3 = FiniteWater.distributeHorizontalBasin(trough2x1, 8);
        assertEquals(8, overflow3, "Full basin must return excess units so water rises into the next vertical layer");
    }

    @Test void curvedUShapedDamSealsDetectsSpillwayNotchAndReportsUnderwaterGaps() {
        // Sloping mountain stream flowing south (+Z), 5 blocks wide (x = -2..2), bed Y=70, waterline Y=72.
        Set<Long> wallBlocks = new HashSet<>();
        java.util.function.BiFunction<Integer, Integer, java.util.function.Function<Integer, Long>> p3 =
            (x, y) -> z -> (((long) (x + 1024) & 0xFFFFF) << 40) | (((long) (y + 512) & 0xFFFFF) << 20) | ((long) (z + 1024) & 0xFFFFF);

        Hydraulics.DamProbe probe = new Hydraulics.DamProbe() {
            @Override public boolean isLoaded(int x, int z) { return true; }
            @Override public boolean isChannel(int x, int z) { return x >= -2 && x <= 2; }
            @Override public int channelBed(int x, int z) { return 70; }
            @Override public int channelLevel(int x, int z) { return 72; }
            @Override public boolean blocksWater(int x, int y, int z) { return wallBlocks.contains(p3.apply(x, y).apply(z)); }
        };

        // Build a curved U-shaped timber dam with wing walls curving upstream (z = -2..1) and a 1-block spillway notch at (0, z=1)!
        int[][] footprint = {
            {-2, -2}, {-2, -1}, {-2, 0},
            {-1, 1}, {0, 1}, {1, 1},
            {2, 0}, {2, -1}, {2, -2}
        };
        for (int[] col : footprint) {
            int maxY = (col[0] == 0 && col[1] == 1) ? 74 : 75; // Lower spillway notch at x=0 -> crest 75 vs 76
            for (int y = 71; y <= maxY; y++) {
                wallBlocks.add(p3.apply(col[0], y).apply(col[1]));
            }
        }

        // 1. Complete curved U-shaped dam seals cleanly and picks the spillway notch crest (74 + 1 = 75)!
        var sealed = Hydraulics.surveyDamSeal(0, 1, 0.0, 1.0, 12, probe);
        assertNotNull(sealed);
        assertTrue(sealed.sealed(), "Curved U-shaped dam across stream must seal");
        assertEquals(75, sealed.crest(), "Dam crest must match lowest spillway notch top + 1");
        assertEquals(0, sealed.spillwayX());
        assertEquals(1, sealed.spillwayZ());

        // 2. Removing a single underwater block at (0, 71, 1) breaches the dam and reports the exact underwater gap!
        wallBlocks.remove(p3.apply(0, 71).apply(1));
        var breached = Hydraulics.surveyDamSeal(0, 1, 0.0, 1.0, 12, probe);
        assertNotNull(breached);
        assertFalse(breached.sealed(), "1-block underwater hole must breach the dam");
        assertEquals(1, breached.gapCount(), "Should report exactly 1 remaining gap");
        assertEquals(71, breached.gapY(), "Should report the exact underwater gap Y");
    }

    @Test void sluiceGateAndFarmlandAssetsExist() throws Exception {
        for (String path : List.of(
            "/assets/mcmax2/blockstates/sluice_gate.json",
            "/assets/mcmax2/models/block/sluice_gate_closed.json",
            "/assets/mcmax2/models/block/sluice_gate_open.json",
            "/assets/mcmax2/models/item/sluice_gate.json",
            "/assets/mcmax2/textures/block/sluice_gate_closed.png",
            "/assets/mcmax2/textures/block/sluice_gate_frame.png",
            "/data/mcmax2/loot_table/blocks/sluice_gate.json",
            "/data/mcmax2/recipe/sluice_gate.json",
            "/data/minecraft/tags/block/maintains_farmland.json"
        )) {
            assertNotNull(getClass().getResource(path), "Missing asset: " + path);
        }
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream("/assets/mcmax2/lang/en_us.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var lang = JsonParser.parseReader(reader).getAsJsonObject();
            assertEquals("Hydraulic Sluice Gate", lang.get("block.mcmax2.sluice_gate").getAsString());
            assertTrue(lang.has("generator.mcmax2.water_demo"), "Missing water_demo world preset name");
        }
        assertNotNull(getClass().getResource("/data/mcmax2/worldgen/world_preset/water_demo.json"),
            "Missing water_demo world preset JSON");
        // Verify neither closed nor open sluice gate models have overlapping (z-fighting) cuboids.
        for (String modelPath : List.of("/assets/mcmax2/models/block/sluice_gate_closed.json", "/assets/mcmax2/models/block/sluice_gate_open.json")) {
            try (var stream = Objects.requireNonNull(getClass().getResourceAsStream(modelPath));
                 var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                var elements = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("elements");
                assertTrue(elements.size() >= 4, "Expected detailed multi-part gate model in " + modelPath);
                for (int i = 0; i < elements.size(); i++) {
                    var a = elements.get(i).getAsJsonObject();
                    var af = a.getAsJsonArray("from");
                    var at = a.getAsJsonArray("to");
                    for (int j = i + 1; j < elements.size(); j++) {
                        var b = elements.get(j).getAsJsonObject();
                        var bf = b.getAsJsonArray("from");
                        var bt = b.getAsJsonArray("to");
                        boolean overlapX = af.get(0).getAsDouble() < bt.get(0).getAsDouble() && bf.get(0).getAsDouble() < at.get(0).getAsDouble();
                        boolean overlapY = af.get(1).getAsDouble() < bt.get(1).getAsDouble() && bf.get(1).getAsDouble() < at.get(1).getAsDouble();
                        boolean overlapZ = af.get(2).getAsDouble() < bt.get(2).getAsDouble() && bf.get(2).getAsDouble() < at.get(2).getAsDouble();
                        assertFalse(overlapX && overlapY && overlapZ,
                            "Overlapping z-fighting cuboids " + i + " and " + j + " in " + modelPath);
                    }
                }
            }
        }
    }

    @Test void unifiedFarmingHydrologyScalesWithAqueductsClimateAndCustomCrops() throws Exception {
        // 1. Elevated overhead live aqueduct (dy = +2) hydrates terraced farmland; isolated water at dy = +2 does not.
        assertEquals(7, Irrigation.moistureFromCell(8, 3, true, Salinity.WaterType.FRESHWATER, 2));
        assertEquals(0, Irrigation.moistureFromCell(8, 1, false, Salinity.WaterType.FRESHWATER, 2));
        assertEquals(0, Irrigation.moistureFromCell(8, 1, true, Salinity.WaterType.SALTWATER, 2));

        // 2. Unified crop growth multiplier across alluvial supply, rain, brackish estuaries, frost, and heatwaves.
        float alluvial = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.RIVER_OR_CANAL, 7, 18.0, true, 0, false, false, false);
        float aqueduct = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.AQUEDUCT, 7, 18.0, true, 0, false, false, false);
        float rain = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.RAIN_FED, 7, 16.0, true, 0, false, false, false);
        float basin = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, 18.0, true, 0, false, false, false);
        assertEquals(1.35f, alluvial, 0.01f);
        assertEquals(1.35f, aqueduct, 0.01f);
        assertEquals(1.20f, rain, 0.01f);
        assertEquals(1.00f, basin, 0.01f);

        // Brackish estuary penalizes standard crops but nourishes salt-tolerant coastal/marsh plants.
        float brackishStandard = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.BRACKISH_ESTUARY, 3, 18.0, true, 0, false, false, false);
        float brackishTolerant = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.BRACKISH_ESTUARY, 3, 18.0, true, 0, false, false, true);
        assertTrue(brackishStandard < 0.70f, "Standard crops should slow in brackish water: " + brackishStandard);
        assertTrue(brackishTolerant > 1.15f, "Estuary-adapted plants should thrive in brackish water: " + brackishTolerant);

        // Open-sky hard freeze slows tender crops, while greenhouse cover, warm lantern light, and boreal hardiness resist it.
        float exposedFrost = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, -8.0, true, 0, false, false, false);
        float greenhouseFrost = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, -8.0, false, 0, false, false, false);
        float litFrost = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, -8.0, true, 12, false, false, false);
        float hardyFrost = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, -8.0, true, 0, true, false, false);
        assertTrue(exposedFrost <= 0.45f, "Exposed tender crop should slow in hard freeze: " + exposedFrost);
        assertTrue(greenhouseFrost >= 0.90f, "Greenhouse roof should shield crop from frost: " + greenhouseFrost);
        assertTrue(litFrost >= 0.90f, "Warm torch/lantern light should shield crop from frost: " + litFrost);
        assertTrue(hardyFrost >= 0.95f, "Frost-hardy boreal crops should shrug off frost: " + hardyFrost);

        // Scorching heatwave stresses un-sustained crops, is shielded by live canals, and boosts desert xerophytes.
        float basinHeat = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.FINITE_BASIN, 7, 38.0, true, 0, false, false, false);
        float canalHeat = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.AQUEDUCT, 7, 38.0, true, 0, false, false, false);
        float cactusHeat = Irrigation.cropGrowthMultiplier(Irrigation.SourceKind.DRY, 0, 38.0, true, 0, false, true, false);
        assertTrue(basinHeat < 0.75f, "Heatwave should stress un-sustained basin crops: " + basinHeat);
        assertTrue(canalHeat > 1.35f, "Live aqueduct should shield & boost crops in heatwaves: " + canalHeat);
        assertTrue(cactusHeat > 1.15f, "Xerophytes should thrive in heatwaves: " + cactusHeat);

        // 3. Verify custom McMax farmable plants & berry bushes are registered in generated maintains_farmland.json
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream("/data/minecraft/tags/block/maintains_farmland.json"));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var tagJson = JsonParser.parseReader(reader).getAsJsonObject();
            assertFalse(tagJson.get("replace").getAsBoolean(), "maintains_farmland tag must not replace vanilla entries");
            var values = tagJson.getAsJsonArray("values");
            Set<String> entries = new HashSet<>();
            values.forEach(e -> entries.add(e.getAsString()));
            for (String expected : List.of(
                "mcmax2:wild_garlic", "mcmax2:wild_onion", "mcmax2:wild_mint", "mcmax2:wild_taro",
                "mcmax2:fiddlehead_fern", "mcmax2:porcini_mushroom", "mcmax2:cranberry_bush",
                "mcmax2:elderberry_bush", "mcmax2:cloudberry_bush", "mcmax2:prickly_pear"
            )) {
                assertTrue(entries.contains(expected), "Missing " + expected + " in maintains_farmland.json");
            }
        }
    }
}
