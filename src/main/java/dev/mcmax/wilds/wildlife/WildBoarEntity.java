package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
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
 * Bristly woodland tusker traveling in family sounders through beech, oak, aspen, and birch forests.
 * Roots through mossy soil to unearth wild Morels and Golden Chanterelles, digs Animal Burrows,
 * and delivers fierce defensive tusk charges when provoked!
 */
public final class WildBoarEntity extends EcosystemAnimal {
    private int tuskAnimTimer;

    public WildBoarEntity(EntityType<? extends WildBoarEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 18.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
            .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.1)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
    }

    public static boolean canSpawn(EntityType<WildBoarEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.MUD));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.5));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, true));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.35, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                tuskAnimTimer = 12;
            }
        });
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.15));
        goalSelector.add(6, new WildlifeShelterGoals.BoarRootingForFungiGoal(this));
        goalSelector.add(6, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(7, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 0.95));
        goalSelector.add(8, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, false));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.95));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.9));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this).setGroupRevenge());
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && tuskAnimTimer > 0 && --tuskAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildFood.MOREL) || stack.isOf(WildFood.CHANTERELLE)
            || stack.isOf(WildFood.PORCINI) || stack.isOf(WildFood.WILD_ONION) || stack.isOf(WildFood.FIDDLEHEAD)
            || stack.isOf(WildFood.ELDERBERRY) || stack.isOf(WildFood.TARO_ROOT) || stack.isOf(WildFood.WILD_GARLIC)
            || stack.isOf(Items.CARROT) || stack.isOf(Items.POTATO) || stack.isOf(Items.APPLE);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.WILD_BOAR.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.BOAR_GRUNT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_HOGLIN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_HOGLIN_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.28f : 0.94f; }
    @Override protected float getSoundVolume() { return 0.52f; }
}
