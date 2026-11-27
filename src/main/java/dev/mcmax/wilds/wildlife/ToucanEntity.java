package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import java.util.EnumSet;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.FlightMoveControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.BirdNavigation;
import net.minecraft.entity.ai.pathing.EntityNavigation;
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
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/**
 * Vibrant oversized-bill Scarlet Toucan inhabiting cloud forests, kapok lowlands, karst pinnacles, and bamboo gorges.
 * Glides between misty tree crowns, perches and nests high in canopy branches, and feeds on wild figs and berries!
 */
public final class ToucanEntity extends EcosystemAnimal {
    private Vec3d canopyCenter;
    private float angle;

    public ToucanEntity(EntityType<? extends ToucanEntity> type, World world) {
        super(type, world);
        this.moveControl = new FlightMoveControl(this, 18, true);
        this.angle = this.random.nextFloat() * MathHelper.TAU;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 7.0)
            .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.50)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24);
    }

    public static boolean canSpawn(EntityType<ToucanEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, net.minecraft.util.math.random.Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.PODZOL)
                || floor.isOf(Blocks.JUNGLE_LEAVES) || floor.isOf(Blocks.OAK_LEAVES) || floor.isOf(Blocks.MUD));
    }

    @Override protected EntityNavigation createNavigation(World world) {
        BirdNavigation nav = new BirdNavigation(this, world);
        nav.setCanSwim(true);
        return nav;
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.45));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.3, this::isBreedingItem));
        goalSelector.add(3, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.05, true));
        goalSelector.add(3, new EcosystemGoals.PerchAndRoostGoal(this, 1.0, true));
        goalSelector.add(4, new CanopyGlideGoal(this));
        goalSelector.add(5, new AnimalMateGoal(this, 1.0));
        goalSelector.add(5, new TemptGoal(this, 1.15, this::isBreedingItem, false));
        goalSelector.add(6, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 9.0f));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }
    @Override protected void fall(double h, boolean onGround, net.minecraft.block.BlockState s, BlockPos p) {}

    @Override public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(WildFood.WILD_FIG) || stack.isOf(WildFood.ELDERBERRY) || stack.isOf(WildFood.BLACKBERRY)
            || stack.isOf(Items.MELON_SLICE) || stack.isOf(Items.SWEET_BERRIES) || stack.isOf(Items.WHEAT_SEEDS);
    }

    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.TOUCAN.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 300; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_PARROT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.78f; }
    @Override protected float getSoundVolume() { return 0.50f; }

    private static final class CanopyGlideGoal extends Goal {
        private final ToucanEntity bird;
        CanopyGlideGoal(ToucanEntity bird) {
            this.bird = bird;
            setControls(EnumSet.of(Control.MOVE));
        }
        @Override public boolean canStart() {
            return !bird.inSevereWeather() && bird.posture() != WildlifePosture.RESTING
                && bird.posture() != WildlifePosture.GROOMING && bird.posture() != WildlifePosture.BUILDING;
        }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void start() {
            if (bird.canopyCenter == null) bird.canopyCenter = bird.getPos();
            bird.setPosture(WildlifePosture.SOARING);
        }
        @Override public void tick() {
            if (bird.canopyCenter == null || bird.squaredDistanceTo(bird.canopyCenter) > 1400.0) {
                bird.canopyCenter = bird.getPos();
            }
            bird.angle += 0.055f;
            double tx = bird.canopyCenter.x + Math.cos(bird.angle) * 11.0;
            double tz = bird.canopyCenter.z + Math.sin(bird.angle) * 11.0;
            int groundY = bird.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, (int) tx, (int) tz);
            double ty = Math.min(bird.getWorld().getTopY() - 12, groundY + 8.0 + Math.sin(bird.angle * 2.0) * 2.0);
            bird.getMoveControl().moveTo(tx, ty, tz, 1.0);
            bird.setPosture(WildlifePosture.SOARING);
        }
        @Override public void stop() {
            if (bird.posture() == WildlifePosture.SOARING) bird.setPosture(WildlifePosture.IDLE);
        }
    }
}
