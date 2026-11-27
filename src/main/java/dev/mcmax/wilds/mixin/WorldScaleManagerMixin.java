package dev.mcmax.wilds.mixin;

import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleSelectionState;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleSettingsState;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Raises the default world scale for newly created worlds from 2 (15 m/block) to 3 (10 m/block)
 * for grander hills, deeper valleys, and taller mountain ranges, while leaving existing saved
 * worlds on their persisted scale so chunk borders never tear.
 */
@Mixin(value = WorldScaleManager.class, remap = false)
public abstract class WorldScaleManagerMixin {
    @Shadow
    private static volatile int currentScale;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void mcmax2$initialDefaultScale(CallbackInfo ci) {
        currentScale = 3;
    }

    @Inject(method = "initializeForWorld", at = @At("HEAD"))
    private static void mcmax2$defaultNewWorldToScale3(ServerWorld world, CallbackInfo ci) {
        WorldScaleSettingsState state = world.getPersistentStateManager()
            .getOrCreate(WorldScaleSettingsState.TYPE, "terrain_diffusion_world_settings");
        if (!state.hasExplicitScale()) {
            Integer pending = WorldScaleSelectionState.consumePendingScale();
            WorldScaleSelectionState.setPendingScale(pending != null ? pending : 3);
        }
    }
}
