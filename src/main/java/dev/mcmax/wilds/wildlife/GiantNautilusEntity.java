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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Ancient chambered-shell marine cephalopod drifting along reef drop-offs, twilight seas, and sunken seamounts.
 * Propels itself in gentle rhythmic jet bursts with bubble trails and drops Nautilus Shells and Calamari.
 */
public final class GiantNautilusEntity extends WaterCreatureEntity {
    public GiantNautilusEntity(EntityType<? extends GiantNautilusEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 70, 10, 0.02f, 0.08f, true);
        this.lookControl = new YawAdjustingLookControl(this, 8);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
            .add(EntityAttributes.GENERIC_ARMOR, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.85);
    }

    public static boolean canSpawnInOcean(EntityType<GiantNautilusEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, ReefSharkEntity.class, 10.0f, 1.3, 1.5));
        goalSelector.add(1, new FleeEntityGoal<>(this, AbyssalAnglerfishEntity.class, 10.0f, 1.3, 1.5));
        goalSelector.add(2, new SwimAroundGoal(this, 0.9, 30));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (getWorld().isClient && isTouchingWater() && age % 16 == 0) {
            getWorld().addParticle(ParticleTypes.BUBBLE, getX(), getY() + 0.35, getZ(), 0, 0.04, 0);
        }
    }

    @Override public int getMinAmbientSoundDelay() { return 360; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SHULKER_HURT_CLOSED; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SQUID_DEATH; }
    @Override public float getSoundPitch() { return 0.85f; }
    @Override public float getSoundVolume() { return 0.35f; }
}
