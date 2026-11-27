package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Armored semi-aquatic ambush predator of cypress blackwater, tidal mangroves, and floodplains.
 * Floats motionless near reedbeds until drinking prey or wading players draw near, then lunges with snapping jaws.
 */
public final class MarshCrocodileEntity extends EcosystemAnimal {
    public MarshCrocodileEntity(EntityType<? extends MarshCrocodileEntity> type, World world) {
        super(type, world);
        this.hunger = 50f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 28.0)
            .add(EntityAttributes.GENERIC_ARMOR, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 20.0);
    }

    public static boolean canSpawn(EntityType<MarshCrocodileEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.GRASS_BLOCK)
                || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.WATER));
    }

    @Override public boolean isPredator() { return true; }
    @Override public int getMaxAir() { return 2400; }
    @Override public boolean isAmphibious() { return true; }

    private static boolean isCrocFood(ItemStack s) {
        return s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.RAW_TROUT) || s.isOf(WildFood.RAW_PIKE)
            || s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_BOAR_MEAT)
            || s.isOf(Items.SALMON) || s.isOf(Items.COD) || s.isOf(Items.CHICKEN) || s.isOf(Items.BEEF);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.2));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.05, MarshCrocodileEntity::isCrocFood));
        goalSelector.add(3, new EcosystemGoals.WaterAmbushGoal(this, 1.25));
        goalSelector.add(4, new EcosystemGoals.CarcassScavengeGoal(this, 0.95));
        goalSelector.add(5, new AnimalMateGoal(this, 0.9));
        goalSelector.add(6, new FollowParentGoal(this, 1.0));
        goalSelector.add(7, new WanderAroundFarGoal(this, 0.78));
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(9, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, MallardDuckEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, CapybaraEntity.class, 24, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && squaredDistanceTo(e) < 121.0));
        targetSelector.add(2, new ActiveTargetGoal<>(this, JungleTapirEntity.class, 28, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && squaredDistanceTo(e) < 121.0));
        targetSelector.add(2, new ActiveTargetGoal<>(this, BlueHeronEntity.class, 26, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && squaredDistanceTo(e) < 100.0));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RiverBeaverEntity.class, 28, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FrogEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RedDeerEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && squaredDistanceTo(e) < 100.0));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PigEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured() && squaredDistanceTo(e) < 100.0));
        targetSelector.add(3, new ActiveTargetGoal<>(this, ChickenEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RiverOtterEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 30, true, false,
            p -> isHungry() && !isPacified() && !isBadlyInjured() && !isBaby()
                && (p.isTouchingWater() || squaredDistanceTo(p) < 49.0)));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && getTarget() == null && isTouchingWater() && getVelocity().horizontalLengthSquared() < 0.002) {
            setPosture(WildlifePosture.AMBUSH);
        } else if (!getWorld().isClient && posture() == WildlifePosture.AMBUSH && !isTouchingWater()) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isCrocFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.MARSH_CROCODILE.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.CROCODILE_BELLOW; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_TURTLE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_TURTLE_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.96f; }
    @Override protected float getSoundVolume() { return 0.58f; }
}
