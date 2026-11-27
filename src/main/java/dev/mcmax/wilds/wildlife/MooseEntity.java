package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.*;
import org.jetbrains.annotations.Nullable;

/**
 * Towering semi-aquatic giant of boreal fens, tamarack bogs, larch valleys, and birch lakesides.
 * Adult bulls carry sweeping palmate antlers while cows are antlerless; wades deep into lakes to browse
 * aquatic plants and fiercely defends calves against predators!
 */
public final class MooseEntity extends EcosystemAnimal {
    private static final TrackedData<Boolean> IS_BULL = DataTracker.registerData(MooseEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private int attackAnimTimer;

    public MooseEntity(EntityType<? extends MooseEntity> type, World world) {
        super(type, world);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(IS_BULL, true);
    }

    public boolean isBull() { return dataTracker.get(IS_BULL); }
    public void setBull(boolean bull) { dataTracker.set(IS_BULL, bull); }
    public boolean hasAntlers() { return !isBaby() && isBull(); }
    @Override public boolean isAmphibious() { return true; }
    @Override public int getMaxAir() { return 1200; }

    @Override public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                           @Nullable EntityData entityData) {
        setBull(world.getRandom().nextBoolean());
        return super.initialize(world, difficulty, spawnReason, entityData);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 32.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
            .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.6)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.5)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.25);
    }

    public static boolean canSpawn(EntityType<MooseEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.COARSE_DIRT)
                || floor.isOf(Blocks.SNOW_BLOCK));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.ProtectYoungGoal(this, true));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.32, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                attackAnimTimer = 14;
            }
        });
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.12, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.15));
        goalSelector.add(6, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, false, false, true));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.95));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.88));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && attackAnimTimer > 0 && --attackAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildFood.CRANBERRY) || stack.isOf(WildFood.ELDERBERRY)
            || stack.isOf(WildFood.CLOUDBERRY) || stack.isOf(WildFood.FIDDLEHEAD)
            || stack.isOf(WildPlant.ARCTIC_WILLOW.asItem()) || stack.isOf(WildPlant.CATTAIL.asItem())
            || stack.isOf(Items.APPLE) || stack.isOf(Items.WHEAT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        MooseEntity calf = WildFauna.MOOSE.create(world);
        if (calf != null) calf.setBull(world.getRandom().nextBoolean());
        return calf;
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("McMaxBull", isBull());
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("McMaxBull")) setBull(nbt.getBoolean("McMaxBull"));
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.DEER_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_COW_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_COW_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.15f : 0.68f; }
    @Override protected float getSoundVolume() { return 0.62f; }
}
