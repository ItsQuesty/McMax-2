package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildSounds;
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
 * Stocky, fearless boreal taiga & alpine-ridge scavenger and mesopredator.
 * Sniffs carcasses from afar, hunts rodents, squirrels, and grouse, holds its ground in predator standoffs,
 * and packs fierce toughness well beyond its size!
 */
public final class WolverineEntity extends EcosystemAnimal {
    private int attackAnimTimer;

    public WolverineEntity(EntityType<? extends WolverineEntity> type, World world) {
        super(type, world);
        this.hunger = 50f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.5)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.45)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.05);
    }

    public static boolean canSpawn(EntityType<WolverineEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SNOW_BLOCK)
                || floor.isOf(Blocks.STONE));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }

    private static boolean isWolverineFood(ItemStack s) {
        return s.isOf(WildFood.RAW_CARIBOU) || s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_PRIME_CUT)
            || s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.CRANBERRY) || s.isOf(WildFood.BILBERRY)
            || s.isOf(Items.BEEF) || s.isOf(Items.RABBIT) || s.isOf(Items.MUTTON);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.32));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.18, WolverineEntity::isWolverineFood));
        goalSelector.add(3, new MeleeAttackGoal(this, 1.32, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                attackAnimTimer = 12;
            }
        });
        goalSelector.add(4, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(5, new EcosystemGoals.CarcassScavengeGoal(this, 1.15));
        goalSelector.add(6, new EcosystemGoals.FollowScentTrailGoal(this, 0.96));
        goalSelector.add(7, new AnimalMateGoal(this, 1.0));
        goalSelector.add(8, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 0.95));
        goalSelector.add(9, new EcosystemGoals.BrowseBerryBushGoal(this, 0.95));
        goalSelector.add(9, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(11, new FollowParentGoal(this, 1.1));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.92));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(14, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RabbitEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PtarmiganEntity.class, 24, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RedSquirrelEntity.class, 24, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && attackAnimTimer > 0 && --attackAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isWolverineFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.WOLVERINE.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.BOAR_GRUNT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_WOLF_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_WOLF_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.78f; }
    @Override protected float getSoundVolume() { return 0.50f; }
}
