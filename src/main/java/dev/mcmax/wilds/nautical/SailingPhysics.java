package dev.mcmax.wilds.nautical;

import dev.mcmax.water.Field;

/**
 * Pure, deterministic sailing aerodynamics, hydrodynamics, and lifeboat hazard math.
 * Models real points of sail (in irons, close-hauled, beam reach, broad reach, running),
 * sail-to-displacement efficiency, wind heeling roll, wave pitch, and open-ocean lifeboat swamping.
 */
public final class SailingPhysics {
    private SailingPhysics() {}

    public enum PointOfSail {
        ANCHORED("Anchored"),
        ADRIFT("Drifting / Oars"),
        IN_IRONS("In Irons (Headwind)"),
        CLOSE_HAULED("Close-Hauled"),
        BEAM_REACH("Beam Reach (Optimal)"),
        BROAD_REACH("Broad Reach"),
        RUNNING("Running Downwind");

        public final String label;
        PointOfSail(String label) { this.label = label; }
    }

    public record Step(
        double forwardSpeedBpt,
        double targetHeelDeg,
        double targetPitchDeg,
        PointOfSail pointOfSail,
        double windAngleDeg,
        double windSpeedMs,
        double knots
    ) {}

    /**
     * Computes angle in degrees [0..180] between the ship's bow heading vector and the direction
     * the wind is BLOWING FROM (0° = dead headwind / in irons, 90° = beam reach, 180° = dead tailwind).
     */
    public static double relativeWindAngleDeg(double bowX, double bowZ, double windX, double windZ) {
        double windMag = Math.hypot(windX, windZ);
        if (windMag < 1e-4) return 90.0;
        // Wind vector (windX, windZ) is where air moves TO. Wind comes FROM (-windX, -windZ).
        double fromX = -windX / windMag;
        double fromZ = -windZ / windMag;
        double bowMag = Math.max(1e-6, Math.hypot(bowX, bowZ));
        double dot = Field.clamp((bowX * fromX + bowZ * fromZ) / bowMag, -1.0, 1.0);
        return Math.toDegrees(Math.acos(dot));
    }

    /** Real-world sailing polar multiplier as a function of relative wind angle (0°=headwind, 180°=tailwind). */
    public static double polarDrive(double angleDeg) {
        double a = Field.clamp(angleDeg, 0.0, 180.0);
        if (a < 24.0) {
            // In irons: sails luff, only minimal tacking momentum
            return 0.10 * (a / 24.0);
        }
        if (a < 58.0) {
            // Close-hauled: climbs cleanly from 0.15 up to 0.72
            return Field.lerp(0.15, 0.72, Field.smooth((a - 24.0) / 34.0));
        }
        if (a < 112.0) {
            // Beam reach: aerodynamic peak lift (0.72 -> 1.00 -> 0.96)
            double u = (a - 58.0) / 54.0;
            return 0.72 + 0.28 * Math.sin(u * Math.PI * 0.85);
        }
        if (a < 152.0) {
            // Broad reach: fast surfing speed (0.96 -> 0.86)
            return Field.lerp(0.96, 0.86, Field.smooth((a - 112.0) / 40.0));
        }
        // Dead run: steady downwind push (0.86 -> 0.76)
        return Field.lerp(0.86, 0.76, Field.smooth((a - 152.0) / 28.0));
    }

    public static PointOfSail classifyPointOfSail(double angleDeg, double sailTrim, boolean anchored) {
        if (anchored) return PointOfSail.ANCHORED;
        if (sailTrim < 0.05) return PointOfSail.ADRIFT;
        if (angleDeg < 26.0) return PointOfSail.IN_IRONS;
        if (angleDeg < 60.0) return PointOfSail.CLOSE_HAULED;
        if (angleDeg < 118.0) return PointOfSail.BEAM_REACH;
        if (angleDeg < 154.0) return PointOfSail.BROAD_REACH;
        return PointOfSail.RUNNING;
    }

