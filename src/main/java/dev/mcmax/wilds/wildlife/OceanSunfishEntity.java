package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.AquaticMoveControl;
import net.minecraft.entity.ai.control.YawAdjustingLookControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** Gentle towering disc-shaped Ocean Sunfish (Mola mola) lazily waving tall fins through open pelagic seas. */
public final class OceanSunfishEntity extends WaterCreatureEntity {
    public OceanSunfishEntity(EntityType<? extends OceanSunfishEntity> type, World world) {
        super(type, world);
        this.moveControl = new AquaticMoveControl(this, 55, 8, 0.02f, 0.07f, true);
        this.lookControl = new YawAdjustingLookControl(this, 6);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 38.0)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.72);
    }

    public static boolean canSpawnInOcean(EntityType<OceanSunfishEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        return world.getFluidState(pos).isIn(FluidTags.WATER)
            && world.getBlockState(pos).isOf(Blocks.WATER)
            && world.getFluidState(pos.down()).isIn(FluidTags.WATER)
            && Salinity.isSaltwater(world, pos);
    }

    @Override protected EntityNavigation createNavigation(World world) { return new SwimNavigation(this, world); }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new SwimAroundGoal(this, 0.8, 36));
        goalSelector.add(2, new LookAtEntityGoal(this, PlayerEntity.class, 12.0f));
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SALMON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SALMON_DEATH; }
    @Override public float getSoundPitch() { return 0.55f; }
}
