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
 * Industrious watershed engineer of alder riverlands, oxbows, lakes, and fens.
 * Constructs real waterlogged-safe Beaver Lodges on riverbanks and slaps its broad paddle tail
 * on the water surface as a loud alarm splash whenever predators draw near!
 */
public final class RiverBeaverEntity extends EcosystemAnimal {
    public RiverBeaverEntity(EntityType<? extends RiverBeaverEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 12.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24);
    }

    public static boolean canSpawn(EntityType<RiverBeaverEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY)
                || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.ROOTED_DIRT));
    }

    @Override public int getMaxAir() { return 1800; }
    @Override public boolean isAmphibious() { return true; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.5));
        goalSelector.add(2, new WildlifeShelterGoals.BeaverTailSlapAlarmGoal(this));
        goalSelector.add(3, new EcosystemGoals.HerdFleePredatorGoal(this, 15.0, 1.5));
        goalSelector.add(4, new AnimalMateGoal(this, 1.0));
        goalSelector.add(5, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(6, new FollowParentGoal(this, 1.1));
        goalSelector.add(7, new WildlifeShelterGoals.BuildBeaverLodgeGoal(this));
        goalSelector.add(8, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(10, new WanderAroundFarGoal(this, 0.9));
        goalSelector.add(11, new LookAtEntityGoal(this, PlayerEntity.class, 7.0f));
        goalSelector.add(12, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildPlant.CATTAIL.asItem())
            || stack.isOf(WildFood.FIDDLEHEAD) || stack.isOf(WildFood.WILD_MINT)
            || stack.isOf(Items.STICK) || stack.isOf(Items.OAK_SAPLING) || stack.isOf(Items.BIRCH_SAPLING)
            || stack.isOf(Items.SUGAR_CANE);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.RIVER_BEAVER.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.OTTER_CHIRP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_FOX_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_FOX_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.15f : 0.78f; }
    @Override protected float getSoundVolume() { return 0.42f; }
}
