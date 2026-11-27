package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.*;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** Jewel-bright striped Emperor Angelfish schooling through sunlit coral reefs, lagoons, and outer reef drop-offs. */
public final class EmperorAngelfishEntity extends SchoolingFishEntity {
    public EmperorAngelfishEntity(EntityType<? extends EmperorAngelfishEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return FishEntity.createFishAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 5.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.15);
    }

    @Override protected void initGoals() {
        super.initGoals();
        goalSelector.add(1, new FleeEntityGoal<>(this, ReefSharkEntity.class, 9.0f, 1.4, 1.7));
    }

    public static boolean canSpawnInOcean(EntityType<EmperorAngelfishEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override public int getMaxGroupSize() { return 8; }
    @Override public ItemStack getBucketItem() { return new ItemStack(WildFauna.EMPEROR_ANGELFISH_BUCKET); }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_TROPICAL_FISH_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_TROPICAL_FISH_DEATH; }
    @Override protected SoundEvent getFlopSound() { return SoundEvents.ENTITY_TROPICAL_FISH_FLOP; }
}
