package dev.mcmax.water;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Volume-conserving finite water engine (8 discrete units per block) with aqueduct spout flow,
 * open sluice-gate pass-through, horizontal-first basin filling, intuitive puddle scooping/mopping,
 * sustained watershed reservoir draws, and irrigation absorption.
 */
public final class FiniteWater {
    public enum DrainResult {
        NONE,
        FILLED_BUCKET,
        MOPPED_PUDDLE,
        TOO_SHALLOW
    }

    private static final int[] HORIZ_DX = {0, -1, 0, 1}; // SOUTH, WEST, NORTH, EAST
    private static final int[] HORIZ_DZ = {1, 0, -1, 0};
    private static final ThreadLocal<Boolean> SPONGE_ABSORBING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void setSpongeAbsorbing(boolean active) {
        if (active) SPONGE_ABSORBING.set(Boolean.TRUE);
        else SPONGE_ABSORBING.remove();
    }

    public static boolean isSpongeAbsorbing() {
        return Boolean.TRUE.equals(SPONGE_ABSORBING.get());
    }

    /**
     * Unconditionally drains a water block when absorbed by a Sponge — including below sea level
     * inside boat hulls, underwater rooms, or rivers — so sponges always dry enclosed interiors cleanly.
     */
    public static boolean tryDrainSponge(ServerWorld world, BlockPos pos) {
        int here = units(world.getBlockState(pos));
        if (here <= 0) return false;
        var work = WatershedMod.runtime(world);
        if (work != null) work.runInternal(() -> set(world, pos, here, 0));
        else set(world, pos, here, 0);
        return true;
    }

    public static int units(BlockState state) {
        if (state.isAir()) return 0;
        if (!state.isOf(Blocks.WATER)) return -1;
        int level = state.get(FluidBlock.LEVEL);
        return level == 0 || level >= 8 ? 8 : 8 - level;
    }

    public static BlockState state(int units) {
        return units <= 0 ? Blocks.AIR.getDefaultState()
            : Blocks.WATER.getDefaultState().with(FluidBlock.LEVEL, 8 - Math.min(8, units));
    }

    public static boolean isOceanReservoir(ServerWorld world, BlockPos pos) {
        var work = WatershedMod.runtime(world);
        return work != null && pos.getY() <= RiverNetwork.SEA && work.land.ground(pos.getX(), pos.getZ()).y() <= RiverNetwork.SEA;
    }

    public static boolean isSustainedWater(ServerWorld world, BlockPos pos) {
        var work = WatershedMod.runtime(world);
        return work != null && work.isSustainedWater(pos);
    }

