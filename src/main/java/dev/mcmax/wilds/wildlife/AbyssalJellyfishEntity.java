package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.AquaticMoveControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Bioluminescent deep-sea medusa drifting in glowing vertical pulses through twilight seas and abyssal trenches.
 * Illuminates the dark depths and stings careless swimmers on contact with brief venomous shock.
 */
public final class AbyssalJellyfishEntity extends WaterCreatureEntity {
    private int stingCooldown;

    public AbyssalJellyfishEntity(EntityType<? extends AbyssalJellyfishEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 60, 8, 0.015f, 0.06f, true);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.65);
    }

    public static boolean canSpawnInDeepOcean(EntityType<AbyssalJellyfishEntity> type, WorldAccess world,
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
        goalSelector.add(1, new SwimAroundGoal(this, 0.75, 36));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (stingCooldown > 0) stingCooldown--;
        if (isTouchingWater()) {
            // Rhythmic vertical medusa bell propulsion pulse
            double pulse = MathHelper.sin((age + getId() * 7) * 0.11f) * 0.016;
            setVelocity(getVelocity().x * 0.94, getVelocity().y * 0.88 + pulse, getVelocity().z * 0.94);
            if (getWorld().isClient && age % 12 == 0) {
                getWorld().addParticle(ParticleTypes.GLOW,
                    getX() + (random.nextDouble() - 0.5) * 0.6,
                    getY() + 0.35 + (random.nextDouble() - 0.5) * 0.3,
                    getZ() + (random.nextDouble() - 0.5) * 0.6,
                    0, -0.01, 0);
            }
            if (!getWorld().isClient && stingCooldown == 0 && age % 5 == 0) {
                for (LivingEntity other : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(0.35),
                    e -> e != this && !(e instanceof AbyssalJellyfishEntity) && !(e instanceof AbyssalKrakenEntity) && e.isAlive())) {
                    other.damage(getDamageSources().mobAttack(this), 2.5f);
                    other.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 65, 0));
                    playSound(SoundEvents.ENTITY_PUFFER_FISH_STING, 0.65f, 1.35f);
                    stingCooldown = 30;
                    break;
                }
            }
        }
    }

    @Override public int getMinAmbientSoundDelay() { return 360; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.JELLYFISH_PULSE; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GLOW_SQUID_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GLOW_SQUID_DEATH; }
    @Override public float getSoundPitch() { return 1.02f; }
    @Override public float getSoundVolume() { return 0.28f; }
}
