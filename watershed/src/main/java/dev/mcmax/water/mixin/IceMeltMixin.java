package dev.mcmax.water.mixin;

import dev.mcmax.water.WatershedMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.IceBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IceBlock.class)
abstract class IceMeltMixin {
    @Inject(method = "melt", at = @At("TAIL"))
    private void mcmax$flowMeltedIce(BlockState state, World world, BlockPos pos, CallbackInfo ci) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server) && server.getBlockState(pos).isOf(Blocks.WATER)) {
            server.scheduleFluidTick(pos, Fluids.WATER, 1);
            WatershedMod.wakeAround(server, pos);
        }
    }

    @Inject(method = "afterBreak", at = @At("TAIL"))
    private void mcmax$flowBrokenIce(World world, PlayerEntity player, BlockPos pos, BlockState state,
                                     @Nullable BlockEntity blockEntity, ItemStack tool, CallbackInfo ci) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server) && server.getBlockState(pos).isOf(Blocks.WATER)) {
            server.scheduleFluidTick(pos, Fluids.WATER, 1);
            WatershedMod.wakeAround(server, pos);
        }
    }
}
