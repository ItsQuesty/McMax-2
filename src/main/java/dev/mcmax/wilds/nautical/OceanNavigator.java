package dev.mcmax.wilds.nautical;

import dev.mcmax.wilds.ContinentalSource;

/**
 * Long-range maritime navigation & landfall discovery engine powered by Terrain Diffusion's coarse
 * continental elevation model.
 * - Sights strictly in the direction the sailor is looking (±55° forward fan, widening to ±100° if needed).
 * - Requires crossing genuine open ocean water BEFORE counting a landfall, so sighting while leaving
 *   a harbor or continent NEVER locks back onto the shore you are trying to depart from!
 */
public final class OceanNavigator {
    private OceanNavigator() {}

    public enum LandKind { CONTINENT, ISLAND }

    public record Landfall(
        LandKind kind,
        int targetX,
        int targetZ,
        int distanceBlocks,
        double bearingDeg,
        String compassPoint,
        String climateHint
    ) {}

    /**
     * Directional ocean-crossing sighting: casts rays forward from the sailor's look heading
     * (`lookYawDeg` in Minecraft yaw: 0=S, 90=W, 180=N, 270=E), crosses open water first so the
     * departing landmass is skipped completely, and finds the next distant continent or island ahead.
     */
    public static Landfall sightLandfall(ContinentalSource source, int originX, int originZ,
                                         double lookYawDeg, int maxDistance, boolean preferContinent,
                                         Integer skipTargetX, Integer skipTargetZ) {
        double lookBearing = yawToBearingDeg(lookYawDeg);
        // Pass 1: focused forward cone (±55° around where the player is looking)
        Landfall primary = scanSector(source, originX, originZ, lookBearing, 55.0, 11,
            maxDistance, preferContinent, skipTargetX, skipTargetZ);
        if (primary != null) return primary;

        // Pass 2: wider forward hemisphere (±100°, still NEVER behind the player onto departing shore)
        Landfall wider = scanSector(source, originX, originZ, lookBearing, 100.0, 17,
            maxDistance, preferContinent, skipTargetX, skipTargetZ);
        if (wider != null) return wider;

        // Pass 3: if skipTarget filtered out the only land ahead, allow returning it cleanly
        if (skipTargetX != null && skipTargetZ != null) {
            return scanSector(source, originX, originZ, lookBearing, 100.0, 17,
                maxDistance, preferContinent, null, null);
        }
        return null;
    }

    /** Backwards-compatible overload (sights forward along North if no look heading provided). */
    public static Landfall sightLandfall(ContinentalSource source, int originX, int originZ,
                                         int minDistance, int maxDistance, boolean preferContinent) {
        return sightLandfall(source, originX, originZ, 180.0, maxDistance, preferContinent, null, null);
    }

