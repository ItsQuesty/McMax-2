package dev.mcmax.water;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;

/** A local mass balance for glacier surfaces and their moving margins. Quantities are full blocks. */
final class GlacierProcess {
    private GlacierProcess() {}

    static void tickNearby(ServerWorld world, WatershedLandscape land, WaterworksState state) {
        var players = world.getPlayers();
        if (players.isEmpty()) return;
        int first = Math.floorMod(world.getTime() / 120, players.size());
        for (int i = 0; i < Math.min(players.size(), 8); i++) {
            var player = players.get((first + i) % players.size());
            for (int sample = 0; sample < 3; sample++) {
                int x = player.getBlockX() + world.random.nextInt(49) - 24;
                int z = player.getBlockZ() + world.random.nextInt(49) - 24;
                if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;
                long col = Field.key(x, z);
                if (!state.protectedIce.contains(col) && (state.advancedIce.containsKey(col) || land.glacial(x, z)))
                    update(world, land, state, x, z, WatershedMod.weather.at(world, x, z));
            }
        }
    }

    static void update(ServerWorld world, WatershedLandscape land, WaterworksState state, int x, int z,
                       WatershedMod.Forcing air) {
        long col = Field.key(x, z);
        if (state.protectedIce.contains(col) || (!state.advancedIce.containsKey(col) && !land.glacial(x,z))) return;
        BlockPos surface = world.getTopPosition(Heightmap.Type.WORLD_SURFACE, new BlockPos(x, 0, z)).down();
        if (Math.abs(surface.getY() - land.ground(x, z).y()) > 10) return;
        var material = world.getBlockState(surface);
        var below = world.getBlockState(surface.down());

        if (material.isOf(Blocks.SNOW)) {
            if (material.get(SnowBlock.LAYERS) == 8 && air.celsius() < -.5 && air.runoff() > .04
                && glacialMaterial(below)) {
                if (below.isOf(Blocks.SNOW_BLOCK))
                    world.setBlockState(surface.down(), Blocks.PACKED_ICE.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(surface, Blocks.SNOW_BLOCK.getDefaultState(), Block.NOTIFY_ALL);
            }
            return;
        }
        if (!glacialMaterial(material)) return;
        if (air.celsius() > 1) {
            // One exposed block of ice releases one full block of finite water.
            if (world.setBlockState(surface, FiniteWater.state(8), Block.NOTIFY_ALL)) {
                world.scheduleFluidTick(surface, world.getFluidState(surface).getFluid(), 2);
                retreat(state, col);
            }
            return;
        }
        if (!glacialMaterial(below) || !glacialMaterial(world.getBlockState(surface.down(2)))) return;
        BlockPos target = null;
        int start = (int)(world.getTime() / 120 + col) & 3;
        for (int i = 0; i < 4; i++) {
            var neighbor = surface.offset(Direction.fromHorizontal((start + i) & 3));
            int nx = neighbor.getX(), nz = neighbor.getZ();
            if (!world.getChunkManager().isChunkLoaded(nx >> 4, nz >> 4)
                || state.protectedIce.contains(Field.key(nx,nz))) continue;
            BlockPos opening = world.getTopPosition(Heightmap.Type.WORLD_SURFACE, neighbor);
            int drop = surface.getY() - opening.getY();
            if (drop < 1 || drop > 6 || Math.abs(opening.getY() - land.ground(nx,nz).y()) > 9
                || !world.isAir(opening) || !bedrockOrTill(world.getBlockState(opening.down()))) continue;
            if (target == null || opening.getY() < target.getY()) target = opening;
        }
        if (target == null) return;
        var deposited = material.isOf(Blocks.SNOW_BLOCK) ? Blocks.PACKED_ICE.getDefaultState() : material;
        if (!world.setBlockState(target, deposited, Block.NOTIFY_LISTENERS)) return;
        if (!world.setBlockState(surface, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL)) {
            world.setBlockState(target, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            return;
        }
        retreat(state, col);
        long dest = Field.key(target.getX(),target.getZ());
        if (!land.glacial(target.getX(),target.getZ())) {
            state.advancedIce.merge(dest,1,Integer::sum);
            state.markDirty();
        }
    }

    private static void retreat(WaterworksState state, long col) {
        Integer depth = state.advancedIce.get(col);
        if (depth == null) return;
        if (depth <= 1) state.advancedIce.remove(col);
        else state.advancedIce.put(col,depth-1);
        state.markDirty();
    }
    private static boolean glacialMaterial(BlockState block) {
        return block.isOf(Blocks.BLUE_ICE) || block.isOf(Blocks.PACKED_ICE) || block.isOf(Blocks.SNOW_BLOCK);
    }
    private static boolean bedrockOrTill(BlockState block) {
        return glacialMaterial(block) || block.isIn(BlockTags.BASE_STONE_OVERWORLD) || block.isOf(Blocks.GRAVEL)
            || block.isOf(Blocks.CLAY) || block.isOf(Blocks.CALCITE);
    }
}
