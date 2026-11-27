package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidBlock.class)
abstract class FluidDrainMixin {
    @Inject(method = "tryDrainFluid", at = @At("HEAD"), cancellable = true)
    private void mcmax$finiteDrain(PlayerEntity player, WorldAccess world, BlockPos pos, BlockState state,
                                   CallbackInfoReturnable<ItemStack> cir) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server) && state.isOf(Blocks.WATER)) {
            if (FiniteWater.isSpongeAbsorbing()) {
                cir.setReturnValue(FiniteWater.tryDrainSponge(server, pos)
                    ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY);
                return;
            }
            var outcome = FiniteWater.tryDrainBucket(server, pos, player);
            cir.setReturnValue(outcome == FiniteWater.DrainResult.FILLED_BUCKET
                ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY);
        }
    }
}