    private static Landfall scanSector(ContinentalSource source, int originX, int originZ,
                                       double centerBearingDeg, double halfSpreadDeg, int rayCount,
                                       int maxDistance, boolean preferContinent,
                                       Integer skipX, Integer skipZ) {
        // Order rays center-out: 0, +step, -step, +2*step, -2*step, ...
        double[] rayBearings = new double[rayCount];
        rayBearings[0] = centerBearingDeg;
        int idx = 1;
        int pairs = rayCount / 2;
        double stepDeg = pairs > 0 ? halfSpreadDeg / pairs : 0.0;
        for (int k = 1; k <= pairs && idx < rayCount; k++) {
            rayBearings[idx++] = normalizeDeg(centerBearingDeg + k * stepDeg);
            if (idx < rayCount) rayBearings[idx++] = normalizeDeg(centerBearingDeg - k * stepDeg);
        }

        // Minimum continuous open-sea crossing before counting a new landmass
        int minOceanCross = preferContinent ? 440 : 220;
        int step = 180;

        Landfall bestPreferred = null;
        double bestPreferredScore = Double.POSITIVE_INFINITY;
        Landfall bestFallback = null;
        double bestFallbackScore = Double.POSITIVE_INFINITY;

        for (double bearing : rayBearings) {
            double rad = Math.toRadians(bearing);
            // Bearing: 0=N (-Z), 90=E (+X), 180=S (+Z), 270=W (-X)
            double dirX = Math.sin(rad);
            double dirZ = -Math.cos(rad);

            int openWaterRun = 0;
            boolean crossedOpenSea = false;
            double angPenalty = Math.abs(angleDiffDeg(centerBearingDeg, bearing)) * 18.0;

            for (int dist = step; dist <= maxDistance; dist += (dist < 3200 ? step : 340)) {
                int px = originX + (int) Math.round(dirX * dist);
                int pz = originZ + (int) Math.round(dirZ * dist);
                ContinentalSource.Climate clim;
                try {
                    clim = source.climate(px, pz);
                } catch (Exception ex) {
                    continue;
                }

                double elev = clim.elevationMeters();
                if (elev <= 2.0) {
                    openWaterRun += (dist < 3200 ? step : 340);
                    if (openWaterRun >= minOceanCross) crossedOpenSea = true;
                    continue;
                }

                // Still on the departing landmass / peninsula — keep marching out until we cross open water!
                if (!crossedOpenSea) {
                    openWaterRun = 0;
                    continue;
                }

                // We crossed open ocean and hit a distinct new shoreline!
                if (elev < 10.0) continue; // skip barely submerged shoals

                // Skip previous sighting area when cycling to fresh horizons
                if (skipX != null && skipZ != null && Math.hypot(px - skipX, pz - skipZ) < 850.0) {
                    continue;
                }

                // Distinguish a full continent (>= 3 of 4 wide neighbors are dry land) vs an offshore island
                int landNeighbors = 0;
                for (int[] off : new int[][]{{550, 0}, {-550, 0}, {0, 550}, {0, -550}}) {
                    try {
                        if (source.climate(px + off[0], pz + off[1]).elevationMeters() > 8.0) landNeighbors++;
                    } catch (Exception ignored) {}
                }
                LandKind kind = landNeighbors >= 3 ? LandKind.CONTINENT : LandKind.ISLAND;
                double actualBearing = bearingDeg(originX, originZ, px, pz);
                double score = dist + angPenalty;
                Landfall found = new Landfall(kind, px, pz, dist, actualBearing, compassPoint(actualBearing), describeClimate(clim));

                boolean matchesPref = (preferContinent && kind == LandKind.CONTINENT)
                    || (!preferContinent && kind == LandKind.ISLAND);
                if (matchesPref && score < bestPreferredScore) {
                    bestPreferredScore = score;
                    bestPreferred = found;
                } else if (score < bestFallbackScore) {
                    bestFallbackScore = score;
                    bestFallback = found;
                }
                // Stop marching deeper inland along this ray once we've charted its facing shoreline
                break;
            }
        }
        return bestPreferred != null ? bestPreferred : bestFallback;
    }

    /** Converts Minecraft player yaw (0=S, 90=W, 180=N, 270=E) into compass bearing (0=N, 90=E, 180=S, 270=W). */
    public static double yawToBearingDeg(double mcYawDeg) {
        return normalizeDeg(mcYawDeg + 180.0);
    }

    public static double normalizeDeg(double deg) {
        return ((deg % 360.0) + 360.0) % 360.0;
    }

    /** Signed shortest angular difference in [-180, 180]. */
    public static double angleDiffDeg(double fromDeg, double toDeg) {
        return ((toDeg - fromDeg + 540.0) % 360.0) - 180.0;
    }

    /** Navigation bearing in degrees [0..360): 0=N (-Z), 90=E (+X), 180=S (+Z), 270=W (-X). */
    public static double bearingDeg(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        return normalizeDeg(deg);
    }

    /** Converts a navigation bearing [0..360) into a 16-point mariner's compass rose label. */
    public static String compassPoint(double bearingDeg) {
        String[] pts = {
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
        };
        int idx = (int) Math.round(normalizeDeg(bearingDeg) / 22.5) & 15;
        return pts[idx];
    }

    public static String describeClimate(ContinentalSource.Climate clim) {
        double t = clim.temperature();
        double rain = clim.annualRain();
        if (t <= 1.0) return "Frozen polar coast";
        if (t <= 8.0) return rain > 700 ? "Boreal fjord coast" : "Cold tundra shore";
        if (t >= 22.0) return rain < 420 ? "Arid desert coast" : rain > 1500 ? "Tropical rainforest shore" : "Warm savanna shore";
        return rain < 480 ? "Dry steppe headland" : "Temperate green coast";
    }
}