    /** Public fluid-inclusive raycast matching player block interaction reach. */
    public static BlockHitResult raycastWater(World world, PlayerEntity player) {
        double reach = player.getBlockInteractionRange();
        Vec3d start = player.getEyePos();
        Vec3d end = start.add(player.getRotationVector().multiply(reach));
        return world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, player));
    }

    /**
     * Volume-conserving empty-bucket scoop:
     * - Sustained oceans, rivers, lakes, reservoirs, and live canals draw cleanly from the watershed
     *   without leaving permanent scarred craters across open water surfaces.
     * - Isolated full 8/8 inland blocks drain cleanly and wake neighbors.
     * - Partial 1..7 puddles gather exact 8 units from connected finite water cells (within 5 blocks)
     *   so a poured bucket on flat ground can always be scooped back up in one click.
     * - Sneak + Right-Click on a shallow residual puddle (< 8 units) mops it up cleanly.
     */
    public static boolean tryDrainBucket(ServerWorld world, BlockPos pos) {
        return tryDrainBucket(world, pos, null) == DrainResult.FILLED_BUCKET;
    }

    public static DrainResult tryDrainBucket(ServerWorld world, BlockPos pos, @Nullable PlayerEntity player) {
        BlockState bs = world.getBlockState(pos);
        int here = units(bs);
        if (here <= 0) return DrainResult.NONE;
        if (isOceanReservoir(world, pos)) return DrainResult.FILLED_BUCKET;

        var work = WatershedMod.runtime(world);
        if (work != null && work.canDrawSustainedBucket(pos, here)) {
            if (here < 8) {
                work.runInternal(() -> set(world, pos, here, 8));
            }
            work.requestChannelReplenish(Field.key(pos.getX(), pos.getZ()));
            return DrainResult.FILLED_BUCKET;
        }

        if (here == 8) {
            if (work != null) work.runInternal(() -> set(world, pos, 8, 0));
            else set(world, pos, 8, 0);
            return DrainResult.FILLED_BUCKET;
        }

        // Gather up to 8 units from connected finite water cells within 5 blocks horizontally (BFS).
        List<BlockPos> cells = new ArrayList<>(24);
        Map<BlockPos, Integer> available = new LinkedHashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos.toImmutable());
        available.put(pos.toImmutable(), here);
        int total = here;

        while (!queue.isEmpty() && cells.size() < 64) {
            BlockPos cur = queue.removeFirst();
            cells.add(cur);
            if (total >= 8 && cells.size() >= 12) break;
            for (Direction d : Direction.values()) {
                BlockPos next = cur.offset(d);
                if (available.containsKey(next)) continue;
                if (Math.abs(next.getX() - pos.getX()) > 5 || Math.abs(next.getY() - pos.getY()) > 2
                    || Math.abs(next.getZ() - pos.getZ()) > 5) continue;
                if (!world.getChunkManager().isChunkLoaded(next.getX() >> 4, next.getZ() >> 4)) continue;
                int u = units(world.getBlockState(next));
                if (u > 0) {
                    available.put(next, u);
                    total += u;
                    queue.add(next);
                }
            }
        }
        if (total < 8) {
            if (player != null) {
                if (player.isSneaking()) {
                    for (int i = cells.size() - 1; i >= 0; i--) {
                        BlockPos cell = cells.get(i);
                        int cur = available.get(cell);
                        if (work != null) work.runInternal(() -> set(world, cell, cur, 0));
                        else set(world, cell, cur, 0);
                    }
                    world.playSound(null, pos, SoundEvents.ITEM_BUCKET_FILL, SoundCategory.BLOCKS, 0.7f, 1.25f);
                    player.sendMessage(Text.literal("Mopped up shallow puddle (" + total + "/8 bucket)")
                        .formatted(Formatting.AQUA), true);
                    return DrainResult.MOPPED_PUDDLE;
                }
                player.sendMessage(Text.literal("Shallow puddle (" + total + "/8 bucket) — Need 8/8 to fill, or Sneak + Use to mop up")
                    .formatted(Formatting.YELLOW), true);
            }
            return DrainResult.TOO_SHALLOW;
        }

        // Deduct exact 8 units starting from outer cells inward so the water surface shrinks naturally.
        int need = 8;
        for (int i = cells.size() - 1; i >= 0 && need > 0; i--) {
            BlockPos cell = cells.get(i);
            int cur = available.get(cell);
            int take = Math.min(cur, need);
            int nextUnits = cur - take;
            need -= take;
            if (work != null) work.runInternal(() -> set(world, cell, cur, nextUnits));
            else set(world, cell, cur, nextUnits);
        }
        return DrainResult.FILLED_BUCKET;
    }

    /**
     * Pure grid distribution algorithm for horizontal-first basin filling:
     * Given a local 7x7 horizontal grid (centered at [3][3], -1 = solid wall, 0..8 = water units),
     * deposits `addUnits` into [3][3] first and distributes any remainder horizontally across the
     * connected basin (topping up existing partial water cells before empty cells) so pouring N buckets
     * into an N-block trough produces N clean 8/8 full blocks without overflowing upward prematurely.
     * Returns any leftover units (0..addUnits) that could not fit horizontally and should rise to `pos.up()`.
     */
    public static int distributeHorizontalBasin(int[][] grid, int addUnits) {
        int c = grid.length / 2;
        if (grid[c][c] < 0 || addUnits <= 0) return addUnits;
        int roomHere = 8 - grid[c][c];
        int takeHere = Math.min(addUnits, roomHere);
        grid[c][c] += takeHere;
        int remaining = addUnits - takeHere;
        if (remaining <= 0) return 0;

        boolean[][] visited = new boolean[grid.length][grid.length];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        List<int[]> partialCells = new ArrayList<>();
        List<int[]> emptyCells = new ArrayList<>();
        visited[c][c] = true;
        queue.add(new int[]{c, c});

        while (!queue.isEmpty()) {
            int[] cur = queue.removeFirst();
            for (int d = 0; d < 4; d++) {
                int nx = cur[0] + HORIZ_DX[d], nz = cur[1] + HORIZ_DZ[d];
                if (nx < 0 || nx >= grid.length || nz < 0 || nz >= grid.length || visited[nx][nz]) continue;
                int u = grid[nx][nz];
                if (u < 0) continue;
                visited[nx][nz] = true;
                queue.add(new int[]{nx, nz});
                if (u > 0 && u < 8) partialCells.add(new int[]{nx, nz});
                else if (u == 0) emptyCells.add(new int[]{nx, nz});
            }
        }

        for (int[] cell : partialCells) {
            if (remaining <= 0) break;
            int add = Math.min(remaining, 8 - grid[cell[0]][cell[1]]);
            grid[cell[0]][cell[1]] += add;
            remaining -= add;
        }
        for (int[] cell : emptyCells) {
            if (remaining <= 0) break;
            int add = Math.min(remaining, 8 - grid[cell[0]][cell[1]]);
            grid[cell[0]][cell[1]] += add;
            remaining -= add;
        }
        return remaining;
    }

    /**
     * Volume-conserving water-bucket placement:
     * Adds 8 units to `pos`; if `pos` already holds partial finite water, tops up `pos` and connected
     * horizontal basin neighbors FIRST before rising to `pos.up()`, so filling a 2-block or 2x2 tank
     * produces clean 8/8 full blocks instead of spilling over 1-block-tall walls.
     */
    public static boolean tryPlaceBucket(ServerWorld world, BlockPos pos) {
        BlockState current = world.getBlockState(pos);
        int existing = units(current);
        if (existing < 0) {
            if (!current.isReplaceable()) return false;
            existing = 0;
        }
        var work = WatershedMod.runtime(world);
        final int prev = existing;
        Runnable deposit = () -> {
            if (prev == 0) {
                set(world, pos, 0, 8);
                world.scheduleFluidTick(pos, Fluids.WATER, 1);
                return;
            }
            int size = 7, center = 3;
            int[][] grid = new int[size][size];
            int[][] before = new int[size][size];
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int dx = -center; dx <= center; dx++) {
                for (int dz = -center; dz <= center; dz++) {
                    int wx = pos.getX() + dx, wz = pos.getZ() + dz;
                    int val = -1;
                    if (world.getChunkManager().isChunkLoaded(wx >> 4, wz >> 4)) {
                        probe.set(wx, pos.getY(), wz);
                        val = units(world.getBlockState(probe));
                    }
                    grid[center + dx][center + dz] = val;
                    before[center + dx][center + dz] = val;
                }
            }
            before[center][center] = prev;
            grid[center][center] = prev;
            int remaining = distributeHorizontalBasin(grid, 8);
            for (int dx = -center; dx <= center; dx++) {
                for (int dz = -center; dz <= center; dz++) {
                    int b = before[center + dx][center + dz];
                    int a = grid[center + dx][center + dz];
                    if (a >= 0 && a != b) {
                        set(world, pos.add(dx, 0, dz), Math.max(0, b), a);
                    }
                }
            }
            if (remaining > 0 && !world.isOutOfHeightLimit(pos.up())) {
                BlockPos above = pos.up();
                int aboveUnits = units(world.getBlockState(above));
                if (aboveUnits >= 0 && aboveUnits < 8) {
                    int add = Math.min(remaining, 8 - aboveUnits);
                    set(world, above, aboveUnits, aboveUnits + add);
                }
            }
            world.scheduleFluidTick(pos, Fluids.WATER, 1);
        };
        if (work != null) work.runInternal(deposit);
        else deposit.run();
        return true;
    }

    /** Filling a glass bottle consumes 2/8 units from isolated inland finite water (watershed bodies replenish). */
    public static boolean tryFillBottle(ServerWorld world, BlockPos pos) {
        int here = units(world.getBlockState(pos));
        if (here <= 0) return false;
        if (isOceanReservoir(world, pos) || isSustainedWater(world, pos)) return true;
        int next = Math.max(0, here - 2);
        var work = WatershedMod.runtime(world);
        if (work != null) work.runInternal(() -> set(world, pos, here, next));
        else set(world, pos, here, next);
        return true;
    }

    /** Consumes `count` units from an isolated (non-sustained) water cell, e.g. for dry-weather farm irrigation. */
    public static boolean consumeUnits(ServerWorld world, BlockPos pos, int count) {
        if (count <= 0 || isSustainedWater(world, pos)) return false;
        int here = units(world.getBlockState(pos));
        if (here <= 0) return false;
        int next = Math.max(0, here - count);
        var work = WatershedMod.runtime(world);
        if (work != null) work.runInternal(() -> set(world, pos, here, next));
        else set(world, pos, here, next);
        return true;
    }

    /** A successful transfer removes precisely as much as it deposits. */
    public static boolean tick(ServerWorld world, BlockPos pos) {
        var work = WatershedMod.runtime(world);
        if (work == null) return false;
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        int lx = px & 15, lz = pz & 15;
        WorldChunk chunk = world.getChunk(px >> 4, pz >> 4);
        BlockState current = chunk.getBlockState(pos);
        if (!current.isOf(Blocks.WATER)) return false;

        if (!work.hasFluidBudget()) {
            int delay = 2 + Math.floorMod(px + 3 * pz + py, 6);
            Fluid fluid = current.getFluidState().getFluid();
            if (!world.getFluidTickScheduler().isQueued(pos, fluid)) {
                world.scheduleFluidTick(pos, fluid, delay);
            }
            return true;
        }

        // Coast and ocean water below mean sea level are an effectively infinite reservoir.
        BlockPos.Mutable probe = new BlockPos.Mutable(px, py - 1, pz);
        int belowY = py - 1;
        BlockState belowState = belowY >= world.getBottomY() ? chunk.getBlockState(probe) : null;
        if (py <= RiverNetwork.SEA && (belowState == null || !belowState.isAir())
            && work.land.ground(px, pz).y() <= RiverNetwork.SEA) return false;

        work.consumeFluidTick();
        int initial = units(current), amount = initial;
        if (belowState != null && !WatershedMod.isProtectedAirSpace.test(world, probe)) {
            int lower = units(belowState);
            if (lower >= 0 && lower < 8) {
                int move = Math.min(amount, 8 - lower);
                setInternal(work, world, pos.down(), lower, lower + move);
                amount -= move;
            }
        }

        if (amount > 1) {
            int start = (int) (world.getTime() / 5 + px + 3L * pz) & 3;
            boolean interior = lx > 1 && lx < 14 && lz > 1 && lz < 14;
            int d0 = start, d1 = (start + 1) & 3, d2 = (start + 2) & 3, d3 = (start + 3) & 3;
            int step0 = 1, step1 = 1, step2 = 1, step3 = 1;
            int l0 = probeNeighbor(world, work, chunk, interior, pos, probe, d0);
            if (l0 == -2) { step0 = 2; l0 = probeBeyondGate(world, work, pos, probe, d0); }
            int l1 = probeNeighbor(world, work, chunk, interior, pos, probe, d1);
            if (l1 == -2) { step1 = 2; l1 = probeBeyondGate(world, work, pos, probe, d1); }
            int l2 = probeNeighbor(world, work, chunk, interior, pos, probe, d2);
            if (l2 == -2) { step2 = 2; l2 = probeBeyondGate(world, work, pos, probe, d2); }
            int l3 = probeNeighbor(world, work, chunk, interior, pos, probe, d3);
            if (l3 == -2) { step3 = 2; l3 = probeBeyondGate(world, work, pos, probe, d3); }
            int o0 = l0, o1 = l1, o2 = l2, o3 = l3;

            while (amount > 1) {
                int lowest = -1, bestVal = Integer.MAX_VALUE;
                if (l0 >= 0 && l0 + 1 < amount && l0 < bestVal) { bestVal = l0; lowest = 0; }
                if (l1 >= 0 && l1 + 1 < amount && l1 < bestVal) { bestVal = l1; lowest = 1; }
                if (l2 >= 0 && l2 + 1 < amount && l2 < bestVal) { bestVal = l2; lowest = 2; }
                if (l3 >= 0 && l3 + 1 < amount && l3 < bestVal) { lowest = 3; }
                if (lowest < 0) break;
                switch (lowest) {
                    case 0 -> l0++;
                    case 1 -> l1++;
                    case 2 -> l2++;
                    default -> l3++;
                }
                amount--;
            }

            if (l0 != o0) applyNeighbor(work, world, pos, d0, step0, o0, l0);
            if (l1 != o1) applyNeighbor(work, world, pos, d1, step1, o1, l1);
            if (l2 != o2) applyNeighbor(work, world, pos, d2, step2, o2, l2);
            if (l3 != o3) applyNeighbor(work, world, pos, d3, step3, o3, l3);
        }
        if (amount != initial) {
            setInternal(work, world, pos, initial, amount);
            // If an active aqueduct/canal spout poured water out, top it back up from its live river/reservoir intake.
            if (amount < initial && work.isSustainedWater(pos)) {
                long col = Field.key(px, pz);
                work.requestChannelReplenish(col);
            }
        }
        return true;
    }

    private static void applyNeighbor(WaterRuntime work, ServerWorld world, BlockPos origin, int dirIdx, int step, int prev, int next) {
        int dx = HORIZ_DX[dirIdx], dz = HORIZ_DZ[dirIdx];
        if (step == 2) {
            BlockPos gatePos = origin.add(dx, 0, dz);
            BlockState gate = world.getBlockState(gatePos);
            if (gate.getBlock() instanceof SluiceGateBlock && gate.get(SluiceGateBlock.OPEN) && !gate.get(SluiceGateBlock.WATERLOGGED)) {
                work.runInternal(() -> world.setBlockState(gatePos, gate.with(SluiceGateBlock.WATERLOGGED, true), Block.NOTIFY_LISTENERS));
            }
        }
        setInternal(work, world, origin.add(dx * step, 0, dz * step), prev, next);
    }

    private static void setInternal(WaterRuntime work, ServerWorld world, BlockPos pos, int prev, int next) {
        work.runInternal(() -> set(world, pos, prev, next));
    }

    /** Returns >=0 for water/air units, -1 for blocked/unloaded, -2 for an open sluice gate pass-through. */
    private static int probeNeighbor(ServerWorld world, WaterRuntime work, WorldChunk chunk, boolean interior,
                                     BlockPos origin, BlockPos.Mutable probe, int horizIndex) {
        int nx = origin.getX() + HORIZ_DX[horizIndex];
        int nz = origin.getZ() + HORIZ_DZ[horizIndex];
        probe.set(nx, origin.getY(), nz);
        if (WatershedMod.isProtectedAirSpace.test(world, probe)) return -1;
        BlockState bs;
        if (interior) {
            bs = chunk.getBlockState(probe);
        } else if (world.getChunkManager().isChunkLoaded(nx >> 4, nz >> 4)) {
            bs = world.getBlockState(probe);
        } else {
            work.defer(origin, Direction.fromHorizontal(horizIndex));
            return -1;
        }
        if (bs.getBlock() instanceof SluiceGateBlock && bs.get(SluiceGateBlock.OPEN)) return -2;
        return units(bs);
    }

    private static int probeBeyondGate(ServerWorld world, WaterRuntime work, BlockPos origin, BlockPos.Mutable probe, int horizIndex) {
        int nx = origin.getX() + HORIZ_DX[horizIndex] * 2;
        int nz = origin.getZ() + HORIZ_DZ[horizIndex] * 2;
        if (!world.getChunkManager().isChunkLoaded(nx >> 4, nz >> 4)) {
            work.defer(origin, Direction.fromHorizontal(horizIndex));
            return -1;
        }
        probe.set(nx, origin.getY(), nz);
        return units(world.getBlockState(probe));
    }

    static void set(ServerWorld w, BlockPos p, int amount) {
        set(w, p, units(w.getBlockState(p)), amount);
    }

    static void set(ServerWorld w, BlockPos p, int previous, int amount) {
        BlockState next = state(amount);
        w.setBlockState(p, next, Block.NOTIFY_ALL);
        var scheduler = w.getFluidTickScheduler();
        if (amount < previous) {
            BlockPos.Mutable q = new BlockPos.Mutable();
            int px = p.getX(), py = p.getY(), pz = p.getZ();
            for (Direction d : Direction.values()) {
                int qx = px + d.getOffsetX(), qy = py + d.getOffsetY(), qz = pz + d.getOffsetZ();
                if (!w.getChunkManager().isChunkLoaded(qx >> 4, qz >> 4)) continue;
                q.set(qx, qy, qz);
                FluidState fluid = w.getFluidState(q);
                if (fluid.getFluid() instanceof WaterFluid && !scheduler.isQueued(q, fluid.getFluid())) {
                    w.scheduleFluidTick(q.toImmutable(), fluid.getFluid(), 2);
                }
            }
        }
        if (amount > 0) {
            boolean canAct = amount > 1;
            if (!canAct && p.getY() > w.getBottomY()) {
                int below = units(w.getBlockState(p.down()));
                canAct = below >= 0 && below < 8;
            }
            if (canAct) {
                Fluid fluid = next.getFluidState().getFluid();
                if (!scheduler.isQueued(p, fluid)) w.scheduleFluidTick(p, fluid, 2);
            }
        }
    }

    private FiniteWater() {}
}
