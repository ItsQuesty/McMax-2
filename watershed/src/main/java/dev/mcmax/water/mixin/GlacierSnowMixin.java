package dev.mcmax.water.mixin;

import dev.mcmax.water.WatershedMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowBlock.class)
abstract class GlacierSnowMixin {
    @Inject(method="canPlaceAt",at=@At("HEAD"),cancellable=true)
    private void mcmax$glacierSnow(BlockState state,WorldView view,BlockPos pos,CallbackInfoReturnable<Boolean> result) {
        if(view instanceof ServerWorld world && world.getServer().isOnThread()
            && world.getBlockState(pos.down()).isOf(Blocks.PACKED_ICE)
            && WatershedMod.supportsGlacierSnow(world,pos.down())) result.setReturnValue(true);
    }
}
