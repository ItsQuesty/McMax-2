package dev.mcmax.wilds;

import com.google.gson.JsonParser;
import dev.mcmax.wilds.nautical.OceanNavigator;
import dev.mcmax.wilds.nautical.SailingPhysics;
import dev.mcmax.wilds.nautical.ShipBlueprint;
import dev.mcmax.wilds.nautical.VesselClass;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NauticalTest {
    @Test void vesselClassesScaleCleanlyFromCutterToGalleon() {
        assertEquals(VesselClass.CUTTER, VesselClass.classify(28, 7, 10));
        assertEquals(VesselClass.SLOOP, VesselClass.classify(78, 12, 24));
        assertEquals(VesselClass.BRIGANTINE, VesselClass.classify(190, 17, 52));
        assertEquals(VesselClass.FRIGATE, VesselClass.classify(360, 23, 88));
        assertEquals(VesselClass.GALLEON, VesselClass.classify(720, 31, 140));

        // Larger ocean-going classes carry more crew, have deeper drafts, and withstand fiercer storms
        assertTrue(VesselClass.GALLEON.maxPassengers > VesselClass.CUTTER.maxPassengers);
        assertTrue(VesselClass.GALLEON.stormRatingMs > VesselClass.CUTTER.stormRatingMs);
        assertTrue(VesselClass.GALLEON.draft > VesselClass.SLOOP.draft);
        // Cutters turn fastest; sleek Frigates hit the highest open-ocean speed
        assertTrue(VesselClass.CUTTER.turnRateDeg > VesselClass.GALLEON.turnRateDeg);
        assertTrue(VesselClass.FRIGATE.maxSpeedBpt > VesselClass.CUTTER.maxSpeedBpt);
        assertTrue(VesselClass.GALLEON.idealSailArea() > VesselClass.BRIGANTINE.idealSailArea());
    }

    @Test void polarSailingPhysicsFavorsBeamReachOverInIronsAndHeelsWithCrosswind() {
        // Wind blowing due East (+X = 12 m/s, Z = 0) -> wind comes FROM the West (-X)
        double windX = 12.0, windZ = 0.0;
        double fullSails = VesselClass.BRIGANTINE.idealSailArea();

        // Sailing North (yaw = 180 -> bow = (0, -1)) -> wind 90° off bow = Beam Reach (fastest!)
        var beam = SailingPhysics.evaluate(VesselClass.BRIGANTINE, fullSails, 1.0, false, 180.0, windX, windZ, 10L, 0.0);
        // Sailing East (yaw = 270 -> bow = (+1, 0)) -> Running downwind (180° relative wind)
        var running = SailingPhysics.evaluate(VesselClass.BRIGANTINE, fullSails, 1.0, false, 270.0, windX, windZ, 10L, 0.0);
        // Sailing West (yaw = 90 -> bow = (-1, 0)) -> Dead headwind (In Irons!)
        var inIrons = SailingPhysics.evaluate(VesselClass.BRIGANTINE, fullSails, 1.0, false, 90.0, windX, windZ, 10L, 0.0);
        // Anchored -> dead stop
        var anchored = SailingPhysics.evaluate(VesselClass.BRIGANTINE, fullSails, 1.0, true, 180.0, windX, windZ, 10L, 0.0);

        assertEquals(SailingPhysics.PointOfSail.BEAM_REACH, beam.pointOfSail());
        assertEquals(SailingPhysics.PointOfSail.RUNNING, running.pointOfSail());
        assertEquals(SailingPhysics.PointOfSail.IN_IRONS, inIrons.pointOfSail());
        assertEquals(SailingPhysics.PointOfSail.ANCHORED, anchored.pointOfSail());

        assertTrue(beam.forwardSpeedBpt() > running.forwardSpeedBpt() * 1.05,
            "Beam reach should outperform dead running: beam=" + beam.forwardSpeedBpt() + " run=" + running.forwardSpeedBpt());
        assertTrue(beam.forwardSpeedBpt() > inIrons.forwardSpeedBpt() * 2.5,
            "Beam reach must far outperform In Irons: beam=" + beam.forwardSpeedBpt() + " irons=" + inIrons.forwardSpeedBpt());
        assertEquals(0.0, anchored.forwardSpeedBpt(), 1e-6);
        assertTrue(beam.knots() > 10.0, "Brigantine on a beam reach should make > 10 knots: " + beam.knots());

        // Crosswind heels the hull; dead downwind barely heels
        assertTrue(Math.abs(beam.targetHeelDeg()) > 3.0, "Crosswind beam reach should visibly heel: " + beam.targetHeelDeg());
        assertTrue(Math.abs(beam.targetHeelDeg()) > Math.abs(running.targetHeelDeg()) * 5.0);

        // Storm seas increase wave pitch amplitude across a swell cycle
        double maxCalmPitch = 0.0, maxGalePitch = 0.0;
        for (long t = 0; t < 120; t += 4) {
            maxCalmPitch = Math.max(maxCalmPitch, Math.abs(
                SailingPhysics.evaluate(VesselClass.SLOOP, 20.0, 1.0, false, 180.0, windX, windZ, t, 0.0).targetPitchDeg()));
            maxGalePitch = Math.max(maxGalePitch, Math.abs(
                SailingPhysics.evaluate(VesselClass.SLOOP, 20.0, 1.0, false, 180.0, windX * 1.5, windZ, t, 1.0).targetPitchDeg()));
        }
        assertTrue(maxGalePitch > maxCalmPitch * 3.0, "Storm swell must markedly increase wave pitch");
    }

    @Test void vanillaLifeboatIsSafeInRiversAndCoastsButHazardousInDeepOpenOceanStorms() {
        int sea = 63;
        // River / shallow bay (waterDepth < 8) is always completely safe for vanilla boats
        assertEquals(0.0, SailingPhysics.lifeboatOceanHazard(59, sea, 25.0, 1.0), 1e-6);
        assertEquals(0.0, SailingPhysics.lifeboatOceanHazard(56, sea, 25.0, 1.0), 1e-6);

        // Deep calm sea has moderate caution; deep open-ocean storm is dangerous (> 0.85)
        double calmDeep = SailingPhysics.lifeboatOceanHazard(32, sea, 6.0, 0.0);
        double stormDeep = SailingPhysics.lifeboatOceanHazard(32, sea, 24.0, 1.0);
        assertTrue(calmDeep > 0.15 && calmDeep < 0.40, "Calm deep sea hazard should be moderate: " + calmDeep);
        assertTrue(stormDeep > 0.85, "Deep ocean storm must threaten small lifeboats: " + stormDeep);
    }

    @Test void oceanNavigatorBearingsAndCompassPointsAreGeographicallyExact() {
        // North is -Z -> 0 deg (N), East is +X -> 90 deg (E), South is +Z -> 180 deg (S), West is -X -> 270 deg (W)
        assertEquals(0.0, OceanNavigator.bearingDeg(0, 0, 0, -1000), 1e-3);
        assertEquals(90.0, OceanNavigator.bearingDeg(0, 0, 1000, 0), 1e-3);
        assertEquals(180.0, OceanNavigator.bearingDeg(0, 0, 0, 1000), 1e-3);
        assertEquals(270.0, OceanNavigator.bearingDeg(0, 0, -1000, 0), 1e-3);

        assertEquals("N", OceanNavigator.compassPoint(0.0));
        assertEquals("NE", OceanNavigator.compassPoint(45.0));
        assertEquals("E", OceanNavigator.compassPoint(90.0));
        assertEquals("SE", OceanNavigator.compassPoint(135.0));
        assertEquals("S", OceanNavigator.compassPoint(180.0));
        assertEquals("SW", OceanNavigator.compassPoint(225.0));
        assertEquals("W", OceanNavigator.compassPoint(270.0));
        assertEquals("NW", OceanNavigator.compassPoint(315.0));

        // Minecraft yaw (0=S, 90=W, 180=N, 270=E) -> Compass bearing (0=N, 90=E, 180=S, 270=W)
        assertEquals(180.0, OceanNavigator.yawToBearingDeg(0.0), 1e-6);
        assertEquals(270.0, OceanNavigator.yawToBearingDeg(90.0), 1e-6);
        assertEquals(0.0, OceanNavigator.yawToBearingDeg(180.0), 1e-6);
        assertEquals(90.0, OceanNavigator.yawToBearingDeg(270.0), 1e-6);
        assertEquals(20.0, OceanNavigator.angleDiffDeg(350.0, 10.0), 1e-6);
        assertEquals(-20.0, OceanNavigator.angleDiffDeg(10.0, 350.0), 1e-6);
    }

    @Test void shipBlueprintCardinalYawAndDockRotationRoundTrip() {
        for (Direction dir : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
            float yaw = ShipBlueprint.directionToYaw(dir);
            assertEquals(dir, ShipBlueprint.yawToCardinal(yaw), "Round-trip cardinal direction failed for " + dir);
        }
    }

    @Test void keelDraftSubmergesKeelBelowWaterWhileKeepingMainDeckDry() {
        double waterTop = 0.89;
        // For every vessel depth (Cutter -2 through Galleon -5 and tall bridges -6):
        // - Keel bottom (helmAboveWater + minYOffset) sits cleanly BELOW waterTop (draft >= 1.0 block)
        // - Main deck top (helmAboveWater, top of dy=-1) stays dry ABOVE waterTop (>= 1.55)
        double prevDraft = 0.0;
        for (int minY : new int[]{-2, -3, -4, -5, -6}) {
            float helmAbove = SailingPhysics.computeHelmAboveWater(minY);
            double keelBottom = helmAbove + minY;
            double actualDraft = waterTop - keelBottom;
            assertTrue(helmAbove >= 1.55f, "Main deck too low for minY=" + minY + ": helmAbove=" + helmAbove);
            assertTrue(actualDraft >= 1.0, "Keel must sit well below water surface for minY=" + minY + ", draft=" + actualDraft);
            assertTrue(actualDraft <= 2.65, "Keel draft unreasonably deep for minY=" + minY + ", draft=" + actualDraft);
            assertTrue(actualDraft >= prevDraft - 1e-6, "Deeper hulls must not draft shallower than smaller hulls");
            prevDraft = actualDraft;
        }
    }

    @Test void vesselCollisionLocalWorldTransformsRoundTripAtAllHeadings() {
        double shipX = 123.4, shipZ = -456.7;
        for (double yaw : new double[]{0.0, 37.5, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0}) {
            for (double[] local : new double[][]{{0, 0}, {0, 8}, {-3, -5}, {4.5, 11.2}}) {
                double wx = dev.mcmax.wilds.nautical.VesselCollision.localToWorldX(shipX, yaw, local[0], local[1]);
                double wz = dev.mcmax.wilds.nautical.VesselCollision.localToWorldZ(shipZ, yaw, local[0], local[1]);
                double lx = dev.mcmax.wilds.nautical.VesselCollision.worldToLocalX(shipX, shipZ, yaw, wx, wz);
                double lz = dev.mcmax.wilds.nautical.VesselCollision.worldToLocalZ(shipX, shipZ, yaw, wx, wz);
                assertEquals(local[0], lx, 1e-6, "Local X mismatch at yaw=" + yaw);
                assertEquals(local[1], lz, 1e-6, "Local Z mismatch at yaw=" + yaw);
            }
        }
        // Bow (lx=0, lz=+5) points West (-X) at yaw=90, North (-Z) at yaw=180, East (+X) at yaw=270, South (+Z) at yaw=0
        assertEquals(shipX - 5.0, dev.mcmax.wilds.nautical.VesselCollision.localToWorldX(shipX, 90.0, 0, 5), 1e-6);
        assertEquals(shipZ - 5.0, dev.mcmax.wilds.nautical.VesselCollision.localToWorldZ(shipZ, 180.0, 0, 5), 1e-6);
        assertEquals(shipX + 5.0, dev.mcmax.wilds.nautical.VesselCollision.localToWorldX(shipX, 270.0, 0, 5), 1e-6);
        assertEquals(shipZ + 5.0, dev.mcmax.wilds.nautical.VesselCollision.localToWorldZ(shipZ, 0.0, 0, 5), 1e-6);
    }

    @Test void allNauticalAssetsTexturesModelsRecipesAndSubtitlesArePresentAndCrisp32() throws IOException {
        try (var s = getClass().getResourceAsStream("/assets/mcmax2/lang/en_us.json")) {
            assertNotNull(s, "Missing en_us.json");
            var lang = JsonParser.parseReader(new InputStreamReader(s, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String key : List.of(
                "block.mcmax2.ship_helm", "block.mcmax2.canvas_sail", "block.mcmax2.ship_anchor",
                "item.mcmax2.mariners_sextant", "item.mcmax2.wayfinder_compass", "entity.mcmax2.vessel",
                "category.mcmax2.nautical", "key.mcmax2.ship_dock",
                "key.mcmax2.ship_lifeboat", "key.mcmax2.ship_furl",
                "subtitles.mcmax2.nautical.sail_billow", "subtitles.mcmax2.nautical.hull_creak", "subtitles.mcmax2.nautical.bow_wake"
            )) {
                assertTrue(lang.has(key), "Missing lang key: " + key);
            }
        }

        for (String tex : List.of(
            "/assets/mcmax2/textures/block/ship_helm.png",
            "/assets/mcmax2/textures/block/ship_helm_wheel.png",
            "/assets/mcmax2/textures/block/canvas_sail.png",
            "/assets/mcmax2/textures/block/ship_anchor.png",
            "/assets/mcmax2/textures/item/mariners_sextant.png",
            "/assets/mcmax2/textures/item/wayfinder_compass.png"
        )) {
            try (var in = getClass().getResourceAsStream(tex)) {
                assertNotNull(in, "Missing nautical texture: " + tex);
                BufferedImage img = ImageIO.read(in);
                assertNotNull(img);
                assertEquals(32, img.getWidth(), "Expected 32x32 width for " + tex);
                assertEquals(32, img.getHeight(), "Expected 32x32 height for " + tex);
                int opaque = 0;
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < 32; x++) {
                        int a = (img.getRGB(x, y) >>> 24) & 0xFF;
                        assertTrue(a == 0 || a == 255, "Non-binary alpha in " + tex + " at " + x + "," + y);
                        if (a == 255) opaque++;
                    }
                }
                assertTrue(opaque >= 25, "Too few opaque pixels in " + tex);
            }
        }

        for (String id : List.of("ship_helm", "canvas_sail", "ship_anchor")) {
            assertNotNull(getClass().getResource("/assets/mcmax2/blockstates/" + id + ".json"), "Missing blockstate " + id);
            assertNotNull(getClass().getResource("/assets/mcmax2/models/block/" + id + ".json"), "Missing block model " + id);
            assertNotNull(getClass().getResource("/assets/mcmax2/models/item/" + id + ".json"), "Missing item model " + id);
            assertNotNull(getClass().getResource("/data/mcmax2/loot_table/blocks/" + id + ".json"), "Missing loot table " + id);
            assertNotNull(getClass().getResource("/data/mcmax2/recipe/" + id + ".json"), "Missing recipe " + id);
        }
        for (String item : List.of("mariners_sextant", "wayfinder_compass")) {
            assertNotNull(getClass().getResource("/assets/mcmax2/models/item/" + item + ".json"), "Missing item model " + item);
            assertNotNull(getClass().getResource("/data/mcmax2/recipe/" + item + ".json"), "Missing recipe " + item);
        }
    }
}
