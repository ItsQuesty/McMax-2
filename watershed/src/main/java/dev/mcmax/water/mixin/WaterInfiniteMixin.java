package dev.mcmax.water.mixin;

import dev.mcmax.water.WatershedMod;
import net.minecraft.fluid.WaterFluid;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WaterFluid.class)
abstract class WaterInfiniteMixin {
    @Inject(method = "isInfinite", at = @At("HEAD"), cancellable = true)
    private void mcmax$disableVanillaInfiniteWater(World world, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server)) {
            cir.setReturnValue(false);
        }
    }
}
