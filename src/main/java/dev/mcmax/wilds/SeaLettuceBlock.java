package dev.mcmax.wilds;

import net.minecraft.block.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;

/** Submerged emerald coastal macroalgae that grows across sunlit lagoons, kelp shelves and estuaries. */
public final class SeaLettuceBlock extends SeagrassBlock {
    public SeaLettuceBlock(AbstractBlock.Settings settings) {
        super(settings);
    }

    @Override public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        return new ItemStack(WildFood.SEA_LETTUCE);
    }

    @Override protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return super.canPlantOnTop(floor, world, pos)
            || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CLAY)
            || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.SANDSTONE);
    }

    @Override public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        // Spread gently to adjacent submerged coastal/estuary blocks (faster in sunlit marine/brackish water).
        int maxSpread = dev.mcmax.water.Salinity.classify(world, pos) != dev.mcmax.water.Salinity.WaterType.FRESHWATER ? 2 : 1;
        int placed = 0;
        for (int i = 0; i < 6 && placed < maxSpread; i++) {
            BlockPos next = pos.add(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
            if (!next.equals(pos) && world.getBlockState(next).isOf(Blocks.WATER) && getDefaultState().canPlaceAt(world, next)) {
                world.setBlockState(next, getDefaultState(), Block.NOTIFY_LISTENERS);
                placed++;
            }
        }
    }
}
