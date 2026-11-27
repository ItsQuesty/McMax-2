package dev.mcmax.wilds.wildlife;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.passive.SchoolingFishEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** Speckled freshwater trout schooling through McMax 2 mountain brooks, rivers, and glacial tarns, darting away from otters and wading bears. */
public final class RiverTroutEntity extends SchoolingFishEntity {
    public RiverTroutEntity(EntityType<? extends RiverTroutEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return FishEntity.createFishAttributes();
    }

    @Override protected void initGoals() {
        super.initGoals();
        goalSelector.add(1, new FleeEntityGoal<>(this, RiverOtterEntity.class, 7.0f, 1.4, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, NorthernPikeEntity.class, 7.5f, 1.45, 1.85));
        goalSelector.add(1, new FleeEntityGoal<>(this, GrizzlyBearEntity.class, 8.0f, 1.4, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, MarshCrocodileEntity.class, 8.0f, 1.4, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, JaguarEntity.class, 8.0f, 1.4, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, GoldenEagleEntity.class, 9.0f, 1.45, 1.85));
    }

    /** Supports elevated mountain streams and inland glacial lakes while avoiding marine saltwater. */
    public static boolean canSpawnInFreshwater(EntityType<RiverTroutEntity> type, WorldAccess world,
                                               SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && !dev.mcmax.water.Salinity.isSaltwater(world, pos)
            && (world.getFluidState(pos.down()).isIn(FluidTags.WATER) || world.getFluidState(pos.up()).isIn(FluidTags.WATER));
    }

    @Override public int getMaxGroupSize() { return 6; }
    @Override public ItemStack getBucketItem() { return new ItemStack(WildFauna.RIVER_TROUT_BUCKET); }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SALMON_DEATH; }
    @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) { return SoundEvents.ENTITY_SALMON_HURT; }
    @Override protected SoundEvent getFlopSound() { return SoundEvents.ENTITY_SALMON_FLOP; }
}
