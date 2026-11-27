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
 * Tuxedoed Emperor Penguin waddling along polar sea-ice, glaciers, and fjord shingle while torpedo-diving underwater!
 * Hunts cod, salmon, and bluefin tuna, huddles cleanly in colonies, and anchors the polar predator web for Orcas & Polar Bears.
 */
public final class EmperorPenguinEntity extends EcosystemAnimal {
    public EmperorPenguinEntity(EntityType<? extends EmperorPenguinEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.22)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0);
    }

    public static boolean canSpawn(EntityType<EmperorPenguinEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.PACKED_ICE) || floor.isOf(Blocks.BLUE_ICE)
                || floor.isOf(Blocks.ICE) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SAND)
                || floor.isOf(Blocks.STONE));
    }

    @Override public boolean isAmphibious() { return true; }
    @Override public int getMaxAir() { return 2400; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.45));
        goalSelector.add(2, new FleeEntityGoal<>(this, PolarBearEntity.class, 16.0f, 1.35, 1.65));
        goalSelector.add(2, new FleeEntityGoal<>(this, OrcaEntity.class, 22.0f, 1.5, 1.85));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.45));
        goalSelector.add(3, new EcosystemGoals.ScavengeFoodGoal(this, 1.2, this::isBreedingItem));
        goalSelector.add(4, new MeleeAttackGoal(this, 1.35, false));
        goalSelector.add(5, new AnimalMateGoal(this, 1.0));
        goalSelector.add(5, new TemptGoal(this, 1.12, this::isBreedingItem, false));
        goalSelector.add(6, new FollowParentGoal(this, 1.1));
        goalSelector.add(7, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.85));
        goalSelector.add(8, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, true));
        goalSelector.add(9, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.92));
        goalSelector.add(10, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(11, new LookAtEntityGoal(this, PlayerEntity.class, 9.0f));
        goalSelector.add(12, new LookAroundGoal(this));

        targetSelector.add(1, new ActiveTargetGoal<>(this, CodEntity.class, 22, true, false,
            e -> isHungry() && e.isTouchingWater()));
        targetSelector.add(1, new ActiveTargetGoal<>(this, SalmonEntity.class, 22, true, false,
            e -> isHungry() && e.isTouchingWater()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, BluefinTunaEntity.class, 28, true, false,
            e -> isHungry() && e.isTouchingWater()));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(Items.COD) || stack.isOf(Items.SALMON)
            || stack.isOf(WildFood.RAW_TUNA) || stack.isOf(WildFood.RAW_TROUT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.EMPEROR_PENGUIN.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.DUCK_QUACK; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.45f : 0.78f; }
    @Override protected float getSoundVolume() { return 0.46f; }
}
