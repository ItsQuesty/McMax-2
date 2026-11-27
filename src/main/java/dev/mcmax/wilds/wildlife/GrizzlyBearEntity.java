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
 * Territorial apex omnivore of boreal taigas, fens, and riverlands.
 * Stands upright in REARING warning before charging encroaching players, fishes salmon/trout in rivers,
 * forages wild berries, and can be appeased with dropped fish or berries.
 */
public final class GrizzlyBearEntity extends EcosystemAnimal {
    private int attackAnimTimer;

    public GrizzlyBearEntity(EntityType<? extends GrizzlyBearEntity> type, World world) {
        super(type, world);
        this.hunger = 45f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 36.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.5)
            .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.35)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.45)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    public static boolean canSpawn(EntityType<GrizzlyBearEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.COARSE_DIRT));
    }

    @Override public boolean isPredator() { return true; }

    private static boolean isBearFood(ItemStack s) {
        return s.isOf(WildFood.RAW_TROUT) || s.isOf(WildFood.RAW_PIKE) || s.isOf(WildFood.RAW_STURGEON)
            || s.isOf(Items.SALMON) || s.isOf(Items.COD)
            || s.isOf(WildFood.BILBERRY) || s.isOf(WildFood.CLOUDBERRY) || s.isOf(WildFood.BLACKBERRY)
            || s.isOf(WildFood.CROWBERRY) || s.isOf(WildFood.ELDERBERRY) || s.isOf(WildFood.CRANBERRY)
            || s.isOf(WildFood.PORCINI) || s.isOf(Items.SWEET_BERRIES) || s.isOf(Items.HONEYCOMB)
            || s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_CARIBOU);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.3));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.1, GrizzlyBearEntity::isBearFood));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, true));
        goalSelector.add(3, new EcosystemGoals.TerritorialWarningGoal(this));
        goalSelector.add(4, new MeleeAttackGoal(this, 1.28, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                attackAnimTimer = 14;
            }
        });
        goalSelector.add(5, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(6, new EcosystemGoals.GrizzlyRiverFishingGoal(this));
        goalSelector.add(7, new EcosystemGoals.CarcassScavengeGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.FollowScentTrailGoal(this, 0.88));
        goalSelector.add(9, new AnimalMateGoal(this, 1.0));
        goalSelector.add(10, new FollowParentGoal(this, 1.15));
        goalSelector.add(11, new EcosystemGoals.BrowseBerryBushGoal(this, 0.98));
        goalSelector.add(11, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(12, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(13, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.85));
        goalSelector.add(14, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(15, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(16, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(17, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 20, true, false,
            e -> isHungry() && !isPacified()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, NorthernPikeEntity.class, 24, true, false,
            e -> isHungry() && !isPacified()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, SalmonEntity.class, 20, true, false,
            e -> isHungry() && !isPacified()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, RedDeerEntity.class, 45, true, false,
            e -> hunger >= 65f && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, CaribouEntity.class, 45, true, false,
            e -> hunger >= 65f && !isPacified() && !isBadlyInjured()));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && attackAnimTimer > 0 && --attackAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isBearFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.GRIZZLY_BEAR.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return isBaby() ? SoundEvents.ENTITY_POLAR_BEAR_AMBIENT_BABY : dev.mcmax.wilds.WildSounds.BEAR_ROAR; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_POLAR_BEAR_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_POLAR_BEAR_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.1f : 0.94f; }
    @Override protected float getSoundVolume() { return 0.70f; }
}
