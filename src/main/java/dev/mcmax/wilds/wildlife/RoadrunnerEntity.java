package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildSounds;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Lightning-fast crested desert & canyon Roadrunner sprinting across sandstone mesas, kopjes, and thornveld.
 * Venom-immune snake hunter that darts in to dispatch Desert Rattlesnakes, field mice, and small prey!
 */
public final class RoadrunnerEntity extends EcosystemAnimal {
    public RoadrunnerEntity(EntityType<? extends RoadrunnerEntity> type, World world) {
        super(type, world);
        this.hunger = 46f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 8.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.39)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 22.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    public static boolean canSpawn(EntityType<RoadrunnerEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA)
                || floor.isOf(Blocks.ORANGE_TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
                || floor.isOf(Blocks.SANDSTONE) || floor.isOf(Blocks.RED_SANDSTONE)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.GRASS_BLOCK));
    }

    @Override public boolean isPredator() { return true; }

    /** Roadrunners are naturally resilient against rattlesnake venom! */
    @Override public boolean canHaveStatusEffect(StatusEffectInstance effect) {
        if (effect.getEffectType() == StatusEffects.POISON) return false;
        return super.canHaveStatusEffect(effect);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.65));
        goalSelector.add(1, new FleeEntityGoal<>(this, CoyoteEntity.class, 16.0f, 1.45, 1.75));
        goalSelector.add(1, new FleeEntityGoal<>(this, CougarEntity.class, 16.0f, 1.45, 1.75));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.42, false));
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(3, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(4, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.05, false));
        goalSelector.add(5, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, true));
        goalSelector.add(7, new FollowParentGoal(this, 1.15));
        goalSelector.add(8, new WanderAroundFarGoal(this, 1.05));
        goalSelector.add(9, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(10, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RattlesnakeEntity.class, 16, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RabbitEntity.class, 28, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        Vec3d v = getVelocity();
        if (!isOnGround() && v.y < 0.0) {
            setVelocity(v.multiply(1.0, 0.65, 1.0));
        }
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.PRICKLY_PEAR_FRUIT) || stack.isOf(WildFood.WILD_FIG)
            || stack.isOf(Items.SPIDER_EYE) || stack.isOf(Items.WHEAT_SEEDS) || stack.isOf(Items.RABBIT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.ROADRUNNER.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.PTARMIGAN_CLUCK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CHICKEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CHICKEN_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.55f : 1.32f; }
    @Override protected float getSoundVolume() { return 0.44f; }
}
