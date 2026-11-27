package dev.mcmax.wilds;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CavernsTest {
    @Test void cavernsEnforceStrictOverburdenAndZeroSurfaceCraters() {
        long seed = 731947L;
        int sampled = 0, chamberHits = 0;
        int fernCount = 0, calciteCount = 0, basaltCount = 0;
        boolean foundFernSpring = false, foundCalciteRimstone = false, foundBasaltBridge = false, foundBasaltLava = false;

        for (int z = -2048; z <= 2048; z += 16) {
            for (int x = -2048; x <= 2048; x += 16) {
                sampled++;
                for (int terrain : new int[]{64, 82, 120}) {
                    var s = Caverns.sample(seed, x, z, terrain);
                    if (s == null) continue;
                    assertEquals(0, s.courtDepth(), "Surface sinkhole craters must never be generated at " + x + "," + z);
                    assertTrue(s.roof() <= terrain - 12,
                        "Cave roof " + s.roof() + " breached 12-block rock overburden under terrain " + terrain);
                    assertTrue(s.roof() - s.floor() >= 4, "Cavern section too thin: " + s);
                    assertTrue(s.floor() >= -55, "Cavern floor cut into bedrock zone: " + s.floor());
                    if (terrain == 82) {
                        chamberHits++;
                        switch (s.habitat()) {
                            case FERN -> {
                                fernCount++;
                                if (s.liquidLevel() > s.floor()) foundFernSpring = true;
                            }
                            case CALCITE -> {
                                calciteCount++;
                                if (s.rimstone() && s.liquidLevel() > s.floor()) foundCalciteRimstone = true;
                            }
                            case BASALT -> {
                                basaltCount++;
                                if (s.bridge() != Integer.MIN_VALUE) foundBasaltBridge = true;
                                if (s.liquidLevel() > s.floor()) foundBasaltLava = true;
                            }
                            default -> fail("Unexpected underground habitat: " + s.habitat());
                        }
                    }
                }
            }
        }

        double occupancy = (double) chamberHits / sampled;
        assertTrue(occupancy > 0.005 && occupancy < 0.18,
            "Chamber density should feel natural (not an endless hollow grid), got " + String.format("%.3f", occupancy));
        assertTrue(fernCount > 10 && calciteCount > 10 && basaltCount > 10,
            "All three cavern habitats must occur: fern=" + fernCount + ", calcite=" + calciteCount + ", basalt=" + basaltCount);
        assertTrue(foundFernSpring, "Expected underground spring pools inside fern grottoes");
        assertTrue(foundCalciteRimstone, "Expected travertine rimstone pools inside calcite galleries");
        assertTrue(foundBasaltBridge && foundBasaltLava, "Expected natural rock bridges and deep lava rifts in basalt organ halls");
    }

    @Test void glacialCavesStaySafelyUnderGlacierSurface() {
        long seed = 731947L;
        int iceHits = 0;
        for (int z = -1024; z <= 1024; z += 8) {
            for (int x = -1024; x <= 1024; x += 8) {
                // Low terrain below glacier elevation must never carve ice caves.
                assertNull(Caverns.glacial(seed, x, z, 70), "Glacial cave must not form at low elevation");
                var s = Caverns.glacial(seed, x, z, 118);
                if (s == null) continue;
                iceHits++;
                assertEquals(Caverns.Habitat.ICE, s.habitat());
                assertTrue(s.roof() <= 118 - 6, "Glacier cave roof breached 6-block ice overburden: " + s.roof());
                assertTrue(s.roof() - s.floor() >= 4, "Glacier tunnel height too narrow: " + s);
            }
        }
        assertTrue(iceHits > 50, "Expected glacial blueways under high glacier terrain, got " + iceHits);
    }

    @Test void tunnelNoiseAndChamberGeometryAreSmoothAcrossChunkBorders() {
        long seed = 918273L;
        // 3D tunnel noise continuity across chunk boundary x=15 -> x=16
        for (int y = -48; y <= 36; y += 6) {
            for (int z = -256; z <= 256; z += 16) {
                double a = Caverns.noise3(seed + 6101, 15, y, z, 54.0, 25.0);
                double b = Caverns.noise3(seed + 6101, 16, y, z, 54.0, 25.0);
                assertTrue(Math.abs(a - b) < 0.12, "3D tunnel noise discontinuous across chunk border: " + a + " vs " + b);
            }
        }
        // Chamber roof/floor continuity across chunk borders when both sides are inside a chamber
        int borderChecks = 0;
        for (int z = -1536; z <= 1536; z += 8) {
            for (int x = -1536; x <= 1536; x += 16) {
                var left = Caverns.sample(seed, x - 1, z, 96);
                var right = Caverns.sample(seed, x, z, 96);
                if (left != null && right != null && left.habitat() == right.habitat()) {
                    borderChecks++;
                    assertTrue(Math.abs(left.roof() - right.roof()) <= 5,
                        "Chamber roof jump across chunk border at " + x + "," + z + ": " + left.roof() + " vs " + right.roof());
                }
            }
        }
        assertTrue(borderChecks > 20, "Expected chamber border checks, got " + borderChecks);
    }

    @Test void generatedBiomesDisableVanillaSurfaceDestroyingCarvers() throws IOException {
        List<String> biomeIds = new ArrayList<>();
        try (var stream = Objects.requireNonNull(getClass().getResourceAsStream("/mcmax-biomes.tsv"));
             var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                if (!line.isBlank() && !line.startsWith("#")) biomeIds.add(line.split("\\|")[0]);
            }
        }
        for (var h : Caverns.Habitat.values()) biomeIds.add(h.id);

        for (String id : biomeIds) {
            String path = "/data/mcmax2/worldgen/biome/" + id + ".json";
            try (var stream = getClass().getResourceAsStream(path)) {
                assertNotNull(stream, "Missing biome JSON: " + path);
                var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                var carvers = json.getAsJsonObject("carvers");
                assertNotNull(carvers, "Missing carvers object in " + id);
                assertEquals(0, carvers.getAsJsonArray("air").size(),
                    "Vanilla air carvers must be empty so canyons/caves do not punch surface holes in " + id);
            }
        }
    }
}
