package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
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

/** Nimble semi-aquatic river, lake, and fjord otter that patrols shorelines, hunts river trout, and scavenges tossed fish. */
public final class RiverOtterEntity extends EcosystemAnimal {
    private int giftCooldown;

    public RiverOtterEntity(EntityType<? extends RiverOtterEntity> type, World world) {
        super(type, world);
    }

    @Override public boolean isAmphibious() { return true; }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && giftCooldown > 0) giftCooldown--;
    }

    @Override protected void onPlayerFed(PlayerEntity player, ItemStack stack) {
        if (isBaby() || giftCooldown > 0 || !(getWorld() instanceof ServerWorld sw)) return;
        // Playful otter river-barter: occasionally tosses a shiny river shell, crystal, clay, or sea lettuce!
        if (random.nextInt(3) == 0) {
            giftCooldown = 600;
            int roll = random.nextInt(10);
            net.minecraft.item.Item gift = roll == 0 ? Items.NAUTILUS_SHELL
                : (roll < 3 ? Items.PRISMARINE_CRYSTALS
                : (roll < 7 ? Items.CLAY_BALL : WildFood.SEA_LETTUCE));
            var dropped = dropItem(gift, 1);
            if (dropped != null) {
                var toPlayer = player.getPos().subtract(getPos()).normalize();
                dropped.setVelocity(toPlayer.x * 0.25, 0.28, toPlayer.z * 0.25);
            }
            playSound(dev.mcmax.wilds.WildSounds.OTTER_CHIRP, 0.72f, 1.18f);
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH, getX(), getY() + 0.45, getZ(), 8, 0.3, 0.2, 0.3, 0.08);
        }
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 10.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0);
    }

    public static boolean canSpawn(EntityType<RiverOtterEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SAND)
                || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.STONE));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.55));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 13.0, 1.55));
        goalSelector.add(3, new EcosystemGoals.ScavengeFoodGoal(this, 1.25, this::isBreedingItem));
        goalSelector.add(4, new MeleeAttackGoal(this, 1.3, false));
        goalSelector.add(5, new AnimalMateGoal(this, 1.05));
        goalSelector.add(6, new TemptGoal(this, 1.2, this::isBreedingItem, false));
        goalSelector.add(7, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.DrinkAtWaterGoal(this, 1.1));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(10, new FollowParentGoal(this, 1.1));
        goalSelector.add(11, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 7.0f));
        goalSelector.add(13, new LookAroundGoal(this));

        targetSelector.add(1, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 25, true, false,
            fish -> isHungry() && !isBadlyInjured()));
        targetSelector.add(2, new ActiveTargetGoal<>(this, ShoreCrabEntity.class, 28, true, false,
            crab -> isHungry() && !isBadlyInjured()));
    }

    @Override public int getMaxAir() { return 1200; }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.RAW_TROUT) || stack.isOf(Items.SALMON) || stack.isOf(Items.COD);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.RIVER_OTTER.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.OTTER_CHIRP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_FOX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_FOX_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 1.02f; }
    @Override protected float getSoundVolume() { return 0.45f; }
}
