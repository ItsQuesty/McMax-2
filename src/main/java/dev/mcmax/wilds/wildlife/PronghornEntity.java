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
 * Blazing-fast North American steppe and prairie antelope with forked horns and flashing white rump alarm.
 * Outruns cougars and wolves across open grassland and migrates coherently in wide-ranging herds.
 */
public final class PronghornEntity extends EcosystemAnimal {
    public PronghornEntity(EntityType<? extends PronghornEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.36)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.15);
    }

    public static boolean canSpawn(EntityType<PronghornEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.SAND)
                || floor.isOf(Blocks.TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA) || floor.isOf(Blocks.GRAVEL)
                || floor.isOf(Blocks.BASALT) || floor.isOf(dev.mcmax.wilds.MarineBlocks.VOLCANIC_ASH));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.75));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 22.0, 1.78));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, false));
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FleeEntityGoal<>(this, PlayerEntity.class, 9.0f, 1.45, 1.75,
            p -> p.isSprinting() && !isBreedingItem(p.getMainHandStack())));
        goalSelector.add(6, new FollowParentGoal(this, 1.2));
        goalSelector.add(7, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(8, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(9, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.95));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, false));
        goalSelector.add(11, new EcosystemGoals.RegionalHerdMigrationGoal(this, 1.08));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.95));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 9.0f));
        goalSelector.add(14, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildPlant.PRAIRIE_SAGE.asItem())
            || stack.isOf(WildPlant.GOLDEN_GOLDENROD.asItem()) || stack.isOf(WildPlant.WILD_LAVENDER.asItem())
            || stack.isOf(WildPlant.OATS.asItem()) || stack.isOf(WildPlant.BLUESTEM.asItem()) || stack.isOf(Items.WHEAT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.PRONGHORN.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.DEER_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GOAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GOAT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.38f : 1.12f; }
    @Override protected float getSoundVolume() { return 0.44f; }
}
