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
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Ancient armored freshwater giant inhabiting deep rivers, gravel braidplains, glacial tarns, and reed lakes.
 * Strictly avoids ocean saltwater, cruises riverbeds probing for food, and occasionally breaches the surface!
 */
public final class RiverSturgeonEntity extends WaterCreatureEntity {
    private int breachCooldown = 260;

    public RiverSturgeonEntity(EntityType<? extends RiverSturgeonEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 75, 12, 0.025f, 0.1f, true);
        this.lookControl = new YawAdjustingLookControl(this, 10);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.05);
    }

    public static boolean canSpawnInFreshwater(EntityType<RiverSturgeonEntity> type, WorldAccess world,
                                               SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && !Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, GrizzlyBearEntity.class, 10.0f, 1.4, 1.65));
        goalSelector.add(1, new FleeEntityGoal<>(this, MarshCrocodileEntity.class, 10.0f, 1.4, 1.65));
        goalSelector.add(2, new SwimAroundGoal(this, 1.0, 28));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && isTouchingWater()) {
            if (breachCooldown > 0) breachCooldown--;
            else if (getWorld().isAir(getBlockPos().up(2)) && random.nextInt(90) == 0) {
                breachCooldown = 380 + random.nextInt(260);
                setVelocity(getVelocity().x * 1.4, 0.46, getVelocity().z * 1.4);
                velocityModified = true;
                playSound(SoundEvents.ENTITY_DOLPHIN_SPLASH, 0.7f, 0.85f);
                if (getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.SPLASH, getX(), getY() + 0.4, getZ(), 14, 0.45, 0.15, 0.45, 0.1);
                }
            }
        }
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SALMON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SALMON_DEATH; }
    @Override public float getSoundPitch() { return 0.65f; }
}
