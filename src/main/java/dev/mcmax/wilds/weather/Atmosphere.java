package dev.mcmax.wilds.weather;

import dev.mcmax.water.Field;
import java.util.*;

/**
 * Analytic regional atmospheric simulation with cyclones, hurricanes, supercells, tornadoes,
 * haboobs, blizzards, derechos, heatwaves, ashfall, and polar auroras.
 */
public final class Atmosphere {
    public enum Weather {
        CLEAR, AURORA, HIGH_CLOUD, BROKEN_CLOUD, VALLEY_FOG, SEA_FOG,
        HEATWAVE, DRIZZLE, SHOWERS, STEADY_RAIN, MONSOON,
        SLEET, FREEZING_RAIN, SNOW, BLOWING_SNOW, BLIZZARD,
        DUST, HABOOB, ASHFALL, DRY_LIGHTNING,
        THUNDERSTORM, HAIL, SQUALL, DERECHO,
        SUPERCELL, TORNADO, TROPICAL_STORM, HURRICANE, HURRICANE_EYE
    }

    public enum StormKind {
        CYCLONE,
        HURRICANE,
        SUPERCELL,
        TORNADO,
        SANDSTORM,
        BLIZZARD_FRONT
    }

    public interface Ocean { boolean warm(int x, int z); }

    public record Storm(double x, double z, double radius, double strength, double spin, boolean tropical, StormKind kind) {
        /** Backward-compatible constructor used by tests and legacy storm fixtures. */
        public Storm(double x, double z, double radius, double strength, double spin, boolean tropical) {
            this(x, z, radius, strength, spin, tropical, tropical ? StormKind.HURRICANE : StormKind.CYCLONE);
        }

        public boolean isTornado() { return kind == StormKind.TORNADO; }
        public boolean isSupercell() { return kind == StormKind.SUPERCELL || kind == StormKind.TORNADO; }
        public boolean isHurricane() { return tropical || kind == StormKind.HURRICANE; }

        /** Core funnel radius (blocks) for active tornadoes; 0 for non-tornado systems. */
        public double funnelRadius() {
            if (kind != StormKind.TORNADO) return 0.0;
            return Math.clamp(7.0 + strength * 12.0, 6.0, 22.0);
        }
    }

    public record Air(Weather weather, double temperature, double humidity, double pressure, double windX, double windZ,
                      double rain, double thunder, double cloud, double fog) {
        public double wind() { return Math.hypot(windX, windZ); }
        public double runoff() {
            double base = Math.max(0, rain - .20);
            return switch (weather) {
                case HURRICANE -> base + 0.45;
                case MONSOON, SUPERCELL, TORNADO, DERECHO -> base + 0.25;
                case TROPICAL_STORM -> base + 0.20;
                default -> base;
            };
        }
        public float visibilityBlocks() { return (float) (30 + 3400 * Math.pow(1 - fog, 4.2) + 2900 * Math.pow(1 - fog, 12)); }
        public float hazeStartBlocks() { return (float) (visibilityBlocks() * (.79 - .45 * fog)); }
    }

    private static final long LIFE = 80000;

