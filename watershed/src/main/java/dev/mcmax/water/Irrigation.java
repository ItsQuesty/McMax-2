package dev.mcmax.water;

import net.minecraft.block.*;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;

/**
 * Unified Watershed Agricultural & Finite-Water Irrigation Engine.
 * Bridges McMax 2's hydrology, salinity, local weather, and farming systems:
 * - Supports sunken riverbanks/canals (dy = -1), level ditches (dy = 0), raised troughs (dy = +1),
 *   and elevated live aqueducts (dy = +2 when watershed-sustained) for terraced hillside farming.
 * - Classifies every farm plot's exact water source (Alluvial River/Canal, Elevated Aqueduct, Rain-Fed,
 *   Finite Basin, Brackish Estuary, or Saltwater-Blocked) and local climate (temperature / frost / heatwave).
 * - Computes unified crop vigor multipliers for vanilla crops, sugar cane, wild berry bushes, and edible flora.
 * - Supports open-sky rainwater catchment into partially depleted finite farm cisterns and basins.
 */
public final class Irrigation {
    public enum SourceKind {
        DRY("Dry Soil"),
        SALTWATER_BLOCKED("Saltwater (Blocked)"),
        BRACKISH_ESTUARY("Brackish Estuary"),
        FINITE_BASIN("Finite Basin"),
        RAIN_FED("Rain-Fed"),
        RIVER_OR_CANAL("Live River / Canal"),
        AQUEDUCT("Elevated Aqueduct");

        private final String label;
        SourceKind(String label) { this.label = label; }
        public String label() { return label; }
        public boolean isAlluvial() { return this == RIVER_OR_CANAL || this == AQUEDUCT; }
    }

    public record Hydration(int targetMoisture, boolean sustained, BlockPos source,
                            SourceKind kind, int sourceUnits, double celsius) {
        public static final Hydration DRY = new Hydration(0, false, null, SourceKind.DRY, 0, 14.0);

        public Hydration(int targetMoisture, boolean sustained, BlockPos source) {
            this(targetMoisture, sustained, source,
                targetMoisture <= 0 ? SourceKind.DRY : (sustained ? SourceKind.RIVER_OR_CANAL : SourceKind.FINITE_BASIN),
                targetMoisture <= 0 ? 0 : 8, 14.0);
        }

        public boolean wet() { return targetMoisture > 0; }
        public boolean alluvial() { return kind.isAlluvial(); }
    }

    /** Pure hydration calculation for a single freshwater cell at Chebyshev horizontal distance `dist`. */
    public static int moistureFromCell(int units, int horizontalDist, boolean sustained) {
        return moistureFromCell(units, horizontalDist, sustained, Salinity.WaterType.FRESHWATER, 0);
    }

    /** Pure hydration calculation accounting for water salinity (marine saltwater cannot hydrate crops). */
    public static int moistureFromCell(int units, int horizontalDist, boolean sustained, Salinity.WaterType salinity) {
        return moistureFromCell(units, horizontalDist, sustained, salinity, 0);
    }

    /**
     * Pure hydration calculation accounting for depth (`units`), horizontal distance, sustained watershed feed,
     * water salinity, and vertical offset (`dy = waterY - farmlandY`).
     * - Sustained rivers/canals/aqueducts hydrate across `dy in [-1..+1]` and overhead terraced aqueducts at `dy == +2`.
     * - Isolated finite puddles/cisterns hydrate across `dy in [-1..+1]` (shallow 1..3/8 puddles reach 2 blocks).
     * - Marine saltwater (35 PSU) NEVER hydrates crops; brackish estuaries cap moisture at 3/7.
     */
    public static int moistureFromCell(int units, int horizontalDist, boolean sustained,
                                       Salinity.WaterType salinity, int dy) {
        if (units <= 0 || horizontalDist > 4 || salinity == Salinity.WaterType.SALTWATER) return 0;
        if (dy < -1 || dy > 2) return 0;
        if (dy == 2 && !sustained) return 0; // Only live overhead aqueducts drip-irrigate terraces 2 blocks below
        int base;
        if (sustained || units >= 4) base = 7;
        else if (horizontalDist <= 2) base = Math.min(7, 2 + units);
        else base = 0;
        if (salinity == Salinity.WaterType.BRACKISH) return Math.min(3, base);
        return base;
    }

