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
import net.minecraft.entity.passive.*;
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
 * Bold coastal & sea-cliff seabird that rides sea breezes in broad wheeling glides,
 * swoops down to snatch dropped fish or bread, plunges for cod, and nests on chalk cliffs.
 */
public final class SeagullEntity extends EcosystemAnimal {
    private Vec3d glideCenter;
    private float angle;

    public SeagullEntity(EntityType<? extends SeagullEntity> type, World world) {
        super(type, world);
        this.moveControl = new FlightMoveControl(this, 18, true);
        this.angle = this.random.nextFloat() * MathHelper.TAU;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 7.0)
            .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.52)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.24)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.5)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0);
    }

    public static boolean canSpawn(EntityType<SeagullEntity> type, WorldAccess world, SpawnReason reason,
                                   BlockPos pos, net.minecraft.util.math.random.Random random) {
        var floor = world.getBlockState(pos.down());
        return isLightLevelValidForNaturalSpawn(world, pos)
            && (floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CALCITE)
                || floor.isOf(Blocks.BASALT) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.GRASS_BLOCK));
    }

    @Override protected EntityNavigation createNavigation(World world) {
        BirdNavigation nav = new BirdNavigation(this, world);
        nav.setCanSwim(true);
        return nav;
    }

    private static boolean isGullFood(ItemStack s) {
        return s.isOf(Items.COD) || s.isOf(Items.SALMON) || s.isOf(WildFood.RAW_TROUT)
            || s.isOf(WildFood.RAW_TUNA) || s.isOf(WildFood.HERB_FLATBREAD)
            || s.isOf(Items.BREAD) || s.isOf(WildFood.SEA_LETTUCE) || s.isOf(WildFood.COOKED_TROUT);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EcosystemGoals.HerdFleePredatorGoal(this, 14.0, 1.4));
        goalSelector.add(2, new PlungeFishGoal(this));
        goalSelector.add(2, new EcosystemGoals.ScavengeFoodGoal(this, 1.35, SeagullEntity::isGullFood));
        goalSelector.add(3, new WildlifeShelterGoals.BuildNestAndIncubateGoal(this, 1.1, false));
        goalSelector.add(3, new EcosystemGoals.PerchAndRoostGoal(this, 1.0, false));
        goalSelector.add(4, new CoastalGlideGoal(this));
        goalSelector.add(5, new EcosystemGoals.NaturalLifeActionGoal(this, true, false, true));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));

        targetSelector.add(1, new ActiveTargetGoal<>(this, CodEntity.class, 30, true, false,
            e -> isHungry() && !isPacified() && e.getWorld().isAir(e.getBlockPos().up())));
        targetSelector.add(2, new ActiveTargetGoal<>(this, RiverTroutEntity.class, 35, true, false,
            e -> isHungry() && !isPacified() && e.getWorld().isAir(e.getBlockPos().up())));
        targetSelector.add(2, new ActiveTargetGoal<>(this, ShoreCrabEntity.class, 24, true, false,
            e -> isHungry() && !isPacified()));
    }

    @Override public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) { return false; }
    @Override protected void fall(double h, boolean onGround, net.minecraft.block.BlockState s, BlockPos p) {}

    @Override public boolean isBreedingItem(ItemStack stack) { return isGullFood(stack); }
    @Override @Nullable public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
        return WildFauna.SEAGULL.create(world);
    }

    @Override public int getMinAmbientSoundDelay() { return 320; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.SEAGULL_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PARROT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_PARROT_DEATH; }
    @Override public float getSoundPitch() { return isBaby() ? 1.25f : 0.98f; }
    @Override protected float getSoundVolume() { return 0.52f; }

    private static final class CoastalGlideGoal extends Goal {
        private final SeagullEntity gull;
        private int shipScanTick;
        CoastalGlideGoal(SeagullEntity gull) {
            this.gull = gull;
            setControls(EnumSet.of(Control.MOVE));
        }
        @Override public boolean canStart() {
            return gull.getTarget() == null && !gull.inSevereWeather()
                && gull.posture() != WildlifePosture.BUILDING
                && gull.posture() != WildlifePosture.RESTING
                && gull.posture() != WildlifePosture.GROOMING;
        }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void start() {
            if (gull.glideCenter == null) gull.glideCenter = gull.getPos();
            gull.setPosture(WildlifePosture.SOARING);
        }
        @Override public void tick() {
            // Wheel overhead following nearby sailing ships across coastal bays and open seas!
            if (++shipScanTick % 25 == 0) {
                var ships = gull.getWorld().getEntitiesByClass(
                    dev.mcmax.wilds.nautical.VesselEntity.class, gull.getBoundingBox().expand(48.0, 28.0, 48.0), Entity::isAlive);
                if (!ships.isEmpty()) {
                    gull.glideCenter = ships.getFirst().getPos();
                }
            }
            if (gull.glideCenter == null || gull.squaredDistanceTo(gull.glideCenter) > 2000.0) gull.glideCenter = gull.getPos();
            gull.angle += 0.055f;
            double tx = gull.glideCenter.x + Math.cos(gull.angle) * 13.0;
            double tz = gull.glideCenter.z + Math.sin(gull.angle) * 13.0;
            int groundY = gull.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, (int) tx, (int) tz);
            double ty = Math.min(gull.getWorld().getTopY() - 12, groundY + 11.0 + Math.sin(gull.angle * 2.0) * 2.5);
            gull.getMoveControl().moveTo(tx, ty, tz, 1.0);
            gull.setPosture(WildlifePosture.SOARING);
        }
        @Override public void stop() {
            if (gull.posture() == WildlifePosture.SOARING) gull.setPosture(WildlifePosture.IDLE);
        }
    }

    /** Plunge-dive for surface fish along coastal shallows and river mouths! */
    private static final class PlungeFishGoal extends Goal {
        private final SeagullEntity gull;
        private int strikeCd;
        PlungeFishGoal(SeagullEntity gull) {
            this.gull = gull;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }
        @Override public boolean canStart() {
            LivingEntity t = gull.getTarget();
            return t != null && t.isAlive() && !gull.isPacified() && gull.squaredDistanceTo(t) < 900.0;
        }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void tick() {
            LivingEntity t = gull.getTarget();
            if (t == null) return;
            if (strikeCd > 0) strikeCd--;
            gull.getLookControl().lookAt(t, 35f, 35f);
            boolean diving = gull.getY() > t.getY() + 1.8;
            gull.setPosture(diving ? WildlifePosture.DIVING : WildlifePosture.ATTACKING);
            gull.getMoveControl().moveTo(t.getX(), t.getY() + 0.35, t.getZ(), diving ? 1.45 : 1.15);
            if (gull.squaredDistanceTo(t) <= 3.0 && strikeCd == 0) {
                gull.tryAttack(t);
                gull.satisfyHunger(40f);
                gull.playSound(SoundEvents.ENTITY_GENERIC_SPLASH, 0.55f, 1.25f);
                gull.setVelocity(gull.getVelocity().x, 0.48, gull.getVelocity().z);
                gull.velocityModified = true;
                strikeCd = 30;
            }
        }
        @Override public void stop() { gull.setPosture(WildlifePosture.SOARING); }
    }
}