    public static List<Storm> systems(long seed, long time, int x, int z, Ocean ocean) {
        List<Storm> storms = new ArrayList<>();
        int size = 3584, cx = Math.floorDiv(x, size), cz = Math.floorDiv(z, size);
        long epoch = Math.floorDiv(time, LIFE);
        for (long e = epoch - 1; e <= epoch; e++) {
            for (int i = cx - 2; i <= cx + 2; i++) {
                for (int j = cz - 2; j <= cz + 2; j++) {
                    long salt = seed + e * 0x632be59bd9b4e019L;
                    double odds = Field.unit(salt + 13, i, j);
                    if (odds > .56) continue;
                    double start = (e + Field.unit(salt + 23, i, j) * .64) * LIFE;
                    double t = (time - start) / LIFE;
                    if (t <= 0 || t >= 1) continue;
                    double life = Math.sin(Math.PI * t);
                    double ox = (i + .2 + .6 * Field.unit(salt + 37, i, j)) * size;
                    double oz = (j + .2 + .6 * Field.unit(salt + 41, i, j)) * size;
                    double heading = Field.unit(salt + 43, i, j) * 2 * Math.PI;
                    double ax = ox + Math.cos(heading) * t * 2240;
                    double az = oz + Math.sin(heading) * t * 2240 + 210 * Math.sin(t * Math.PI);
                    if (Math.hypot(x - ax, z - az) > 5200) continue;

                    boolean warmOrigin = ocean.warm((int) ox, (int) oz);
                    boolean tropical = odds < .14 && warmOrigin;
                    StormKind kind;
                    double peak, radius;
                    if (tropical) {
                        kind = StormKind.HURRICANE;
                        peak = 1.06 + .36 * Field.unit(salt + 59, i, j);
                        radius = 820 * (.68 + .44 * life);
                    } else if (!warmOrigin && odds >= .14 && odds < .195) {
                        // Rare continental supercell that spawns an active tornado near peak maturity!
                        boolean touchDown = life > 0.58 && Field.unit(salt + 71, i, j) < 0.48;
                        kind = touchDown ? StormKind.TORNADO : StormKind.SUPERCELL;
                        peak = 0.88 + .35 * Field.unit(salt + 59, i, j);
                        radius = (touchDown ? 420 : 480) * (.70 + .35 * life);
                    } else {
                        kind = StormKind.CYCLONE;
                        peak = .57 + .35 * Field.unit(salt + 59, i, j);
                        radius = 370 * (.65 + .45 * life);
                    }
                    storms.add(new Storm(ax, az, radius, life * peak,
                        heading + t * (tropical ? 3.4 : kind == StormKind.TORNADO ? 14.0 : 1.1), tropical, kind));
                }
            }
        }
        storms.sort(Comparator.comparingDouble(s -> Math.hypot(s.x - x, s.z - z)));
        return List.copyOf(storms.subList(0, Math.min(8, storms.size())));
    }

    private static double pressure(long seed, long t, int x, int z) {
        return Field.noise(seed + 301, x - t * .016, z + t * .007, 1800) * .67
            + Field.noise(seed + 307, x - t * .031, z - t * .012, 630) * .33;
    }

    public static Air sample(long seed, long time, int x, int y, int z, double normalC, double wetness, boolean marine,
                             double lift, List<Storm> storms) {
        return sample(seed, time, x, y, z, normalC, wetness, marine, false, lift, storms);
    }

