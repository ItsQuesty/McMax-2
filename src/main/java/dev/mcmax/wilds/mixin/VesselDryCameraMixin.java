package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.nautical.VesselCollision;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps camera vision crystal-clear (zero blue underwater fog/overlay) when standing inside a
 * sailing vessel's enclosed below-waterline cabin or lower hold.
 */
@Mixin(Camera.class)
abstract class VesselDryCameraMixin {
    @Shadow private BlockView area;
    @Shadow private Vec3d pos;

    @Inject(method = "getSubmersionType", at = @At("RETURN"), cancellable = true)
    private void mcmax$dryCabinCamera(CallbackInfoReturnable<CameraSubmersionType> cir) {
        if (cir.getReturnValue() == CameraSubmersionType.WATER
            && this.area instanceof World world
            && VesselCollision.isPointInsideDryHull(world, this.pos)) {
            cir.setReturnValue(CameraSubmersionType.NONE);
        }
    }
}
