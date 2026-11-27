package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import java.util.EnumSet;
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
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Graceful broad-winged oceanic Manta Ray gliding across open saltwater sounds, reefs, and twilight pelagic seas.
 * Sweeps its articulated pectoral wings in slow rhythmic waves and glides peacefully beside swimmers and vessels.
 */
public final class MantaRayEntity extends WaterCreatureEntity {
    public MantaRayEntity(EntityType<? extends MantaRayEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 65, 10, 0.025f, 0.08f, true);
        this.lookControl = new YawAdjustingLookControl(this, 8);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 26.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.12);
    }

    public static boolean canSpawnInOcean(EntityType<MantaRayEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && world.getFluidState(pos.down()).isIn(FluidTags.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, ReefSharkEntity.class, 12.0f, 1.35, 1.55));
        goalSelector.add(1, new FleeEntityGoal<>(this, AbyssalLeviathanEntity.class, 24.0f, 1.5, 1.8));
        goalSelector.add(2, new ShipGlideGoal(this));
        goalSelector.add(3, new SwimAroundGoal(this, 1.0, 24));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 14.0f));
    }

    @Override public int getMinAmbientSoundDelay() { return 360; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_DOLPHIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_DOLPHIN_DEATH; }
    @Override public float getSoundPitch() { return 0.72f; }
    @Override protected float getSoundVolume() { return 0.40f; }

    /** Curious giant manta rays glide serenely beneath or beside passing vessels in clear coastal & pelagic waters. */
    private static final class ShipGlideGoal extends Goal {
        private final MantaRayEntity ray;
        private double tx, ty, tz;
        private int timer, cooldown;

        ShipGlideGoal(MantaRayEntity ray) {
            this.ray = ray;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (!ray.isTouchingWater() || (ray.age + ray.getId()) % 22 != 0) return false;
            var ships = ray.getWorld().getEntitiesByClass(
                dev.mcmax.wilds.nautical.VesselEntity.class, ray.getBoundingBox().expand(36.0, 12.0, 36.0), Entity::isAlive);
            if (ships.isEmpty()) return false;
            var ship = ships.getFirst();
            double side = (ray.getId() & 1) == 0 ? 7.5 : -7.5;
            double rad = Math.toRadians(ship.getYaw());
            tx = ship.getX() + Math.cos(rad) * side;
            tz = ship.getZ() + Math.sin(rad) * side;
            ty = Math.min(ray.getY(), ship.getY() - 2.5);
            timer = 80;
            return true;
        }

        @Override public void start() { ray.getNavigation().startMovingTo(tx, ty, tz, 1.05); }
        @Override public boolean shouldContinue() { return timer > 0 && ray.isTouchingWater() && !ray.getNavigation().isIdle(); }
        @Override public void tick() { timer--; }
        @Override public void stop() { cooldown = 90 + ray.getRandom().nextInt(60); }
    }
}
