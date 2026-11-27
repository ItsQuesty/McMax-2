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
 * Clever, lean arid-steppe, mesa, and canyon Coyote hunting rabbits, roadrunners, and mice at dusk.
 * Tracks prey scent trails, scavenges carcasses, howls across canyons at twilight, and yields to Cougars and Grizzlies!
 */
public final class CoyoteEntity extends EcosystemAnimal {
    public CoyoteEntity(EntityType<? extends CoyoteEntity> type, World world) {
        super(type, world);
        this.hunger = 48f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 26.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.05);
    }

    public static boolean canSpawn(EntityType<CoyoteEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.SAND)
                || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA) || floor.isOf(Blocks.ORANGE_TERRACOTTA)
                || floor.isOf(Blocks.YELLOW_TERRACOTTA) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SANDSTONE));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }

    private static boolean isCoyoteFood(ItemStack s) {
        return s.isOf(WildFood.RAW_PRONGHORN) || s.isOf(WildFood.RAW_FOWL) || s.isOf(WildFood.RAW_VENISON)
            || s.isOf(WildFood.PRICKLY_PEAR_FRUIT) || s.isOf(Items.RABBIT) || s.isOf(Items.CHICKEN) || s.isOf(Items.MUTTON);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.4));
        goalSelector.add(1, new FleeEntityGoal<>(this, CougarEntity.class, 16.0f, 1.38, 1.65));
        goalSelector.add(1, new FleeEntityGoal<>(this, GrizzlyBearEntity.class, 16.0f, 1.38, 1.65));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.2, CoyoteEntity::isCoyoteFood));
        goalSelector.add(3, new MeleeAttackGoal(this, 1.32, false));
        goalSelector.add(4, new EcosystemGoals.CarcassScavengeGoal(this, 1.15));
        goalSelector.add(5, new EcosystemGoals.FollowScentTrailGoal(this, 0.96));
        goalSelector.add(6, new AnimalMateGoal(this, 1.0));
        goalSelector.add(6, new TemptGoal(this, 1.15, CoyoteEntity::isCoyoteFood, false));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 0.98));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.92));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, true));
        goalSelector.add(10, new FollowParentGoal(this, 1.1));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this).setGroupRevenge());
        targetSelector.add(2, new ActiveTargetGoal<>(this, RabbitEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RoadrunnerEntity.class, 24, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 18, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, ChickenEntity.class, 25, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, PronghornEntity.class, 45, true, false,
            e -> e.isBaby() && hunger >= 60f && !isPacified() && !isBadlyInjured()));
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isCoyoteFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.COYOTE.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.WOLF_HOWL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_WOLF_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_WOLF_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.52f : 1.28f; }
    @Override protected float getSoundVolume() { return 0.52f; }
}
