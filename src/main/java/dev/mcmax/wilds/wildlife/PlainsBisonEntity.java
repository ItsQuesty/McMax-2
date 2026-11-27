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
 * Massive, shaggy-shouldered grassland and steppe megafauna herbivore grazing in protective herds.
 * Adult bulls and cows fiercely defend calves with bone-rattling horn charges and migrate across open prairies.
 */
public final class PlainsBisonEntity extends EcosystemAnimal {
    private int chargeAnimTimer;

    public PlainsBisonEntity(EntityType<? extends PlainsBisonEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 34.0)
            .add(EntityAttributes.GENERIC_ARMOR, 3.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
            .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.8)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.65)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.05);
    }

    public static boolean canSpawn(EntityType<PlainsBisonEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL)
                || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.SAND));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.ProtectYoungGoal(this, true));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.38, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                playSound(SoundEvents.ENTITY_GOAT_RAM_IMPACT, 1.0f, 0.65f);
                chargeAnimTimer = 14;
            }
        });
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.1, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.15));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.85));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, true));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.96));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 9.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this).setGroupRevenge());
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && chargeAnimTimer > 0 && --chargeAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildPlant.BLUESTEM.asItem())
            || stack.isOf(WildPlant.OATS.asItem()) || stack.isOf(WildPlant.GOLDEN_GOLDENROD.asItem())
            || stack.isOf(WildPlant.PRAIRIE_SAGE.asItem()) || stack.isOf(Items.WHEAT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.PLAINS_BISON.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_COW_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_COW_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_COW_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.12f : 0.62f; }
    @Override protected float getSoundVolume() { return 0.65f; }
}
