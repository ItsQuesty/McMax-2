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
 * Clever masked Woodland Raccoon prowling forests, riverbanks, and camps at dusk and night.
 * Sneaks into exposed outdoor chests, barrels, and smokers to pilfer food, carries its prize to
 * the nearest riverbank to wash and eat it, and flees from pet Cats, tamed Wolves, and sprinting players!
 */
public final class RaccoonEntity extends EcosystemAnimal {
    public RaccoonEntity(EntityType<? extends RaccoonEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.29)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0);
    }

    public static boolean canSpawn(EntityType<RaccoonEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.GRAVEL));
    }

    @Override public boolean isDiurnal() { return false; }
    /** Feeding a woodland raccoon earns a 5-minute camp truce against exposed-storage raids! */
    @Override protected int handFeedPacifyTicks() { return 6000; }

    private static boolean isRaccoonFood(ItemStack s) {
        return s.isOf(WildFood.BLACKBERRY) || s.isOf(WildFood.BILBERRY) || s.isOf(WildFood.ELDERBERRY)
            || s.isOf(WildFood.CRANBERRY) || s.isOf(WildFood.PORCINI) || s.isOf(WildFood.HERB_FLATBREAD)
            || s.isOf(WildFood.RAW_TROUT) || s.isOf(WildFood.WILD_EGG)
            || s.isOf(Items.SWEET_BERRIES) || s.isOf(Items.APPLE) || s.isOf(Items.COD);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, CatEntity.class, 14.0f, 1.35, 1.6));
        goalSelector.add(1, new FleeEntityGoal<>(this, WolfEntity.class, 14.0f, 1.35, 1.6,
            w -> w instanceof WolfEntity wolf && wolf.isTamed()));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.4));
        goalSelector.add(2, new EscapeDangerGoal(this, 1.45));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(3, new TemptGoal(this, 1.12, RaccoonEntity::isRaccoonFood, false));
        goalSelector.add(4, new StorageRaiderGoals.RaidExposedStorageGoal(this, 1.18, true));
        goalSelector.add(4, new EcosystemGoals.ScavengeFoodGoal(this, 1.22, RaccoonEntity::isRaccoonFood));
        goalSelector.add(5, new EcosystemGoals.BrowseBerryBushGoal(this, 1.08));
        goalSelector.add(5, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(5, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(7, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 9.0f));
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return isRaccoonFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.RACCOON.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.RACCOON_CHITTER; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_FOX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_FOX_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.32f : 0.98f; }
    @Override protected float getSoundVolume() { return 0.48f; }
}
