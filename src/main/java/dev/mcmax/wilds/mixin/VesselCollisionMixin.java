package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.nautical.VesselCollision;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Resolves walkable per-block VoxelShapes of live custom sailing vessels at the return of
 * Entity.adjustMovementForCollisions(Vec3d). Hooking the outer instance method guarantees
 * 100% compatibility with Lithium's entity collision optimizations as well as vanilla movement,
 * on both client and server, with full stair/slab step-up support.
 */
@Mixin(Entity.class)
abstract class VesselCollisionMixin {
    @Shadow public abstract Box getBoundingBox();
    @Shadow public abstract boolean isOnGround();
    @Shadow public abstract float getStepHeight();
    @Shadow private static Vec3d adjustMovementForCollisions(Vec3d movement, Box entityBoundingBox, List<VoxelShape> collisions) {
        throw new AssertionError();
    }

    @Inject(method = "adjustMovementForCollisions(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;",
            at = @At("RETURN"), cancellable = true)
    private void mcmax$collideWithVessels(Vec3d originalMovement, CallbackInfoReturnable<Vec3d> cir) {
        Entity self = (Entity) (Object) this;
        Vec3d resolved = cir.getReturnValue();
        if (resolved == null || resolved.lengthSquared() == 0.0) return;

        Box box = this.getBoundingBox();
        float stepH = this.getStepHeight();
        Box sweep = box.stretch(resolved).expand(0.05, Math.max(0.25, stepH + 0.1), 0.05);
        List<VoxelShape> shipShapes = VesselCollision.collectCollisions(self.getWorld(), self, sweep);
        if (shipShapes.isEmpty()) return;

        Vec3d adjusted = adjustMovementForCollisions(resolved, box, shipShapes);
        boolean hitHoriz = resolved.x != adjusted.x || resolved.z != adjusted.z;
        boolean onFloor = this.isOnGround() || (resolved.y < 0.0 && resolved.y != adjusted.y);

        // Full native step-up support so players walk smoothly up ship stairs, slabs, and deck lips!
        if (stepH > 0.0f && onFloor && hitHoriz) {
            Vec3d stepMove = adjustMovementForCollisions(new Vec3d(resolved.x, stepH, resolved.z), box, shipShapes);
            Vec3d stepUp = adjustMovementForCollisions(new Vec3d(0.0, stepH, 0.0), box.stretch(resolved.x, 0.0, resolved.z), shipShapes);
            if (stepUp.y < stepH) {
                Vec3d stepHoriz = adjustMovementForCollisions(new Vec3d(resolved.x, 0.0, resolved.z), box.offset(stepUp), shipShapes).add(stepUp);
                if (stepHoriz.horizontalLengthSquared() > stepMove.horizontalLengthSquared()) {
                    stepMove = stepHoriz;
                }
            }
            if (stepMove.horizontalLengthSquared() > adjusted.horizontalLengthSquared()) {
                Vec3d dropDown = adjustMovementForCollisions(new Vec3d(0.0, -stepMove.y + resolved.y, 0.0), box.offset(stepMove), shipShapes);
                adjusted = stepMove.add(dropDown);
            }
        }
        cir.setReturnValue(adjusted);
    }
}
