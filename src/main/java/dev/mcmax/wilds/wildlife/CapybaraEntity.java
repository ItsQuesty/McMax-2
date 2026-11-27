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
 * Calm, sociable giant semi-aquatic grazer of jungle rivers, mangroves, and oxbow marshes.
 * Rests peacefully along sunny riverbanks, swims cleanly, and dives in unison when jaguars or crocodiles approach.
 */
public final class CapybaraEntity extends EcosystemAnimal {
    public CapybaraEntity(EntityType<? extends CapybaraEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 14.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.23);
    }

    public static boolean canSpawn(EntityType<CapybaraEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY)
                || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.SAND));
    }

    @Override public int getMaxAir() { return 1200; }
    @Override public boolean isAmphibious() { return true; }

    @Override protected void onPlayerFed(PlayerEntity player, ItemStack stack) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        // Iconic Capybara Serenity: soothes nearby players briefly and calms surrounding wildlife tension!
        for (PlayerEntity nearby : sw.getEntitiesByClass(PlayerEntity.class, getBoundingBox().expand(8.0), Entity::isAlive)) {
            nearby.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.REGENERATION, 100, 0, true, true));
        }
        for (EcosystemAnimal eco : sw.getEntitiesByClass(EcosystemAnimal.class, getBoundingBox().expand(12.0), Entity::isAlive)) {
            eco.pacify(400);
        }
        sw.spawnParticles(net.minecraft.particle.ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 6, 0.5, 0.3, 0.5, 0.02);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, 1.55));
        goalSelector.add(2, new EcosystemGoals.HerdFleePredatorGoal(this, 16.0, 1.55));
        goalSelector.add(3, new AnimalMateGoal(this, 1.0));
        goalSelector.add(4, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(5, new FollowParentGoal(this, 1.1));
        goalSelector.add(6, new EcosystemGoals.GrazeGoal(this));
        goalSelector.add(7, new EcosystemGoals.DrinkAtWaterGoal(this, 1.0));
        goalSelector.add(8, new EcosystemGoals.SeekShelterAndRestGoal(this, 0.9));
        goalSelector.add(9, new EcosystemGoals.NaturalLifeActionGoal(this, true, true, false));
        goalSelector.add(10, new EcosystemGoals.RegionalHerdMigrationGoal(this, 0.92));
        goalSelector.add(11, new WanderAroundFarGoal(this, 0.88));
        goalSelector.add(12, new LookAtEntityGoal(this, PlayerEntity.class, 7.0f));
        goalSelector.add(13, new LookAroundGoal(this));
    }

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.FORAGE_FODDER) || stack.isOf(WildFood.TARO_ROOT)
            || stack.isOf(WildFood.WILD_FIG) || stack.isOf(WildFood.WILD_MINT)
            || stack.isOf(WildFood.FIDDLEHEAD) || stack.isOf(WildFood.ELDERBERRY)
            || stack.isOf(Items.MELON_SLICE) || stack.isOf(Items.SUGAR_CANE);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.CAPYBARA.create(world);
    }

    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.OTTER_CHIRP; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PIG_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PIG_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.18f : 0.86f; }
    @Override protected float getSoundVolume() { return 0.38f; }
}
