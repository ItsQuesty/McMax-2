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
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** Clever benthic Reef & Seamount Octopus that explores seafloors and jets away in a defensive ink puff when hurt. */
public final class ReefOctopusEntity extends WaterCreatureEntity {
    public ReefOctopusEntity(EntityType<? extends ReefOctopusEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 75, 12, 0.025f, 0.1f, true);
        this.lookControl = new YawAdjustingLookControl(this, 10);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.05);
    }

    public static boolean canSpawnInOcean(EntityType<ReefOctopusEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) { return new SwimNavigation(this, world); }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, ReefSharkEntity.class, 10.0f, 1.4, 1.7));
        goalSelector.add(1, new FleeEntityGoal<>(this, OrcaEntity.class, 12.0f, 1.4, 1.7));
        goalSelector.add(2, new SwimAroundGoal(this, 0.9, 28));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
    }

    @Override public boolean damage(DamageSource source, float amount) {
        boolean hurt = super.damage(source, amount);
        if (hurt && !getWorld().isClient && getWorld() instanceof ServerWorld sw) {
            playSound(SoundEvents.ENTITY_SQUID_SQUIRT, 0.7f, 1.1f);
            sw.spawnParticles(ParticleTypes.SQUID_INK, getX(), getBodyY(0.5), getZ(), 18, 0.45, 0.35, 0.45, 0.08);
            if (source.getAttacker() != null) {
                Vec3d away = getPos().subtract(source.getAttacker().getPos()).normalize();
                setVelocity(away.x * 0.85, 0.18, away.z * 0.85);
                velocityModified = true;
            }
        }
        return hurt;
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SQUID_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SQUID_DEATH; }
    @Override public float getSoundPitch() { return 1.05f; }
}
