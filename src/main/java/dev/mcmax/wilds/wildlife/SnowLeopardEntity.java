package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.Wilderness;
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
 * Ghost of the high peaks: sure-footed alpine and tundra stalking predator with a massive counterbalance tail.
 * Hunts Bighorn Sheep, Goats, and Ptarmigans across dolomite ledges, leaps chasms safely, and flanks players.
 */
public final class SnowLeopardEntity extends EcosystemAnimal {
    public SnowLeopardEntity(EntityType<? extends SnowLeopardEntity> type, World world) {
        super(type, world);
        this.hunger = 50f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 30.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.25);
    }

    public static boolean canSpawn(EntityType<SnowLeopardEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CALCITE)
                || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.ANDESITE) || floor.isOf(Blocks.GRASS_BLOCK)
                || floor.isOf(Blocks.PODZOL) || floor.isOf(Wilderness.DOLOMITE));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }

    private static boolean isMeat(ItemStack s) {
        return s.isOf(WildFood.RAW_PRIME_CUT) || s.isOf(WildFood.RAW_CARIBOU) || s.isOf(WildFood.RAW_FOWL)
            || s.isOf(WildFood.RAW_VENISON) || s.isOf(Items.MUTTON) || s.isOf(Items.RABBIT) || s.isOf(Items.BEEF);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.38));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.15, SnowLeopardEntity::isMeat));
        goalSelector.add(3, new EcosystemGoals.StalkAndPounceGoal(this, 0.74, 1.28, 7.0f));
        goalSelector.add(4, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(5, new EcosystemGoals.CarcassScavengeGoal(this, 1.12));
        goalSelector.add(6, new EcosystemGoals.FollowScentTrailGoal(this, 0.95));
        goalSelector.add(7, new AnimalMateGoal(this, 1.0));
        goalSelector.add(8, new FollowParentGoal(this, 1.1));
        goalSelector.add(9, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, true));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.88));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, BighornSheepEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, CaribouEntity.class, 26, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, GoatEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PtarmiganEntity.class, 18, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RabbitEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(4, new ActiveTargetGoal<>(this, PlayerEntity.class, 45, true, false,
            p -> isHungry() && !isPacified() && !isBadlyInjured() && !isBaby()
                && (getWorld().isNight() || hunger >= 68f)));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return fallDistance > 11.0f && super.handleFallDamage(fallDistance - 10.0f, damageMultiplier, damageSource);
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isMeat(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.SNOW_LEOPARD.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.BIGCAT_GROWL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.28f : 1.04f; }
    @Override protected float getSoundVolume() { return 0.55f; }
}
