package dev.mcmax.water.mixin;

import dev.mcmax.water.Irrigation;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Unifies Sugar Cane with Watershed salinity and river/canal irrigation:
 * - Rejects marine ocean saltwater so coastal cane requires freshwater canals, river mouths, or brackish estuaries.
 * - Allows rooting on wet irrigated farmland (moisture >= 4) or within 2 blocks of a live freshwater river/canal.
 * - Grants an alluvial growth surge when rooted beside live rivers, canals, or nutrient-rich estuaries.
 */
@Mixin(SugarCaneBlock.class)
abstract class SugarCaneWatershedMixin {
    @Inject(method = "canPlaceAt", at = @At("HEAD"), cancellable = true)
    private void mcmax$requireFreshOrBrackishWater(BlockState state, WorldView world, BlockPos pos,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (!(world instanceof ServerWorld server) || !WatershedMod.hasWatershed(server)) return;
        BlockState below = world.getBlockState(pos.down());
        if (below.isOf(Blocks.SUGAR_CANE)) {
            cir.setReturnValue(true);
            return;
        }
        boolean validSoil = below.isIn(BlockTags.DIRT) || below.isIn(BlockTags.SAND) || below.isOf(Blocks.FARMLAND);
        if (!validSoil) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(Irrigation.supportsSugarCaneWater(world, pos));
    }

    @Inject(method = "randomTick", at = @At("TAIL"))
    private void mcmax$alluvialReedSurge(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (!WatershedMod.hasWatershed(world) || !world.isAir(pos.up())) return;
        int height = 1;
        while (world.getBlockState(pos.down(height)).isOf(Blocks.SUGAR_CANE)) height++;
        if (height >= 3) return;
        var h = Irrigation.evaluate(world, pos.down(height));
        if ((h.alluvial() || h.kind() == Irrigation.SourceKind.BRACKISH_ESTUARY) && h.celsius() > 2.0 && random.nextInt(14) == 0) {
            int age = state.get(SugarCaneBlock.AGE);
            if (age >= 14) {
                world.setBlockState(pos.up(), Blocks.SUGAR_CANE.getDefaultState());
                world.setBlockState(pos, state.with(SugarCaneBlock.AGE, 0), Block.NO_REDRAW);
            } else {
                world.setBlockState(pos, state.with(SugarCaneBlock.AGE, age + 1), Block.NO_REDRAW);
            }
        }
    }
}
