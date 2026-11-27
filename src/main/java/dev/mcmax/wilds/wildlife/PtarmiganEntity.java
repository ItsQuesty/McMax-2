package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import dev.mcmax.wilds.Wilderness;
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

/** Plump highland, alpine, and tundra grouse that forages on heather moors, shelters from gales, and glides off ledges. */
public final class PtarmiganEntity extends EcosystemAnimal {
    public float flapProgress, maxWingDeviation, prevMaxWingDeviation, prevFlapProgress;
    public float flapSpeed = 1.0f;

    public PtarmiganEntity(EntityType<? extends PtarmiganEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25);
    }

    public static boolean canSpawn(EntityType<PtarmiganEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL)
                || floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.ANDESITE) || floor.isOf(Blocks.STONE) || floor.isOf(Wilderness.DOLOMITE));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.5));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 16.0, 1.55));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.1, this::isBreedingItem, false));
        goalSelector.add(5, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.0, false));
        goalSelector.add(8, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(8, new FollowParentGoal(this, 1.1));
        goalSelector.add(9, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.95));
        goalSelector.add(10, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(11, new LookAtEntityGoal(this, PlayerEntity.class, 6.0f));
        goalSelector.add(12, new LookAroundGoal(this));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        prevFlapProgress = flapProgress;
        prevMaxWingDeviation = maxWingDeviation;
        maxWingDeviation = MathHelper.clamp(maxWingDeviation + (isOnGround() ? -0.3f : 1.2f), 0.0f, 1.0f);
        if (!isOnGround() && flapSpeed < 1.0f) flapSpeed = 1.0f;
        flapSpeed *= 0.9f;
        Vec3d velocity = getVelocity();
        if (!isOnGround() && velocity.y < 0.0) {
            setVelocity(velocity.multiply(1.0, 0.58, 1.0));
        }
        flapProgress += flapSpeed * 2.0f;
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.BILBERRY) || stack.isOf(WildFood.CLOUDBERRY)
            || stack.isOf(WildFood.CRANBERRY) || stack.isOf(WildFood.ELDERBERRY)
            || stack.isOf(WildPlant.HEATHER.asItem()) || stack.isOf(Items.SWEET_BERRIES);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.PTARMIGAN.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.PTARMIGAN_CLUCK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_CHICKEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_CHICKEN_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.98f; }
    @Override protected float getSoundVolume() { return 0.42f; }
}
