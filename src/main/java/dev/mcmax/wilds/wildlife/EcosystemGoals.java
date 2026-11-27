package dev.mcmax.wilds.wildlife;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.*;

/**
 * Rain World-inspired emergent ecosystem AI goals:
 * - Herbivore grazing, river drinking, storm/night sheltering, and herd alarm flight
 * - Predator stealth stalking with eye-contact flanking, pouncing, territorial rearing warnings,
 *   waterline ambush lunges, dropped-food pacification, and injury self-preservation retreats
 */
public final class EcosystemGoals {
    private EcosystemGoals() {}

    /** Herbivores & omnivores pause to graze on grass, wild flora, or berry bushes. */
    public static final class GrazeGoal extends Goal {
        private final EcosystemAnimal mob;
        private int timer, cooldown;

        public GrazeGoal(EcosystemAnimal mob) {
            this.mob = mob;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.getTarget() != null || mob.isAlert() || mob.isTouchingWater() || !mob.isOnGround()) return false;
            if (mob.getRandom().nextInt(mob.isHungry() ? 35 : 110) != 0) return false;
            BlockState below = mob.getWorld().getBlockState(mob.getBlockPos().down());
            BlockState at = mob.getWorld().getBlockState(mob.getBlockPos());
            if (below.isOf(Blocks.GRASS_BLOCK) || below.isOf(Blocks.MOSS_BLOCK) || below.isOf(Blocks.PODZOL)
                || at.getBlock() instanceof PlantBlock) {
                return true;
            }
            // Biome-accurate tundra, alpine & steppe foraging (caribou cratering snow for lichen, steppe antelope & bighorn).
            if (mob instanceof CaribouEntity && (below.isOf(Blocks.SNOW_BLOCK) || below.isOf(Blocks.GRAVEL) || below.isOf(Blocks.COARSE_DIRT))) {
                return true;
            }
            if (mob instanceof PronghornEntity && below.isOf(Blocks.COARSE_DIRT)) {
                return true;
            }
            return mob instanceof BighornSheepEntity && (below.isOf(Blocks.COARSE_DIRT) || below.isOf(Blocks.GRAVEL));
        }

        @Override public void start() {
            timer = 45 + mob.getRandom().nextInt(40);
            mob.getNavigation().stop();
            mob.setPosture(WildlifePosture.GRAZING);
        }

        @Override public boolean shouldContinue() {
            return timer > 0 && mob.getTarget() == null && !mob.isAlert() && mob.isOnGround();
        }

        @Override public void tick() {
            timer--;
            if (timer % 12 == 0 && mob.getWorld() instanceof ServerWorld sw) {
                boolean snowy = mob instanceof CaribouEntity && sw.getBlockState(mob.getBlockPos().down()).isOf(Blocks.SNOW_BLOCK);
                sw.spawnParticles(snowy ? ParticleTypes.SNOWFLAKE : ParticleTypes.COMPOSTER,
                    mob.getX(), mob.getY() + 0.2, mob.getZ(), 1, 0.25, 0.1, 0.25, 0.01);
            }
        }

