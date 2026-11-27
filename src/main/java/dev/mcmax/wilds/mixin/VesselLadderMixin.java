package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.nautical.VesselCollision;
import java.util.Optional;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables native Minecraft ladder climbing on mast & cabin ladders aboard live VesselEntities
 * (so players can climb straight up to the crow's nest even while sailing!).
 */
@Mixin(LivingEntity.class)
abstract class VesselLadderMixin {
    @Shadow private Optional<BlockPos> climbingPos;

    @Inject(method = "isClimbing", at = @At("HEAD"), cancellable = true)
    private void mcmax$climbShipLadders(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.isSpectator()) return;
        if (VesselCollision.isOnShipLadder(self)) {
            this.climbingPos = Optional.of(self.getBlockPos());
            cir.setReturnValue(true);
        }
    }
}
