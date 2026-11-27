package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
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
 * Silent nocturnal woodland & boreal forest raptor with tufted ear-plumes and broad muffled wings.
 * Roosts calmly in tree crowns by day, builds canopy Bird Nests, and glides through moonlit forests
 * hunting rabbits, ptarmigans, and small game.
 */
public final class GreatHornedOwlEntity extends EcosystemAnimal {
    private Vec3d patrolCenter;
    private float angle;

    public GreatHornedOwlEntity(EntityType<? extends GreatHornedOwlEntity> type, World world) {
        super(type, world);
        this.moveControl = new FlightMoveControl(this, 16, true);
        this.hunger = 48f;
        this.angle = this.random.nextFloat() * MathHelper.TAU;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
            .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.54)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 36.0);
    }

    public static boolean canSpawn(EntityType<GreatHornedOwlEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, net.minecraft.util.math.random.Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.OAK_LEAVES) || floor.isOf(Blocks.SPRUCE_LEAVES));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }

    @Override protected EntityNavigation createNavigation(World world) {
        BirdNavigation nav = new BirdNavigation(this, world);
        nav.setCanSwim(true);
        return nav;
    }

    private static boolean isOwlFood(ItemStack s) {
        return s.isOf(Items.RABBIT) || s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.RAW_TROUT) || s.isOf(Items.CHICKEN);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.2));
        goalSelector.add(2, new SilentSwoopGoal(this));
        goalSelector.add(3, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.0, true));
        goalSelector.add(3, new EcosystemGoals.PerchAndRoostGoal(this, 1.0, true));
        goalSelector.add(4, new NocturnalGlideGoal(this));
        goalSelector.add(5, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 18, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && getWorld().isNight()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RedSquirrelEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && getWorld().isNight()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RabbitEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && getWorld().isNight()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PtarmiganEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && getWorld().isNight()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, ChickenEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && getWorld().isNight()));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }
    @Override protected void fall(double h, boolean onGround, net.minecraft.block.BlockState s, BlockPos p) {}

    @Override public boolean isBreedingItem(ItemStack stack) { return isOwlFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.GREAT_HORNED_OWL.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 340; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.OWL_HOOT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return 0.98f; }
    @Override protected float getSoundVolume() { return 0.55f; }

    private static final class NocturnalGlideGoal extends Goal {
        private final GreatHornedOwlEntity owl;
        NocturnalGlideGoal(GreatHornedOwlEntity owl) {
            this.owl = owl;
            setControls(EnumSet.of(Control.MOVE));
        }
        @Override public boolean canStart() {
            return owl.getTarget() == null && !owl.inSevereWeather()
                && (owl.getWorld().isNight() || owl.getRandom().nextInt(12) == 0);
        }
        @Override public boolean shouldContinue() { return owl.getTarget() == null && !owl.inSevereWeather() && owl.getWorld().isNight(); }
        @Override public void start() {
            if (owl.patrolCenter == null) owl.patrolCenter = owl.getPos();
            owl.setPosture(WildlifePosture.SOARING);
        }
        @Override public void tick() {
            if (owl.patrolCenter == null || owl.squaredDistanceTo(owl.patrolCenter) > 1600.0) owl.patrolCenter = owl.getPos();
            owl.angle += 0.048f;
            double tx = owl.patrolCenter.x + Math.cos(owl.angle) * 14.0;
            double tz = owl.patrolCenter.z + Math.sin(owl.angle) * 14.0;
            int groundY = owl.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, (int) tx, (int) tz);
            owl.getMoveControl().moveTo(tx, Math.min(owl.getWorld().getTopY() - 12, groundY + 10.0), tz, 1.0);
            owl.setPosture(WildlifePosture.SOARING);
        }
        @Override public void stop() {
            if (owl.posture() == WildlifePosture.SOARING) owl.setPosture(WildlifePosture.IDLE);
        }
    }

    private static final class SilentSwoopGoal extends Goal {
        private final GreatHornedOwlEntity owl;
        private int strikeCd;
        SilentSwoopGoal(GreatHornedOwlEntity owl) {
            this.owl = owl;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }
        @Override public boolean canStart() {
            LivingEntity t = owl.getTarget();
            return t != null && t.isAlive() && !owl.isBadlyInjured();
        }
        @Override public boolean shouldContinue() { return canStart() && owl.squaredDistanceTo(owl.getTarget()) < 1600.0; }
        @Override public void tick() {
            LivingEntity t = owl.getTarget();
            if (t == null) return;
            if (strikeCd > 0) strikeCd--;
            owl.getLookControl().lookAt(t, 35f, 35f);
            boolean diving = owl.getY() > t.getY() + 2.0;
            owl.setPosture(diving ? WildlifePosture.DIVING : WildlifePosture.ATTACKING);
            owl.getMoveControl().moveTo(t.getX(), t.getY() + 0.4, t.getZ(), diving ? 1.45 : 1.15);
            if (owl.squaredDistanceTo(t) <= 3.2 && strikeCd == 0) {
                owl.tryAttack(t);
                owl.setVelocity(owl.getVelocity().x, 0.45, owl.getVelocity().z);
                owl.velocityModified = true;
                strikeCd = 28;
            }
        }
        @Override public void stop() { owl.setPosture(WildlifePosture.SOARING); }
    }
}
