package dev.mcmax.wilds;

import dev.mcmax.water.Salinity;
import net.minecraft.block.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;

/** Floating flowering water lotus / water hyacinth pad crowning freshwater lakes, rivers, oxbows, and brackish marshes. */
public final class WaterLotusBlock extends LilyPadBlock {
    private static final VoxelShape SHAPE = Block.createCuboidShape(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);

    public WaterLotusBlock(AbstractBlock.Settings settings) {
        super(settings);
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        if (!super.canPlantOnTop(floor, world, pos)) return false;
        if (world instanceof WorldView wv && Salinity.isSaltwater(wv, pos)) return false;
        return true;
    }
}
