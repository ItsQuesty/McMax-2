package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildSounds;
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
 * Shy, heavy-bodied semi-aquatic tropical browser with a flexible prehensile snout.
 * Roams cloud forests, kapok lowlands, karst gorges, and mangroves foraging wild figs and taro,
 * swims swiftly into rivers when Jaguars approach, and thickens the tropical megafauna prey tier!
 */
public final class JungleTapirEntity extends EcosystemAnimal {
    public JungleTapirEntity(EntityType<? extends JungleTapirEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 22.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
            .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.05);
    }

    public static boolean canSpawn(EntityType<JungleTapirEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.MUD)
                || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.COARSE_DIRT));
    }

    @Override public boolean isAmphibious() { return true; }
    @Override public int getMaxAir() { return 1500; }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.55));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 16.0, 1.58));
        goalSelector.add(2, new EcosystemGoals.ProtectYoungGoal(this, false));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.12, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.12));
        goalSelector.add(6, new EcosystemGoals.BrowseBerryBushGoal(this, 1.0));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, false, true, false));
        goalSelector.add(10, new WanderAroundFarGoal(this, 0.88));
        goalSelector.add(11, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(12, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.WILD_FIG) || stack.isOf(WildFood.TARO_ROOT) || stack.isOf(WildFood.GINGER_ROOT)
            || stack.isOf(WildFood.WILD_MINT) || stack.isOf(WildFood.FORAGE_FODDER)
            || stack.isOf(Items.MELON_SLICE) || stack.isOf(Items.BAMBOO);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.JUNGLE_TAPIR.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return WildSounds.BOAR_GRUNT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PIG_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PIG_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.4f : 1.12f; }
    @Override protected float getSoundVolume() { return 0.42f; }
}
