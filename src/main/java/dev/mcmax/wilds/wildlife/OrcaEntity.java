package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import dev.mcmax.wilds.WildSounds;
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
 * Majestic oceanic Orca (Killer Whale) cruising cold sounds, kelp shelves, and twilight seas in pods.
 * Hunts Harbor Seals, Reef Sharks, and Bluefin Tuna, accompanies sailing ships, breaches dramatically above waves,
 * and calls with authentic clicks/whistles!
 */
public final class OrcaEntity extends WaterCreatureEntity {
    private int breachCooldown = 280;

    public OrcaEntity(EntityType<? extends OrcaEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 75, 12, 0.035f, 0.13f, true);
        this.lookControl = new YawAdjustingLookControl(this, 10);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 65.0)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.42)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 9.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 36.0);
    }

    public static boolean canSpawnInOcean(EntityType<OrcaEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && world.getFluidState(pos.down()).isIn(FluidTags.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) { return new SwimNavigation(this, world); }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.45, true));
        goalSelector.add(2, new PodAndShipCruiseGoal(this));
        goalSelector.add(3, new SwimAroundGoal(this, 1.05, 22));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 16.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, HarborSealEntity.class, 35, true, false, Entity::isTouchingWater));
        targetSelector.add(2, new ActiveTargetGoal<>(this, EmperorPenguinEntity.class, 32, true, false, Entity::isTouchingWater));
        targetSelector.add(3, new ActiveTargetGoal<>(this, ReefSharkEntity.class, 40, true, false, Entity::isTouchingWater));
        targetSelector.add(3, new ActiveTargetGoal<>(this, BluefinTunaEntity.class, 35, true, false, Entity::isTouchingWater));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && isTouchingWater()) {
            if (breachCooldown > 0) breachCooldown--;
            else if (getWorld().isAir(getBlockPos().up(2)) && random.nextInt(120) == 0) {
                breachCooldown = 440 + random.nextInt(260);
                setVelocity(getVelocity().x * 1.4, 0.56, getVelocity().z * 1.4);
                velocityModified = true;
                playSound(SoundEvents.ENTITY_DOLPHIN_SPLASH, 0.95f, 0.65f);
                if (getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.SPLASH, getX(), getY() + 0.6, getZ(), 24, 0.9, 0.3, 0.9, 0.15);
                }
            }
        }
    }

    @Override public int getMinAmbientSoundDelay() { return 300; }
    @Override protected SoundEvent getAmbientSound() { return WildSounds.ORCA_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_DOLPHIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_DOLPHIN_DEATH; }
    @Override public float getSoundPitch() { return 0.94f; }
    @Override protected float getSoundVolume() { return 0.72f; }

    /** Keeps oceanic Orcas cruising together in cohesive pods and bow-riding alongside passing sailing vessels! */
    private static final class PodAndShipCruiseGoal extends Goal {
        private final OrcaEntity orca;
        private double tx, ty, tz;
        private int timer, cooldown;

        PodAndShipCruiseGoal(OrcaEntity orca) {
            this.orca = orca;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (!orca.isTouchingWater() || orca.getTarget() != null) return false;
            if ((orca.age + orca.getId()) % 18 != 0) return false;

            // 1. Accompany a nearby sailing ship at a respectful flank distance!
            var ships = orca.getWorld().getEntitiesByClass(
                dev.mcmax.wilds.nautical.VesselEntity.class, orca.getBoundingBox().expand(44.0, 14.0, 44.0), Entity::isAlive);
            if (!ships.isEmpty()) {
                var ship = ships.getFirst();
                double side = (orca.getId() & 1) == 0 ? 10.0 : -10.0;
                double rad = Math.toRadians(ship.getYaw());
                tx = ship.getX() + Math.cos(rad) * side;
                tz = ship.getZ() + Math.sin(rad) * side;
                ty = Math.min(orca.getY(), ship.getY() - 2.0);
                timer = 75;
                return true;
            }

            // 2. Stay together with nearby Orca podmates!
            var pod = orca.getWorld().getEntitiesByClass(
                OrcaEntity.class, orca.getBoundingBox().expand(38.0, 14.0, 38.0),
                m -> m != orca && m.isAlive() && m.isTouchingWater());
            if (!pod.isEmpty()) {
                double cx = 0, cy = 0, cz = 0;
                for (OrcaEntity mate : pod) { cx += mate.getX(); cy += mate.getY(); cz += mate.getZ(); }
                cx /= pod.size(); cy /= pod.size(); cz /= pod.size();
                if (orca.squaredDistanceTo(cx, cy, cz) > 144.0) {
                    tx = cx + (orca.getRandom().nextDouble() - 0.5) * 6.0;
                    ty = cy;
                    tz = cz + (orca.getRandom().nextDouble() - 0.5) * 6.0;
                    timer = 85;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            orca.getNavigation().startMovingTo(tx, ty, tz, 1.18);
        }

        @Override public boolean shouldContinue() {
            return timer > 0 && orca.isTouchingWater() && orca.getTarget() == null && !orca.getNavigation().isIdle();
        }

        @Override public void tick() { timer--; }

        @Override public void stop() {
            cooldown = 70 + orca.getRandom().nextInt(60);
        }
    }
}
