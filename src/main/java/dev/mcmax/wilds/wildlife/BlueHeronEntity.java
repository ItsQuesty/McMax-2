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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Stately long-legged Great Blue Heron stalking shallow rivers, oxbows, fens, mangroves, and tidal estuaries.
 * Freezes motionless at the water's edge before unleashing a spear-beak lunge at trout, salmon, frogs, mice, and crabs!
 */
public final class BlueHeronEntity extends EcosystemAnimal {
    private int strikeTimer;

    public BlueHeronEntity(EntityType<? extends BlueHeronEntity> type, World world) {
        super(type, world);
        this.hunger = 48f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 11.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    public static boolean canSpawn(EntityType<BlueHeronEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY)
                || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.ROOTED_DIRT));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isAmphibious() { return true; }

    private static boolean isHeronFood(ItemStack s) {
        return s.isOf(WildFood.RAW_TROUT) || s.isOf(WildFood.RAW_PIKE) || s.isOf(Items.SALMON) || s.isOf(Items.COD);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.35));
        goalSelector.add(2, new FleeEntityGoal<>(this, MarshCrocodileEntity.class, 12.0f, 1.35, 1.6));
        goalSelector.add(2, new FleeEntityGoal<>(this, CougarEntity.class, 14.0f, 1.35, 1.6));
        goalSelector.add(3, new EcosystemGoals.ScavengeFoodGoal(this, 1.15, BlueHeronEntity::isHeronFood));
        goalSelector.add(4, new MeleeAttackGoal(this, 1.3, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                playSound(SoundEvents.ENTITY_GENERIC_SPLASH, 0.65f, 1.15f);
                strikeTimer = 10;
            }
        });
        goalSelector.add(5, new AnimalMateGoal(this, 1.0));
        goalSelector.add(5, new TemptGoal(this, 1.1, BlueHeronEntity::isHeronFood, false));
        goalSelector.add(6, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.0, false));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(10, new FollowParentGoal(this, 1.1));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 18, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, SalmonEntity.class, 22, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, FrogEntity.class, 18, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, ShoreCrabEntity.class, 20, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, FieldMouseEntity.class, 24, true, false,
            e -> isHungry() && !isPacified() && !isBadlyInjured()));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        Vec3d v = getVelocity();
        if (!isOnGround() && !isTouchingWater() && v.y < 0.0) {
            setVelocity(v.multiply(1.0, 0.62, 1.0));
        }
        if (!getWorld().isClient) {
            if (strikeTimer > 0 && --strikeTimer == 0 && posture() == WildlifePosture.ATTACKING) {
                setPosture(WildlifePosture.IDLE);
            }
            if (getTarget() == null && isTouchingWater() && v.horizontalLengthSquared() < 0.0015) {
                setPosture(WildlifePosture.AMBUSH);
            } else if (posture() == WildlifePosture.AMBUSH && (!isTouchingWater() || v.horizontalLengthSquared() > 0.006)) {
                setPosture(WildlifePosture.IDLE);
            }
        }
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }
    @Override public boolean isBreedingItem(ItemStack stack) { return isHeronFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.BLUE_HERON.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.SEAGULL_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return MathHelper.clamp(isBaby() ? 1.15f : 0.66f, 0.5f, 1.8f); }
    @Override protected float getSoundVolume() { return 0.48f; }
}
