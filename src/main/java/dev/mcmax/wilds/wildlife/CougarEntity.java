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
 * Intelligent stalking predator of foothills, forests, mesas, and palisades.
 * Creeps silently, flanks when spotted, pounces from cover, retreats if gravely injured,
 * and can be pacified by tossing raw meat on the ground.
 */
public final class CougarEntity extends EcosystemAnimal {
    public CougarEntity(EntityType<? extends CougarEntity> type, World world) {
        super(type, world);
        this.hunger = 52f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    public static boolean canSpawn(EntityType<CougarEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.PODZOL)
                || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.RED_SAND)
                || floor.isOf(Blocks.TERRACOTTA) || floor.isOf(Blocks.GRANITE) || floor.isOf(Blocks.ANDESITE));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; } // Crepuscular / nocturnal hunter

    private static boolean isRawMeat(ItemStack s) {
        return s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_PRONGHORN) || s.isOf(WildFood.RAW_BOAR_MEAT)
            || s.isOf(WildFood.RAW_CARIBOU) || s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.RAW_PRIME_CUT)
            || s.isOf(Items.BEEF) || s.isOf(Items.MUTTON) || s.isOf(Items.RABBIT) || s.isOf(Items.PORKCHOP);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.35));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.15, CougarEntity::isRawMeat));
        goalSelector.add(3, new EcosystemGoals.StalkAndPounceGoal(this, 0.72, 1.25, 7.5f));
        goalSelector.add(4, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(5, new EcosystemGoals.CarcassScavengeGoal(this, 1.1));
        goalSelector.add(6, new EcosystemGoals.FollowScentTrailGoal(this, 0.92));
        goalSelector.add(7, new AnimalMateGoal(this, 1.0));
        goalSelector.add(8, new FollowParentGoal(this, 1.1));
        goalSelector.add(9, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(10, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(11, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));
        goalSelector.add(14, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RedDeerEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PronghornEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, BighornSheepEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, WildBoarEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, SheepEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PigEntity.class, 35, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, GoatEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RabbitEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PtarmiganEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RedSquirrelEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RoadrunnerEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, CoyoteEntity.class, 35, true, false,
            e -> hunger >= 60f && !isPacified() && !isBadlyInjured()));
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 40, true, false,
            p -> isHungry() && !isPacified() && !isBadlyInjured() && !isBaby()
                && (getWorld().isNight() || hunger >= 65f || squaredDistanceTo(p) < 64.0)));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return fallDistance > 7.0f && super.handleFallDamage(fallDistance - 5.0f, damageMultiplier, damageSource);
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isRawMeat(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.COUGAR.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.BIGCAT_GROWL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.96f; }
    @Override protected float getSoundVolume() { return 0.58f; }
}
