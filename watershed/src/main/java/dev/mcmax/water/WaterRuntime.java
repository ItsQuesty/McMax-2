package dev.mcmax.water;

import java.util.*;
import java.util.concurrent.*;
import net.minecraft.block.*;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.WaterFluid;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.LoggerFactory;

final class WaterRuntime {
    private static final int MAX_FLUID_STEPS_PER_TICK = 512;
    private static final int MIN_GUARANTEED_FLUID_STEPS = 128;
    private static final long MAX_FLUID_NANOS_PER_TICK = 1_500_000L; // 1.5 ms soft frame budget

    final WatershedLandscape land;
    private final ServerWorld world;
    private final WaterworksState state;
    private final Set<Long> loaded = new HashSet<>();
    private final LinkedHashSet<Long> reconcile = new LinkedHashSet<>();
    private final Map<Long, Set<Long>> managedColumns = new HashMap<>();
    private final Map<Long, Set<Long>> edgeChunks = new HashMap<>();
    private final Map<BlockPos, Boolean> edits = new LinkedHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mcmax-watershed");
        t.setDaemon(true);
        return t;
    });
    private Hydraulics.Solution solution = Hydraulics.Solution.EMPTY;
    private record Update(Hydraulics.Solution routing, Hydraulics.CanalPlan canals) {}
    private CompletableFuture<Update> pending;
    private final LinkedHashSet<Long> canalWork = new LinkedHashSet<>();
    private final Map<Long, Integer> managedChunks = new HashMap<>();
    private Set<Long> affectedCells = Set.of();
    private boolean dirty = true;
    private boolean internalUpdate;
    private long revision, submitted, fluidTick = Long.MIN_VALUE, fluidTickStartNanos;
    private long cutsVersion, submittedCuts, routedCuts = -1;
    private Hydraulics.CanalPlan canals = Hydraulics.CanalPlan.EMPTY;
    private int fluidSteps, scan;
    // A cursor per loaded chunk lets old saves and freshly generated terrain share the same wake-up pass.
    private final LinkedHashMap<Long, Integer> waterScans = new LinkedHashMap<>();
    // Already-scanned neighbor chunks only need their 1-block facing border checked when an adjacent chunk loads.
    private final LinkedHashMap<Long, Integer> borderScans = new LinkedHashMap<>();
    private long scanTarget, lastScanTick = Long.MIN_VALUE;
    private boolean hasScanTarget;
    private ChunkPos lastWaterwork;

    // Main-thread reusable scratch objects & per-tick weather chunk cache.
    private final BlockPos.Mutable scratchPos = new BlockPos.Mutable();
    private long weatherTick = Long.MIN_VALUE;
    private long weatherChunkKey = Long.MIN_VALUE;
    private WatershedMod.Forcing cachedWeather = WatershedMod.Forcing.CALM;
    private final Map<UUID, Long> lastHintTick = new HashMap<>();
    private final Set<Long> notifiedFullDams = new HashSet<>();
    private BlockPos lastEditedPos;

    boolean isInternalUpdate() { return internalUpdate; }

    void runInternal(Runnable action) {
        boolean prev = internalUpdate;
        internalUpdate = true;
        try {
            action.run();
        } finally {
            internalUpdate = prev;
        }
    }

    /** True if this block seals water (solid full block or closed sluice gate). */
    static boolean blocksWater(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || state.isOf(Blocks.WATER)) return false;
        if (state.getBlock() instanceof SluiceGateBlock) return !state.get(SluiceGateBlock.OPEN);
        return state.isSolidBlock(world, pos);
    }

    /** True if water can freely occupy this block space (air, water, or open sluice gate). */
    static boolean openForWater(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || state.isOf(Blocks.WATER)) return true;
        if (state.getBlock() instanceof SluiceGateBlock) return state.get(SluiceGateBlock.OPEN);
        return state.getCollisionShape(world, pos).isEmpty();
    }

    /** Called by WorldBlockChangeMixin so pistons, sluice gates, dispensers, TNT and falling blocks update waterworks. */
    void onWorldBlockChanged(BlockPos pos, BlockState oldState, BlockState newState) {
        if (internalUpdate) return;
        boolean oldWater = oldState.isOf(Blocks.WATER);
        boolean newWater = newState.isOf(Blocks.WATER);
        boolean oldOpen = oldState.isAir() || oldWater
            || (oldState.getBlock() instanceof SluiceGateBlock && oldState.get(SluiceGateBlock.OPEN))
            || oldState.getCollisionShape(world, pos).isEmpty();
        boolean newOpen = newState.isAir() || newWater
            || (newState.getBlock() instanceof SluiceGateBlock && newState.get(SluiceGateBlock.OPEN))
            || newState.getCollisionShape(world, pos).isEmpty();
        if (oldOpen == newOpen && oldWater == newWater) return;

        // Opening a space next to water immediately wakes adjacent finite water.
        if (newOpen && !oldOpen) {
            wakeAdjacentWater(pos);
        }
        queueEdit(pos, newOpen && !oldOpen);
    }

    void wakeAdjacentWater(BlockPos pos) {
        var scheduler = world.getFluidTickScheduler();
        BlockPos.Mutable q = new BlockPos.Mutable();
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        for (Direction d : Direction.values()) {
            int qx = px + d.getOffsetX(), qy = py + d.getOffsetY(), qz = pz + d.getOffsetZ();
            if (!loaded.contains(ChunkPos.toLong(qx >> 4, qz >> 4))) continue;
            q.set(qx, qy, qz);
            var fluid = world.getFluidState(q);
            if (fluid.getFluid() instanceof WaterFluid && !scheduler.isQueued(q, fluid.getFluid())) {
                world.scheduleFluidTick(q.toImmutable(), fluid.getFluid(), 1);
            }
        }
    }

    void requestChannelReplenish(long col) {
        if (canals.levels().containsKey(col)) canalWork.add(col);
    }

    boolean hasFreshCanalAt(BlockPos pos) {
        Integer canalLevel = canals.levels().get(Field.key(pos.getX(), pos.getZ()));
        return canalLevel != null && pos.getY() <= canalLevel;
    }

    /**
     * True when scooping a bucket at `pos` should draw cleanly from a live watershed body
     * (ocean, active river/lake surface, impounded reservoir, or connected canal/aqueduct)
     * without leaving permanent stepped holes across open water.
     */
    boolean canDrawSustainedBucket(BlockPos pos, int here) {
        if (here <= 0 || !isSustainedWater(pos)) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (y <= RiverNetwork.SEA && land.ground(x, z).y() <= RiverNetwork.SEA) return true;
        long col = Field.key(x, z);
        Integer canalLevel = canals.levels().get(col);
        if (canalLevel != null && y <= canalLevel) return true;
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockPos n = pos.offset(d);
            if (!world.getChunkManager().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue;
            if (world.getFluidState(n).isIn(FluidTags.WATER)) return true;
        }
        return y > world.getBottomY() && world.getFluidState(pos.down()).isIn(FluidTags.WATER);
    }

    Text describeSluiceToggle(BlockPos pos, boolean open, boolean waterlogged) {
        int x = pos.getX(), z = pos.getZ();
        long col = Field.key(x, z);
        Integer canalStage = canals.levels().get(col);
        if (canalStage == null) {
            for (int d = 0; d < 4 && canalStage == null; d++) {
                canalStage = canals.levels().get(Field.key(x + Hydraulics.EAST[d], z + Hydraulics.SOUTH[d]));
            }
        }
        var w = land.rivers().sample(x, z, land.ground(x, z).y());
        Integer pool = w.kind() == RiverNetwork.Kind.DRY ? null : solution.pools().get(w.reach());
        int head = pool != null ? pool : (canalStage != null ? canalStage : (w.wet() ? w.level() : Integer.MIN_VALUE));
        if (open) {
            String detail = head != Integer.MIN_VALUE
                ? "Passing flow (head Y " + head + ")"
                : (waterlogged ? "Passing water" : "Open for water");
            return Text.literal("Sluice Gate: OPEN — " + detail).formatted(Formatting.AQUA);
        } else {
            String detail = head != Integer.MIN_VALUE
                ? "Sealing channel (holding head Y " + head + ")"
                : "Channel sealed";
            return Text.literal("Sluice Gate: CLOSED — " + detail).formatted(Formatting.GOLD);
        }
    }

    private void notifyBuildersNear(BlockPos origin, Text message, boolean allowRepeat) {
        if (origin == null || world.getPlayers().isEmpty()) return;
        long now = world.getTime();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) continue;
            if (player.squaredDistanceTo(origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5) > 40.0 * 40.0) continue;
            long prev = lastHintTick.getOrDefault(player.getUuid(), -100L);
            if (!allowRepeat && now - prev < 15L) continue;
            lastHintTick.put(player.getUuid(), now);
            player.sendMessage(message, true);
        }
    }

    /** Plain-English inspection summary for `/watershed`, complementing the telemetry report. */
    Text friendlySummary(ServerPlayerEntity player) {
        BlockPos targetPos = player.getBlockPos();
        if (player != null) {
            BlockHitResult hit = FiniteWater.raycastWater(world, player);
            if (hit.getType() == HitResult.Type.BLOCK) {
                targetPos = hit.getBlockPos();
            }
        }
        int x = targetPos.getX(), y = targetPos.getY(), z = targetPos.getZ();
        BlockState bs = world.getBlockState(targetPos);
        int u = FiniteWater.units(bs);
        MutableText out = Text.literal("Watershed Inspector ").formatted(Formatting.AQUA)
            .append(Text.literal("(" + x + ", " + y + ", " + z + ")\n").formatted(Formatting.GRAY));

        if (u > 0) {
            boolean sustained = isSustainedWater(targetPos);
            var sal = Salinity.classify(world, targetPos);
            out.append(Text.literal("• Water here: ").formatted(Formatting.WHITE))
                .append(Text.literal(u + "/8 units").formatted(u == 8 ? Formatting.AQUA : Formatting.YELLOW))
                .append(Text.literal(" · " + sal.label() + " · "
                    + (sustained ? "Live watershed supply (self-replenishing)" : "Isolated finite water")).formatted(Formatting.GRAY))
                .append(Text.literal("\n"));
            if (!sustained && u < 8) {
                out.append(Text.literal("  Tip: Empty Bucket gathers 8/8 from nearby connected puddles; Sneak + Use mops up < 8/8 spills.\n")
                    .formatted(Formatting.DARK_AQUA));
            }
        } else if (bs.getBlock() instanceof SluiceGateBlock) {
            boolean open = bs.get(SluiceGateBlock.OPEN);
            out.append(Text.literal("• Block: Hydraulic Sluice Gate — " + (open ? "OPEN (passing water)" : "CLOSED (waterproof seal)") + "\n")
                .formatted(open ? Formatting.AQUA : Formatting.GOLD));
        }

        long col = Field.key(x, z);
        Integer stage = canals.levels().get(col);
        Integer packedConduit = state.conduits.get(col);
        Integer cutFloor = state.cuts.get(col);
        if (packedConduit != null) {
            int cFloor = WaterworksState.conduitFloor(packedConduit);
            int cRim = WaterworksState.conduitRim(packedConduit);
            if (stage != null) {
                out.append(Text.literal("• Channel: Active Aqueduct/Trough (floor Y " + cFloor + ", walls to Y " + cRim + ", flowing at Y " + stage + ")\n")
                    .formatted(Formatting.GREEN));
            } else {
                String why = diagnoseDryColumn(x, z, cFloor);
                out.append(Text.literal("• Channel: Dry Aqueduct/Trough (floor Y " + cFloor + ", walls to Y " + cRim + ") — " + why + "\n")
                    .formatted(Formatting.YELLOW));
            }
        } else if (cutFloor != null) {
            if (stage != null) {
                out.append(Text.literal("• Channel: Active Dug Canal (bed Y " + cutFloor + ", flowing at Y " + stage + ")\n")
                    .formatted(Formatting.GREEN));
            } else {
                String why = diagnoseDryColumn(x, z, cutFloor);
                out.append(Text.literal("• Channel: Dry Dug Trench (bed Y " + cutFloor + ") — " + why + "\n")
                    .formatted(Formatting.YELLOW));
            }
        }

        var river = land.rivers().sample(x, z, land.ground(x, z).y());
        if (river.kind() != RiverNetwork.Kind.DRY) {
            String regimeLabel = switch (river.regime()) {
                case WATERFALL -> "Waterfall";
                case PLUNGE_POOL -> "Plunge Pool";
                case CASCADE -> "Mountain Cascade";
                case RAPIDS -> "Whitewater Rapids";
                case GLIDE -> river.kind() == RiverNetwork.Kind.RIVER ? "Rushing River" : "Flowing Stream";
                case TRANQUIL -> "Tranquil Stream";
                case STILL -> river.kind() == RiverNetwork.Kind.LAKE ? "Standing Lake" : "Calm Reach";
            };
            out.append(Text.literal("• Watershed: ").formatted(Formatting.WHITE))
                .append(Text.literal(regimeLabel + String.format(" (width ~%.0f, current %.2f)\n",
                    river.width() * 2.0, river.current())).formatted(Formatting.AQUA));
            var gate = solution.gates().get(river.reach());
            if (gate != null) {
                int base = gate.dam().base() == Integer.MIN_VALUE ? river.level() : gate.dam().base();
                int crestY = gate.dam().crest();
                int head = solution.pools().getOrDefault(river.reach(), base);
                int pct = Math.clamp((int) Math.round(100.0 * Math.max(0, head - base) / Math.max(1, crestY - base)), 0, 100);
                out.append(Text.literal("• Dam Reservoir: ").formatted(Formatting.WHITE))
                    .append(Text.literal("Head Y " + head + " / Crest Y " + crestY + " (" + pct + "% · "
                        + (gate.filling() ? "Impounding" : "Full & spilling over crest") + ")\n")
                        .formatted(gate.filling() ? Formatting.AQUA : Formatting.GREEN));
            }
        }

        BlockPos farmPos = bs.isOf(Blocks.FARMLAND) ? targetPos
            : world.getBlockState(player != null ? player.getBlockPos() : targetPos).isOf(Blocks.FARMLAND) ? player.getBlockPos()
            : world.getBlockState((player != null ? player.getBlockPos() : targetPos).down()).isOf(Blocks.FARMLAND)
                ? (player != null ? player.getBlockPos() : targetPos).down() : null;
        if (farmPos != null) {
            out.append(Text.literal("• ").formatted(Formatting.WHITE)).append(describeFarmland(farmPos)).append(Text.literal("\n"));
        }

        out.append(Text.literal("• Telemetry: " + report(x, y, z)).formatted(Formatting.DARK_GRAY));
        return out;
    }

    Text describeFarmland(BlockPos farmPos) {
        BlockState fs = world.getBlockState(farmPos);
        int moisture = fs.isOf(Blocks.FARMLAND) ? fs.get(FarmlandBlock.MOISTURE) : 0;
        var hydration = Irrigation.evaluate(world, farmPos);
        int tempC = (int) Math.round(hydration.celsius());
        boolean skyVisible = world.isSkyVisible(farmPos.up());
        int blockLight = world.getLightLevel(net.minecraft.world.LightType.BLOCK, farmPos.up());
        float mult = Irrigation.cropGrowthMultiplier(
            hydration.kind(), Math.max(moisture, hydration.targetMoisture()), hydration.celsius(),
            skyVisible, blockLight, false, false, false);
        String climateNote = "";
        if (hydration.celsius() <= -4.0) {
            climateNote = (!skyVisible || blockLight >= 10)
                ? " · " + tempC + "°C (Sheltered)" : " · " + tempC + "°C Frost Slowdown (add glass/torch)";
        } else if (hydration.celsius() >= 34.0) {
            climateNote = hydration.alluvial()
                ? " · " + tempC + "°C (Canal Cooled)" : " · " + tempC + "°C Heatwave (high evap)";
        } else {
            climateNote = " · " + tempC + "°C";
        }

        return switch (hydration.kind()) {
            case RIVER_OR_CANAL, AQUEDUCT -> Text.literal(
                String.format("Soil %d/7 · %s (+%d%% Alluvial Growth)%s",
                    moisture, hydration.kind().label(), Math.round((mult - 1.0f) * 100f), climateNote))
                .formatted(Formatting.AQUA);
            case RAIN_FED -> Text.literal(
                String.format("Soil %d/7 · Rain-Fed (+%d%% Shower Boost)%s",
                    moisture, Math.max(0, Math.round((mult - 1.0f) * 100f)), climateNote))
                .formatted(Formatting.AQUA);
            case FINITE_BASIN -> Text.literal(
                String.format("Soil %d/7 · Finite Basin (%d/8 units left · refills in rain)%s",
                    moisture, hydration.sourceUnits(), climateNote))
                .formatted(Formatting.GREEN);
            case BRACKISH_ESTUARY -> Text.literal(
                String.format("Soil %d/7 · Brackish Estuary (max 3/7 · great for cane/cranberries)%s",
                    moisture, climateNote))
                .formatted(Formatting.YELLOW);
            case SALTWATER_BLOCKED -> Text.literal(
                String.format("Soil %d/7 · Dry — Ocean saltwater blocked! Route river, canal, or rain cistern%s",
                    moisture, climateNote))
                .formatted(Formatting.GOLD);
            default -> Text.literal(
                String.format("Soil %d/7 · Dry — Route freshwater within 4 blocks (or water with a Water Bottle)%s",
                    moisture, climateNote))
                .formatted(Formatting.YELLOW);
        };
    }

    boolean hasSaltwaterNearFarmland(BlockPos farmlandPos) {
        for (BlockPos probe : BlockPos.iterate(farmlandPos.add(-4, -1, -4), farmlandPos.add(4, 1, 4))) {
            if (!world.getFluidState(probe).isIn(FluidTags.WATER)) continue;
            if (Salinity.classify(world, probe) == Salinity.WaterType.SALTWATER) return true;
        }
        return false;
    }

    private String diagnoseDryColumn(int x, int z, int floorY) {
        int bestWater = Integer.MIN_VALUE;
        boolean gated = false;
        for (int r = 1; r <= 3; r++) {
            for (int d = 0; d < 4; d++) {
                int nx = x + Hydraulics.EAST[d] * r, nz = z + Hydraulics.SOUTH[d] * r;
                if (!world.getChunkManager().isChunkLoaded(nx >> 4, nz >> 4)) continue;
                BlockState adj = world.getBlockState(scratchPos.set(nx, floorY, nz));
                if (adj.getBlock() instanceof SluiceGateBlock && !adj.get(SluiceGateBlock.OPEN)) {
                    gated = true;
                }
                var sup = Hydraulics.supply(land.rivers(), nx, nz, solution.pools());
                if (sup.wet()) bestWater = Math.max(bestWater, sup.level());
            }
        }
        if (gated) return "Closed Sluice Gate is holding back flow";
        if (bestWater != Integer.MIN_VALUE && floorY > bestWater) {
            return "Floor (Y " + floorY + ") is above nearby waterline (Y " + bestWater + "); dig deeper or dam the river";
        }
        return "Not yet connected to a river, lake, or reservoir intake at or above Y " + floorY;
    }

    /** True if the block at pos is part of a continuously fed river, lake, ocean, canal, aqueduct, or dam reservoir. */
    boolean isSustainedWater(BlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        var g = land.ground(x, z);
        if (y <= RiverNetwork.SEA && g.y() <= RiverNetwork.SEA) return true;
        long col = Field.key(x, z);
        Integer canalLevel = canals.levels().get(col);
        if (canalLevel != null && y <= canalLevel) return true;
        var w = land.rivers().sample(x, z, g.y());
        if (w.wet() && y <= w.level()) return true;
        if (w.kind() != RiverNetwork.Kind.DRY) {
            Integer pool = solution.pools().get(w.reach());
            if (pool != null && y <= pool) return true;
        }
        return false;
    }

    WatershedMod.Forcing weatherAtChunk(int x, int z) {
        long tick = world.getTime();
        long key = ChunkPos.toLong(x >> 4, z >> 4);
        if (tick == weatherTick && key == weatherChunkKey) return cachedWeather;
        weatherTick = tick;
        weatherChunkKey = key;
        cachedWeather = WatershedMod.weather.at(world, (x & -16) + 8, (z & -16) + 8);
        return cachedWeather;
    }

    private void wakeLoadedWater() {
        if (world.getPlayers().isEmpty() || lastScanTick == world.getTime()) return;
        lastScanTick = world.getTime();
        if (world.getTime() % 40 == 0) {
            for (var player : world.getPlayers()) {
                waterScans.putIfAbsent(player.getChunkPos().toLong(), -1);
                // Open-sky local Watershed rain fills nearby rain-barrel Cauldrons with freshwater!
                var wForcing = weatherAtChunk(player.getBlockX(), player.getBlockZ());
                if (wForcing.runoff() > 0.24 && wForcing.celsius() > 0.5) {
                    var rng = world.random;
                    int rx = player.getBlockX() + rng.nextInt(25) - 12;
                    int rz = player.getBlockZ() + rng.nextInt(25) - 12;
                    if (world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) {
                        int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, rx, rz) - 1;
                        scratchPos.set(rx, topY, rz);
                        BlockState topState = world.getBlockState(scratchPos);
                        if (topState.isOf(Blocks.CAULDRON)) {
                            world.setBlockState(scratchPos.toImmutable(),
                                Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, 1), Block.NOTIFY_ALL);
                        } else if (topState.isOf(Blocks.WATER_CAULDRON)) {
                            int lvl = topState.get(LeveledCauldronBlock.LEVEL);
                            if (lvl < 3) {
                                world.setBlockState(scratchPos.toImmutable(),
                                    topState.with(LeveledCauldronBlock.LEVEL, lvl + 1), Block.NOTIFY_ALL);
                            }
                        }
                    }
                }
            }
        }
        processBorderScans();
        if (waterScans.isEmpty()) return;
        if (!hasScanTarget || !waterScans.containsKey(scanTarget)) {
            long best = Long.MAX_VALUE;
            var players = world.getPlayers();
            for (long key : waterScans.keySet()) {
                int kx = ChunkPos.getPackedX(key), kz = ChunkPos.getPackedZ(key);
                for (int i = 0; i < players.size(); i++) {
                    var pos = players.get(i).getChunkPos();
                    long dx = kx - pos.x, dz = kz - pos.z;
                    long distance = dx * dx + dz * dz;
                    if (distance < best) { best = distance; scanTarget = key; }
                }
                if (best == 0) break;
            }
            hasScanTarget = true;
        }
        int cx = ChunkPos.getPackedX(scanTarget), cz = ChunkPos.getPackedZ(scanTarget);
        var manager = world.getChunkManager();
        WorldChunk chunk = manager.isChunkLoaded(cx, cz) ? manager.getWorldChunk(cx, cz) : null;
        if (chunk == null) { waterScans.remove(scanTarget); hasScanTarget = false; return; }
        ChunkSection[] sections = chunk.getSectionArray();
        int cursor = waterScans.get(scanTarget);
        if (cursor < 0) cursor = sections.length - 1;

        WorldChunk northChunk = manager.isChunkLoaded(cx, cz - 1) ? manager.getWorldChunk(cx, cz - 1) : null;
        WorldChunk southChunk = manager.isChunkLoaded(cx, cz + 1) ? manager.getWorldChunk(cx, cz + 1) : null;
        WorldChunk westChunk = manager.isChunkLoaded(cx - 1, cz) ? manager.getWorldChunk(cx - 1, cz) : null;
        WorldChunk eastChunk = manager.isChunkLoaded(cx + 1, cz) ? manager.getWorldChunk(cx + 1, cz) : null;

        int inspected = 0;
        var scheduler = world.getFluidTickScheduler();
        int bottomY = world.getBottomY();
        int baseX = cx << 4, baseZ = cz << 4;

        while (cursor >= 0 && inspected < 2) {
            int secIdx = cursor--;
            ChunkSection section = sections[secIdx];
            if (section.isEmpty() || !section.hasAny(block -> block.isOf(Blocks.WATER))) continue;
            inspected++;
            int baseY = bottomY + (secIdx << 4);
            ChunkSection belowSec = secIdx > 0 ? sections[secIdx - 1] : null;
            ChunkSection northSec = northChunk != null ? northChunk.getSectionArray()[secIdx] : null;
            ChunkSection southSec = southChunk != null ? southChunk.getSectionArray()[secIdx] : null;
            ChunkSection westSec = westChunk != null ? westChunk.getSectionArray()[secIdx] : null;
            ChunkSection eastSec = eastChunk != null ? eastChunk.getSectionArray()[secIdx] : null;

            boolean uniformFullWater = !section.hasAny(state -> !state.isOf(Blocks.WATER) || state.get(FluidBlock.LEVEL) != 0);
            if (uniformFullWater) {
                boolean belowFull = belowSec != null && !belowSec.hasAny(state -> !state.isOf(Blocks.WATER) || state.get(FluidBlock.LEVEL) != 0);
                if (!belowFull && belowSec != null) {
                    for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        int below = FiniteWater.units(belowSec.getBlockState(x, 15, z));
                        if (below >= 0 && below < 8) {
                            scheduleIfWorthy(baseX + x, baseY, baseZ + z, section.getFluidState(x, 0, z).getFluid(), below, scheduler);
                        }
                    }
                }
                scanUniformFace(northSec, baseX, baseY, baseZ, 0, 15, true, section, scheduler);
                scanUniformFace(southSec, baseX, baseY, baseZ, 15, 0, true, section, scheduler);
                scanUniformFace(westSec, baseX, baseY, baseZ, 0, 15, false, section, scheduler);
                scanUniformFace(eastSec, baseX, baseY, baseZ, 15, 0, false, section, scheduler);
                continue;
            }

            for (int y = 0; y < 16; y++) {
                int wy = baseY + y;
                for (int z = 0; z < 16; z++) {
                    int wz = baseZ + z;
                    for (int x = 0; x < 16; x++) {
                        BlockState bs = section.getBlockState(x, y, z);
                        int amount = FiniteWater.units(bs);
                        if (amount <= 0) continue;
                        int below = y > 0 ? FiniteWater.units(section.getBlockState(x, y - 1, z))
                            : (belowSec != null ? FiniteWater.units(belowSec.getBlockState(x, 15, z)) : -1);
                        boolean canMove = (below >= 0 && below < 8 && wy > bottomY);
                        if (!canMove && amount > 1) {
                            canMove = neighborAccepts(section, northSec, southSec, westSec, eastSec, x, y, z, amount);
                        }
                        if (canMove) {
                            scheduleIfWorthy(baseX + x, wy, wz, bs.getFluidState().getFluid(), below, scheduler);
                        }
                    }
                }
            }
        }
        if (cursor < 0) { waterScans.remove(scanTarget); hasScanTarget = false; }
        else waterScans.put(scanTarget, cursor);
    }

    private void scanUniformFace(ChunkSection neighborSec, int baseX, int baseY, int baseZ,
                                 int localEdge, int neighborEdge, boolean alongZ,
                                 ChunkSection section, net.minecraft.world.tick.QueryableTickScheduler<Fluid> scheduler) {
        if (neighborSec == null) return;
        if (!neighborSec.hasAny(state -> !state.isOf(Blocks.WATER) || state.get(FluidBlock.LEVEL) != 0)) return;
        for (int y = 0; y < 16; y++) {
            int wy = baseY + y;
            for (int u = 0; u < 16; u++) {
                int other = alongZ
                    ? FiniteWater.units(neighborSec.getBlockState(u, y, neighborEdge))
                    : FiniteWater.units(neighborSec.getBlockState(neighborEdge, y, u));
                if (other >= 0 && other < 7) {
                    int lx = alongZ ? u : localEdge;
                    int lz = alongZ ? localEdge : u;
                    scheduleIfWorthy(baseX + lx, wy, baseZ + lz, section.getFluidState(lx, y, lz).getFluid(), 8, scheduler);
                }
            }
        }
    }

    private void processBorderScans() {
        if (borderScans.isEmpty()) return;
        List<long[]> batch = new ArrayList<>(2);
        var it = borderScans.entrySet().iterator();
        while (it.hasNext() && batch.size() < 2) {
            var entry = it.next();
            long chunkKey = entry.getKey();
            int mask = entry.getValue();
            it.remove();
            if (!waterScans.containsKey(chunkKey)) batch.add(new long[]{chunkKey, mask});
        }
        if (batch.isEmpty()) return;
        var manager = world.getChunkManager();
        var scheduler = world.getFluidTickScheduler();
        int bottomY = world.getBottomY();
        for (long[] item : batch) {
            long chunkKey = item[0];
            int mask = (int) item[1];
            int cx = ChunkPos.getPackedX(chunkKey), cz = ChunkPos.getPackedZ(chunkKey);
            if (!manager.isChunkLoaded(cx, cz)) continue;
            WorldChunk chunk = manager.getWorldChunk(cx, cz);
            if (chunk == null) continue;
            ChunkSection[] sections = chunk.getSectionArray();
            int baseX = cx << 4, baseZ = cz << 4;
            for (int dirIdx = 0; dirIdx < 4; dirIdx++) {
                if ((mask & (1 << dirIdx)) == 0) continue;
                Direction dir = Direction.fromHorizontal(dirIdx);
                int ncx = cx + dir.getOffsetX(), ncz = cz + dir.getOffsetZ();
                if (!manager.isChunkLoaded(ncx, ncz)) continue;
                WorldChunk neighbor = manager.getWorldChunk(ncx, ncz);
                if (neighbor == null) continue;
                ChunkSection[] nSections = neighbor.getSectionArray();
                boolean alongZ = dir.getAxis() == Direction.Axis.Z;
                int localEdge = (dir == Direction.SOUTH || dir == Direction.EAST) ? 15 : 0;
                int neighborEdge = 15 - localEdge;
                for (int secIdx = 0; secIdx < sections.length; secIdx++) {
                    ChunkSection sec = sections[secIdx];
                    if (sec.isEmpty() || !sec.hasAny(b -> b.isOf(Blocks.WATER))) continue;
                    ChunkSection nSec = nSections[secIdx];
                    if (!nSec.hasAny(s -> !s.isOf(Blocks.WATER) || s.get(FluidBlock.LEVEL) != 0)) continue;
                    int baseY = bottomY + (secIdx << 4);
                    for (int y = 0; y < 16; y++) {
                        int wy = baseY + y;
                        for (int u = 0; u < 16; u++) {
                            int lx = alongZ ? u : localEdge;
                            int lz = alongZ ? localEdge : u;
                            BlockState bs = sec.getBlockState(lx, y, lz);
                            int amount = FiniteWater.units(bs);
                            if (amount <= 1) continue;
                            int other = alongZ
                                ? FiniteWater.units(nSec.getBlockState(u, y, neighborEdge))
                                : FiniteWater.units(nSec.getBlockState(neighborEdge, y, u));
                            if (other >= 0 && other + 1 < amount) {
                                scheduleIfWorthy(baseX + lx, wy, baseZ + lz, bs.getFluidState().getFluid(), 8, scheduler);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean neighborAccepts(ChunkSection section, ChunkSection northSec, ChunkSection southSec,
                                           ChunkSection westSec, ChunkSection eastSec,
                                           int x, int y, int z, int amount) {
        int other;
        if (z > 0) other = FiniteWater.units(section.getBlockState(x, y, z - 1));
        else other = northSec != null ? FiniteWater.units(northSec.getBlockState(x, y, 15)) : -1;
        if (other >= 0 && other + 1 < amount) return true;
        if (z < 15) other = FiniteWater.units(section.getBlockState(x, y, z + 1));
        else other = southSec != null ? FiniteWater.units(southSec.getBlockState(x, y, 0)) : -1;
        if (other >= 0 && other + 1 < amount) return true;
        if (x > 0) other = FiniteWater.units(section.getBlockState(x - 1, y, z));
        else other = westSec != null ? FiniteWater.units(westSec.getBlockState(15, y, z)) : -1;
        if (other >= 0 && other + 1 < amount) return true;
        if (x < 15) other = FiniteWater.units(section.getBlockState(x + 1, y, z));
        else other = eastSec != null ? FiniteWater.units(eastSec.getBlockState(0, y, z)) : -1;
        return other >= 0 && other + 1 < amount;
    }

    private void scheduleIfWorthy(int wx, int wy, int wz, Fluid fluid, int belowUnits,
                                  net.minecraft.world.tick.QueryableTickScheduler<Fluid> scheduler) {
        if (wy <= RiverNetwork.SEA && belowUnits != 0 && land.ground(wx, wz).y() <= RiverNetwork.SEA) return;
        scratchPos.set(wx, wy, wz);
        if (!scheduler.isQueued(scratchPos, fluid)) {
            world.scheduleFluidTick(scratchPos.toImmutable(), fluid, 1);
        }
    }

    WaterRuntime(ServerWorld world, WatershedLandscape land) {
        this.world = world;
        this.land = land;
        state = world.getPersistentStateManager().getOrCreate(WaterworksState.TYPE, "mcmax_watersheds");
        for (long k : state.managed.keySet()) index(k);
        state.sleepingEdges.forEach((p, mask) -> indexEdge(BlockPos.fromLong(p), mask));
    }

    private void index(long k) {
        BlockPos p = BlockPos.fromLong(k);
        if (managedColumns.computeIfAbsent(Field.key(p.getX(), p.getZ()), v -> new HashSet<>()).add(k))
            managedChunks.merge(ChunkPos.toLong(p), 1, Integer::sum);
    }

    void load(long chunk) {
        loaded.add(chunk);
        waterScans.putIfAbsent(chunk, -1);
        borderScans.remove(chunk);
        int cx = ChunkPos.getPackedX(chunk), cz = ChunkPos.getPackedZ(chunk);
        for (Direction side : Direction.Type.HORIZONTAL) {
            long neighbor = ChunkPos.toLong(cx + side.getOffsetX(), cz + side.getOffsetZ());
            if (loaded.contains(neighbor) && !waterScans.containsKey(neighbor)) {
                int faceBit = 1 << side.getOpposite().getHorizontal();
                borderScans.merge(neighbor, faceBit, (a, b) -> a | b);
            }
        }
        if (managedChunks.containsKey(chunk) || affectedCells.contains(chunkCell(chunk))) reconcile.add(chunk);
        if (!canals.levels().isEmpty()) {
            int x = cx << 4, z = cz << 4;
            for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
                long col = Field.key(x + dx, z + dz);
                if (canals.levels().containsKey(col)) canalWork.add(col);
            }
        }
        Set<Long> edges = edgeChunks.remove(chunk);
        if (edges == null) return;
        for (long id : edges) {
            BlockPos p = BlockPos.fromLong(id);
            int mask = state.sleepingEdges.getOrDefault(id, 0), remaining = mask;
            for (int i = 0; i < 4; i++) if ((mask & (1 << i)) != 0) {
                BlockPos q = p.offset(Direction.fromHorizontal(i));
                if (loaded.contains(ChunkPos.toLong(p)) && loaded.contains(ChunkPos.toLong(q))) remaining &= ~(1 << i);
            }
            if (remaining != mask) {
                var fluid = world.getFluidState(p);
                if (!fluid.isEmpty()) world.scheduleFluidTick(p, fluid.getFluid(), 2);
                if (remaining == 0) state.sleepingEdges.remove(id); else state.sleepingEdges.put(id, remaining);
                state.markDirty();
            }
            if (remaining != 0) indexEdge(p, remaining);
        }
    }

    void defer(BlockPos p, Direction direction) {
        int old = state.sleepingEdges.getOrDefault(p.asLong(), 0), mask = old | (1 << direction.getHorizontal());
        if (mask == old) return;
        state.sleepingEdges.put(p.asLong(), mask);
        indexEdge(p, mask);
        state.markDirty();
    }

    private void indexEdge(BlockPos p, int mask) {
        long id = p.asLong();
        edgeChunks.computeIfAbsent(ChunkPos.toLong(p), k -> new HashSet<>()).add(id);
        for (int i = 0; i < 4; i++) if ((mask & (1 << i)) != 0)
            edgeChunks.computeIfAbsent(ChunkPos.toLong(p.offset(Direction.fromHorizontal(i))), k -> new HashSet<>()).add(id);
    }

    void unload(long chunk) {
        loaded.remove(chunk);
        waterScans.remove(chunk);
        borderScans.remove(chunk);
        if (!reconcile.isEmpty() && reconcile.getFirst() == chunk) scan = 0;
        reconcile.remove(chunk);
    }

    void close() { worker.shutdownNow(); }

    boolean hasFluidBudget() {
        long tick = world.getTime();
        if (tick != fluidTick) {
            fluidTick = tick;
            fluidSteps = 0;
            fluidTickStartNanos = System.nanoTime();
            return true;
        }
        if (fluidSteps >= MAX_FLUID_STEPS_PER_TICK) return false;
        if (fluidSteps >= MIN_GUARANTEED_FLUID_STEPS && System.nanoTime() - fluidTickStartNanos >= MAX_FLUID_NANOS_PER_TICK) {
            return false;
        }
        return true;
    }

    void consumeFluidTick() {
        long tick = world.getTime();
        if (tick != fluidTick) {
            fluidTick = tick;
            fluidSteps = 0;
            fluidTickStartNanos = System.nanoTime();
        }
        fluidSteps++;
    }

    boolean permitFluidTick() {
        if (!hasFluidBudget()) return false;
        consumeFluidTick();
        return true;
    }

    void queueEdit(BlockPos p, boolean cut) {
        if (edits.size() < 4096 || edits.containsKey(p)) {
            edits.merge(p.toImmutable(), cut, (a, b) -> a || b);
        }
    }

    boolean glacierSurface(BlockPos p) {
        int x = p.getX(), z = p.getZ();
        long column = Field.key(x, z);
        return !state.protectedIce.contains(column) && (state.advancedIce.containsKey(column) || land.glacial(x, z))
            && Math.abs(p.getY() - land.ground(x, z).y()) <= 10;
    }

    private void changed(BlockPos p) {
        lastWaterwork = new ChunkPos(p);
        state.markDirty();
        revision++;
        dirty = true;
    }

    private static long chunkCell(long chunk) {
        return RiverNetwork.cell(ChunkPos.getPackedX(chunk) << 4, ChunkPos.getPackedZ(chunk) << 4);
    }

    private void refreshLoaded() {
        scan = 0;
        Set<Long> cells = new HashSet<>();
        Set<Long> reaches = new HashSet<>(solution.flowChange().keySet());
        reaches.addAll(solution.pools().keySet());
        for (long reach : reaches) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            cells.add(Field.key(Field.x(reach) + dx, Field.z(reach) + dz));
        affectedCells = cells;
        for (long chunk : loaded) {
            if (managedChunks.containsKey(chunk)) reconcile.addFirst(chunk);
            else if (cells.contains(chunkCell(chunk))) reconcile.add(chunk);
        }
        if (lastWaterwork != null) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                long chunk = ChunkPos.toLong(lastWaterwork.x + dx, lastWaterwork.z + dz);
                if (loaded.contains(chunk)) reconcile.addFirst(chunk);
            }
            if (loaded.contains(lastWaterwork.toLong())) reconcile.addFirst(lastWaterwork.toLong());
        }
    }

    String report(int x, int z) {
        return report(x, land.ground(x, z).y(), z);
    }

    String report(int x, int y, int z) {
        var n = land.rivers();
        var water = n.sample(x, z, land.ground(x, z).y());
        int dams = state.dams.size(), links = solution.canals().size();
        String label = water.kind() == RiverNetwork.Kind.RIVER && water.width() >= 13 ? "MAIN RIVER" : water.kind().name();
        String result = String.format(Locale.ROOT, "%s • waterline %s • %d %s • %d routed %s • %.1f change in upstream discharge",
            label, water.wet() ? water.level() : "dry", dams, dams == 1 ? "dam" : "dams", links, links == 1 ? "canal" : "canals",
            solution.flowChange().getOrDefault(water.reach(), 0.));
        long col = Field.key(x, z);
        Integer stage = canals.levels().get(col);
        Integer packedConduit = state.conduits.get(col);
        if (packedConduit != null) {
            int cFloor = WaterworksState.conduitFloor(packedConduit);
            int cRim = WaterworksState.conduitRim(packedConduit);
            result += stage != null
                ? String.format(Locale.ROOT, " • active aqueduct (floor Y %d, rim Y %d, waterline Y %d)", cFloor, cRim, stage)
                : String.format(Locale.ROOT, " • dry aqueduct trough (floor Y %d, rim Y %d)", cFloor, cRim);
        } else if (stage != null) {
            result += " • connected canal, waterline Y " + stage;
        }
        Integer pool = water.kind() == RiverNetwork.Kind.DRY ? null : solution.pools().get(water.reach());
        if (pool != null) result += " • impounded reservoir head Y " + pool;
        BlockPos feet = new BlockPos(x, y, z);
        var waterType = Salinity.classify(world, feet);
        result += " • " + waterType.label();
        if (waterType == Salinity.WaterType.SALTWATER && y <= RiverNetwork.SEA) {
            result += " (" + Salinity.depthZone(y) + ")";
        }
        BlockPos farmPos = world.getBlockState(feet).isOf(Blocks.FARMLAND) ? feet
            : world.getBlockState(feet.down()).isOf(Blocks.FARMLAND) ? feet.down() : null;
        if (farmPos != null) {
            int moisture = world.getBlockState(farmPos).get(FarmlandBlock.MOISTURE);
            var hydration = Irrigation.evaluate(world, farmPos);
            result += hydration.wet()
                ? String.format(Locale.ROOT, " • farmland moisture %d/%d (%s)", moisture, hydration.targetMoisture(),
                    hydration.sustained() ? "sustained watershed supply" : "finite basin")
                : String.format(Locale.ROOT, " • dry farmland (moisture %d/7, needs water within 4 blocks)", moisture);
        }
        if (water.wet() && water.kind() != RiverNetwork.Kind.LAKE)
            result += String.format(Locale.ROOT, " • about %.0f blocks across, %d deep here", 2 * water.width(), water.level() - water.bed());
        if (water.wet()) for (var canal : solution.canals()) if (canal.from() == water.reach()) {
            var receiving = n.node(canal.to());
            return result + " • diverts toward X " + receiving.x() + ", Z " + receiving.z();
        }
        return result;
    }

    void tick() {
        wakeLoadedWater();
        long time = world.getTime();
        if (!edits.isEmpty()) {
            // Drain batch before surveying so re-entrant block-change hooks can safely enqueue new edits without CME.
            List<Map.Entry<BlockPos, Boolean>> batch = new ArrayList<>(Math.min(64, edits.size()));
            var it = edits.entrySet().iterator();
            for (int i = 0; i < 64 && it.hasNext(); i++) {
                var e = it.next();
                batch.add(Map.entry(e.getKey(), e.getValue()));
                it.remove();
            }
            for (var e : batch) {
                survey(e.getKey(), e.getValue());
            }
        }
        if (time % 10 == 0 && !state.dams.isEmpty()) {
            boolean anyFilling = solution.gates().isEmpty()
                || solution.gates().values().stream().anyMatch(Hydraulics.Gate::filling);
            if (anyFilling) dirty = true;
        }
        if (time % 120 == 0) GlacierProcess.tickNearby(world, land, state);
        if (pending != null && pending.isDone()) {
            try {
                var next = pending.join();
                boolean canalsChanged = !next.canals.levels().equals(canals.levels()) || !next.canals.diversions().equals(canals.diversions());
                if (submittedCuts == cutsVersion && (routedCuts != cutsVersion || canalsChanged)) {
                    var levels = next.canals.levels();
                    int newlyWet = 0, maxNewStage = Integer.MIN_VALUE;
                    boolean newlyConduit = false;
                    for (long column : canals.levels().keySet())
                        if (!levels.containsKey(column)) canalWork.add(column);
                    for (var e : levels.entrySet()) {
                        if (!Objects.equals(canals.levels().get(e.getKey()), e.getValue())) {
                            canalWork.add(e.getKey());
                            if (!canals.levels().containsKey(e.getKey())) {
                                newlyWet++;
                                maxNewStage = Math.max(maxNewStage, e.getValue());
                                if (state.conduits.containsKey(e.getKey())) newlyConduit = true;
                            }
                        }
                    }
                    canals = next.canals;
                    routedCuts = cutsVersion;
                    if (newlyWet > 0 && lastEditedPos != null) {
                        var editRiver = land.rivers().sample(lastEditedPos.getX(), lastEditedPos.getZ(),
                            land.ground(lastEditedPos.getX(), lastEditedPos.getZ()).y());
                        if (!editRiver.wet() || lastEditedPos.getY() > editRiver.level() + 2) {
                            String kind = newlyConduit ? "Aqueduct" : "Canal";
                            notifyBuildersNear(lastEditedPos,
                                Text.literal(kind + " connected — Flowing at waterline Y " + maxNewStage).formatted(Formatting.AQUA), false);
                        }
                    } else if (lastEditedPos != null) {
                        long editCol = Field.key(lastEditedPos.getX(), lastEditedPos.getZ());
                        Integer packedC = state.conduits.get(editCol);
                        Integer cutF = state.cuts.get(editCol);
                        Integer floorCheck = packedC != null ? Integer.valueOf(WaterworksState.conduitFloor(packedC)) : cutF;
                        if (floorCheck != null && !levels.containsKey(editCol)) {
                            maybeHintIntakeIssue(lastEditedPos, floorCheck);
                        }
                    }
                }
                if (submitted == revision && !next.routing.equals(solution)) {
                    for (var entry : next.routing.gates().entrySet()) {
                        var gate = entry.getValue();
                        if (!gate.filling() && notifiedFullDams.add(gate.dam().position())) {
                            BlockPos damPos = BlockPos.fromLong(gate.dam().position());
                            notifyBuildersNear(damPos,
                                Text.literal("Dam reservoir full (Y " + gate.dam().crest() + ") — Spilling over crest")
                                    .formatted(Formatting.GREEN), true);
                            wakeAdjacentWater(damPos.up(Math.max(1, gate.dam().crest() - damPos.getY())));
                        }
                    }
                    solution = next.routing;
                    refreshLoaded();
                }
            } catch (CompletionException e) {
                LoggerFactory.getLogger("McMax Watershed").error("Drainage update failed", e.getCause());
                dirty = true;
            }
            pending = null;
        }
        if (dirty && pending == null) {
            dirty = false;
            submitted = revision;
            submittedCuts = cutsVersion;
            var dams = List.copyOf(state.dams.values());
            if (dams.isEmpty() && state.cuts.isEmpty() && state.conduits.isEmpty()) {
                canalWork.addAll(canals.levels().keySet());
                canals = Hydraulics.CanalPlan.EMPTY;
                routedCuts = cutsVersion;
                if (solution != Hydraulics.Solution.EMPTY) {
                    solution = Hydraulics.Solution.EMPTY;
                    refreshLoaded();
                }
            } else {
                var network = land.rivers();
                // Resurvey whenever cuts/conduits changed OR when dams exist (reservoir pools can rise into aqueduct intakes).
                boolean resurvey = cutsVersion != routedCuts || (!dams.isEmpty() && (!state.cuts.isEmpty() || !state.conduits.isEmpty()));
                var cuts = resurvey ? Map.copyOf(state.cuts) : Map.<Long, Integer>of();
                var conduits = resurvey ? state.unpackedConduits() : Map.<Long, Hydraulics.Conduit>of();
                var masks = resurvey ? Map.copyOf(state.mouthMasks) : Map.<Long, Integer>of();
                var previous = canals;
                pending = CompletableFuture.supplyAsync(() -> {
                    // Coupled 2-pass solve: dams raise reservoir pools, which can feed elevated aqueducts and canals.
                    var initialRoute = dams.isEmpty() ? Hydraulics.Solution.EMPTY : Hydraulics.route(network, dams, previous.diversions(), time);
                    var plan = resurvey ? Hydraulics.surveyCanals(network, cuts, conduits, masks, initialRoute.pools()) : previous;
                    var finalRoute = (dams.isEmpty() || !plan.diversions().equals(previous.diversions()))
                        ? Hydraulics.route(network, dams, plan.diversions(), time)
                        : initialRoute;
                    return new Update(finalRoute, plan);
                }, worker);
            }
        }
        for (int i = 0; i < 64 && !canalWork.isEmpty(); i++) {
            long col = canalWork.removeFirst();
            int x = Field.x(col), z = Field.z(col);
            if (loaded.contains(ChunkPos.toLong(x >> 4, z >> 4))) adjust(x, z);
        }
        int reconciled = 0, inspectedCols = 0;
        while (reconciled < 64 && inspectedCols < 512 && !reconcile.isEmpty()) {
            long k = reconcile.getFirst();
            boolean affected = affectedCells.contains(chunkCell(k));
            if (!affected && !managedChunks.containsKey(k)) {
                reconcile.removeFirst();
                scan = 0;
                continue;
            }
            int cx = ChunkPos.getPackedX(k) << 4, cz = ChunkPos.getPackedZ(k) << 4;
            int x = cx + (scan & 15), z = cz + (scan >> 4);
            inspectedCols++;
            if (affected || managedColumns.containsKey(Field.key(x, z))) {
                adjust(x, z);
                reconciled++;
            }
            if (++scan == 256) { reconcile.removeFirst(); scan = 0; }
        }
        if (time % 4 == 0) for (var player : world.getPlayers()) {
            int x = player.getBlockX(), z = player.getBlockZ();
            var weather = WatershedMod.weather.at(world, x, z);
            double stormBoost = 1.0 + Math.min(0.45, weather.runoff() * 0.55);
            if (player.isTouchingWater() || player.hasVehicle()) {
                var g = land.ground(x, z);
                var w = land.rivers().sample(x, z, g.y());
                if (w.wet() && Math.abs(player.getY() - w.level()) < 5) {
                    var entity = player.hasVehicle() ? player.getVehicle() : player;
                    if (entity != null && !WatershedMod.skipExternalCurrent.test(entity) && (entity.isTouchingWater() || player.isTouchingWater())) {
                        double boatScale = player.hasVehicle() ? 0.62 : 0.54;
                        double speed = w.current() * boatScale * stormBoost;
                        double churnY = 0.0;
                        if (w.regime() == RiverNetwork.FlowRegime.PLUNGE_POOL) {
                            churnY = (world.random.nextDouble() - 0.35) * 0.055;
                        } else if (w.whitewater()) {
                            churnY = (world.random.nextDouble() - 0.48) * 0.025 * w.turbulence();
                        }
                        entity.addVelocity(w.dx() * speed, churnY, w.dz() * speed);
                        entity.velocityModified = true;
                    }
                } else if (g.y() <= RiverNetwork.SEA && Math.abs(player.getY() - RiverNetwork.SEA) < 3) {
                    var entity = player.hasVehicle() ? player.getVehicle() : player;
                    if (entity != null && !WatershedMod.skipExternalCurrent.test(entity) && entity.isTouchingWater()) {
                        double wind = Math.hypot(weather.windX(), weather.windZ());
                        double phase = (x * weather.windX() + z * weather.windZ()) / (15 * Math.max(1, wind)) - time * .09;
                        double heave = Math.sin(phase) + .38 * Math.sin(phase * 1.63 + .6);
                        entity.addVelocity(weather.windX() * .0007, heave * Math.min(.09, wind * .0016), weather.windZ() * .0007);
                        entity.velocityModified = true;
                    }
                }
            }
            // Carry nearby floating items, boats, and swimming creatures naturally down active rivers.
            if (time % 8 == 0) {
                var box = player.getBoundingBox().expand(22.0, 8.0, 22.0);
                for (var ent : world.getOtherEntities(player, box, e -> e.isTouchingWater() && !(e instanceof ServerPlayerEntity) && !WatershedMod.skipExternalCurrent.test(e))) {
                    int ex = ent.getBlockX(), ez = ent.getBlockZ();
                    var eg = land.ground(ex, ez);
                    if (eg.y() <= RiverNetwork.SEA) continue;
                    var ew = land.rivers().sample(ex, ez, eg.y());
                    if (ew.wet() && ew.current() > 0.02 && Math.abs(ent.getY() - ew.level()) < 4.5) {
                        double push = ew.current() * 0.72 * stormBoost;
                        ent.addVelocity(ew.dx() * push, 0, ew.dz() * push);
                        ent.velocityModified = true;
                    }
                }
            }
            boolean activeWeather = weather.runoff() > .52 || weather.surge() >= 1;
            int bestAudioScore = 0;
            RiverNetwork.FlowRegime bestAudioRegime = RiverNetwork.FlowRegime.STILL;
            double bestAx = x, bestAy = player.getY(), bestAz = z;
            float bestVol = 0f;

            for (int i = 0; i < 10; i++) {
                int xx = x + world.random.nextInt(45) - 22, zz = z + world.random.nextInt(45) - 22;
                if (!world.getChunkManager().isChunkLoaded(xx >> 4, zz >> 4)) continue;
                boolean needAdjust = (time % 8 == 0) && (activeWeather || managedColumns.containsKey(Field.key(xx, zz)));
                if (i < 5 || needAdjust) {
                    var g = land.ground(xx, zz);
                    var w = g.y() <= RiverNetwork.SEA ? RiverNetwork.DRY : land.rivers().sample(xx, zz, g.y());
                    if (w.wet() && Math.abs(player.getY() - w.level()) < 26) {
                        renderWaterDynamics(xx, zz, g, w, weather);
                        int score = audioScore(w);
                        if (score > bestAudioScore) {
                            bestAudioScore = score;
                            bestAudioRegime = w.regime();
                            bestAx = xx + 0.5;
                            bestAy = w.level() + 0.8;
                            bestAz = zz + 0.5;
                            bestVol = audioVolume(w, stormBoost);
                        }
                    }
                    if (needAdjust) adjust(xx, zz, g, w, weather);
                    else if (time % 8 == 0 && i == 0) recharge(xx, zz, g, w, weather);
                }
            }
            if (bestAudioScore > 0 && (time + Math.abs(player.getId() * 13)) % 44 == 0) {
                float pitch = (bestAudioRegime == RiverNetwork.FlowRegime.WATERFALL || bestAudioRegime == RiverNetwork.FlowRegime.PLUNGE_POOL)
                    ? 0.88f + world.random.nextFloat() * 0.16f
                    : 0.92f + world.random.nextFloat() * 0.18f;
                WatershedMod.waterAudio.play(world, bestAx, bestAy, bestAz, bestAudioRegime, bestVol, pitch);
            }
            // During active McMax rainfall, gently recharge open-air shallow farm ponds & cisterns.
            if (time % 8 == 0 && weather.runoff() > 0.32 && world.random.nextInt(4) == 0) {
                int rx = x + world.random.nextInt(33) - 16, rz = z + world.random.nextInt(33) - 16;
                if (world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) {
                    rainCatchment(rx, rz);
                }
            }
        }
        if (time % 400 == 0 && !managedColumns.isEmpty())
            for (long chunk : loaded) if (managedChunks.containsKey(chunk)) reconcile.add(chunk);
    }

    /** Heavy McMax rain slowly refills open-sky water basins, cauldrons, and farm ditches. */
    private void rainCatchment(int x, int z) {
        int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        if (topY <= world.getBottomY() + 1) return;
        scratchPos.set(x, topY - 1, z);
        BlockState top = world.getBlockState(scratchPos);
        if (top.isOf(Blocks.CAULDRON)) {
            runInternal(() -> world.setBlockState(scratchPos.toImmutable(),
                Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, 1), Block.NOTIFY_ALL));
            return;
        }
        if (top.isOf(Blocks.WATER_CAULDRON)) {
            int lvl = top.get(LeveledCauldronBlock.LEVEL);
            if (lvl < 3) {
                runInternal(() -> world.setBlockState(scratchPos.toImmutable(),
                    top.with(LeveledCauldronBlock.LEVEL, lvl + 1), Block.NOTIFY_ALL));
            }
            return;
        }
        if (top.isOf(Blocks.WATER)) {
            int units = FiniteWater.units(top);
            if (units > 0 && units < 8) {
                BlockPos target = scratchPos.toImmutable();
                runInternal(() -> FiniteWater.set(world, target, units, Math.min(8, units + 1)));
            }
        }
    }

    private static int audioScore(RiverNetwork.Water w) {
        if (!w.wet() || w.kind() == RiverNetwork.Kind.LAKE) return 0;
        return switch (w.regime()) {
            case WATERFALL -> 6;
            case PLUNGE_POOL -> 5;
            case CASCADE -> 4;
            case RAPIDS -> 3;
            case GLIDE -> w.kind() == RiverNetwork.Kind.RIVER ? 2 : 1;
            case TRANQUIL -> 1;
            case STILL -> 0;
        };
    }

    private static float audioVolume(RiverNetwork.Water w, double stormBoost) {
        float base = switch (w.regime()) {
            case WATERFALL -> 1.15f;
            case PLUNGE_POOL -> 1.00f;
            case CASCADE -> 0.85f;
            case RAPIDS -> 0.72f;
            case GLIDE -> w.kind() == RiverNetwork.Kind.RIVER ? 0.52f : 0.36f;
            default -> 0.32f;
        };
        return (float) Math.min(1.45, base * (0.82 + 0.32 * w.turbulence()) * stormBoost);
    }

    private void renderWaterDynamics(int x, int z, RiverNetwork.Ground ground, RiverNetwork.Water water, WatershedMod.Forcing weather) {
        if (ground.y() <= RiverNetwork.SEA || !water.wet() || water.kind() == RiverNetwork.Kind.LAKE) return;
        var regime = water.regime();
        boolean stormChurn = weather.runoff() > 0.48 && water.kind() == RiverNetwork.Kind.RIVER;
        if (!water.whitewater() && !stormChurn && (regime == RiverNetwork.FlowRegime.STILL || regime == RiverNetwork.FlowRegime.TRANQUIL)) return;
        scratchPos.set(x, water.level(), z);
        if (!world.getFluidState(scratchPos).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return;
        scratchPos.set(x, water.level() + 1, z);
        if (!world.isAir(scratchPos)) return;
        double px = x + 0.5, py = water.level() + 0.96, pz = z + 0.5;
        switch (regime) {
            case WATERFALL -> {
                world.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH, px, py, pz, 8, 0.38, 0.25, 0.38, 0.08);
                world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, px, py + 0.5, pz, 2, 0.45, 0.35, 0.45, 0.025);
                world.spawnParticles(net.minecraft.particle.ParticleTypes.BUBBLE_POP, px, py, pz, 3, 0.32, 0.12, 0.32, 0.04);
            }
            case PLUNGE_POOL -> {
                world.spawnParticles(net.minecraft.particle.ParticleTypes.BUBBLE_POP, px, py, pz, 5, 0.48, 0.08, 0.48, 0.05);
                world.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH, px, py + 0.1, pz, 6, 0.45, 0.16, 0.45, 0.065);
                if (world.random.nextInt(2) == 0) {
                    world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, px, py + 0.7, pz, 2, 0.65, 0.28, 0.65, 0.02);
                }
            }
            case CASCADE, RAPIDS -> {
                int count = regime == RiverNetwork.FlowRegime.CASCADE ? 6 : 4;
                world.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH, px, py, pz, count, 0.34, 0.08, 0.34, 0.055);
                if (water.turbulence() > 0.58) {
                    world.spawnParticles(net.minecraft.particle.ParticleTypes.BUBBLE_POP, px, py, pz, 2, 0.28, 0.04, 0.28, 0.03);
                }
                if (regime == RiverNetwork.FlowRegime.CASCADE && world.random.nextInt(3) == 0) {
                    world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, px, py + 0.3, pz, 1, 0.3, 0.15, 0.3, 0.015);
                }
            }
            default -> {
                if (water.riffle() || stormChurn) {
                    world.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH, px, py, pz, stormChurn ? 3 : 2, 0.28, 0.04, 0.28, 0.035);
                }
            }
        }
    }

    private void recharge(int x, int z, RiverNetwork.Ground g, RiverNetwork.Water w, WatershedMod.Forcing weather) {
        if (g.y() <= RiverNetwork.SEA || !w.wet() || solution.flowChange().containsKey(w.reach())) return;
        var gate = solution.gates().get(w.reach());
        if (gate != null && gate.filling()) return;
        scratchPos.set(x, w.level(), z);
        int amount = FiniteWater.units(world.getBlockState(scratchPos));
        boolean centerlineStream = w.kind() != RiverNetwork.Kind.LAKE && w.distance() <= 1.75;
        // Centerline streams can re-seed from 0; wide rivers and lakes gently self-heal partial dents (1..7 -> 8)
        // while leaving completely drained (0) lake surfaces dry until re-wetted.
        if (amount < 8 && (centerlineStream ? amount >= 0 : amount > 0)) {
            boolean melt = (g.climate() == 32 || g.climate() == 33 || g.climate() == 16) && weather.celsius() > 0;
            BlockPos target = scratchPos.toImmutable();
            runInternal(() -> world.setBlockState(target, FiniteWater.state(Math.min(8, amount + (melt ? 4 : 2))), Block.NOTIFY_ALL));
        }
    }

    private final Hydraulics.ConduitProbe conduitProbe = new Hydraulics.ConduitProbe() {
        @Override public boolean openForWater(int x, int y, int z) {
            if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return false;
            return WaterRuntime.openForWater(world, scratchPos.set(x, y, z));
        }
        @Override public boolean blocksWater(int x, int y, int z) {
            if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return false;
            return WaterRuntime.blocksWater(world, scratchPos.set(x, y, z));
        }
        @Override public boolean isChannelOrWater(int x, int y, int z) {
            return WaterRuntime.this.isChannelOrWater(x, y, z);
        }
        @Override public boolean isOpenSkyOrCulvert(int x, int y, int z) {
            return WaterRuntime.this.isOpenSkyOrCulvert(new BlockPos(x, y, z));
        }
        @Override public boolean hasNearbyConduit(int x, int y, int z) {
            return WaterRuntime.this.hasNearbyConduit(x, y, z);
        }
    };

    /**
     * Detects a 1..4-block-wide player-built walled channel or elevated aqueduct trough at column (x, z)
     * near refY (including straight spans, dead-ends, 90-degree bends, and T-junctions).
     * Never misclassifies a dam or wing-walled barrier sitting inside a natural river/stream as an aqueduct.
     */
    private Integer detectConduit(int x, int z, int refY) {
        int g = land.ground(x, z).y();
        var natural = land.rivers().sample(x, z, g);
        if (natural.wet() && refY <= natural.level() + 2) return null;
        int minY = Math.max(world.getBottomY() + 2, Math.min(refY - 2, g - 10));
        int maxY = Math.min(world.getTopY() - 3, Math.max(refY + 2, g + 48));
        Hydraulics.Conduit c = Hydraulics.detectConduit(x, z, refY, g, minY, maxY, conduitProbe);
        if (c != null && natural.wet() && c.floor() <= natural.level() + 2) return null;
        return c == null ? null : WaterworksState.packConduit(c.floor(), c.rim());
    }

    private boolean isChannelOrWater(int x, int y, int z) {
        long col = Field.key(x, z);
        Integer packed = state.conduits.get(col);
        if (packed != null && Math.abs(WaterworksState.conduitFloor(packed) - y) <= 2) return true;
        Integer cutY = state.cuts.get(col);
        if (cutY != null && Math.abs(cutY - y) <= 2) return true;
        if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return false;
        return world.getFluidState(scratchPos.set(x, y, z)).isIn(FluidTags.WATER);
    }

    private boolean hasNearbyConduit(int x, int y, int z) {
        for (int d = 0; d < 4; d++) {
            Integer packed = state.conduits.get(Field.key(x + Hydraulics.EAST[d], z + Hydraulics.SOUTH[d]));
            if (packed != null && Math.abs(WaterworksState.conduitFloor(packed) - y) <= 2) return true;
        }
        return false;
    }

    private void maybeHintIntakeIssue(BlockPos editPos, int floorY) {
        int x = editPos.getX(), z = editPos.getZ();
        int bestWater = Integer.MIN_VALUE;
        boolean gated = false;
        for (int d = 0; d < 4; d++) {
            int nx = x + Hydraulics.EAST[d], nz = z + Hydraulics.SOUTH[d];
            if (!world.getChunkManager().isChunkLoaded(nx >> 4, nz >> 4)) continue;
            BlockState adj = world.getBlockState(scratchPos.set(nx, floorY, nz));
            if (adj.getBlock() instanceof SluiceGateBlock && !adj.get(SluiceGateBlock.OPEN)) {
                gated = true;
            }
            var sup = Hydraulics.supply(land.rivers(), nx, nz, solution.pools());
            if (sup.wet()) bestWater = Math.max(bestWater, sup.level());
        }
        if (gated) {
            notifyBuildersNear(editPos, Text.literal("Channel ready — Open the Sluice Gate to start water flow")
                .formatted(Formatting.YELLOW), false);
        } else if (bestWater != Integer.MIN_VALUE && floorY > bestWater) {
            notifyBuildersNear(editPos, Text.literal("Intake too high — Channel floor (Y " + floorY
                + ") is above waterline (Y " + bestWater + "); dig deeper or dam the river")
                .formatted(Formatting.GOLD), false);
        }
    }

    private void refreshConduitAt(int x, int z, int refY, BlockPos edit) {
        if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return;
        long col = Field.key(x, z);
        Integer existing = state.conduits.get(col);
        int probeY = existing != null ? WaterworksState.conduitFloor(existing) : refY;
        Integer detected = detectConduit(x, z, probeY);
        if (detected == null && existing != null && Math.abs(refY - probeY) > 1) {
            detected = detectConduit(x, z, refY);
        }
        if (!Objects.equals(existing, detected)) {
            if (detected == null) state.conduits.remove(col);
            else state.conduits.put(col, detected);
            cutsVersion++;
            changed(edit);
            canalWork.add(col);
        }
    }

    private void survey(BlockPos p, boolean excavated) {
        int x = p.getX(), z = p.getZ();
        long col = Field.key(x, z);
        if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return;
        int g = land.ground(x, z).y();
        // Allow elevated stone aqueducts up to 48 blocks above valleys and excavations down to 12 below ground.
        if (p.getY() < g - 12 || p.getY() > g + 48) return;
        lastEditedPos = p.toImmutable();
        if (Math.abs(p.getY() - g) <= 12 && (state.advancedIce.containsKey(col) || land.glacial(x, z))
            && state.protectedIce.add(col)) state.markDirty();

        // 1. Update excavated ground canals (`cuts`), allowing bridges/culverts over connected channels.
        if (excavated && p.getY() <= g && openForWater(world, p) && isOpenSkyOrCulvert(p)) {
            Integer prev = state.cuts.get(col);
            if (prev == null || p.getY() < prev) {
                state.cuts.put(col, p.getY());
                cutsVersion++;
                changed(p);
                canalWork.add(col);
                wakeAdjacentWater(p);
            }
        } else if (state.cuts.containsKey(col) && blocksWater(world, p) && p.getY() <= state.cuts.get(col)) {
            int floor = state.cuts.get(col);
            while (floor <= g && !openForWater(world, scratchPos.set(x, floor, z))) floor++;
            if (floor > g || !isOpenSkyOrCulvert(new BlockPos(x, floor, z))) state.cuts.remove(col);
            else state.cuts.put(col, floor);
            cutsVersion++;
            changed(p);
            canalWork.add(col);
        }

        // 2. Update 1..4-wide walled channels & elevated aqueducts around the edit (axes first, then corner box).
        int refY = p.getY() + (blocksWater(world, p) ? 1 : 0);
        refreshConduitAt(x, z, refY, p);
        for (int step = 1; step <= Hydraulics.MAX_CONDUIT_WIDTH; step++) {
            for (int d = 0; d < 4; d++) {
                refreshConduitAt(x + Hydraulics.EAST[d] * step, z + Hydraulics.SOUTH[d] * step, refY, p);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 || dz == 0) continue;
                refreshConduitAt(x + dx, z + dz, refY, p);
            }
        }

        // 3. Refresh water intake mouths on self and nearby canal/aqueduct columns.
        for (int dx = -Hydraulics.MAX_CONDUIT_WIDTH; dx <= Hydraulics.MAX_CONDUIT_WIDTH; dx++) {
            for (int dz = -Hydraulics.MAX_CONDUIT_WIDTH; dz <= Hydraulics.MAX_CONDUIT_WIDTH; dz++) {
                if (Math.abs(dx) > 2 && Math.abs(dz) > 2) continue;
                long next = Field.key(x + dx, z + dz);
                if (state.cuts.containsKey(next) || state.conduits.containsKey(next)) refreshMouth(next, p);
                else state.mouthMasks.remove(next);
            }
        }

        // 4. Survey dams (including closing block placed on the bank edge within 2 blocks of a wet channel).
        var water = land.rivers().sample(x, z, g);
        BlockPos damProbe = p;
        if (!water.wet() || water.kind() == RiverNetwork.Kind.LAKE) {
            for (int r = 1; r <= 2 && (!water.wet() || water.kind() == RiverNetwork.Kind.LAKE); r++) {
                for (int d = 0; d < 4; d++) {
                    int nx = x + Hydraulics.EAST[d] * r, nz = z + Hydraulics.SOUTH[d] * r;
                    var cand = land.rivers().sample(nx, nz, land.ground(nx, nz).y());
                    if (cand.wet() && cand.kind() != RiverNetwork.Kind.LAKE && Math.abs(cand.level() - p.getY()) <= 8) {
                        water = cand;
                        damProbe = new BlockPos(nx, Math.min(p.getY(), cand.level()), nz);
                        break;
                    }
                }
            }
        }
        if (!water.wet() || water.kind() == RiverNetwork.Kind.LAKE || Math.abs(water.level() - p.getY()) > 8) return;

        // Recheck previously identified cross-sections, including underwater breaches or sluice gate openings.
        for (var d : List.copyOf(state.dams.values())) if (d.reach() == water.reach()) {
            BlockPos old = BlockPos.fromLong(d.position());
            var oldWater = land.rivers().sample(old.getX(), old.getZ(), land.ground(old.getX(), old.getZ()).y());
            var seal = surveyDam(old, oldWater);
            if (seal == null) continue;
            if (!seal.sealed()) {
                state.dams.remove(d.position());
                notifiedFullDams.remove(d.position());
                changed(p);
                notifyBuildersNear(p, Text.literal("Dam opened — Releasing reservoir downstream")
                    .formatted(Formatting.AQUA), true);
            } else if (seal.crest() != d.crest()) {
                state.dams.put(d.position(), new Hydraulics.Dam(d.reach(), d.base(), seal.crest(), d.builtAt(), d.position()));
                if (seal.crest() > d.crest()) notifiedFullDams.remove(d.position());
                changed(p);
                notifyBuildersNear(p, Text.literal("Dam crest updated to Y " + seal.crest()
                    + (seal.crest() > d.crest() ? " — Impounding deeper reservoir" : ""))
                    .formatted(Formatting.AQUA), true);
            } else if (Math.abs((p.getX() - old.getX()) * water.dx() + (p.getZ() - old.getZ()) * water.dz()) < 1.5) return;
        }
        if (!blocksWater(world, p)) return;
        for (var dam : state.dams.values()) {
            if (dam.reach() == water.reach() && BlockPos.fromLong(dam.position()).getSquaredDistance(damProbe) < 4) return;
        }
        var seal = surveyDam(damProbe, water);
        if (seal == null) return;
        if (seal.sealed()) {
            long position = damProbe.asLong();
            state.dams.put(position, new Hydraulics.Dam(water.reach(), water.level(), seal.crest(), world.getTime(), position));
            notifiedFullDams.remove(position);
            changed(p);
            notifyBuildersNear(p, Text.literal("Dam sealed! Impounding reservoir from Y " + water.level() + " → crest Y " + seal.crest())
                .formatted(Formatting.AQUA), true);
        } else if (seal.gapCount() > 0) {
            notifyBuildersNear(p, Text.literal("Dam nearly sealed — " + seal.gapCount()
                + (seal.gapCount() == 1 ? " gap left at Y " : " gaps left near Y ") + seal.gapY() + " (check underwater)")
                .formatted(Formatting.YELLOW), false);
        }
    }

    private void refreshMouth(long col, BlockPos edit) {
        int mask = state.mouthMasks.getOrDefault(col, 0);
        for (int d = 0; d < 5; d++) {
            int x = Field.x(col) + Hydraulics.EAST[d], z = Field.z(col) + Hydraulics.SOUTH[d];
            if (!loaded.contains(ChunkPos.toLong(x >> 4, z >> 4))) continue;
            var supply = Hydraulics.supply(land.rivers(), x, z, solution.pools());
            boolean wet = supply.wet() && (
                world.getFluidState(scratchPos.set(x, supply.level(), z)).isIn(net.minecraft.registry.tag.FluidTags.WATER)
                || world.getFluidState(scratchPos.set(x, Math.max(world.getBottomY() + 1, supply.level() - 1), z))
                    .isIn(net.minecraft.registry.tag.FluidTags.WATER)
            );
            if (wet) mask |= 1 << d; else mask &= ~(1 << d);
        }
        if (!Objects.equals(state.mouthMasks.put(col, mask), mask)) { cutsVersion++; changed(edit); }
    }

    /**
     * True if open to the sky OR a shallow bridge/culvert underpass (within 6 blocks of ground)
     * directly linked to an existing surface canal, aqueduct, or natural water body.
     */
    private boolean isOpenSkyOrCulvert(BlockPos p) {
        if (surfaceExcavation(p)) return true;
        int x = p.getX(), y = p.getY(), z = p.getZ();
        int g = land.ground(x, z).y();
        if (y < g - 6) return false;
        if (state.cuts.containsKey(Field.key(x, z))) return true;
        for (int d = 0; d < 4; d++) {
            int nx = x + Hydraulics.EAST[d], nz = z + Hydraulics.SOUTH[d];
            long nCol = Field.key(nx, nz);
            if (state.cuts.containsKey(nCol) || state.conduits.containsKey(nCol)) return true;
            var w = land.rivers().sample(nx, nz, land.ground(nx, nz).y());
            if (w.wet() && Math.abs(w.level() - y) <= 3) return true;
        }
        return false;
    }

    private boolean surfaceExcavation(BlockPos p) {
        int top = world.getTopY(Heightmap.Type.OCEAN_FLOOR, p.getX(), p.getZ());
        var above = p.mutableCopy();
        for (int y = p.getY() + 1; y < top; y++) {
            above.setY(y);
            var block = world.getBlockState(above);
            if (!block.isIn(BlockTags.LEAVES) && !block.isIn(BlockTags.LOGS) && blocksWater(world, above)) return false;
        }
        return true;
    }

    private final Hydraulics.DamProbe damProbeAdapter = new Hydraulics.DamProbe() {
        private int cachedX = Integer.MIN_VALUE, cachedZ = Integer.MIN_VALUE;
        private RiverNetwork.Water cachedW = RiverNetwork.DRY;

        private RiverNetwork.Water sample(int x, int z) {
            if (x != cachedX || z != cachedZ) {
                cachedX = x;
                cachedZ = z;
                cachedW = land.rivers().sample(x, z, land.ground(x, z).y());
            }
            return cachedW;
        }

        @Override public boolean isLoaded(int x, int z) {
            return world.getChunkManager().isChunkLoaded(x >> 4, z >> 4);
        }
        @Override public boolean isChannel(int x, int z) {
            var w = sample(x, z);
            return w.wet() && w.kind() != RiverNetwork.Kind.LAKE;
        }
        @Override public int channelBed(int x, int z) { return sample(x, z).bed(); }
        @Override public int channelLevel(int x, int z) { return sample(x, z).level(); }
        @Override public boolean blocksWater(int x, int y, int z) {
            return WaterRuntime.blocksWater(world, scratchPos.set(x, y, z));
        }
    };

    private Hydraulics.DamSeal surveyDam(BlockPos p, RiverNetwork.Water w) {
        if (!w.wet() || w.kind() == RiverNetwork.Kind.LAKE) return Hydraulics.DamSeal.NONE;
        int fast = crestAlong(p, w, -w.dz(), w.dx());
        if (fast >= 0) return new Hydraulics.DamSeal(true, fast, 0, 0, 0, 0, p.getX(), p.getZ());
        int aligned = Math.abs(w.dx()) >= Math.abs(w.dz()) ? crestAlong(p, w, 0, 1) : crestAlong(p, w, 1, 0);
        if (aligned >= 0) return new Hydraulics.DamSeal(true, aligned, 0, 0, 0, 0, p.getX(), p.getZ());
        int halfSpan = Math.min(26, Math.max(10, (int) Math.ceil(w.width() * 2 + 6)));
        return Hydraulics.surveyDamSeal(p.getX(), p.getZ(), w.dx(), w.dz(), halfSpan, damProbeAdapter);
    }

    private int crestAlong(BlockPos p, RiverNetwork.Water w, double dx, double dz) {
        int min = Integer.MAX_VALUE, span = (int) Math.ceil(2 * w.width() + 3), count = 0;
        for (int side : new int[]{-1, 1}) for (int i = side < 0 ? 0 : 1; i <= span; i++) {
            int x = (int) Math.round(p.getX() + dx * i * side), z = (int) Math.round(p.getZ() + dz * i * side);
            var cross = land.rivers().sample(x, z, land.ground(x, z).y());
            if (!cross.wet()) break;
            if (cross.kind() == RiverNetwork.Kind.LAKE) return -1;
            if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return Integer.MIN_VALUE;
            int y = cross.level();
            for (int below = cross.bed() + 1; below <= y; below++) {
                scratchPos.set(x, below, z);
                if (!blocksWater(world, scratchPos)) return -1;
            }
            int top = y;
            while (top < y + 7 && blocksWater(world, scratchPos.set(x, top + 1, z))) top++;
            min = Math.min(min, top + 1);
            count++;
            if (i == span) return -1;
        }
        return count >= 2 ? min : -1;
    }

    void adjust(int x, int z) {
        var g = land.ground(x, z);
        var w = g.y() <= RiverNetwork.SEA ? RiverNetwork.DRY : land.rivers().sample(x, z, g.y());
        adjust(x, z, g, w, weatherAtChunk(x, z));
    }

    private void adjust(int x, int z, RiverNetwork.Ground g, RiverNetwork.Water w, WatershedMod.Forcing forcing) {
        var network = land.rivers();
        int natural = w.wet() ? w.level() : g.y() <= RiverNetwork.SEA ? RiverNetwork.SEA : g.y() - 1, desired = natural;
        if (w.wet()) {
            double delta = solution.flowChange().getOrDefault(w.reach(), 0.);
            if (delta != 0) {
                double ratio = Math.max(0, 1 + delta / network.discharge(w.reach()));
                desired += Math.clamp((int) Math.round((Math.sqrt(ratio) - 1) * (natural - w.bed())), -8, 4);
            }
            if (forcing.runoff() > 0 && world.getFluidState(scratchPos.set(x, natural, z)).isIn(net.minecraft.registry.tag.FluidTags.WATER))
                desired += Math.clamp((int) (forcing.runoff() * 3), 0, 3);
        }
        if (forcing.surge() >= 1 && g.y() <= RiverNetwork.SEA + 4 && (g.y() <= RiverNetwork.SEA ||
            land.ground(x + 24, z).y() <= RiverNetwork.SEA || land.ground(x - 24, z).y() <= RiverNetwork.SEA ||
            land.ground(x, z + 24).y() <= RiverNetwork.SEA || land.ground(x, z - 24).y() <= RiverNetwork.SEA))
            desired = Math.max(desired, RiverNetwork.SEA + (int) Math.floor(forcing.surge()));
        long reach = w.reach();
        int pool = w.kind() == RiverNetwork.Kind.DRY ? Integer.MIN_VALUE : solution.pools().getOrDefault(reach, Integer.MIN_VALUE);
        var gate = solution.gates().get(reach);
        if (gate != null) {
            BlockPos barrier = BlockPos.fromLong(gate.dam().position());
            var barrierW = network.sample(barrier.getX(), barrier.getZ(), land.ground(barrier.getX(), barrier.getZ()).y());
            double fx, fz;
            if (barrierW.wet() && (barrierW.dx() != 0 || barrierW.dz() != 0)) {
                fx = barrierW.dx();
                fz = barrierW.dz();
            } else {
                var a = network.node(reach);
                var b = network.receiver(reach);
                fx = b.x() - a.x();
                fz = b.z() - a.z();
            }
            double dot = (x - barrier.getX()) * fx + (z - barrier.getZ()) * fz;
            if (dot > 0) {
                pool = Integer.MIN_VALUE;
                if (gate.filling() && w.wet()) {
                    // Drain the river bed immediately downstream of a sealed dam while the reservoir fills.
                    int depth = Math.max(1, natural - w.bed());
                    int drop = Math.clamp((int) ((world.getTime() - gate.dam().builtAt() + 10) / 15), 1, depth);
                    desired = Math.max(w.bed(), desired - drop);
                }
            } else if (!gate.filling() && pool != Integer.MIN_VALUE && Math.abs(dot) <= 2.5) {
                // Reservoir is full: wake water at the crest behind the dam so it spills over the spillway notch.
                scratchPos.set(x, pool, z);
                var crestFluid = world.getFluidState(scratchPos);
                if (crestFluid.getFluid() instanceof WaterFluid) {
                    world.scheduleFluidTick(scratchPos.toImmutable(), crestFluid.getFluid(), 2);
                }
            }
        }
        if (pool > desired && (w.wet() || pool >= g.y() - 1)) desired = Math.min(natural + 8, pool);
        long col = Field.key(x, z);
        Integer cutFloor = state.cuts.get(col);
        Integer packedConduit = state.conduits.get(col);
        Integer floor = cutFloor;
        if (packedConduit != null) {
            int cFloor = WaterworksState.conduitFloor(packedConduit);
            floor = (cutFloor == null || cFloor > g.y()) ? cFloor : Math.min(cutFloor, cFloor);
        }
        Integer canal = canals.levels().get(col);
        boolean activeConduit = packedConduit != null && canal != null && floor != null && floor <= canal;
        if (floor != null && canal != null && floor <= canal) {
            // For elevated aqueducts above natural ground, only fill from floor..canal (never fill the air under the arch!).
            if (packedConduit != null && floor > natural + 1) {
                natural = floor - 1;
                desired = canal;
            } else {
                natural = Math.min(natural, floor - 1);
                desired = w.wet() ? Math.max(desired, canal) : canal;
            }
            for (int y = floor; y <= desired; y++) {
                scratchPos.set(x, y, z);
                if (!openForWater(world, scratchPos)) { desired = y - 1; break; }
            }
        }
        Set<Long> old = managedColumns.get(col);
        int lo = Math.min(natural, desired), hi = Math.max(natural, desired);
        if (old != null) for (long key : Set.copyOf(old)) {
            BlockPos p = BlockPos.fromLong(key);
            if (p.getY() <= lo || p.getY() > hi) {
                int entry = state.managed.remove(key);
                old.remove(key);
                managedChunks.computeIfPresent(ChunkPos.toLong(p), (k, count) -> count == 1 ? null : count - 1);
                int now = FiniteWater.units(world.getBlockState(p));
                if ((entry & WaterworksState.CANAL_WATER) != 0 && canal == null && now > 0) {
                    world.scheduleFluidTick(p, world.getFluidState(p).getFluid(), 1);
                } else if (now == (entry & 15)) {
                    runInternal(() -> FiniteWater.set(world, p, now, (entry >> 4) & 15));
                }
                state.markDirty();
            }
        }
        if (old != null && old.isEmpty()) managedColumns.remove(col);
        for (int y = lo + 1; y <= hi; y++) {
            scratchPos.set(x, y, z);
            BlockState curState = world.getBlockState(scratchPos);
            if (curState.getBlock() instanceof SluiceGateBlock && curState.get(SluiceGateBlock.OPEN)) {
                boolean shouldWet = desired > natural;
                if (curState.get(SluiceGateBlock.WATERLOGGED) != shouldWet) {
                    BlockPos p = scratchPos.toImmutable();
                    runInternal(() -> world.setBlockState(p, curState.with(SluiceGateBlock.WATERLOGGED, shouldWet), Block.NOTIFY_ALL));
                }
                continue;
            }
            int before = FiniteWater.units(curState);
            int after = desired > natural ? 8 : 0;
            if (before < 0 || before == after) continue;
            BlockPos p = scratchPos.toImmutable();
            int cause = canal != null && floor != null && y >= floor && y <= canal && after == 8 ? WaterworksState.CANAL_WATER : 0;
            state.managed.compute(p.asLong(), (key, oldValue) -> oldValue == null ? (before << 4) | after | cause : (oldValue & 240) | after | cause);
            index(p.asLong());
            runInternal(() -> FiniteWater.set(world, p, before, after));
            state.markDirty();
        }
        // Keep active aqueduct and canal spouts continuously pouring into lower basins or irrigation trenches.
        if (canal != null && floor != null && desired >= floor) {
            scratchPos.set(x, desired, z);
            var fluid = world.getFluidState(scratchPos);
            if (fluid.getFluid() instanceof WaterFluid) {
                world.scheduleFluidTick(scratchPos.toImmutable(), fluid.getFluid(), 2);
            }
        }
    }
}
