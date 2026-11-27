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
 * Tiny scurrying Field Mouse inhabiting meadows, woodlands, prairies, and farm edges.
 * Digs tiny earth burrows, flees from cats, owls, eagles, and snakes, and sneaks into exposed
 * outdoor chests and barrels to nibble single pieces of food or grain!
 */
public final class FieldMouseEntity extends EcosystemAnimal {
    public FieldMouseEntity(EntityType<? extends FieldMouseEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 5.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30);
    }

    public static boolean canSpawn(EntityType<FieldMouseEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.DIRT)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.MOSS_BLOCK));
    }

    @Override protected int handFeedPacifyTicks() { return 4800; }

    private static boolean isMouseFood(ItemStack s) {
        return s.isOf(Items.WHEAT) || s.isOf(Items.WHEAT_SEEDS) || s.isOf(WildFood.FORAGE_FODDER)
            || s.isOf(WildFood.BLACKBERRY) || s.isOf(WildFood.BILBERRY) || s.isOf(WildFood.ELDERBERRY)
            || s.isOf(WildFood.CRANBERRY) || s.isOf(WildFood.HERB_FLATBREAD) || s.isOf(Items.SWEET_BERRIES);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, CatEntity.class, 12.0f, 1.5, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, OcelotEntity.class, 12.0f, 1.5, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, WolfEntity.class, 10.0f, 1.45, 1.7));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 12.0, 1.6));
        goalSelector.add(2, new FleeEntityGoal<>(this, PlayerEntity.class, 6.0f, 1.35, 1.6,
            p -> p instanceof PlayerEntity pl && !pl.isSneaking() && !isMouseFood(pl.getMainHandStack())));
        goalSelector.add(2, new EscapeDangerGoal(this, 1.6));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(3, new TemptGoal(this, 1.1, FieldMouseEntity::isMouseFood, true));
        goalSelector.add(4, new StorageRaiderGoals.RaidExposedStorageGoal(this, 1.22, false));
        goalSelector.add(5, new EcosystemGoals.ScavengeFoodGoal(this, 1.2, FieldMouseEntity::isMouseFood));
        goalSelector.add(5, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 1.1));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(6, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(7, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 6.0f));
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isMouseFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.FIELD_MOUSE.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 280; }
    @Override protected SoundEvent getAmbientSound() { return WildSounds.MOUSE_SQUEAK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_RABBIT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_RABBIT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.45f : 1.12f; }
    @Override protected float getSoundVolume() { return 0.35f; }
}
