package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.nautical.VesselCollision;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.Fluid;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zero-lag dry-hull interior physics: entities inside an enclosed sailing vessel's lower hold
 * stay completely dry (no swimming drag, no drowning, no underwater fog) without mutating
 * any world water blocks or triggering chunk mesh rebuilds.
 */
@Mixin(Entity.class)
abstract class VesselDryHullMixin {
    @Shadow protected boolean touchingWater;
    @Shadow protected boolean submergedInWater;
    @Shadow protected Object2DoubleMap<TagKey<Fluid>> fluidHeight;
    @Shadow @Final private Set<TagKey<Fluid>> submergedFluidTag;

    @Inject(method = "updateWaterState", at = @At("RETURN"), cancellable = true)
    private void mcmax$dryHullWaterState(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        Entity self = (Entity) (Object) this;
        if (VesselCollision.isInsideDryHull(self)) {
            this.touchingWater = false;
            this.submergedInWater = false;
            this.fluidHeight.removeDouble(FluidTags.WATER);
            this.submergedFluidTag.remove(FluidTags.WATER);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "updateSubmergedInWaterState", at = @At("RETURN"))
    private void mcmax$dryHullSubmerged(CallbackInfo ci) {
        if (!this.submergedInWater) return;
        Entity self = (Entity) (Object) this;
        if (VesselCollision.isInsideDryHull(self)) {
            this.submergedInWater = false;
            this.submergedFluidTag.remove(FluidTags.WATER);
        }
    }
}
