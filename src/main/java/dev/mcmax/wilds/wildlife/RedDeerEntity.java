package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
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
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/** Woodland and meadow browser that grazes in mixed stag/doe herds, drinks at streams, shelters from storms, and relays predator alarms. */
public final class RedDeerEntity extends EcosystemAnimal {
    private static final TrackedData<Boolean> IS_STAG = DataTracker.registerData(RedDeerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    public RedDeerEntity(EntityType<? extends RedDeerEntity> type, World world) {
        super(type, world);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(IS_STAG, true);
    }

    public boolean isStag() { return dataTracker.get(IS_STAG); }
    public void setStag(boolean stag) { dataTracker.set(IS_STAG, stag); }
    /** Adult stags display branching antlers; does and fawns are naturally antlerless. */
    public boolean hasAntlers() { return !isBaby() && isStag(); }

    @Override public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                           @Nullable EntityData entityData) {
        setStag(world.getRandom().nextBoolean());
        return super.initialize(world, difficulty, spawnReason, entityData);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    public static boolean canSpawn(EntityType<RedDeerEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.COARSE_DIRT)
                || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.ROOTED_DIRT));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.65));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 18.0, 1.62));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, false));
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FleeEntityGoal<>(this, PlayerEntity.class, 7.0f, 1.35, 1.6,
            player -> player.isSprinting() && !isBreedingItem(player.getMainHandStack())));
        goalSelector.add(6, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.05));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(9, new FollowParentGoal(this, 1.15));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, true));
        goalSelector.add(11, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.98));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(14, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildPlant.OATS.asItem()) || stack.isOf(WildFood.BILBERRY)
            || stack.isOf(WildFood.BLACKBERRY) || stack.isOf(WildFood.ELDERBERRY) || stack.isOf(WildFood.CRANBERRY)
            || stack.isOf(WildFood.WILD_LEEK) || stack.isOf(WildFood.FIDDLEHEAD)
            || stack.isOf(WildPlant.GLACIER_LILY.asItem())
            || stack.isOf(Items.WHEAT) || stack.isOf(Items.APPLE);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        RedDeerEntity fawn = WildFauna.RED_DEER.create(world);
        if (fawn != null) fawn.setStag(world.getRandom().nextBoolean());
        return fawn;
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("McMaxStag", isStag());
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("McMaxStag")) setStag(nbt.getBoolean("McMaxStag"));
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.DEER_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GOAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GOAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.32f : 0.98f; }
    @Override protected float getSoundVolume() { return 0.50f; }
}
