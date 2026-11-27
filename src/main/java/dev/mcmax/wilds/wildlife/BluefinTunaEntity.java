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

/** Swift metallic-blue schooling pelagic ocean fish cruising sounds, kelp shelves, reefs, and twilight seas. */
public final class BluefinTunaEntity extends SchoolingFishEntity {
    public BluefinTunaEntity(EntityType<? extends BluefinTunaEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return FishEntity.createFishAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 8.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.35);
    }

    @Override protected void initGoals() {
        super.initGoals();
        goalSelector.add(1, new FleeEntityGoal<>(this, ReefSharkEntity.class, 10.0f, 1.45, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, OrcaEntity.class, 14.0f, 1.5, 1.85));
    }

    public static boolean canSpawnInOcean(EntityType<BluefinTunaEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override public int getMaxGroupSize() { return 7; }
    @Override public ItemStack getBucketItem() { return new ItemStack(WildFauna.BLUEFIN_TUNA_BUCKET); }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SALMON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SALMON_DEATH; }
    @Override protected SoundEvent getFlopSound() { return SoundEvents.ENTITY_SALMON_FLOP; }
}
