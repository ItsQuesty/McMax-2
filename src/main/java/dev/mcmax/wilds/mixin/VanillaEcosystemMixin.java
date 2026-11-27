package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.wildlife.VanillaEcosystemGoals;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enriches vanilla passive and predatory animals with McMax 2 living-world ecology:
 * coordinated herd migration, riverbank drinking, storm sheltering, predator panic cascades,
 * scent tracking, kill-site scavenging, and apex standoffs.
 */
@Mixin(MobEntity.class)
public abstract class VanillaEcosystemMixin {
    @Shadow @Final protected GoalSelector goalSelector;
    @Shadow @Final protected GoalSelector targetSelector;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mcmax$enrichVanillaEcology(EntityType<? extends MobEntity> entityType, World world, CallbackInfo ci) {
        if (world != null && !world.isClient && (Object) this instanceof PathAwareEntity mob) {
            VanillaEcosystemGoals.enrich(mob, this.goalSelector, this.targetSelector);
        }
    }
}
