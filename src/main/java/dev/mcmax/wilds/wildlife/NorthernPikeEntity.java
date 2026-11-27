package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.AquaticMoveControl;
import net.minecraft.entity.ai.control.YawAdjustingLookControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.passive.SalmonEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** Sleek ambush predator fish of freshwater reed lakes, slow rivers, and cypress backwaters; hunts River Trout! */
public final class NorthernPikeEntity extends WaterCreatureEntity {
    public NorthernPikeEntity(EntityType<? extends NorthernPikeEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 85, 12, 0.03f, 0.12f, true);
        this.lookControl = new YawAdjustingLookControl(this, 10);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.32)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 16.0);
    }

    public static boolean canSpawnInFreshwater(EntityType<NorthernPikeEntity> type, WorldAccess world,
                                               SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && !Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) { return new SwimNavigation(this, world); }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, RiverOtterEntity.class, 9.0f, 1.4, 1.7));
        goalSelector.add(1, new FleeEntityGoal<>(this, GrizzlyBearEntity.class, 10.0f, 1.4, 1.7));
        goalSelector.add(1, new FleeEntityGoal<>(this, MarshCrocodileEntity.class, 10.0f, 1.4, 1.7));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.45, true));
        goalSelector.add(3, new SwimAroundGoal(this, 0.85, 32));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 35, true, false, Entity::isTouchingWater));
        targetSelector.add(3, new ActiveTargetGoal<>(this, SalmonEntity.class, 40, true, false, Entity::isTouchingWater));
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SALMON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SALMON_DEATH; }
    @Override public float getSoundPitch() { return 0.82f; }
}
