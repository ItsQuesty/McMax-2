package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import net.minecraft.fluid.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowableFluid.class)
abstract class FluidTickMixin {
    @Inject(method="onScheduledTick",at=@At("HEAD"),cancellable=true)
    private void mcmax$transfer(World w,BlockPos p,FluidState state,CallbackInfo ci) {
        if(w instanceof ServerWorld server && state.getFluid() instanceof WaterFluid && FiniteWater.tick(server,p)) ci.cancel();
    }
}
