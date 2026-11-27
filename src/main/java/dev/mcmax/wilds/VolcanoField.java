package dev.mcmax.wilds;

import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;

/**
 * Deterministic geological field sculpting two grand landforms cleanly across chunk boundaries:
 * 1. Stratovolcanoes & Volcanic Islands (apron ash slopes -> basalt lava flanks -> summit rim & molten lava caldera).
 * 2. Deep-Sea Bathymetry (twilight pelagic basins -> submarine seamounts -> abyssal trenches & hydrothermal rift vents).
 */
public final class VolcanoField {
    public enum VolcanoZone { NONE, ASH_SLOPES, LAVA_FIELDS, CALDERA }
    public enum SeaZone { SHELF, TWILIGHT_PELAGIC, SUNKEN_SEAMOUNT, ABYSSAL_TRENCH, HYDROTHERMAL_VENTS }

    public record VolcanoSample(VolcanoZone zone, int lift, boolean inCrater, int craterFloorDrop) {
        public static final VolcanoSample NONE = new VolcanoSample(VolcanoZone.NONE, 0, false, 0);
        public boolean active() { return zone != VolcanoZone.NONE; }
    }

    public record Bathymetry(SeaZone zone, int floorOffset) {
        public static final Bathymetry SHELF = new Bathymetry(SeaZone.SHELF, 0);
    }

    private static final int VOLCANO_CELL = 1152;
    private static final double MAX_EFFECTIVE_RADIUS = 158.0; // (92 + 48) * (1 + 0.075 + 0.045)

    /** Fast chunk-level check: returns true only if an active volcano cone can overlap [startX..startX+15, startZ..startZ+15]. */
    public static boolean chunkHasVolcano(long seed, int startX, int startZ) {
        return regionHasVolcano(seed, startX, startZ, 16);
    }

