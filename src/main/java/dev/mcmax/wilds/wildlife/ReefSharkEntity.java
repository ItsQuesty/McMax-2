package dev.mcmax.wilds.wildlife;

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
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Sleek marine apex predator patrolling coral lagoons, outer reef slopes, and kelp shelves.
 * Cruises gracefully hunting fish and squid, ignores healthy cautious swimmers unless provoked,
 * but senses bleeding/wounded swimmers (< 55% HP) in the water and strikes with snapping jaws!
 */
public final class ReefSharkEntity extends WaterCreatureEntity {
    public int biteAnimTicks;

    public ReefSharkEntity(EntityType<? extends ReefSharkEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 85, 10, 0.03f, 0.12f, true);
        this.lookControl = new YawAdjustingLookControl(this, 10);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 28.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.35)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28.0);
    }

    public static boolean canSpawnInOcean(EntityType<ReefSharkEntity> type, WorldAccess world, SpawnReason reason,
                                          BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && world.getFluidState(pos.down()).isIn(FluidTags.WATER)
            && dev.mcmax.water.Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.35, true) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                biteAnimTicks = 12;
                getWorld().sendEntityStatus(ReefSharkEntity.this, (byte) 4);
                playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 0.8f, 0.78f);
            }
        });
        goalSelector.add(2, new SwimAroundGoal(this, 1.0, 20));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, CodEntity.class, 28, true, false,
            e -> e.isTouchingWater() && getHealth() > getMaxHealth() * 0.35f));
        targetSelector.add(2, new ActiveTargetGoal<>(this, TropicalFishEntity.class, 30, true, false,
            e -> e.isTouchingWater() && getHealth() > getMaxHealth() * 0.35f));
        targetSelector.add(3, new ActiveTargetGoal<>(this, SquidEntity.class, 30, true, false,
            e -> e.isTouchingWater() && getHealth() > getMaxHealth() * 0.35f));
        targetSelector.add(3, new ActiveTargetGoal<>(this, HarborSealEntity.class, 35, true, false,
            e -> e.isTouchingWater() && getHealth() > getMaxHealth() * 0.35f));
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 25, true, false,
            p -> p.isTouchingWater() && p.getHealth() < p.getMaxHealth() * 0.55f && getHealth() > getMaxHealth() * 0.35f));
    }

    @Override public void handleStatus(byte status) {
        if (status == 4) {
            biteAnimTicks = 12;
        } else {
            super.handleStatus(status);
        }
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (biteAnimTicks > 0) biteAnimTicks--;
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_DOLPHIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_DOLPHIN_DEATH; }
    @Override public float getSoundPitch() { return 0.58f; }
}
