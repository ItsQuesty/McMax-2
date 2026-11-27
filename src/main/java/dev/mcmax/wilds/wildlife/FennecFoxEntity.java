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

/** Large-eared desert and dry-steppe fox that rests through scorching noon, scavenges fruit, and listens sharply for predators. */
public final class FennecFoxEntity extends EcosystemAnimal {
    public FennecFoxEntity(EntityType<? extends FennecFoxEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 8.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.31);
    }

    public static boolean canSpawn(EntityType<FennecFoxEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA)
                || floor.isOf(Blocks.ORANGE_TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
                || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.COARSE_DIRT)
                || floor.isOf(Blocks.GRASS_BLOCK));
    }

    @Override public boolean isDiurnal() { return false; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.6));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 17.0, 1.65));
        goalSelector.add(3, new EcosystemGoals.ScavengeFoodGoal(this, 1.25, this::isBreedingItem));
        goalSelector.add(4, new AnimalMateGoal(this, 1.05));
        goalSelector.add(5, new TemptGoal(this, 1.2, this::isBreedingItem, false));
        goalSelector.add(6, new FleeEntityGoal<>(this, PlayerEntity.class, 6.0f, 1.35, 1.6,
            player -> player.isSprinting() && !isBreedingItem(player.getMainHandStack())));
        goalSelector.add(7, new WildlifeShelterGoals.DigBurrowAndShelterGoal(this, 1.05));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.DrinkAtWaterGoal(this, 1.05));
        goalSelector.add(9, new EcosystemGoals.CarcassScavengeGoal(this, 1.12));
        goalSelector.add(10, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(11, new FollowParentGoal(this, 1.15));
        goalSelector.add(12, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(13, new LookAtEntityGoal(this, PlayerEntity.class, 7.0f));
        goalSelector.add(14, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.PRICKLY_PEAR_FRUIT) || stack.isOf(WildFood.WILD_FIG)
            || stack.isOf(Items.SWEET_BERRIES) || stack.isOf(Items.RABBIT);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.FENNEC_FOX.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_FOX_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_FOX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_FOX_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.65f : 1.32f; }
    @Override protected float getSoundVolume() { return 0.5f; }
}