    /**
     * Evaluates one sailing physics step for a custom vessel.
     *
     * @param vesselClass       Ship class (Cutter .. Galleon)
     * @param effectiveSailArea Weighted sail area (Canvas Sail = 1.6, Wool = 1.0, Banner = 0.6)
     * @param sailTrim          Current sail trim [0..1]
     * @param anchored          True if anchor is dropped
     * @param bowYawDeg         Minecraft yaw degrees (0 = +Z South, 90 = -X West, 180 = -Z North, 270 = +X East)
     * @param windX             Atmosphere wind X (m/s)
     * @param windZ             Atmosphere wind Z (m/s)
     * @param waveTime          World tick time for swell oscillation
     * @param stormSeverity     0..1 weather storminess (rain/wind/cyclone)
     */
    public static Step evaluate(VesselClass vesselClass, double effectiveSailArea, double sailTrim,
                                boolean anchored, double bowYawDeg, double windX, double windZ,
                                long waveTime, double stormSeverity) {
        double rad = Math.toRadians(bowYawDeg);
        double bowX = -Math.sin(rad);
        double bowZ = Math.cos(rad);
        double windMag = Math.hypot(windX, windZ);
        // Ensure calm days still have a gentle 3.5 m/s sea breeze so ocean voyages never stall indefinitely.
        double effectiveWind = Math.max(3.8, windMag);
        double angle = relativeWindAngleDeg(bowX, bowZ, windMag < 0.5 ? 3.5 : windX, windMag < 0.5 ? 1.5 : windZ);
        PointOfSail pos = classifyPointOfSail(angle, sailTrim, anchored);

        // Sail area efficiency (having >= idealSailArea reaches 100%, oversized rigging grants up to +15%).
        double sailRatio = effectiveSailArea / Math.max(1.0, vesselClass.idealSailArea());
        double sailEff = sailRatio <= 0.01 ? 0.22 : Math.min(1.15, 0.35 + 0.65 * Math.sqrt(Math.min(1.4, sailRatio)));

        double windFactor = Field.clamp(0.42 + 0.58 * Math.min(1.35, effectiveWind / 14.0), 0.40, 1.25);
        double polar = polarDrive(angle);

        double speedBpt;
        if (anchored) {
            speedBpt = 0.0;
        } else if (sailTrim < 0.05) {
            speedBpt = 0.0;
        } else {
            // Even in irons, skilled sailors keep gentle headway (~0.11 b/t) to tack across the wind.
            double baseSailSpeed = vesselClass.maxSpeedBpt * sailEff * windFactor * polar * sailTrim;
            speedBpt = Math.max(0.09 * sailTrim, baseSailSpeed);
        }

        // Crosswind heeling roll (negative/positive depending on port vs starboard wind).
        double rightX = -bowZ;
        double rightZ = bowX;
        double crossWind = (windX * rightX + windZ * rightZ);
        double rawHeel = crossWind * sailTrim * vesselClass.heelFactor * 0.42;
        double targetHeel = Field.clamp(rawHeel, -16.0, 16.0);

        // Ocean swell pitch oscillation scaled by storm severity and dampened by heavier vessels.
        double swellAmp = (1.1 + stormSeverity * 6.5) / Math.sqrt(vesselClass.draft);
        double wavePhase = waveTime * 0.085 + (bowX * 0.4 + bowZ * 0.4);
        double targetPitch = Math.sin(wavePhase) * swellAmp + Math.sin(wavePhase * 1.67 + 1.1) * (swellAmp * 0.35);

        // Convert Minecraft blocks/tick (1 b/t = 20 m/s) to real nautical knots (1 m/s = 1.94384 kt).
        double knots = speedBpt * 20.0 * 1.94384;
        return new Step(speedBpt, targetHeel, targetPitch, pos, angle, effectiveWind, knots);
    }

    /**
     * Computes open-ocean swamping risk [0..1] for vanilla Minecraft boats (rebalanced as coastal/lifeboats).
     * Rivers, lakes, and shallow coastal shelves (< 8 blocks deep) are completely safe (0.0);
     * deep open oceans during moderate-to-severe wind/storms pose real swamping & capsizing danger!
     */
    public static double lifeboatOceanHazard(int groundY, int seaLevel, double windSpeedMs, double stormSeverity) {
        int waterDepth = seaLevel - groundY;
        if (waterDepth < 8) return 0.0; // Rivers, lakes, harbors & shallow beaches are safe for lifeboats.
        double depthFactor = Field.smooth(Field.clamp((waterDepth - 8.0) / 14.0, 0.0, 1.0));
        double windFactor = Field.smooth(Field.clamp((windSpeedMs - 9.0) / 16.0, 0.0, 1.0));
        return Field.clamp(depthFactor * (0.28 + 0.52 * windFactor + 0.45 * stormSeverity), 0.0, 1.0);
    }

    /**
     * Computes realistic helm elevation above the water surface block (`waterY`) so the keel sits
     * authentically submerged (1.05..2.55 blocks below water top `waterY + 0.89`) while the main deck stays dry!
     */
    public static float computeHelmAboveWater(int minYOffset) {
        int belowHelm = Math.max(1, -minYOffset);
        double draft = Math.min(2.55, 0.70 + belowHelm * 0.42);
        double waterTop = 0.89;
        double targetAbove = waterTop - draft - minYOffset;
        return (float) Field.clamp(targetAbove, 1.55, 6.5);
    }
}
