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
 * Muscular rosette-spotted apex predator of cloud forests, kapok lowlands, limestone pinnacles, and mangroves.
 * Unlike other big cats, jaguars swim fearlessly through rivers to ambush capybaras, boars, fish, and wading players.
 */
public final class JaguarEntity extends EcosystemAnimal {
    public JaguarEntity(EntityType<? extends JaguarEntity> type, World world) {
        super(type, world);
        this.hunger = 54f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 28.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.15);
    }

    public static boolean canSpawn(EntityType<JaguarEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.MUD)
                || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.COARSE_DIRT));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }
    @Override public int getMaxAir() { return 1200; }
    @Override public boolean isAmphibious() { return true; }

    private static boolean isJaguarMeat(ItemStack s) {
        return s.isOf(WildFood.RAW_BOAR_MEAT) || s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_PRIME_CUT)
            || s.isOf(WildFood.RAW_TROUT) || s.isOf(Items.BEEF) || s.isOf(Items.PORKCHOP) || s.isOf(Items.SALMON);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.38));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.15, JaguarEntity::isJaguarMeat));
        goalSelector.add(3, new EcosystemGoals.StalkAndPounceGoal(this, 0.74, 1.28, 8.5f));
        goalSelector.add(4, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(5, new EcosystemGoals.CarcassScavengeGoal(this, 1.12));
        goalSelector.add(6, new EcosystemGoals.FollowScentTrailGoal(this, 0.94));
        goalSelector.add(7, new AnimalMateGoal(this, 1.0));
        goalSelector.add(8, new FollowParentGoal(this, 1.1));
        goalSelector.add(9, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(10, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(11, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.88));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));
        goalSelector.add(14, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, CapybaraEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, JungleTapirEntity.class, 26, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, WildBoarEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PigEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 38, true, false,
            p -> isHungry() && !isPacified() && !isBadlyInjured() && !isBaby()
                && (getWorld().isNight() || hunger >= 64f || squaredDistanceTo(p) < 64.0)));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return fallDistance > 8.0f && super.handleFallDamage(fallDistance - 6.0f, damageMultiplier, damageSource);
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isJaguarMeat(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.JAGUAR.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.BIGCAT_GROWL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.2f : 0.86f; }
    @Override protected float getSoundVolume() { return 0.62f; }
}
