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
 * Agile, bushy-tailed woodland & conifer Red Squirrel foraging berries, porcini mushrooms, and pine seeds.
 * Forms a key mid-woodland prey tier for Great Horned Owls, Golden Eagles, Cougars, Wolverines, and Arctic Foxes!
 */
public final class RedSquirrelEntity extends EcosystemAnimal {
    public RedSquirrelEntity(EntityType<? extends RedSquirrelEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1);
    }

    public static boolean canSpawn(EntityType<RedSquirrelEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.ROOTED_DIRT)
                || floor.isOf(Blocks.OAK_LEAVES) || floor.isOf(Blocks.SPRUCE_LEAVES));
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.65));
        goalSelector.add(1, new FleeEntityGoal<>(this, CatEntity.class, 12.0f, 1.5, 1.8));
        goalSelector.add(1, new FleeEntityGoal<>(this, FoxEntity.class, 12.0f, 1.5, 1.8));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.65));
        goalSelector.add(3, new FleeEntityGoal<>(this, PlayerEntity.class, 6.5f, 1.4, 1.65,
            p -> !p.isSneaking() && !isBreedingItem(p.getMainHandStack())));
        goalSelector.add(4, new AnimalMateGoal(this, 1.05));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, true));
        goalSelector.add(5, new EcosystemGoals.ScavengeFoodGoal(this, 1.25, this::isBreedingItem));
        goalSelector.add(5, new EcosystemGoals.BrowseBerryBushGoal(this, 1.1));
        goalSelector.add(6, new EcosystemGoals.SeekShelterAndRestGoal(this, 1.05));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(8, new FollowParentGoal(this, 1.15));
        goalSelector.add(9, new WanderAroundFarGoal(this, 1.05));
        goalSelector.add(10, new LookAtEntityGoal(this, PlayerEntity.class, 7.0f));
        goalSelector.add(11, new LookAroundGoal(this));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false; // Agile tree-leaping squirrel lands safely!
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.PORCINI) || stack.isOf(WildFood.MOREL) || stack.isOf(WildFood.CHANTERELLE)
            || stack.isOf(WildFood.ELDERBERRY) || stack.isOf(WildFood.BLACKBERRY) || stack.isOf(WildFood.BILBERRY)
            || stack.isOf(Items.SWEET_BERRIES) || stack.isOf(Items.WHEAT_SEEDS) || stack.isOf(Items.APPLE);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.RED_SQUIRREL.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 260; }
    @Override protected SoundEvent getAmbientSound() { return WildSounds.RACCOON_CHITTER; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_RABBIT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_RABBIT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.65f : 1.38f; }
    @Override protected float getSoundVolume() { return 0.36f; }
}
