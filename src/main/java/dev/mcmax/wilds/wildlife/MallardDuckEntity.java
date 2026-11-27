package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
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

/** Dabbling river, marsh, and lake waterfowl that floats, drinks, dabbles along banks, and scatters from predators. */
public final class MallardDuckEntity extends EcosystemAnimal {
    public float flapProgress, maxWingDeviation, prevMaxWingDeviation, prevFlapProgress;
    public float flapSpeed = 1.0f;

    public MallardDuckEntity(EntityType<? extends MallardDuckEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24);
    }

    public static boolean canSpawn(EntityType<MallardDuckEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY)
                || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.ROOTED_DIRT));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.45));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.55));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.1, this::isBreedingItem, false));
        goalSelector.add(5, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.DrinkAtWaterGoal(this, 1.05));
        goalSelector.add(7, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(8, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.0, false));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, false));
        goalSelector.add(9, new FollowParentGoal(this, 1.1));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.95));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 6.0f));
        goalSelector.add(13, new LookAroundGoal(this));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        prevFlapProgress = flapProgress;
        prevMaxWingDeviation = maxWingDeviation;
        maxWingDeviation = MathHelper.clamp(maxWingDeviation + (isOnGround() || isTouchingWater() ? -0.3f : 1.2f), 0.0f, 1.0f);
        if (!isOnGround() && !isTouchingWater() && flapSpeed < 1.0f) flapSpeed = 1.0f;
        flapSpeed *= 0.9f;
        Vec3d velocity = getVelocity();
        if (!isOnGround() && !isTouchingWater() && velocity.y < 0.0) {
            setVelocity(velocity.multiply(1.0, 0.6, 1.0));
        }
        flapProgress += flapSpeed * 2.0f;
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override public boolean isAmphibious() { return true; }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildPlant.OATS.asItem()) || stack.isOf(WildFood.SEA_LETTUCE)
            || stack.isOf(WildFood.WILD_MINT) || stack.isOf(WildFood.CRANBERRY)
            || stack.isOf(Items.WHEAT_SEEDS) || stack.isOf(Items.BEETROOT_SEEDS);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.MALLARD_DUCK.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.DUCK_QUACK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CHICKEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CHICKEN_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.32f : 0.98f; }
    @Override protected float getSoundVolume() { return 0.48f; }
}