    public static Air sample(long seed, long time, int x, int y, int z, double normalC, double wetness, boolean marine,
                             boolean volcanic, double lift, List<Storm> storms) {
        long dayTime = Math.floorMod(time, 24000);
        double day = Math.cos((dayTime - 6500) * Math.PI / 12000);
        boolean night = dayTime >= 13200 && dayTime <= 22800;
        double season = Math.sin(time * (2 * Math.PI / (24 * 24000.)) + Field.unit(seed, 4, 7) * 2 * Math.PI);
        double temp = normalC + day * (marine ? 1.8 : 4.3) + season * (marine ? 2 : 5) - .045 * Math.max(0, y - 80);
        double p = pressure(seed, time, x, z);
        double gradX = (pressure(seed, time, x + 80, z) - pressure(seed, time, x - 80, z)) / .16;
        double gradZ = (pressure(seed, time, x, z + 80) - pressure(seed, time, x, z - 80)) / .16;
        double wx = 4.6 + gradZ * 16, wz = 1.7 - gradX * 16;
        double airMass = Field.noise(seed + 347, x - time * .023, z - time * .009, 950);
        double humidity = Field.clamp(.16 + wetness * .42 + airMass * .47 + (1 - p) * .18, 0, 1);
        double front = Field.clamp(1 - Math.abs(p - .41) * 5.4, 0, 1);
        double cloud = Field.clamp(humidity * .56 + front * .50 + .15 * lift - .20, 0, 1);
        double rain = Field.clamp((cloud - .53) * 2.2 + (humidity - .72) * .6, 0, 1);
        double thunder = 0, pressure = 992 + p * 38;
        boolean tropical = false, eye = false, severe = false;
        boolean inTornado = false, inSupercell = false, inHaboobFront = false, inBlizzardFront = false;

        for (Storm s : storms) {
            double dx = x - s.x, dz = z - s.z, dist = Math.hypot(dx, dz), r = dist / Math.max(1.0, s.radius);
            if (r >= 1.25) continue;
            double fall = Field.clamp(1 - r / 1.25, 0, 1);

            if (s.kind == StormKind.TORNADO) {
                // Rankine vortex core + surrounding supercell mesocyclone
                double coreR = Math.max(12.0, s.funnelRadius() * 2.4);
                double vortexFactor = dist < coreR
                    ? dist / coreR
                    : Math.pow(coreR / Math.max(coreR, dist), 1.35);
                double tangent = vortexFactor * s.strength * 88.0;
                double inflow = Field.clamp(1.0 - dist / (s.radius * 0.55), 0, 1) * s.strength * 24.0;
                double invDist = 1.0 / Math.max(1.0, dist);
                wx += (-dz * tangent - dx * inflow) * invDist;
                wz += (dx * tangent - dz * inflow) * invDist;
                pressure -= (fall * 28.0 + vortexFactor * 55.0) * s.strength;
                double intensity = Field.clamp(fall * s.strength * 1.15, 0, 1);
                cloud = Math.max(cloud, Math.min(1, .58 + intensity * .45));
                rain = Math.max(rain, Math.min(1, intensity * 1.35));
                thunder = Math.max(thunder, Math.min(1, .45 + intensity * .65));
                if (dist < Math.max(95.0, s.radius * 0.28)) inTornado = true;
                else if (r < 0.85) inSupercell = true;
                continue;
            }

            if (s.kind == StormKind.SUPERCELL) {
                double spiral = .5 + .5 * Math.cos(2 * (Math.atan2(dz, dx) - s.spin) + r * 9);
                double intensity = fall * s.strength * (.68 + .32 * spiral);
                pressure -= fall * s.strength * 26;
                double gust = intensity * 42;
                double invDist = 1.0 / Math.max(1.0, dist);
                wx += (-dz - .38 * dx) * invDist * gust;
                wz += (dx - .38 * dz) * invDist * gust;
                cloud = Math.max(cloud, Math.min(1, .56 + intensity * .46));
                rain = Math.max(rain, Math.min(1, intensity * 1.45));
                thunder = Math.max(thunder, Math.min(1, .45 + intensity * .75));
                if (r < 0.82 && s.strength > 0.5) inSupercell = true;
                continue;
            }

            if (s.kind == StormKind.SANDSTORM) {
                double intensity = fall * s.strength;
                pressure -= fall * s.strength * 14;
                double gust = intensity * 46;
                wx += Math.cos(s.spin) * gust;
                wz += Math.sin(s.spin) * gust;
                cloud = Math.max(cloud, Math.min(1, .45 + intensity * .45));
                rain *= 0.05;
                humidity = Math.min(humidity, 0.28);
                if (r < 0.92 && s.strength > 0.4) inHaboobFront = true;
                continue;
            }

            if (s.kind == StormKind.BLIZZARD_FRONT) {
                double intensity = fall * s.strength;
                pressure -= fall * s.strength * 22;
                temp = Math.min(temp, -4.5 - 6.0 * intensity);
                double gust = intensity * 44;
                wx += (-dz * 0.5 + Math.cos(s.spin) * dist * 0.5) / Math.max(1, dist) * gust;
                wz += (dx * 0.5 + Math.sin(s.spin) * dist * 0.5) / Math.max(1, dist) * gust;
                cloud = Math.max(cloud, Math.min(1, .65 + intensity * .4));
                rain = Math.max(rain, Math.min(1, .55 + intensity * .6));
                if (r < 0.92 && s.strength > 0.4) inBlizzardFront = true;
                continue;
            }

            // Hurricane / Tropical Cyclone / Mid-latitude Cyclone
            double eyeWall = s.isHurricane() ? Math.min(1, r / .18) : 1;
            double spiral = .5 + .5 * Math.cos(3 * (Math.atan2(dz, dx) - s.spin) + r * 13);
            double eyewallBoost = s.isHurricane() && r >= 0.115 && r <= 0.34 ? 1.24 : 1.0;
            double intensity = fall * s.strength * eyeWall * (.62 + .38 * spiral) * eyewallBoost;
            pressure -= fall * s.strength * (s.isHurricane() ? 64 : 15);
            double gust = intensity * (s.isHurricane() ? 76 : 28);
            wx += (-dz - .28 * dx) / Math.max(1, dist) * gust;
            wz += (dx - .28 * dz) / Math.max(1, dist) * gust;
            cloud = Math.max(cloud, Math.min(1, .42 + intensity));
            rain = Math.max(rain, Math.min(1, intensity * 1.75));
            thunder = Math.max(thunder, Math.min(1, intensity * .95));
            if (s.isHurricane() && r < .92 && s.strength > .54) {
                tropical = true;
                severe |= s.strength > .90;
                if (r < .115 && s.strength > .90) eye = true;
            }
        }

        double speed = Math.hypot(wx, wz);
        double fog = Field.clamp((humidity - .68) * 2.3 + (marine ? .12 : .08) - speed * .018 - Math.max(0, day) * .21 + .12 * lift, 0, .9);
        Weather type;
        if (eye) {
            type = Weather.HURRICANE_EYE;
            wx *= .14; wz *= .14; rain *= .08; thunder *= .05; cloud *= .38;
        } else if (inTornado) {
            type = Weather.TORNADO;
        } else if (tropical) {
            type = severe ? Weather.HURRICANE : Weather.TROPICAL_STORM;
        } else if (inSupercell) {
            type = Weather.SUPERCELL;
        } else if (inHaboobFront) {
            type = Weather.HABOOB;
        } else if (inBlizzardFront) {
            type = Weather.BLIZZARD;
        } else if (volcanic && (speed > 9 || rain > .25 || p < .45)) {
            type = Weather.ASHFALL;
        } else if (temp < 1 && rain > .14) {
            type = speed > 19 && rain > .42 ? Weather.BLIZZARD : speed > 12 ? Weather.BLOWING_SNOW : Weather.SNOW;
        } else if (temp < 3 && rain > .22) {
            type = day < 0 ? Weather.FREEZING_RAIN : Weather.SLEET;
        } else if (thunder > .50 && temp > 5 && temp < 26 && lift > .04) {
            type = Weather.HAIL;
        } else if (thunder > .36 && wetness < .22 && humidity < .70) {
            type = Weather.DRY_LIGHTNING;
            rain *= .14;
        } else if (speed > 25 && rain > .35 && thunder > .40) {
            type = Weather.DERECHO;
        } else if (speed > 20 && rain > .35) {
            type = Weather.SQUALL;
        } else if (thunder > .30) {
            type = Weather.THUNDERSTORM;
        } else if (wetness > .78 && temp > 24 && rain > .65) {
            type = Weather.MONSOON;
        } else if (rain > .57) {
            type = Weather.STEADY_RAIN;
        } else if (rain > .30) {
            type = Weather.SHOWERS;
        } else if (rain > .10) {
            type = Weather.DRIZZLE;
        } else if (wetness < .24 && speed > 17 && humidity < .55) {
            type = Weather.HABOOB;
        } else if (wetness < .24 && speed > 10 && humidity < .65) {
            type = Weather.DUST;
        } else if (temp >= 34.0 && humidity < .54 && rain < .05) {
            type = Weather.HEATWAVE;
        } else if (fog > .32) {
            type = marine ? Weather.SEA_FOG : Weather.VALLEY_FOG;
        } else if (cloud > .56) {
            type = Weather.BROKEN_CLOUD;
        } else if (cloud > .34) {
            type = Weather.HIGH_CLOUD;
        } else if (night && temp <= 3.0 && cloud < .32) {
            type = Weather.AURORA;
        } else {
            type = Weather.CLEAR;
        }

        // Wind disperses valley fog but suspends sand, snow, ash, and ocean spray.
        fog = switch (type) {
            case BLIZZARD -> Math.max(fog, .72 + .22 * rain);
            case BLOWING_SNOW -> Math.max(fog, .34 + .34 * rain);
            case HABOOB -> Math.max(fog, Math.min(.88, .58 + speed * .012));
            case DUST -> Math.max(fog, Math.min(.74, .25 + speed * .02));
            case ASHFALL -> Math.max(fog, .48);
            case HURRICANE -> Math.max(fog, .24 + .26 * rain);
            case TORNADO -> Math.max(fog, .12 + .12 * rain);
            case SUPERCELL, DERECHO -> Math.max(fog, .20 + .20 * rain);
            case MONSOON, TROPICAL_STORM, SQUALL -> Math.max(fog, .20 + .42 * rain);
            case HEATWAVE -> Math.max(fog, .18);
            case HURRICANE_EYE -> fog * .18;
            default -> fog;
        };
        return new Air(type, temp, humidity, pressure, wx, wz, rain, thunder, cloud, fog);
    }

    private Atmosphere() {}
}
