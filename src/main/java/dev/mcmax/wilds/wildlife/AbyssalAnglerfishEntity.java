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
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.passive.*;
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
 * Ferocious deep-sea ambush predator lurking in abyssal trenches, hydrothermal vents, and sunken seamounts.
 * Dangles a bioluminescent esca lure in the pitch dark before lunging with oversized fang-lined jaws!
 */
public final class AbyssalAnglerfishEntity extends WaterCreatureEntity {
    private static final TrackedData<Integer> BITE_TICKS =
        DataTracker.registerData(AbyssalAnglerfishEntity.class, TrackedDataHandlerRegistry.INTEGER);

    public AbyssalAnglerfishEntity(EntityType<? extends AbyssalAnglerfishEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 85, 14, 0.03f, 0.11f, true);
        this.lookControl = new YawAdjustingLookControl(this, 12);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 34.0)
            .add(EntityAttributes.GENERIC_ARMOR, 3.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.25)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    public static boolean canSpawnInAbyss(EntityType<AbyssalAnglerfishEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return pos.getY() <= 38
            && world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(BITE_TICKS, 0);
    }

    public int getBiteTicks() { return dataTracker.get(BITE_TICKS); }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.38, true) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                dataTracker.set(BITE_TICKS, 14);
                playSound(dev.mcmax.wilds.WildSounds.ANGLER_SNAP, 0.85f, 0.96f);
            }
        });
        goalSelector.add(2, new SwimAroundGoal(this, 0.85, 24));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 16, true, false,
            p -> p.isTouchingWater() && (!(p instanceof PlayerEntity pl) || (!pl.isCreative() && !pl.isSpectator()))));
        targetSelector.add(3, new ActiveTargetGoal<>(this, CodEntity.class, 22, true, false, Entity::isTouchingWater));
        targetSelector.add(3, new ActiveTargetGoal<>(this, GlowSquidEntity.class, 22, true, false, Entity::isTouchingWater));
        targetSelector.add(4, new ActiveTargetGoal<>(this, GiantNautilusEntity.class, 24, true, false, Entity::isTouchingWater));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient) {
            int b = getBiteTicks();
            if (b > 0) dataTracker.set(BITE_TICKS, b - 1);
        } else if (isTouchingWater() && age % 10 == 0) {
            double rad = Math.toRadians(bodyYaw);
            double lx = getX() - Math.sin(rad) * 0.9;
            double lz = getZ() + Math.cos(rad) * 0.9;
            getWorld().addParticle(ParticleTypes.GLOW, lx, getY() + 0.85, lz, 0, 0.01, 0);
        }
    }

    @Override public int getMinAmbientSoundDelay() { return 340; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GUARDIAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GUARDIAN_DEATH; }
    @Override public float getSoundPitch() { return 0.78f; }
    @Override public float getSoundVolume() { return 0.45f; }
}
