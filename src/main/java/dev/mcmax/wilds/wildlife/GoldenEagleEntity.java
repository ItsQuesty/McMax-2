package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.Wilderness;
import java.util.EnumSet;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Majestic soaring raptor of cliffs, alpine peaks, and highlands.
 * Rides mountain thermals in broad circular glides, then folds its wings into high-speed stoop dives onto prey!
 */
public final class GoldenEagleEntity extends EcosystemAnimal {
    private Vec3d thermalCenter;
    private float circleAngle;

    public GoldenEagleEntity(EntityType<? extends GoldenEagleEntity> type, World world) {
        super(type, world);
        this.moveControl = new FlightMoveControl(this, 16, true);
        this.hunger = 50f;
        this.circleAngle = this.random.nextFloat() * MathHelper.TAU;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.58)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40.0);
    }

    public static boolean canSpawn(EntityType<GoldenEagleEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, net.minecraft.util.math.random.Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.GRAVEL)
                || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.GRANITE) || floor.isOf(Blocks.ANDESITE)
                || floor.isOf(Blocks.TERRACOTTA) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.BASALT)
                || floor.isOf(dev.mcmax.wilds.MarineBlocks.VOLCANIC_ASH) || floor.isOf(Wilderness.DOLOMITE));
    }

    @Override public boolean isPredator() { return true; }

    @Override protected EntityNavigation createNavigation(World world) {
        BirdNavigation nav = new BirdNavigation(this, world);
        nav.setCanPathThroughDoors(false);
        nav.setCanSwim(true);
        return nav;
    }

    private static boolean isRaptorFood(ItemStack s) {
        return s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.RAW_TROUT) || s.isOf(Items.RABBIT) || s.isOf(Items.SALMON);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.2));
        goalSelector.add(2, new StoopDiveGoal(this));
        goalSelector.add(3, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.1, true));
        goalSelector.add(3, new EcosystemGoals.PerchAndRoostGoal(this, 1.05, true));
        goalSelector.add(4, new SoarThermalGoal(this));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RabbitEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RedSquirrelEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RoadrunnerEntity.class, 26, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RattlesnakeEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PtarmiganEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, MallardDuckEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && e.getWorld().isAir(e.getBlockPos().up())));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override protected void fall(double heightDifference, boolean onGround, net.minecraft.block.BlockState state, BlockPos landedPosition) {}

    @Override public boolean isBreedingItem(ItemStack stack) { return isRaptorFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.GOLDEN_EAGLE.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 340; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.EAGLE_CRY; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return 0.96f; }
    @Override protected float getSoundVolume() { return 0.58f; }

    /** Broad circular thermal soaring high above mountain slopes and valleys. */
    private static final class SoarThermalGoal extends Goal {
        private final GoldenEagleEntity eagle;
        SoarThermalGoal(GoldenEagleEntity eagle) {
            this.eagle = eagle;
            setControls(EnumSet.of(Control.MOVE));
        }
        @Override public boolean canStart() {
            return eagle.getTarget() == null && !eagle.inSevereWeather();
        }
        @Override public boolean shouldContinue() {
            return eagle.getTarget() == null && !eagle.inSevereWeather();
        }
        @Override public void start() {
            if (eagle.thermalCenter == null) eagle.thermalCenter = eagle.getPos();
            eagle.setPosture(WildlifePosture.SOARING);
        }
        @Override public void tick() {
            if (eagle.thermalCenter == null || eagle.squaredDistanceTo(eagle.thermalCenter) > 2500.0) {
                eagle.thermalCenter = eagle.getPos();
            }
            eagle.circleAngle += 0.045f;
            double radius = 16.0;
            double tx = eagle.thermalCenter.x + Math.cos(eagle.circleAngle) * radius;
            double tz = eagle.thermalCenter.z + Math.sin(eagle.circleAngle) * radius;
            int groundY = eagle.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, (int) tx, (int) tz);
            double ty = Math.min(eagle.getWorld().getTopY() - 12, groundY + 18.0 + Math.sin(eagle.circleAngle * 2.0) * 3.0);
            eagle.getMoveControl().moveTo(tx, ty, tz, 1.0);
            eagle.setPosture(WildlifePosture.SOARING);
        }
        @Override public void stop() {
            if (eagle.posture() == WildlifePosture.SOARING) eagle.setPosture(WildlifePosture.IDLE);
        }
    }

    /** Folded-wing stoop dive onto spotted prey, followed by a quick climb back onto the thermal. */
    private static final class StoopDiveGoal extends Goal {
        private final GoldenEagleEntity eagle;
        private int strikeCooldown;
        StoopDiveGoal(GoldenEagleEntity eagle) {
            this.eagle = eagle;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }
        @Override public boolean canStart() {
            LivingEntity t = eagle.getTarget();
            return t != null && t.isAlive() && !eagle.isBadlyInjured();
        }
        @Override public boolean shouldContinue() {
            LivingEntity t = eagle.getTarget();
            return t != null && t.isAlive() && !eagle.isBadlyInjured() && eagle.squaredDistanceTo(t) < 2000.0;
        }
        @Override public void tick() {
            LivingEntity target = eagle.getTarget();
            if (target == null) return;
            if (strikeCooldown > 0) strikeCooldown--;
            eagle.getLookControl().lookAt(target, 35f, 35f);
            boolean diving = eagle.getY() > target.getY() + 2.5;
            eagle.setPosture(diving ? WildlifePosture.DIVING : WildlifePosture.ATTACKING);
            eagle.getMoveControl().moveTo(target.getX(), target.getY() + 0.5, target.getZ(), diving ? 1.55 : 1.15);
            if (eagle.squaredDistanceTo(target) <= 3.6 && strikeCooldown == 0) {
                eagle.tryAttack(target);
                eagle.setVelocity(eagle.getVelocity().x, 0.52, eagle.getVelocity().z);
                eagle.velocityModified = true;
                strikeCooldown = 30;
            }
        }
        @Override public void stop() {
            eagle.setPosture(WildlifePosture.SOARING);
        }
    }
}
