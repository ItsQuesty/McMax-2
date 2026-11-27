package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildPlant;
import dev.mcmax.wilds.Wilderness;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Sure-footed highland & alpine herd mammal with sweeping curled horns and shearable alpine fleece.
 * Grazes alpine meadows (regrowing sheared wool), drinks at mountain streams, shelters in storms, bolts in herd waves
 * from Snow Leopards and Cougars, defends lambs, and delivers a defensive headbutt when provoked.
 */
public final class BighornSheepEntity extends EcosystemAnimal {
    private static final TrackedData<Boolean> SHEARED = DataTracker.registerData(BighornSheepEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private int ramAnimTimer;

    public BighornSheepEntity(EntityType<? extends BighornSheepEntity> type, World world) {
        super(type, world);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(SHEARED, false);
    }

    public boolean isSheared() { return dataTracker.get(SHEARED); }
    public void setSheared(boolean sheared) { dataTracker.set(SHEARED, sheared); }

    public void regrowFleece() {
        if (isSheared()) {
            setSheared(false);
            if (getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.8, getZ(), 4, 0.3, 0.25, 0.3, 0.02);
            }
        }
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 16.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4.5)
            .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.4)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.15);
    }

    public static boolean canSpawn(EntityType<BighornSheepEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CALCITE)
                || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.ANDESITE) || floor.isOf(Blocks.COARSE_DIRT)
                || floor.isOf(Blocks.BASALT) || floor.isOf(Blocks.BLACKSTONE) || floor.isOf(Blocks.TUFF)
                || floor.isOf(dev.mcmax.wilds.MarineBlocks.VOLCANIC_ASH) || floor.isOf(Wilderness.DOLOMITE));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 16.0, 1.5));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, true));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.3, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                playSound(SoundEvents.ENTITY_GOAT_RAM_IMPACT, 0.9f, 0.9f);
                ramAnimTimer = 14;
            }
        });
        goalSelector.add(3, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.15));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 0.95));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(9, new EcosystemGoals.PredatorStandoffGoal(this));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, true));
        goalSelector.add(11, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.95));
        goalSelector.add(12, new WanderAroundFarGoal(this, 0.9));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(14, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && ramAnimTimer > 0 && --ramAnimTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return fallDistance > 9.0f && super.handleFallDamage(fallDistance - 8.0f, damageMultiplier, damageSource);
    }

    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (stack.isOf(Items.SHEARS) && isAlive() && !isSheared() && !isBaby()) {
            if (!getWorld().isClient) {
                setSheared(true);
                getWorld().playSoundFromEntity(null, this, SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 1.0f, 0.92f);
                int count = 1 + random.nextInt(3);
                for (int i = 0; i < count; i++) {
                    ItemEntity wool = dropItem(random.nextBoolean() ? Items.BROWN_WOOL : Items.LIGHT_GRAY_WOOL, 1);
                    if (wool != null) {
                        wool.setVelocity(wool.getVelocity().add(
                            (random.nextFloat() - random.nextFloat()) * 0.1,
                            random.nextFloat() * 0.05,
                            (random.nextFloat() - random.nextFloat()) * 0.1));
                    }
                }
                emitGameEvent(GameEvent.SHEAR, player);
                stack.damage(1, player, getSlotForHand(hand));
            }
            return ActionResult.success(getWorld().isClient);
        }
        return super.interactMob(player, hand);
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildPlant.OATS.asItem())
            || stack.isOf(WildPlant.ALPINE_EDELWEISS.asItem()) || stack.isOf(WildPlant.ALPINE_GENTIAN.asItem())
            || stack.isOf(WildPlant.GLACIER_LILY.asItem()) || stack.isOf(WildFood.CRANBERRY)
            || stack.isOf(WildPlant.HEATHER.asItem()) || stack.isOf(Items.WHEAT);
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("McMaxSheared", isSheared());
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("McMaxSheared")) setSheared(nbt.getBoolean("McMaxSheared"));
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.BIGHORN_SHEEP.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_SHEEP_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SHEEP_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SHEEP_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.72f; }
    @Override protected float getSoundVolume() { return 0.52f; }
}
