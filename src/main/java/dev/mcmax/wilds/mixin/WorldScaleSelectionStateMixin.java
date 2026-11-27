package dev.mcmax.wilds.mixin;

import com.github.xandergos.terraindiffusionmc.world.WorldScaleSelectionState;
import java.util.concurrent.atomic.AtomicReference;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WorldScaleSelectionState.class, remap = false)
public abstract class WorldScaleSelectionStateMixin {
    @Shadow
    @Final
    private static AtomicReference<Integer> PENDING_SCALE;

    @Inject(method = "getPendingScaleOrDefault", at = @At("HEAD"), cancellable = true)
    private static void mcmax2$defaultPendingScale3(CallbackInfoReturnable<Integer> cir) {
        if (PENDING_SCALE.get() == null) {
            cir.setReturnValue(3);
        }
    }
}