    /**
     * Unified hydrological & climatic crop growth multiplier:
     * - Live Alluvial River/Canal/Aqueduct water grants a +35% vigor surge (mineral-rich flowing supply).
     * - Local Watershed Rain grants a +20% vigor boost.
     * - Brackish estuaries slow standard crops (0.55x) but nourish salt-tolerant coastal/marsh plants (1.25x).
     * - Hard Freeze (<= -4°C under open sky without torch/lantern warmth) slows tender crops (0.35x);
     *   glass greenhouses (`!skyVisible`), warm light (`blockLight >= 10`), and boreal hardy crops resist frost!
     * - Extreme Heatwave (>= 34°C) stresses un-sustained standard crops (0.65x), while xerophytes thrive (1.30x)
     *   and live canal/aqueduct irrigation shields standard crops completely!
     */
    public static float cropGrowthMultiplier(SourceKind kind, int moisture, double celsius,
                                             boolean skyVisible, int blockLight,
                                             boolean frostHardy, boolean aridAdapted, boolean brackishTolerant) {
        float waterFactor;
        switch (kind) {
            case RIVER_OR_CANAL, AQUEDUCT -> waterFactor = moisture >= 5 ? 1.35f : 1.15f;
            case RAIN_FED -> waterFactor = 1.20f;
            case FINITE_BASIN -> waterFactor = moisture >= 6 ? 1.00f : (0.72f + moisture * 0.045f);
            case BRACKISH_ESTUARY -> waterFactor = brackishTolerant ? 1.25f : 0.55f;
            case SALTWATER_BLOCKED -> waterFactor = aridAdapted ? 0.60f : 0.25f;
            default -> waterFactor = aridAdapted ? 0.95f : (moisture >= 4 ? 0.85f : 0.50f);
        }

        float climateFactor = 1.0f;
        if (celsius <= -4.0 && !frostHardy) {
            boolean sheltered = !skyVisible || blockLight >= 10;
            climateFactor = sheltered ? 0.95f : (celsius <= -12.0 ? 0.25f : 0.40f);
        } else if (celsius >= 34.0) {
            if (aridAdapted) {
                climateFactor = 1.30f;
            } else if (kind.isAlluvial() || kind == SourceKind.RAIN_FED) {
                climateFactor = 1.05f; // Continuous canal/aqueduct water cools and shields desert farms!
            } else {
                climateFactor = 0.65f;
            }
        } else if (aridAdapted && celsius >= 20.0) {
            climateFactor = 1.15f;
        }
        return Math.clamp(waterFactor * climateFactor, 0.20f, 1.65f);
    }

    public static boolean hasFiniteWaterNearby(WorldView world, BlockPos farmlandPos) {
        WaterRuntime runtime = world instanceof ServerWorld sw ? WatershedMod.runtime(sw) : null;
        int maxDy = runtime != null ? 2 : 1;
        for (BlockPos probe : BlockPos.iterate(farmlandPos.add(-4, -1, -4), farmlandPos.add(4, maxDy, 4))) {
            var fluid = world.getFluidState(probe);
            if (!fluid.isIn(FluidTags.WATER)) continue;
            BlockState bs = world.getBlockState(probe);
            int u = bs.isOf(Blocks.WATER) ? FiniteWater.units(bs) : 8;
            int dy = probe.getY() - farmlandPos.getY();
            boolean sustained = runtime != null && runtime.isSustainedWater(probe);
            int dist = Math.max(Math.abs(probe.getX() - farmlandPos.getX()), Math.abs(probe.getZ() - farmlandPos.getZ()));
            if (moistureFromCell(u, dist, sustained, Salinity.classify(world, probe), dy) > 0) return true;
        }
        return false;
    }

