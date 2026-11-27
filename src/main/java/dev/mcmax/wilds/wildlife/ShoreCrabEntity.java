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
 * Bright scarlet-shelled Shore Crab scuttling along coral sand cays, tidal estuaries, beaches, and stormwrack strands.
 * Scavenges sea lettuce and tide-line scraps, snaps its pincers defensively if provoked, and feeds Seagulls, Herons,
 * River Otters, and Raccoons!
 */
public final class ShoreCrabEntity extends EcosystemAnimal {
    private int pinchTimer;

    public ShoreCrabEntity(EntityType<? extends ShoreCrabEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0)
            .add(EntityAttributes.GENERIC_ARMOR, 3.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.5);
    }

    public static boolean canSpawn(EntityType<ShoreCrabEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.MUD)
                || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.GRASS_BLOCK));
    }

    @Override public boolean isAmphibious() { return true; }
    @Override public int getMaxAir() { return 6000; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new FleeEntityGoal<>(this, SeagullEntity.class, 12.0f, 1.4, 1.7));
        goalSelector.add(1, new FleeEntityGoal<>(this, BlueHeronEntity.class, 12.0f, 1.4, 1.7));
        goalSelector.add(1, new FleeEntityGoal<>(this, RiverOtterEntity.class, 12.0f, 1.4, 1.7));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.25, false) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setPosture(WildlifePosture.ATTACKING);
                pinchTimer = 10;
            }
        });
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(3, new TemptGoal(this, 1.1, this::isBreedingItem, false));
        goalSelector.add(4, new EcosystemGoals.ScavengeFoodGoal(this, 1.15, this::isBreedingItem));
        goalSelector.add(5, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.92));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 6.0f));
        goalSelector.add(8, new LookAroundGoal(this));

        targetSelector.add(1, new RevengeGoal(this));
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (!getWorld().isClient && pinchTimer > 0 && --pinchTimer == 0 && posture() == WildlifePosture.ATTACKING) {
            setPosture(WildlifePosture.IDLE);
        }
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.SEA_LETTUCE) || stack.isOf(Items.KELP)
            || stack.isOf(Items.SEAGRASS) || stack.isOf(Items.COD);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.SHORE_CRAB.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_TURTLE_EGG_CRACK; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_TURTLE_EGG_BREAK; }
    @Override public float getSoundPitch() { return isBaby() ? 1.5f : 1.18f; }
    @Override protected float getSoundVolume() { return 0.35f; }
}