        @Override public void stop() {
            if (timer <= 0) {
                mob.satisfyHunger(28f);
                if (mob instanceof BighornSheepEntity sheep && sheep.isSheared()) {
                    sheep.regrowFleece();
                }
            }
            if (mob.posture() == WildlifePosture.GRAZING) mob.setPosture(WildlifePosture.IDLE);
            cooldown = 120 + mob.getRandom().nextInt(140);
        }
    }

    /**
     * Living flora-fauna interaction: hungry bears, deer, caribou, boars, raccoons, and ptarmigans
     * seek out ripe wild berry shrubs (WildBerryBush / SweetBerryBush), browse berries right off the
     * bush (resetting age to 1 so the shrub regrows naturally!), and regain health & hunger!
     */
    public static final class BrowseBerryBushGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private BlockPos bushPos;
        private int eatTicks, cooldown;

        public BrowseBerryBushGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private static boolean isRipeBush(BlockState st) {
            if (st.getBlock() instanceof dev.mcmax.wilds.WildBerryBush) {
                return st.get(dev.mcmax.wilds.WildBerryBush.AGE) >= 2;
            }
            return st.isOf(Blocks.SWEET_BERRY_BUSH) && st.get(SweetBerryBushBlock.AGE) >= 2;
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if ((mob.age + mob.getId()) % 20 != 0) return false;
            if (!mob.isHungry() || mob.getTarget() != null || mob.isAlert() || mob.isTouchingWater()) return false;
            BlockPos base = mob.getBlockPos();
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int i = 0; i < 14; i++) {
                probe.set(
                    base.getX() + mob.getRandom().nextInt(19) - 9,
                    base.getY() + mob.getRandom().nextInt(5) - 2,
                    base.getZ() + mob.getRandom().nextInt(19) - 9
                );
                if (isRipeBush(mob.getWorld().getBlockState(probe))) {
                    bushPos = probe.toImmutable();
                    return true;
                }
            }
            cooldown = 90;
            return false;
        }

        @Override public void start() {
            eatTicks = 36;
            mob.getNavigation().startMovingTo(bushPos.getX() + 0.5, bushPos.getY(), bushPos.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            return bushPos != null && eatTicks > 0 && mob.getTarget() == null && !mob.isAlert()
                && isRipeBush(mob.getWorld().getBlockState(bushPos));
        }

        @Override public void tick() {
            double dSq = mob.squaredDistanceTo(bushPos.getX() + 0.5, bushPos.getY(), bushPos.getZ() + 0.5);
            if (dSq <= 3.6) {
                mob.getNavigation().stop();
                mob.getLookControl().lookAt(bushPos.getX() + 0.5, bushPos.getY() + 0.4, bushPos.getZ() + 0.5);
                mob.setPosture(WildlifePosture.GRAZING);
                eatTicks--;
                if (eatTicks == 18) {
                    mob.playSound(SoundEvents.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, 0.55f, 0.95f + mob.getRandom().nextFloat() * 0.2f);
                }
                if (eatTicks <= 1) {
                    BlockState st = mob.getWorld().getBlockState(bushPos);
                    if (st.getBlock() instanceof dev.mcmax.wilds.WildBerryBush) {
                        mob.getWorld().setBlockState(bushPos, st.with(dev.mcmax.wilds.WildBerryBush.AGE, 1), Block.NOTIFY_LISTENERS);
                    } else if (st.isOf(Blocks.SWEET_BERRY_BUSH)) {
                        mob.getWorld().setBlockState(bushPos, st.with(SweetBerryBushBlock.AGE, 1), Block.NOTIFY_LISTENERS);
                    }
                    mob.satisfyHunger(42f);
                    if (mob.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.COMPOSTER, bushPos.getX() + 0.5, bushPos.getY() + 0.5, bushPos.getZ() + 0.5,
                            4, 0.25, 0.2, 0.25, 0.02);
                    }
                    bushPos = null;
                }
            } else if (mob.getNavigation().isIdle()) {
                eatTicks = 0;
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.GRAZING) mob.setPosture(WildlifePosture.IDLE);
            cooldown = 240 + mob.getRandom().nextInt(180);
            bushPos = null;
        }
    }

    /** Animals periodically visit rivers, streams, or lakes to drink—naturally drawing prey to waterlines. */
    public static final class DrinkAtWaterGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private BlockPos bankPos, waterPos;
        private int drinkTicks, searchCooldown;

        public DrinkAtWaterGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (searchCooldown > 0) { searchCooldown--; return false; }
            if (!mob.isThirsty() || mob.getTarget() != null || mob.isAlert() || mob.isTouchingWater()) return false;
            searchCooldown = 80;
            BlockPos origin = mob.getBlockPos();
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int i = 0; i < 18; i++) {
                int x = origin.getX() + mob.getRandom().nextInt(25) - 12;
                int z = origin.getZ() + mob.getRandom().nextInt(25) - 12;
                for (int dy = -3; dy <= 2; dy++) {
                    int y = origin.getY() + dy;
                    probe.set(x, y, z);
                    if (!mob.getWorld().getFluidState(probe).isIn(FluidTags.WATER)) continue;
                    for (Direction d : Direction.Type.HORIZONTAL) {
                        BlockPos bank = probe.offset(d);
                        if (mob.getWorld().getBlockState(bank).isSolidBlock(mob.getWorld(), bank)
                            && mob.getWorld().isAir(bank.up())) {
                            waterPos = probe.toImmutable();
                            bankPos = bank.up().toImmutable();
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        @Override public void start() {
            drinkTicks = 0;
            mob.getNavigation().startMovingTo(bankPos.getX() + 0.5, bankPos.getY(), bankPos.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            return bankPos != null && mob.getTarget() == null && !mob.isAlert() && drinkTicks < 48;
        }

        @Override public void tick() {
            if (mob.squaredDistanceTo(bankPos.getX() + 0.5, bankPos.getY(), bankPos.getZ() + 0.5) < 3.2) {
                mob.getNavigation().stop();
                mob.getLookControl().lookAt(waterPos.getX() + 0.5, waterPos.getY() + 0.5, waterPos.getZ() + 0.5);
                mob.setPosture(WildlifePosture.DRINKING);
                drinkTicks++;
                if (drinkTicks == 18) {
                    mob.playSound(SoundEvents.ENTITY_GENERIC_DRINK, 0.22f, 1.05f);
                }
                if (drinkTicks % 12 == 0 && mob.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.SPLASH, waterPos.getX() + 0.5, waterPos.getY() + 0.9, waterPos.getZ() + 0.5, 3, 0.15, 0.05, 0.15, 0.02);
                }
            } else if (mob.getNavigation().isIdle()) {
                mob.getNavigation().startMovingTo(bankPos.getX() + 0.5, bankPos.getY(), bankPos.getZ() + 0.5, speed);
            }
        }

        @Override public void stop() {
            if (drinkTicks >= 35) mob.satisfyThirst();
            if (mob.posture() == WildlifePosture.DRINKING) mob.setPosture(WildlifePosture.IDLE);
            bankPos = null;
            waterPos = null;
        }
    }

    /** During heavy McMax storms or nighttime, wildlife seeks shelter beneath trees/overhangs and rests. */
    public static final class SeekShelterAndRestGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private BlockPos shelter;
        private int restTicks, cooldown;

        public SeekShelterAndRestGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private boolean isMiddayNocturnalRest() {
            if (mob.isDiurnal() || mob.isHungry()) return false;
            long tod = mob.getWorld().getTimeOfDay() % 24000L;
            return tod > 3500L && tod < 9500L;
        }

        private boolean wantsShelter() {
            boolean night = mob.isDiurnal() && mob.getWorld().isNight();
            boolean satiatedNap = mob.isPredator() && !mob.isHungry() && mob.getRandom().nextInt(140) == 0;
            return mob.inSevereWeather() || night || isMiddayNocturnalRest() || satiatedNap;
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.getTarget() != null || mob.isAlert() || mob.isTouchingWater()) return false;
            if (!wantsShelter()) return false;
            cooldown = 60;
            BlockPos here = mob.getBlockPos();
            if (!mob.getWorld().isSkyVisible(here)) {
                shelter = here;
                return true;
            }
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int i = 0; i < 16; i++) {
                int x = here.getX() + mob.getRandom().nextInt(21) - 10;
                int z = here.getZ() + mob.getRandom().nextInt(21) - 10;
                for (int dy = -2; dy <= 2; dy++) {
                    probe.set(x, here.getY() + dy, z);
                    if (mob.getWorld().isAir(probe) && mob.getWorld().getBlockState(probe.down()).isSolidBlock(mob.getWorld(), probe.down())
                        && !mob.getWorld().isSkyVisible(probe)) {
                        shelter = probe.toImmutable();
                        return true;
                    }
                }
            }
            // Even without overhead cover, satiated animals may curl up to rest on dry ground.
            if (!mob.inSevereWeather() && mob.isOnGround()) {
                shelter = here;
                return true;
            }
            return false;
        }

        @Override public void start() {
            restTicks = 0;
            if (!mob.getBlockPos().equals(shelter)) {
                mob.getNavigation().startMovingTo(shelter.getX() + 0.5, shelter.getY(), shelter.getZ() + 0.5, speed);
            }
        }

        @Override public boolean shouldContinue() {
            if (mob.getTarget() != null || mob.isAlert() || mob.isTouchingWater()) return false;
            return restTicks < 240 && (mob.inSevereWeather() || (mob.isDiurnal() && mob.getWorld().isNight())
                || isMiddayNocturnalRest() || restTicks < 100);
        }

        @Override public void tick() {
            if (mob.squaredDistanceTo(shelter.getX() + 0.5, shelter.getY(), shelter.getZ() + 0.5) < 2.5) {
                mob.getNavigation().stop();
                mob.setPosture(WildlifePosture.RESTING);
                restTicks++;
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.RESTING) mob.setPosture(WildlifePosture.IDLE);
            shelter = null;
            cooldown = 100;
        }
    }

    /**
     * Rain World-style dropped-food offering & scavenging:
     * Tossing raw meat/fish near a stalking predator draws it off you, satisfies its hunger, and pacifies it!
     */
    public static final class ScavengeFoodGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private final Predicate<ItemStack> diet;
        private ItemEntity foodItem;
        private int cooldown;

        public ScavengeFoodGoal(EcosystemAnimal mob, double speed, Predicate<ItemStack> diet) {
            this.mob = mob;
            this.speed = speed;
            this.diet = diet;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            cooldown = 30;
            List<ItemEntity> items = mob.getWorld().getEntitiesByClass(
                ItemEntity.class, mob.getBoundingBox().expand(14.0, 4.0, 14.0),
                item -> item.isAlive() && !item.cannotPickup() && diet.test(item.getStack())
            );
            if (items.isEmpty()) return false;
            ItemEntity nearest = null;
            double bestSq = Double.POSITIVE_INFINITY;
            for (int i = 0; i < items.size(); i++) {
                ItemEntity it = items.get(i);
                double dSq = mob.squaredDistanceTo(it);
                if (dSq < bestSq) { bestSq = dSq; nearest = it; }
            }
            foodItem = nearest;
            return foodItem != null;
        }

        @Override public void start() {
            mob.setTarget(null);
            mob.getNavigation().startMovingTo(foodItem, speed);
        }

        @Override public boolean shouldContinue() {
            return foodItem != null && foodItem.isAlive() && mob.squaredDistanceTo(foodItem) < 225.0;
        }

        @Override public void tick() {
            mob.getLookControl().lookAt(foodItem, 30f, 30f);
            if (mob.squaredDistanceTo(foodItem) <= 2.8) {
                ItemStack stack = foodItem.getStack();
                stack.decrement(1);
                if (stack.isEmpty()) foodItem.discard();
                mob.satisfyHunger(50f);
                mob.pacify(600); // 30 seconds of Rain World truce!
                mob.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.9f, 0.9f);
                if (mob.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + 1.0, mob.getZ(), 3, 0.3, 0.2, 0.3, 0.02);
                }
                foodItem = null;
            } else if (mob.getNavigation().isIdle()) {
                mob.getNavigation().startMovingTo(foodItem, speed);
            }
        }

        @Override public void stop() {
            foodItem = null;
        }
    }

    /** Rain World self-preservation: injured predators disengage and flee to cover to survive. */
    public static final class InjuryRetreatGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private Vec3d fleeTarget;

        public InjuryRetreatGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (!mob.isBadlyInjured()) return false;
            LivingEntity threat = mob.getAttacker() != null ? mob.getAttacker() : mob.getTarget();
            if (threat == null || mob.squaredDistanceTo(threat) > 256.0) return false;
            fleeTarget = NoPenaltyTargeting.findFrom(mob, 16, 7, threat.getPos());
            return fleeTarget != null;
        }

        @Override public void start() {
            mob.setTarget(null);
            mob.setPosture(WildlifePosture.ALERT);
            mob.getNavigation().startMovingTo(fleeTarget.x, fleeTarget.y, fleeTarget.z, speed);
        }

        @Override public boolean shouldContinue() {
            return mob.isBadlyInjured() && !mob.getNavigation().isIdle();
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.ALERT) mob.setPosture(WildlifePosture.IDLE);
        }
    }

    /** Coordinated herd flight from predators, propagating alarm ripples across nearby prey. */
    public static final class HerdFleePredatorGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double detectRange, fleeSpeed;
        private EcosystemAnimal threat;
        private Vec3d escapePos;

        public HerdFleePredatorGoal(EcosystemAnimal mob, double detectRange, double fleeSpeed) {
            this.mob = mob;
            this.detectRange = detectRange;
            this.fleeSpeed = fleeSpeed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if ((mob.age + mob.getId()) % 12 != 0) return false;
            List<EcosystemAnimal> predators = mob.getWorld().getEntitiesByClass(
                EcosystemAnimal.class, mob.getBoundingBox().expand(detectRange, 5.0, detectRange),
                other -> other.isAlive() && other.isPredator() && !other.isPacified()
            );
            if (predators.isEmpty()) return false;
            EcosystemAnimal nearest = null;
            double nearestSq = Double.POSITIVE_INFINITY;
            for (int i = 0; i < predators.size(); i++) {
                EcosystemAnimal cand = predators.get(i);
                double dSq = mob.squaredDistanceTo(cand);
                if (dSq < nearestSq) { nearestSq = dSq; nearest = cand; }
            }
            if (nearest == null) return false;
            threat = nearest;
            // Notice stealthy stalking predators later than upright/charging ones!
            double effectiveRange = threat.posture() == WildlifePosture.STALKING || threat.posture() == WildlifePosture.AMBUSH
                ? detectRange * 0.48 : detectRange;
            if (nearestSq > effectiveRange * effectiveRange) return false;
            escapePos = NoPenaltyTargeting.findFrom(mob, 18, 7, threat.getPos());
            return escapePos != null;
        }

        @Override public void start() {
            mob.triggerAlert(120);
            mob.broadcastAlarm(16.0);
            mob.getNavigation().startMovingTo(escapePos.x, escapePos.y, escapePos.z, fleeSpeed);
        }

        @Override public boolean shouldContinue() {
            return threat != null && threat.isAlive() && !mob.getNavigation().isIdle()
                && mob.squaredDistanceTo(threat) < (detectRange + 6) * (detectRange + 6);
        }

        @Override public void stop() {
            threat = null;
        }
    }

    /**
     * Intelligent stalking & leaping pounce for Cougar and Snow Leopard:
     * Creeps silently in STALKING posture, flanks sideways if a player stares straight at it,
     * then launches a leaping POUNCING lunge at close range!
     */
    public static final class StalkAndPounceGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double stalkSpeed, chaseSpeed;
        private final float pounceDamage;
        private int attackCooldown, pounceCooldown, flankDir = 1;

        public StalkAndPounceGoal(EcosystemAnimal mob, double stalkSpeed, double chaseSpeed, float pounceDamage) {
            this.mob = mob;
            this.stalkSpeed = stalkSpeed;
            this.chaseSpeed = chaseSpeed;
            this.pounceDamage = pounceDamage;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !mob.isPacified() && !mob.isBadlyInjured();
        }

        @Override public void start() {
            flankDir = mob.getRandom().nextBoolean() ? 1 : -1;
            mob.setPosture(WildlifePosture.STALKING);
        }

        @Override public boolean shouldContinue() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !mob.isPacified() && !mob.isBadlyInjured()
                && mob.squaredDistanceTo(t) < 900.0;
        }

        @Override public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            if (attackCooldown > 0) attackCooldown--;
            if (pounceCooldown > 0) pounceCooldown--;

            mob.getLookControl().lookAt(target, 35f, 35f);
            double distSq = mob.squaredDistanceTo(target);
            double dist = Math.sqrt(distSq);

            // Eye-contact awareness: if a player spots the cat from 6..15 blocks away, circle laterally to flank!
            boolean spottedByPlayer = false;
            if (target instanceof PlayerEntity player && dist > 5.5 && dist < 15.0) {
                Vec3d look = player.getRotationVec(1.0f).normalize();
                Vec3d toCat = mob.getPos().subtract(player.getPos()).normalize();
                spottedByPlayer = look.dotProduct(toCat) > 0.85;
            }

            if (dist <= 2.35 && attackCooldown == 0) {
                mob.setPosture(WildlifePosture.ATTACKING);
                mob.tryAttack(target);
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 45, 0));
                attackCooldown = 22;
                return;
            }

            // Leaping pounce from 3.4 to 7.2 blocks!
            if (dist >= 3.4 && dist <= 7.2 && mob.isOnGround() && pounceCooldown == 0 && mob.canSee(target)) {
                Vec3d leap = target.getPos().subtract(mob.getPos()).normalize();
                mob.setVelocity(leap.x * 0.78, 0.44, leap.z * 0.78);
                mob.velocityModified = true;
                mob.setPosture(WildlifePosture.POUNCING);
                mob.playSound(SoundEvents.ENTITY_CAT_HISS, 0.9f, 0.65f);
                pounceCooldown = 70;
                return;
            }

            if (!mob.isOnGround() && mob.posture() == WildlifePosture.POUNCING) {
                if (dist <= 2.6 && attackCooldown == 0) {
                    target.damage(mob.getDamageSources().mobAttack(mob), pounceDamage);
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
                    attackCooldown = 24;
                }
                return;
            }

            if (spottedByPlayer) {
                mob.setPosture(WildlifePosture.STALKING);
                Vec3d toTarget = target.getPos().subtract(mob.getPos()).normalize();
                Vec3d flank = new Vec3d(-toTarget.z * flankDir, 0, toTarget.x * flankDir);
                Vec3d dest = mob.getPos().add(flank.multiply(4.5)).add(toTarget.multiply(1.2));
                mob.getNavigation().startMovingTo(dest.x, dest.y, dest.z, stalkSpeed * 1.15);
            } else if (dist > 6.5) {
                mob.setPosture(WildlifePosture.STALKING);
                mob.getNavigation().startMovingTo(target, stalkSpeed);
            } else {
                mob.setPosture(WildlifePosture.IDLE);
                mob.getNavigation().startMovingTo(target, chaseSpeed);
            }
        }

        @Override public void stop() {
            mob.getNavigation().stop();
            mob.setPosture(WildlifePosture.IDLE);
        }
    }

    /**
     * Territorial Grizzly Bear warning & charge:
     * Stands upright in REARING posture to warn encroaching players; backs off if they retreat,
     * charges if they press closer or ignore the warning!
     */
    public static final class TerritorialWarningGoal extends Goal {
        private final EcosystemAnimal mob;
        private PlayerEntity intruder;
        private int warningTicks, cooldown;

        public TerritorialWarningGoal(EcosystemAnimal mob) {
            this.mob = mob;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if ((mob.age + mob.getId()) % 8 != 0) return false;
            if (mob.getTarget() != null || mob.isPacified() || mob.isBaby()) return false;
            PlayerEntity near = mob.getWorld().getClosestPlayer(mob, 10.5);
            if (near == null || near.isCreative() || near.isSpectator()) return false;
            if (mob.squaredDistanceTo(near) < 30.0) {
                // Too close already — skip warning and charge!
                mob.setTarget(near);
                return false;
            }
            intruder = near;
            return true;
        }

        @Override public void start() {
            warningTicks = 55;
            mob.getNavigation().stop();
            mob.setPosture(WildlifePosture.REARING);
            mob.playSound(dev.mcmax.wilds.WildSounds.BEAR_ROAR, 0.85f, 0.95f);
        }

        @Override public boolean shouldContinue() {
            if (intruder == null || !intruder.isAlive() || intruder.isCreative() || intruder.isSpectator() || mob.isPacified()) return false;
            double dSq = mob.squaredDistanceTo(intruder);
            if (dSq > 169.0) return false; // Player respected the warning and backed off!
            if (dSq < 25.0 || warningTicks <= 0) {
                mob.setTarget(intruder);
                return false;
            }
            return true;
        }

        @Override public void tick() {
            warningTicks--;
            mob.getLookControl().lookAt(intruder, 30f, 30f);
            if (warningTicks == 25) mob.playSound(dev.mcmax.wilds.WildSounds.BEAR_ROAR, 0.78f, 0.90f);
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.REARING) mob.setPosture(WildlifePosture.IDLE);
            intruder = null;
            cooldown = 80;
        }
    }

    /**
     * Marsh Crocodile ambush & lunge:
     * Floats motionless in AMBUSH posture near water, then erupts forward with a bone-crushing jaw lunge!
     */
    public static final class WaterAmbushGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double lungeSpeed;
        private int biteCooldown, lungeCooldown;

        public WaterAmbushGoal(EcosystemAnimal mob, double lungeSpeed) {
            this.mob = mob;
            this.lungeSpeed = lungeSpeed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !mob.isPacified() && !mob.isBadlyInjured();
        }

        @Override public boolean shouldContinue() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && !mob.isPacified() && !mob.isBadlyInjured()
                && mob.squaredDistanceTo(t) < 400.0;
        }

        @Override public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            if (biteCooldown > 0) biteCooldown--;
            if (lungeCooldown > 0) lungeCooldown--;

            mob.getLookControl().lookAt(target, 30f, 30f);
            double dist = Math.sqrt(mob.squaredDistanceTo(target));

            if (dist > 9.0 && mob.isTouchingWater()) {
                // Lie silently half-submerged waiting for prey to approach the waterline!
                mob.getNavigation().stop();
                mob.setPosture(WildlifePosture.AMBUSH);
                return;
            }

            if (dist <= 2.6 && biteCooldown == 0) {
                mob.setPosture(WildlifePosture.ATTACKING);
                mob.tryAttack(target);
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 70, 1));
                mob.playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 0.9f, 0.75f);
                biteCooldown = 26;
                return;
            }

            if (dist >= 3.0 && dist <= 7.5 && lungeCooldown == 0 && mob.canSee(target)) {
                Vec3d burst = target.getPos().subtract(mob.getPos()).normalize();
                mob.setVelocity(burst.x * 0.72, 0.22, burst.z * 0.72);
                mob.velocityModified = true;
                mob.setPosture(WildlifePosture.ATTACKING);
                lungeCooldown = 65;
            }
            mob.getNavigation().startMovingTo(target, mob.isTouchingWater() ? lungeSpeed * 1.25 : lungeSpeed);
        }

        @Override public void stop() {
            mob.getNavigation().stop();
            mob.setPosture(WildlifePosture.IDLE);
        }
    }

    /**
     * Predators lower their nose to the ground (SNIFFING) and follow fresh LivingWorldEcology prey scent trails
     * across valleys and forests until they visually spot the herd!
     */
    public static final class FollowScentTrailGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private LivingWorldEcology.ScentNode trail;
        private int sniffTicks, cooldown;

        public FollowScentTrailGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (!mob.isHungry() || mob.isPacified() || mob.isBadlyInjured() || mob.getTarget() != null) return false;
            trail = LivingWorldEcology.findFreshestScent(mob.getWorld(), mob.getPos(), 38.0, 20.0);
            if (trail == null) { cooldown = 25; return false; }
            return true;
        }

        @Override public void start() {
            sniffTicks = 90 + mob.getRandom().nextInt(60);
            mob.setPosture(WildlifePosture.SNIFFING);
            mob.getNavigation().startMovingTo(trail.x(), trail.y(), trail.z(), speed);
        }

        @Override public boolean shouldContinue() {
            return trail != null && sniffTicks > 0 && mob.getTarget() == null && !mob.isPacified() && !mob.isBadlyInjured();
        }

        @Override public void tick() {
            sniffTicks--;
            mob.setPosture(WildlifePosture.SNIFFING);
            mob.getLookControl().lookAt(trail.x(), trail.y() + 0.1, trail.z(), 25f, 25f);
            if (mob.squaredDistanceTo(trail.x(), trail.y(), trail.z()) <= 6.0 || mob.getNavigation().isIdle()) {
                LivingWorldEcology.ScentNode next = LivingWorldEcology.findFreshestScent(mob.getWorld(), mob.getPos(), 32.0, 12.0);
                if (next != null && next != trail) {
                    trail = next;
                    mob.getNavigation().startMovingTo(trail.x(), trail.y(), trail.z(), speed);
                } else {
                    sniffTicks = 0;
                }
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.SNIFFING) mob.setPosture(WildlifePosture.IDLE);
            cooldown = 100 + mob.getRandom().nextInt(80);
            trail = null;
        }
    }

    /** Predators and scavengers smell recent kill sites up to 48 blocks away, converge, and feed. */
    public static final class CarcassScavengeGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private LivingWorldEcology.KillSite site;
        private int feedTicks, cooldown;

        public CarcassScavengeGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (!mob.isHungry() || mob.isBadlyInjured() || mob.getTarget() != null) return false;
            site = LivingWorldEcology.findNearestKillSite(mob.getWorld(), mob.getPos(), 48.0);
            if (site == null) { cooldown = 30; return false; }
            return true;
        }

        @Override public void start() {
            feedTicks = 55;
            mob.setPosture(WildlifePosture.SNIFFING);
            mob.getNavigation().startMovingTo(site.x, site.y, site.z, speed);
        }

        @Override public boolean shouldContinue() {
            return site != null && !site.isDepleted() && feedTicks > 0 && mob.getTarget() == null;
        }

        @Override public void tick() {
            mob.getLookControl().lookAt(site.x, site.y, site.z, 30f, 30f);
            if (mob.squaredDistanceTo(site.x, site.y, site.z) <= 5.0) {
                mob.getNavigation().stop();
                mob.setPosture(WildlifePosture.GRAZING);
                feedTicks--;
                if (feedTicks % 18 == 0) {
                    mob.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.75f, 0.9f);
                }
                if (feedTicks == 1 && site.consumeMeal()) {
                    mob.satisfyHunger(55f);
                }
            } else if (mob.getNavigation().isIdle()) {
                mob.getNavigation().startMovingTo(site.x, site.y, site.z, speed);
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.SNIFFING || mob.posture() == WildlifePosture.GRAZING) {
                mob.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 160 + mob.getRandom().nextInt(120);
            site = null;
        }
    }

    /** Cohesive regional herd & flock migration across huge valleys, drifting with continental currents and herd leaders. */
    public static final class RegionalHerdMigrationGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private Vec3d dest;
        private int cooldown;

        public RegionalHerdMigrationGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.isAlert() || mob.inSevereWeather() || mob.getRandom().nextInt(55) != 0) return false;

            // 1. Stay together with nearby same-species herd/flock members
            List<? extends EcosystemAnimal> mates = mob.getWorld().getEntitiesByClass(
                mob.getClass(), mob.getBoundingBox().expand(30.0, 8.0, 30.0),
                m -> m != mob && m.isAlive() && !m.isBaby()
            );
            if (!mates.isEmpty()) {
                double avgX = 0, avgZ = 0;
                for (var m : mates) { avgX += m.getX(); avgZ += m.getZ(); }
                avgX /= mates.size(); avgZ /= mates.size();
                if (mob.squaredDistanceTo(avgX, mob.getY(), avgZ) > 72.0) {
                    dest = new Vec3d(avgX + (mob.getRandom().nextDouble() - 0.5) * 4.0, mob.getY(),
                        avgZ + (mob.getRandom().nextDouble() - 0.5) * 4.0);
                    return true;
                }
            }

            // 2. Drift coherently along regional migration currents
            Vec3d heading = LivingWorldEcology.migrationHeading(mob.getWorld(), mob.getX(), mob.getZ());
            dest = NoPenaltyTargeting.findTo(mob, 15, 6, mob.getPos().add(heading.multiply(18.0)), MathHelper.HALF_PI);
            return dest != null;
        }

        @Override public void start() {
            mob.getNavigation().startMovingTo(dest.x, dest.y, dest.z, speed);
        }

        @Override public boolean shouldContinue() {
            return !mob.isAlert() && !mob.getNavigation().isIdle();
        }

        @Override public void stop() {
            cooldown = 80 + mob.getRandom().nextInt(80);
            dest = null;
        }
    }

    /**
     * Rich natural idle behaviors: preening/grooming (GROOMING), joyful herd/pack play hops (PLAYING),
     * and golden-hour territorial/mating vocalizations (CALLING) that make nature feel truly alive!
     */
    public static final class NaturalLifeActionGoal extends Goal {
        private final EcosystemAnimal mob;
        private final boolean canGroom, canPlay, canCall;
        private WildlifePosture activeAction;
        private int timer, cooldown;

        public NaturalLifeActionGoal(EcosystemAnimal mob, boolean canGroom, boolean canPlay, boolean canCall) {
            this.mob = mob;
            this.canGroom = canGroom;
            this.canPlay = canPlay;
            this.canCall = canCall;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.getTarget() != null || mob.isAlert() || mob.inSevereWeather() || !mob.isOnGround()
                || mob.posture() != WildlifePosture.IDLE || mob.getRandom().nextInt(85) != 0) return false;

            // Golden-hour calling (red deer dusk bugle, cougar canyon yowl, ram crest call)
            if (canCall && LivingWorldEcology.isWaterholeHour(mob.getWorld()) && !mob.isBaby() && mob.getRandom().nextInt(3) == 0) {
                activeAction = WildlifePosture.CALLING;
                return true;
            }
            // Playful hops when well-fed or near a young/friendly conspecific
            if (canPlay && (!mob.isHungry() || mob.isBaby()) && mob.getRandom().nextInt(2) == 0) {
                List<? extends EcosystemAnimal> pals = mob.getWorld().getEntitiesByClass(
                    mob.getClass(), mob.getBoundingBox().expand(8.0, 4.0, 8.0),
                    m -> m != mob && m.isAlive()
                );
                if (!pals.isEmpty() || mob.isBaby()) {
                    activeAction = WildlifePosture.PLAYING;
                    return true;
                }
            }
            if (canGroom) {
                activeAction = WildlifePosture.GROOMING;
                return true;
            }
            return false;
        }

        @Override public void start() {
            mob.getNavigation().stop();
            timer = activeAction == WildlifePosture.CALLING ? 45 : (activeAction == WildlifePosture.PLAYING ? 55 : 65);
            mob.setPosture(activeAction);
            if (activeAction == WildlifePosture.CALLING) {
                mob.playAmbientSound();
                if (mob.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.NOTE, mob.getX(), mob.getY() + mob.getHeight() + 0.3, mob.getZ(),
                        2, 0.25, 0.1, 0.25, 0.02);
                }
            }
        }

        @Override public boolean shouldContinue() {
            return timer > 0 && mob.getTarget() == null && !mob.isAlert() && mob.posture() == activeAction;
        }

        @Override public void tick() {
            timer--;
            if (activeAction == WildlifePosture.PLAYING && timer % 16 == 0 && mob.isOnGround()) {
                double ang = mob.getRandom().nextDouble() * MathHelper.TAU;
                mob.setVelocity(Math.cos(ang) * 0.24, 0.34, Math.sin(ang) * 0.24);
                mob.velocityModified = true;
            }
        }

        @Override public void stop() {
            if (mob.posture() == activeAction) mob.setPosture(WildlifePosture.IDLE);
            cooldown = 180 + mob.getRandom().nextInt(180);
            activeAction = null;
        }
    }

    /**
     * Iconic Grizzly Bear river fishing: wades to shallow flowing streams, holds a tense FISHING stance
     * staring into the current, then unleashes a splashing paw-scoop at passing River Trout or Salmon!
     */
    public static final class GrizzlyRiverFishingGoal extends Goal {
        private final GrizzlyBearEntity bear;
        private BlockPos riverSpot;
        private int waitTicks, cooldown;

        public GrizzlyRiverFishingGoal(GrizzlyBearEntity bear) {
            this.bear = bear;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (bear.getTarget() != null || bear.isBadlyInjured() || !bear.isHungry() || bear.getRandom().nextInt(45) != 0) return false;
            BlockPos base = bear.getBlockPos();
            for (int i = 0; i < 18; i++) {
                BlockPos c = base.add(bear.getRandom().nextInt(19) - 9, bear.getRandom().nextInt(5) - 2, bear.getRandom().nextInt(19) - 9);
                if (bear.getWorld().getFluidState(c).isIn(FluidTags.WATER)
                    && bear.getWorld().isAir(c.up())
                    && bear.getWorld().getBlockState(c.down()).isSolidBlock(bear.getWorld(), c.down())) {
                    riverSpot = c;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            waitTicks = 90;
            bear.getNavigation().startMovingTo(riverSpot.getX() + 0.5, riverSpot.getY(), riverSpot.getZ() + 0.5, 0.95);
        }

        @Override public boolean shouldContinue() {
            return riverSpot != null && waitTicks > 0 && bear.getTarget() == null && !bear.isBadlyInjured();
        }

        @Override public void tick() {
            if (bear.squaredDistanceTo(riverSpot.getX() + 0.5, riverSpot.getY(), riverSpot.getZ() + 0.5) <= 4.5) {
                bear.getNavigation().stop();
                bear.setPosture(WildlifePosture.FISHING);
                bear.getLookControl().lookAt(riverSpot.getX() + 0.5, riverSpot.getY() - 0.2, riverSpot.getZ() + 0.5, 30f, 30f);
                waitTicks--;
                // Check for passing fish to scoop!
                List<Entity> fish = bear.getWorld().getOtherEntities(bear, bear.getBoundingBox().expand(3.2, 1.5, 3.2),
                    e -> e.isAlive() && (e instanceof RiverTroutEntity || e instanceof net.minecraft.entity.passive.SalmonEntity));
                if (!fish.isEmpty() || waitTicks == 12) {
                    bear.setPosture(WildlifePosture.ATTACKING);
                    bear.playSound(SoundEvents.ENTITY_GENERIC_SPLASH, 0.9f, 0.85f);
                    if (bear.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.SPLASH, riverSpot.getX() + 0.5, riverSpot.getY() + 0.6, riverSpot.getZ() + 0.5,
                            14, 0.6, 0.35, 0.6, 0.15);
                    }
                    if (!fish.isEmpty()) {
                        bear.tryAttack(fish.getFirst());
                        bear.satisfyHunger(45f);
                    }
                    waitTicks = 0;
                }
            } else if (bear.getNavigation().isIdle()) {
                waitTicks = 0;
            }
        }

        @Override public void stop() {
            if (bear.posture() == WildlifePosture.FISHING || bear.posture() == WildlifePosture.ATTACKING) {
                bear.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 240 + bear.getRandom().nextInt(160);
            riverSpot = null;
        }
    }

    /**
     * Emergent territorial standoffs & ram duels:
     * - Apex predators facing off (e.g. Grizzly rearing at a Cougar; Cougar hissing and yielding territory!).
     * - Adult Bighorn Sheep rams sparring with resonant non-lethal horn clashes!
     */
    public static final class PredatorStandoffGoal extends Goal {
        private final EcosystemAnimal mob;
        private EcosystemAnimal rival;
        private int timer, cooldown;

        public PredatorStandoffGoal(EcosystemAnimal mob) {
            this.mob = mob;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.isBaby() || mob.getTarget() != null || mob.isBadlyInjured() || mob.getRandom().nextInt(50) != 0) return false;
            List<EcosystemAnimal> nearby = mob.getWorld().getEntitiesByClass(
                EcosystemAnimal.class, mob.getBoundingBox().expand(10.0, 4.0, 10.0),
                other -> other != mob && other.isAlive() && !other.isBaby() && other.getTarget() == null
            );
            for (EcosystemAnimal other : nearby) {
                // Bighorn ram sparing duel
                if (mob instanceof BighornSheepEntity && other instanceof BighornSheepEntity) {
                    rival = other;
                    return true;
                }
                // Cross-species apex standoff (Grizzly vs Cougar/SnowLeopard)
                if (mob.isPredator() && other.isPredator() && mob.getClass() != other.getClass()) {
                    rival = other;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            timer = 55;
            mob.getNavigation().stop();
            if (mob instanceof GrizzlyBearEntity) {
                mob.setPosture(WildlifePosture.REARING);
                mob.playSound(dev.mcmax.wilds.WildSounds.BEAR_ROAR, 0.80f, 0.92f);
            } else if (mob instanceof BighornSheepEntity) {
                mob.setPosture(WildlifePosture.CALLING);
                mob.playSound(SoundEvents.ENTITY_GOAT_PREPARE_RAM, 0.85f, 0.9f);
            } else {
                mob.setPosture(WildlifePosture.STALKING);
            }
        }

        @Override public boolean shouldContinue() {
            return rival != null && rival.isAlive() && timer > 0 && mob.getTarget() == null && mob.squaredDistanceTo(rival) < 169.0;
        }

        @Override public void tick() {
            timer--;
            mob.getLookControl().lookAt(rival, 35f, 35f);
            if (mob instanceof BighornSheepEntity && timer == 24) {
                // Non-lethal sparring horn clash!
                mob.setPosture(WildlifePosture.ATTACKING);
                Vec3d dir = rival.getPos().subtract(mob.getPos()).normalize();
                mob.setVelocity(dir.x * 0.45, 0.18, dir.z * 0.45);
                mob.velocityModified = true;
                if (mob.squaredDistanceTo(rival) < 12.0) {
                    mob.playSound(SoundEvents.ENTITY_GOAT_RAM_IMPACT, 1.0f, 0.92f);
                    rival.setVelocity(dir.x * 0.35, 0.20, dir.z * 0.35);
                    rival.velocityModified = true;
                    if (mob.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.CLOUD, (mob.getX() + rival.getX()) * 0.5,
                            mob.getY() + 0.9, (mob.getZ() + rival.getZ()) * 0.5, 5, 0.2, 0.2, 0.2, 0.04);
                    }
                }
            } else if (!(mob instanceof GrizzlyBearEntity) && rival instanceof GrizzlyBearEntity && timer == 22) {
                // Smaller predator smartly yields territory to a rearing Grizzly Bear!
                Vec3d back = NoPenaltyTargeting.findFrom(mob, 14, 5, rival.getPos());
                if (back != null) mob.getNavigation().startMovingTo(back.x, back.y, back.z, 1.25);
                timer = 0;
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.REARING || mob.posture() == WildlifePosture.CALLING
                || mob.posture() == WildlifePosture.STALKING || mob.posture() == WildlifePosture.ATTACKING) {
                mob.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 280 + mob.getRandom().nextInt(200);
            rival = null;
        }
    }

    /**
     * Maternal & herd-guardian instinct: adult bears, wild boars, bighorn sheep, and deer watch over
     * nearby young of their species. If a baby is hurt, defensive species confront the attacker while
     * prey guardians trigger an immediate herd alarm!
     */
    public static final class ProtectYoungGoal extends Goal {
        private final EcosystemAnimal guardian;
        private final boolean confrontsAttacker;
        private LivingEntity aggressor;
        private int cooldown;

        public ProtectYoungGoal(EcosystemAnimal guardian, boolean confrontsAttacker) {
            this.guardian = guardian;
            this.confrontsAttacker = confrontsAttacker;
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (guardian.isBaby() || guardian.isBadlyInjured() || guardian.getTarget() != null) return false;
            if ((guardian.age + guardian.getId()) % 10 != 0) return false;
            List<? extends EcosystemAnimal> young = guardian.getWorld().getEntitiesByClass(
                guardian.getClass(), guardian.getBoundingBox().expand(14.0, 5.0, 14.0),
                m -> m != guardian && m.isAlive() && m.isBaby()
            );
            for (EcosystemAnimal calf : young) {
                LivingEntity attacker = calf.getAttacker();
                if (attacker != null && attacker.isAlive() && calf.age - calf.getLastAttackedTime() < 80) {
                    if (attacker instanceof PlayerEntity pl && (pl.isCreative() || pl.isSpectator())) continue;
                    aggressor = attacker;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            guardian.triggerAlert(140);
            guardian.broadcastAlarm(20.0);
            if (confrontsAttacker && !guardian.isPacified() && aggressor != null) {
                guardian.setTarget(aggressor);
                if (guardian instanceof GrizzlyBearEntity) {
                    guardian.playSound(dev.mcmax.wilds.WildSounds.BEAR_ROAR, 0.90f, 0.88f);
                }
            }
            cooldown = 100;
            aggressor = null;
        }

        @Override public boolean shouldContinue() { return false; }
    }

    /**
     * Natural perching & roosting for flying birds (Golden Eagle, Great Horned Owl, Coastal Seagull):
     * - Nocturnal owls fly into tree crowns/logs to roost (RESTING) through daylight hours.
     * - Eagles and gulls periodically alight on cliff ledges, beaches, or treetops to rest & preen
     *   instead of circling indefinitely, and seek safe perches whenever severe storms roll in.
     */
    public static final class PerchAndRoostGoal extends Goal {
        private final EcosystemAnimal bird;
        private final double speed;
        private final boolean prefersCanopy;
        private BlockPos perchPos;
        private int roostTicks, maxRoostTicks, travelTicks, cooldown;

        public PerchAndRoostGoal(EcosystemAnimal bird, double speed, boolean prefersCanopy) {
            this.bird = bird;
            this.speed = speed;
            this.prefersCanopy = prefersCanopy;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private boolean wantsMandatoryRoost() {
            if (bird.inSevereWeather()) return true;
            return !bird.isDiurnal() && bird.getWorld().isDay();
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (bird.getTarget() != null || bird.isAlert() || bird.isTouchingWater()) return false;
            boolean mandatory = wantsMandatoryRoost();
            if (!mandatory && bird.getRandom().nextInt(260) != 0) return false;
            if (mandatory && (bird.age + bird.getId()) % 12 != 0) return false;

            var world = bird.getWorld();
            BlockPos base = bird.getBlockPos();
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int i = 0; i < 18; i++) {
                int x = base.getX() + bird.getRandom().nextInt(25) - 12;
                int z = base.getZ() + bird.getRandom().nextInt(25) - 12;
                int topY = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z);
                probe.set(x, topY, z);
                if (!world.isAir(probe) || !world.getFluidState(probe).isEmpty()) continue;
                BlockState below = world.getBlockState(probe.down());
                boolean goodPerch = prefersCanopy
                    ? (below.isIn(BlockTags.LEAVES) || below.isIn(BlockTags.LOGS)
                        || below.isOf(Blocks.STONE) || below.isOf(Blocks.CALCITE) || below.isOf(dev.mcmax.wilds.Wilderness.DOLOMITE))
                    : (below.isOf(Blocks.SAND) || below.isOf(Blocks.GRAVEL) || below.isOf(Blocks.STONE)
                        || below.isOf(Blocks.CALCITE) || below.isOf(Blocks.GRASS_BLOCK) || below.isIn(BlockTags.LOGS));
                if (goodPerch) {
                    perchPos = probe.toImmutable();
                    maxRoostTicks = mandatory ? 260 : (110 + bird.getRandom().nextInt(120));
                    return true;
                }
            }
            cooldown = mandatory ? 40 : 120;
            return false;
        }

        @Override public void start() {
            roostTicks = 0;
            travelTicks = 140;
            bird.setPosture(WildlifePosture.SOARING);
            bird.getMoveControl().moveTo(perchPos.getX() + 0.5, perchPos.getY() + 0.15, perchPos.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            if (perchPos == null || bird.getTarget() != null || bird.isAlert()) return false;
            if (roostTicks == 0) return travelTicks > 0;
            return roostTicks < maxRoostTicks || wantsMandatoryRoost();
        }

        @Override public void tick() {
            double px = perchPos.getX() + 0.5, py = perchPos.getY() + 0.1, pz = perchPos.getZ() + 0.5;
            double dSq = bird.squaredDistanceTo(px, py, pz);
            if (dSq <= 2.6 || (bird.isOnGround() && dSq <= 6.2)) {
                bird.getNavigation().stop();
                Vec3d v = bird.getVelocity();
                bird.setVelocity(v.x * 0.35, Math.min(v.y, -0.04), v.z * 0.35);
                bird.setPosture(wantsMandatoryRoost() ? WildlifePosture.RESTING : WildlifePosture.GROOMING);
                roostTicks++;
            } else {
                travelTicks--;
                bird.getMoveControl().moveTo(px, py, pz, speed);
                bird.setPosture(WildlifePosture.SOARING);
            }
        }

        @Override public void stop() {
            if (bird.posture() == WildlifePosture.RESTING || bird.posture() == WildlifePosture.GROOMING) {
                bird.setPosture(WildlifePosture.IDLE);
            }
            perchPos = null;
            cooldown = wantsMandatoryRoost() ? 35 : (220 + bird.getRandom().nextInt(240));
        }
    }
}
