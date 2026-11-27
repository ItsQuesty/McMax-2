package dev.mcmax.water.mixin;

import dev.mcmax.water.WatershedMod;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
abstract class WorldBlockChangeMixin {
    @Inject(method = "onBlockChanged", at = @At("TAIL"))
    private void mcmax$trackWaterworksChange(BlockPos pos, BlockState oldBlock, BlockState newBlock, CallbackInfo ci) {
        WatershedMod.onBlockChanged((ServerWorld) (Object) this, pos, oldBlock, newBlock);
    }
}
