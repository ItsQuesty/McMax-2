package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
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
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Iconic long-distance tundra and boreal migrator crowned with broad palmate antlers.
 * Travels in cohesive regional herds following continental currents, digs through snow for rock lichen,
 * and relays predator alarms across open lichen plains.
 */
public final class CaribouEntity extends EcosystemAnimal {
    public CaribouEntity(EntityType<? extends CaribouEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    public static boolean canSpawn(EntityType<CaribouEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.65));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 19.0, 1.65));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, false));
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.15));
        goalSelector.add(6, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.95));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, true));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 1.05));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(13, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildFood.CROWBERRY)
            || stack.isOf(WildFood.CRANBERRY) || stack.isOf(WildFood.ELDERBERRY)
            || stack.isOf(WildPlant.ROCK_LICHEN.asItem()) || stack.isOf(WildPlant.ARCTIC_WILLOW.asItem())
            || stack.isOf(WildPlant.GLACIER_LILY.asItem()) || stack.isOf(Items.WHEAT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.CARIBOU.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.DEER_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GOAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GOAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.84f; }
    @Override protected float getSoundVolume() { return 0.52f; }
}