    public static Hydration evaluate(ServerWorld world, BlockPos farmlandPos) {
        var runtime = WatershedMod.runtime(world);
        double celsius = 14.0;
        boolean localRain = world.hasRain(farmlandPos.up());
        if (runtime != null) {
            var weather = runtime.weatherAtChunk(farmlandPos.getX(), farmlandPos.getZ());
            celsius = weather.celsius();
            if (!localRain && world.isSkyVisible(farmlandPos.up()) && weather.runoff() > 0.24 && celsius > 0.5) {
                localRain = true;
            }
        }

        int bestMoisture = 0;
        boolean bestSustained = false;
        BlockPos bestSource = null;
        SourceKind bestKind = SourceKind.DRY;
        int bestUnits = 0;
        int bestDistSq = Integer.MAX_VALUE;
        boolean sawSaltwater = false;

        for (BlockPos probe : BlockPos.iterate(farmlandPos.add(-4, -1, -4), farmlandPos.add(4, 2, 4))) {
            var fluid = world.getFluidState(probe);
            if (!fluid.isIn(FluidTags.WATER)) continue;
            BlockState bs = world.getBlockState(probe);
            int units = bs.isOf(Blocks.WATER) ? FiniteWater.units(bs) : 8;
            if (units <= 0) continue;
            int dy = probe.getY() - farmlandPos.getY();
            boolean sustained = runtime != null && runtime.isSustainedWater(probe);
            var salinity = Salinity.classify(world, probe);
            if (salinity == Salinity.WaterType.SALTWATER) {
                if (dy <= 1) sawSaltwater = true;
                continue;
            }
            int dx = probe.getX() - farmlandPos.getX(), dz = probe.getZ() - farmlandPos.getZ();
            int dist = Math.max(Math.abs(dx), Math.abs(dz));
            int moisture = moistureFromCell(units, dist, sustained, salinity, dy);
            if (moisture <= 0) continue;

            SourceKind kind;
            if (salinity == Salinity.WaterType.BRACKISH) {
                kind = SourceKind.BRACKISH_ESTUARY;
            } else if (sustained) {
                kind = (dy >= 1 && runtime != null && runtime.hasFreshCanalAt(probe))
                    ? SourceKind.AQUEDUCT : SourceKind.RIVER_OR_CANAL;
            } else {
                kind = SourceKind.FINITE_BASIN;
            }

            int distSq = dx * dx + dz * dz + dy * dy;
            // Prefer sustained alluvial rivers/aqueducts first, then higher moisture, then closer source.
            boolean better = (sustained && !bestSustained)
                || (sustained == bestSustained && moisture > bestMoisture)
                || (sustained == bestSustained && moisture == bestMoisture && distSq < bestDistSq);
            if (better) {
                bestMoisture = moisture;
                bestSustained = sustained;
                bestSource = probe.toImmutable();
                bestKind = kind;
                bestUnits = units;
                bestDistSq = distSq;
                if (bestSustained && bestMoisture == 7 && kind.isAlluvial()) break;
            }
        }

        // Keep live alluvial supply as primary source even during rain so farmers keep the +35% alluvial bonus;
        // otherwise rain hydrates dry, brackish, or finite-basin soil cleanly to 7/7!
        if (localRain && (!bestSustained || bestMoisture < 7)) {
            return new Hydration(7, true, bestSource, SourceKind.RAIN_FED, 8, celsius);
        }
        if (bestMoisture > 0) {
            return new Hydration(bestMoisture, bestSustained, bestSource, bestKind, bestUnits, celsius);
        }
        return sawSaltwater
            ? new Hydration(0, false, null, SourceKind.SALTWATER_BLOCKED, 0, celsius)
            : new Hydration(0, false, null, SourceKind.DRY, 0, celsius);
    }

