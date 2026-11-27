package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.*;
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
 * Venomous desert & canyon pit viper that coils and rattles an unmistakable warning before striking.
 * Shelters in dug sandy burrows during blistering midday sun and hunts rabbits and rodents at dusk.
 */
public final class RattlesnakeEntity extends EcosystemAnimal {
    private int strikeTimer;

    public RattlesnakeEntity(EntityType<? extends RattlesnakeEntity> type, World world) {
        super(type, world);
        this.hunger = 45f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 10.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 16.0);
    }

    public static boolean canSpawn(EntityType<RattlesnakeEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA)
                || floor.isOf(Blocks.ORANGE_TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
                || floor.isOf(Blocks.SANDSTONE) || floor.isOf(Blocks.RED_SANDSTONE) || floor.isOf(Blocks.GRAVEL)
                || floor.isOf(Blocks.COARSE_DIRT));
    }

    @Override public boolean isPredator() { return true; }
    @Override public boolean isDiurnal() { return false; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.InjuryRetreatGoal(this, 1.35));
        goalSelector.add(2, new WildlifeShelterGoals.RattlesnakeCoilWarningGoal(this));
        goalSelector.add(3, new MeleeAttackGoal(this, 1.32, false) {
            @Override protected void attack(LivingEntity target) {
                setPosture(WildlifePosture.ATTACKING);
                strikeTimer = 12;
                WildlifeShelterGoals.venomousBite(RattlesnakeEntity.this, target);
            }
        });
        goalSelector.add(4, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 0.95));
        goalSelector.add(5, new AnimalMateGoal(this, 0.9));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(7, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RabbitEntity.class, 22, true, false,
            e -> isHungry() && !isBadlyInjured()));
        targetSelector.add(3, new ActiveTargetGoal<>(this, FennecFoxEntity.class, 35, true, false,
            e -> hunger >= 65f && !isBadlyInjured()));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && strikeTimer > 0 && --strikeTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(Items.RABBIT) || stack.isOf(WildFood.WILD_EGG) || stack.isOf(Items.CHICKEN);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.RATTLESNAKE.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 360; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.RATTLESNAKE_RATTLE; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SILVERFISH_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SILVERFISH_DEATH; }
    @Override public float getSoundPitch() { return 0.96f; }
    @Override protected float getSoundVolume() { return 0.32f; }
}