    /** Fast region-level check: returns true only if an active volcano cone can overlap [startX..startX+size-1, startZ..startZ+size-1]. */
    public static boolean regionHasVolcano(long seed, int startX, int startZ, int size) {
        double half = size * 0.5;
        double midX = startX + half, midZ = startZ + half;
        int gx = Math.floorDiv((int) Math.floor(midX), VOLCANO_CELL);
        int gz = Math.floorDiv((int) Math.floor(midZ), VOLCANO_CELL);
        double limit = MAX_EFFECTIVE_RADIUS + half + 4.0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = gx + dx, cz = gz + dz;
                if (Field.unit(seed + 9103, cx, cz) >= 0.36) continue;
                double vx = (cx + 0.22 + 0.56 * Field.unit(seed + 9119, cx, cz)) * VOLCANO_CELL;
                double vz = (cz + 0.22 + 0.56 * Field.unit(seed + 9137, cx, cz)) * VOLCANO_CELL;
                if (Math.abs(midX - vx) <= limit && Math.abs(midZ - vz) <= limit) return true;
            }
        }
        return false;
    }

    /** Samples the nearest active stratovolcano or volcanic island center. Continuous across all chunks. */
    public static VolcanoSample sampleVolcano(long seed, int x, int z) {
        int gx = Math.floorDiv(x, VOLCANO_CELL);
        int gz = Math.floorDiv(z, VOLCANO_CELL);

        VolcanoSample best = VolcanoSample.NONE;
        double bestNorm = Double.MAX_VALUE;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = gx + dx, cz = gz + dz;
                if (Field.unit(seed + 9103, cx, cz) >= 0.36) continue;
                double vx = (cx + 0.22 + 0.56 * Field.unit(seed + 9119, cx, cz)) * VOLCANO_CELL;
                double vz = (cz + 0.22 + 0.56 * Field.unit(seed + 9137, cx, cz)) * VOLCANO_CELL;
                double ox = x - vx, oz = z - vz;
                // Fast axis-aligned bounding-box reject skips hypot/atan2/trig on ~98% of cells!
                if (Math.abs(ox) > MAX_EFFECTIVE_RADIUS || Math.abs(oz) > MAX_EFFECTIVE_RADIUS) continue;
                double radius = 92.0 + 48.0 * Field.unit(seed + 9151, cx, cz);
                double maxR = radius * 1.13;
                if (ox * ox + oz * oz >= maxR * maxR) continue;
                double dist = Math.hypot(ox, oz);
                double angle = Math.atan2(oz, ox);
                // Natural fluted volcanic lava ribs so cones never look perfectly circular.
                double rib = 1.0 + 0.075 * Math.sin(angle * 5.0 + cx * 1.7)
                    + 0.045 * Math.cos(angle * 9.0 - cz * 2.1);
                double effRadius = radius * rib;
                double norm = dist / effRadius;
                if (norm >= 1.0 || norm >= bestNorm) continue;

                bestNorm = norm;
                double peakHeight = 56.0 + 28.0 * Field.unit(seed + 9173, cx, cz);
                double rimPeak = 0.21;
                double profile;
                boolean inCrater = false;
                int craterDrop = 0;

                if (norm >= rimPeak) {
                    double t = (1.0 - norm) / (1.0 - rimPeak);
                    profile = Math.pow(Field.smooth(t), 1.38) * peakHeight;
                } else {
                    // Dramatic recessed summit caldera dipping below the jagged obsidian/basalt rim.
                    double inner = norm / rimPeak; // 0 at center, 1 at rim
                    double bowl = Field.smooth(inner);
                    double depth = 16.0 + 8.0 * Field.unit(seed + 9187, cx, cz);
                    profile = peakHeight - (1.0 - bowl * bowl) * depth;
                    inCrater = norm < 0.145;
                    craterDrop = (int) Math.round((1.0 - bowl * bowl) * depth);
                }

                // Micro-ruggedness along cooled lava flows
                double roughness = (Field.noise(seed + 9203, x, z, 22) - 0.5) * 4.5 * (1.0 - norm);
                int lift = Math.max(0, (int) Math.round(profile + roughness));

                VolcanoZone zone;
                if (norm < 0.27) zone = VolcanoZone.CALDERA;
                else if (norm < 0.62) zone = VolcanoZone.LAVA_FIELDS;
                else zone = VolcanoZone.ASH_SLOPES;

                best = new VolcanoSample(zone, lift, inCrater, craterDrop);
            }
        }
        return best;
    }

    /**
     * Samples deep-sea bathymetry for offshore ocean columns (`baseY <= SEA - 8`).
     * Smoothly carves twilight pelagic basins, submarine seamounts, deep abyssal trenches (down to Y ~ -28),
     * and active hydrothermal rift valleys with zero chunk-border discontinuities.
     */
    public static Bathymetry sampleBathymetry(long seed, int x, int z, int baseY) {
        if (baseY > RiverNetwork.SEA - 8) return Bathymetry.SHELF;

        // Smooth transition from coastal shelf into open ocean so beaches & shallow bays stay gentle.
        double offshore = Field.smooth(Field.clamp((RiverNetwork.SEA - 8 - baseY) / 14.0, 0.0, 1.0));
        if (offshore <= 0.02) return Bathymetry.SHELF;

        double warpX = x + (Field.noise(seed + 4421, x, z, 220) - 0.5) * 180.0;
        double warpZ = z + (Field.noise(seed + 4447, x, z, 220) - 0.5) * 180.0;
        double tectonic = Field.noise(seed + 4409, warpX, warpZ, 520);
        // Ridged trench axis centered near tectonic == 0.5
        double trenchBand = 1.0 - Math.min(1.0, Math.abs(tectonic - 0.50) / 0.20);
        double trench = Field.smooth(Field.clamp(trenchBand, 0.0, 1.0));
        double deepPlain = Field.smooth(Field.clamp((offshore - 0.25) / 0.55, 0.0, 1.0));

        if (trench > 0.36 && offshore > 0.45) {
            double depthFactor = Field.smooth(Field.clamp((trench - 0.36) / 0.54, 0.0, 1.0)) * offshore;
            int carve = -(int) Math.round(16.0 + depthFactor * 44.0);
            double riftHeat = trench > 0.52 ? Field.noise(seed + 4507, warpX, warpZ, 190) : 0.0;
            SeaZone zone = (riftHeat > 0.57 && trench > 0.52)
                ? SeaZone.HYDROTHERMAL_VENTS
                : SeaZone.ABYSSAL_TRENCH;
            // Hydrothermal rifts sit slightly jagged along the trench axis
            if (zone == SeaZone.HYDROTHERMAL_VENTS) {
                carve += (int) Math.round((Field.noise(seed + 4523, x, z, 26) - 0.4) * 7.0);
            }
            return new Bathymetry(zone, carve);
        }

        if (deepPlain > 0.32) {
            if (trench < 0.28) {
                double seamountNoise = Field.noise(seed + 4481, x, z, 155);
                if (seamountNoise > 0.69) {
                    double mount = Field.smooth(Field.clamp((seamountNoise - 0.69) / 0.26, 0.0, 1.0));
                    int offset = (int) Math.round(-10.0 * deepPlain + mount * 22.0);
                    return new Bathymetry(SeaZone.SUNKEN_SEAMOUNT, offset);
                }
            }
            int drop = -(int) Math.round(deepPlain * (12.0 + 14.0 * trench));
            return new Bathymetry(SeaZone.TWILIGHT_PELAGIC, drop);
        }

        return Bathymetry.SHELF;
    }

    private VolcanoField() {}
}