    /**
     * Open-sky rainwater catchment: during active rain, gently replenishes a nearby partially depleted
     * isolated finite water basin (+1/8 unit up to 8/8) so rainstorms refill cisterns & ditches naturally.
     */
    public static boolean tryCatchRainwater(ServerWorld world, BlockPos centerPos) {
        var runtime = WatershedMod.runtime(world);
        if (runtime == null) return false;
        for (BlockPos probe : BlockPos.iterate(centerPos.add(-4, -1, -4), centerPos.add(4, 1, 4))) {
            BlockState bs = world.getBlockState(probe);
            if (!bs.isOf(Blocks.WATER)) continue;
            int u = FiniteWater.units(bs);
            if (u <= 0 || u >= 8) continue;
            if (runtime.isSustainedWater(probe) || Salinity.isSaltwater(world, probe)) continue;
            if (!world.isSkyVisible(probe.up())) continue;
            BlockPos target = probe.toImmutable();
            runtime.runInternal(() -> FiniteWater.set(world, target, u, u + 1));
            return true;
        }
        return false;
    }

    /**
     * Hand-watering dry or partial farmland with a freshwater bottle: immediately hydrates a 3x3 patch
     * around `centerFarm` to moisture 7/7 and returns how many farmland blocks were moistened.
     */
    public static int waterPatchWithFreshBottle(ServerWorld world, BlockPos centerFarm) {
        int hydrated = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = centerFarm.add(dx, 0, dz);
                BlockState s = world.getBlockState(p);
                if (s.isOf(Blocks.FARMLAND) && s.get(FarmlandBlock.MOISTURE) < 7) {
                    world.setBlockState(p, s.with(FarmlandBlock.MOISTURE, 7), Block.NOTIFY_LISTENERS);
                    hydrated++;
                }
            }
        }
        return hydrated;
    }

    /**
     * Called when a Sluice Gate opens: immediately refreshes nearby dry farmland blocks within 4 blocks
     * so farmers see instant hydraulic response when releasing water down an irrigation ditch!
     */
    public static int pulseSluiceIrrigation(ServerWorld world, BlockPos sluicePos) {
        int refreshed = 0;
        for (BlockPos probe : BlockPos.iterate(sluicePos.add(-4, -2, -4), sluicePos.add(4, 1, 4))) {
            BlockState s = world.getBlockState(probe);
            if (!s.isOf(Blocks.FARMLAND)) continue;
            int cur = s.get(FarmlandBlock.MOISTURE);
            if (cur >= 7) continue;
            var h = evaluate(world, probe);
            if (h.wet() && h.targetMoisture() > cur) {
                world.setBlockState(probe, s.with(FarmlandBlock.MOISTURE, h.targetMoisture()), Block.NOTIFY_LISTENERS);
                refreshed++;
            }
        }
        return refreshed;
    }

    /** True when the block at `pos` has freshwater or brackish water (not marine saltwater) suitable for Sugar Cane. */
    public static boolean supportsSugarCaneWater(WorldView world, BlockPos pos) {
        BlockState below = world.getBlockState(pos.down());
        if (below.isOf(Blocks.FARMLAND) && below.get(FarmlandBlock.MOISTURE) >= 4) return true;
        WaterRuntime runtime = world instanceof ServerWorld sw ? WatershedMod.runtime(sw) : null;
        for (BlockPos side : new BlockPos[]{pos.down().north(), pos.down().south(), pos.down().east(), pos.down().west()}) {
            var fluid = world.getFluidState(side);
            if (fluid.isIn(FluidTags.WATER)) {
                if (Salinity.classify(world, side) != Salinity.WaterType.SALTWATER) return true;
            }
            if (world.getBlockState(side).isOf(Blocks.FROSTED_ICE)) return true;
        }
        // Also allow roots within 2 blocks of a live freshwater river/canal/aqueduct at dy = -1..0
        if (runtime != null) {
            for (BlockPos probe : BlockPos.iterate(pos.add(-2, -1, -2), pos.add(2, 0, 2))) {
                if (!world.getFluidState(probe).isIn(FluidTags.WATER)) continue;
                if (Salinity.classify(world, probe) == Salinity.WaterType.SALTWATER) continue;
                if (runtime.isSustainedWater(probe)) return true;
            }
        }
        return false;
    }

    private Irrigation() {}
}
