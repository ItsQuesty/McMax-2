package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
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
 * Playful cold-coast, fjord shingle, and icefoot marine mammal.
 * Hauls out onto shingle bars to bask and wave its flippers, dives gracefully for salmon and cod,
 * and bolts into deep water when polar bears or reef sharks approach.
 */
public final class HarborSealEntity extends EcosystemAnimal {
    public HarborSealEntity(EntityType<? extends HarborSealEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.22)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0);
    }

    public static boolean canSpawn(EntityType<HarborSealEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.SNOW_BLOCK)
                || floor.isOf(Blocks.PACKED_ICE) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.BASALT)
                || floor.isOf(Blocks.GRASS_BLOCK));
    }

    @Override public int getMaxAir() { return 3000; }
    @Override public boolean isAmphibious() { return true; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.5));
        goalSelector.add(2, new FleeEntityGoal<>(this, PolarBearEntity.class, 16.0f, 1.35, 1.65));
        goalSelector.add(2, new FleeEntityGoal<>(this, OrcaEntity.class, 22.0f, 1.5, 1.8));
        goalSelector.add(2, new FleeEntityGoal<>(this, ReefSharkEntity.class, 16.0f, 1.4, 1.7));
        goalSelector.add(3, new EcosystemGoals.ScavengeFoodGoal(this, 1.25, this::isBreedingItem));
        goalSelector.add(4, new MeleeAttackGoal(this, 1.3, false));
        goalSelector.add(5, new AnimalMateGoal(this, 1.0));
        goalSelector.add(6, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(7, new FollowParentGoal(this, 1.1));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.85));
        goalSelector.add(8, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, true));
        goalSelector.add(9, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(10, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(11, new LookAroundGoal(this));

        targetSelector.add(1, new ActiveTargetGoal<>(this, SalmonEntity.class, 22, true, false, e -> isHungry()));
        targetSelector.add(1, new ActiveTargetGoal<>(this, CodEntity.class, 22, true, false, e -> isHungry()));
        targetSelector.add(1, new ActiveTargetGoal<>(this, BluefinTunaEntity.class, 26, true, false, e -> isHungry()));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(Items.SALMON) || stack.isOf(Items.COD)
            || stack.isOf(WildFood.RAW_TROUT) || stack.isOf(WildFood.RAW_TUNA);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.HARBOR_SEAL.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.SEAL_BARK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_DOLPHIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_DOLPHIN_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.28f : 0.96f; }
    @Override protected float getSoundVolume() { return 0.52f; }
}
