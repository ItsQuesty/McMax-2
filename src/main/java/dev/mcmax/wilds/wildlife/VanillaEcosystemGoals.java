package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.WatershedMod;
import dev.mcmax.wilds.WildFood;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.*;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.*;

/**
 * Integrates vanilla wildlife (cows, sheep, horses, pigs, goats, llamas, rabbits, chickens, wolves, foxes, polar bears)
 * directly into McMax 2's living continental ecosystem so the entire world feels coherent and alive.
 */
public final class VanillaEcosystemGoals {
    private VanillaEcosystemGoals() {}

    /** Injects living-world goals into vanilla animals cleanly right after their vanilla initGoals(). */
    public static void enrich(PathAwareEntity mob, GoalSelector goals, GoalSelector targets) {
        if (mob instanceof EcosystemAnimal) return;

        // 1. Vanilla grazing herd mammals: flee McMax predators, migrate across valleys, drink at rivers, shelter in storms
        if (mob instanceof CowEntity || mob instanceof SheepEntity || mob instanceof HorseEntity
            || mob instanceof DonkeyEntity || mob instanceof MuleEntity || mob instanceof PigEntity
            || mob instanceof GoatEntity || mob instanceof LlamaEntity) {
            goals.add(1, new VanillaHerdFleeGoal(mob, 17.0, 1.55));
            goals.add(5, new VanillaStormShelterGoal(mob, 1.15));
            goals.add(6, new VanillaRiverDrinkGoal(mob, 1.0));
            goals.add(7, new VanillaHerdMigrationGoal(mob, 0.95));
            return;
        }

        // 2. Small vanilla prey (rabbits, chickens): panic-scatter from eagles, cougars, snow leopards, foxes
        if (mob instanceof RabbitEntity || mob instanceof ChickenEntity) {
            goals.add(1, new VanillaHerdFleeGoal(mob, 15.0, 1.60));
            goals.add(5, new VanillaStormShelterGoal(mob, 1.10));
            return;
        }

        // 3. Wild Wolves: pack-hunt Red Deer, Caribou, Pronghorn & Bighorn Sheep, track scent trails, scavenge kills & tossed meat, howl at dusk, yield to rearing Grizzlies!
        if (mob instanceof WolfEntity wolf) {
            goals.add(1, new VanillaYieldToApexGoal(wolf, 1.35));
            goals.add(2, new VanillaScavengeAndTruceGoal(wolf, 1.15, VanillaEcosystemGoals::isWolfMeat));
            goals.add(5, new VanillaTrackAndScavengeGoal(wolf, 1.05, true));
            targets.add(5, new ActiveTargetGoal<>(wolf, RedDeerEntity.class, 35, true, false,
                e -> !wolf.isTamed() && wolf.getHealth() > wolf.getMaxHealth() * 0.4f));
            targets.add(5, new ActiveTargetGoal<>(wolf, CaribouEntity.class, 35, true, false,
                e -> !wolf.isTamed() && wolf.getHealth() > wolf.getMaxHealth() * 0.4f));
            targets.add(5, new ActiveTargetGoal<>(wolf, PronghornEntity.class, 40, true, false,
                e -> !wolf.isTamed() && wolf.getHealth() > wolf.getMaxHealth() * 0.4f));
            targets.add(5, new ActiveTargetGoal<>(wolf, BighornSheepEntity.class, 40, true, false,
                e -> !wolf.isTamed() && wolf.getHealth() > wolf.getMaxHealth() * 0.4f));
            return;
        }

        // 4. Wild Foxes: hunt Field Mice, Ptarmigans & Mallards, track small scent trails, flee apex predators, shelter in storms
        if (mob instanceof FoxEntity fox) {
            goals.add(1, new VanillaHerdFleeGoal(fox, 16.0, 1.55));
            goals.add(5, new VanillaStormShelterGoal(fox, 1.1));
            goals.add(6, new VanillaTrackAndScavengeGoal(fox, 1.0, false));
            targets.add(4, new ActiveTargetGoal<>(fox, FieldMouseEntity.class, 20, true, false, e -> true));
            targets.add(4, new ActiveTargetGoal<>(fox, PtarmiganEntity.class, 25, true, false, e -> true));
            targets.add(4, new ActiveTargetGoal<>(fox, MallardDuckEntity.class, 30, true, false, e -> true));
            return;
        }

        // 5. Polar Bears: stalk Harbor Seals on icefoots, fish river trout/salmon, scavenge tossed fish, and track coastal kills
        if (mob instanceof PolarBearEntity bear) {
            goals.add(2, new VanillaScavengeAndTruceGoal(bear, 1.1, VanillaEcosystemGoals::isFish));
            goals.add(6, new VanillaTrackAndScavengeGoal(bear, 0.95, true));
            targets.add(3, new ActiveTargetGoal<>(bear, HarborSealEntity.class, 28, true, false, e -> !bear.isBaby()));
            targets.add(4, new ActiveTargetGoal<>(bear, RiverTroutEntity.class, 25, true, false, e -> true));
            targets.add(4, new ActiveTargetGoal<>(bear, SalmonEntity.class, 25, true, false, e -> true));
        }
    }

    private static boolean isWolfMeat(ItemStack s) {
        return s.isOf(WildFood.RAW_VENISON) || s.isOf(WildFood.RAW_CARIBOU) || s.isOf(WildFood.RAW_PRONGHORN)
            || s.isOf(WildFood.RAW_BOAR_MEAT) || s.isOf(WildFood.RAW_PRIME_CUT) || s.isOf(WildFood.RAW_FOWL)
            || s.isOf(Items.BEEF) || s.isOf(Items.MUTTON) || s.isOf(Items.PORKCHOP) || s.isOf(Items.RABBIT);
    }

    private static boolean isFish(ItemStack s) {
        return s.isOf(WildFood.RAW_TROUT) || s.isOf(WildFood.RAW_TUNA) || s.isOf(WildFood.RAW_PIKE)
            || s.isOf(Items.SALMON) || s.isOf(Items.COD);
    }

    private static boolean inSevereStorm(PathAwareEntity mob) {
        if (mob.getWorld() instanceof ServerWorld sw) {
            var air = WatershedMod.weather.at(sw, mob.getBlockX(), mob.getBlockZ());
            if (air.runoff() > 0.34 || Math.hypot(air.windX(), air.windZ()) > 16.0) return true;
        }
        return mob.getWorld().isRaining() && mob.getWorld().isSkyVisible(mob.getBlockPos());
    }

    /** Vanilla prey flee approaching McMax predators (noticing stalking/ambush predators much later!) and ripple herd alarm. */
    public static final class VanillaHerdFleeGoal extends Goal {
        private final PathAwareEntity mob;
        private final double detectRange, speed;
        private EcosystemAnimal threat;
        private Vec3d escapePos;

        VanillaHerdFleeGoal(PathAwareEntity mob, double detectRange, double speed) {
            this.mob = mob;
            this.detectRange = detectRange;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if ((mob.age + mob.getId()) % 15 != 0) return false;
            List<EcosystemAnimal> preds = mob.getWorld().getEntitiesByClass(
                EcosystemAnimal.class, mob.getBoundingBox().expand(detectRange, 6.0, detectRange),
                p -> p.isAlive() && p.isPredator() && !p.isPacified()
            );
            if (preds.isEmpty()) return false;
            EcosystemAnimal nearest = null;
            double nearestSq = Double.POSITIVE_INFINITY;
            for (int i = 0; i < preds.size(); i++) {
                EcosystemAnimal cand = preds.get(i);
                double dSq = mob.squaredDistanceTo(cand);
                if (dSq < nearestSq) { nearestSq = dSq; nearest = cand; }
            }
            if (nearest == null) return false;
            double effective = (nearest.posture() == WildlifePosture.STALKING || nearest.posture() == WildlifePosture.AMBUSH)
                ? detectRange * 0.48 : detectRange;
            if (nearestSq > effective * effective) return false;
            escapePos = NoPenaltyTargeting.findFrom(mob, 18, 7, nearest.getPos());
            if (escapePos == null) return false;
            threat = nearest;
            return true;
        }

        @Override public void start() {
            mob.getNavigation().startMovingTo(escapePos.x, escapePos.y, escapePos.z, speed);
            // Ripple alarm to nearby McMax prey herds too!
            for (EcosystemAnimal eco : mob.getWorld().getEntitiesByClass(
                EcosystemAnimal.class, mob.getBoundingBox().expand(14.0, 5.0, 14.0),
                e -> e.isAlive() && !e.isPredator())) {
                eco.triggerAlert(100);
            }
        }

        @Override public boolean shouldContinue() {
            return threat != null && threat.isAlive() && !mob.getNavigation().isIdle()
                && mob.squaredDistanceTo(threat) < (detectRange + 6) * (detectRange + 6);
        }

        @Override public void stop() { threat = null; }
    }

    /** Cohesive regional herd migration + scent trail laying across valleys and grasslands for vanilla grazing herds. */
    public static final class VanillaHerdMigrationGoal extends Goal {
        private final PathAwareEntity mob;
        private final double speed;
        private Vec3d dest;
        private int cooldown;

        VanillaHerdMigrationGoal(PathAwareEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            // Periodically leave a trackable scent breadcrumb while active
            if (mob.age % 35 == 0 && mob.getVelocity().horizontalLengthSquared() > 0.001) {
                LivingWorldEcology.recordScent(mob.getWorld(), mob.getX(), mob.getY(), mob.getZ(), true);
            }
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.getRandom().nextInt(60) != 0) return false;

            // 1. Follow a nearby same-species herd mate if straggling behind (herd cohesion!)
            List<? extends PathAwareEntity> mates = mob.getWorld().getEntitiesByClass(
                mob.getClass(), mob.getBoundingBox().expand(28.0, 8.0, 28.0),
                m -> m != mob && m.isAlive() && !m.isBaby()
            );
            if (!mates.isEmpty()) {
                double avgX = 0, avgZ = 0;
                for (var m : mates) { avgX += m.getX(); avgZ += m.getZ(); }
                avgX /= mates.size(); avgZ /= mates.size();
                if (mob.squaredDistanceTo(avgX, mob.getY(), avgZ) > 64.0) {
                    dest = new Vec3d(avgX + (mob.getRandom().nextDouble() - 0.5) * 4.0, mob.getY(),
                        avgZ + (mob.getRandom().nextDouble() - 0.5) * 4.0);
                    return true;
                }
            }

            // 2. Otherwise drift along the continental regional migration current!
            Vec3d heading = LivingWorldEcology.migrationHeading(mob.getWorld(), mob.getX(), mob.getZ());
            Vec3d bias = mob.getPos().add(heading.multiply(16.0));
            dest = NoPenaltyTargeting.findTo(mob, 14, 6, bias, MathHelper.HALF_PI);
            return dest != null;
        }

        @Override public void start() {
            mob.getNavigation().startMovingTo(dest.x, dest.y, dest.z, speed);
        }

        @Override public boolean shouldContinue() {
            return !mob.getNavigation().isIdle();
        }

        @Override public void stop() {
            cooldown = 90 + mob.getRandom().nextInt(90);
            dest = null;
        }
    }

    /** Vanilla animals seek tree canopy or cliff overhangs during severe Watershed storms. */
    public static final class VanillaStormShelterGoal extends Goal {
        private final PathAwareEntity mob;
        private final double speed;
        private BlockPos shelter;

        VanillaStormShelterGoal(PathAwareEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if ((mob.age + mob.getId()) % 30 != 0) return false;
            if (!inSevereStorm(mob) || !mob.getWorld().isSkyVisible(mob.getBlockPos())) return false;
            BlockPos base = mob.getBlockPos();
            BlockPos.Mutable probe = new BlockPos.Mutable();
            BlockPos.Mutable below = new BlockPos.Mutable();
            for (int i = 0; i < 16; i++) {
                int x = base.getX() + mob.getRandom().nextInt(15) - 7;
                int y = base.getY() + mob.getRandom().nextInt(5) - 2;
                int z = base.getZ() + mob.getRandom().nextInt(15) - 7;
                probe.set(x, y, z);
                below.set(x, y - 1, z);
                if (!mob.getWorld().isSkyVisible(probe) && mob.getWorld().isAir(probe)
                    && mob.getWorld().getBlockState(below).isSolidBlock(mob.getWorld(), below)) {
                    shelter = probe.toImmutable();
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            mob.getNavigation().startMovingTo(shelter.getX() + 0.5, shelter.getY(), shelter.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            if (shelter == null || mob.getNavigation().isIdle()) return false;
            return (mob.age & 15) != 0 || inSevereStorm(mob);
        }

        @Override public void stop() { shelter = null; }
    }

    /** Dawn/dusk riverbank drinking for vanilla grazing herds so waterholes feel teeming with life. */
    public static final class VanillaRiverDrinkGoal extends Goal {
        private final PathAwareEntity mob;
        private final double speed;
        private BlockPos bank;
        private int drinkTicks, cooldown;

        VanillaRiverDrinkGoal(PathAwareEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (!LivingWorldEcology.isWaterholeHour(mob.getWorld()) || mob.getRandom().nextInt(90) != 0) return false;
            BlockPos base = mob.getBlockPos();
            for (int i = 0; i < 16; i++) {
                BlockPos c = base.add(mob.getRandom().nextInt(17) - 8, mob.getRandom().nextInt(5) - 2, mob.getRandom().nextInt(17) - 8);
                if (mob.getWorld().getFluidState(c).isIn(FluidTags.WATER)) {
                    for (Direction d : Direction.Type.HORIZONTAL) {
                        BlockPos b = c.offset(d);
                        if (mob.getWorld().isAir(b) && mob.getWorld().getBlockState(b.down()).isSolidBlock(mob.getWorld(), b.down())) {
                            bank = b;
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        @Override public void start() {
            drinkTicks = 50;
            mob.getNavigation().startMovingTo(bank.getX() + 0.5, bank.getY(), bank.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            return bank != null && drinkTicks > 0;
        }

        @Override public void tick() {
            if (mob.squaredDistanceTo(bank.getX() + 0.5, bank.getY(), bank.getZ() + 0.5) <= 4.0) {
                mob.getNavigation().stop();
                drinkTicks--;
                if (drinkTicks == 25) {
                    mob.playSound(SoundEvents.ENTITY_GENERIC_DRINK, 0.22f, 1.0f);
                }
                if (drinkTicks % 16 == 0 && mob.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + 0.3, mob.getZ(), 2, 0.2, 0.1, 0.2, 0.02);
                }
            } else if (mob.getNavigation().isIdle()) {
                drinkTicks = 0;
            }
        }

        @Override public void stop() {
            cooldown = 360 + mob.getRandom().nextInt(240);
            bank = null;
        }
    }

    /** Wild wolves back down when an adult Grizzly Bear rears up or when badly injured. */
    public static final class VanillaYieldToApexGoal extends Goal {
        private final WolfEntity wolf;
        private final double speed;
        private Vec3d retreatPos;

        VanillaYieldToApexGoal(WolfEntity wolf, double speed) {
            this.wolf = wolf;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (wolf.isTamed() || (wolf.age + wolf.getId()) % 12 != 0) return false;
            if (wolf.getHealth() < wolf.getMaxHealth() * 0.32f && wolf.getAttacker() != null) {
                retreatPos = NoPenaltyTargeting.findFrom(wolf, 14, 6, wolf.getAttacker().getPos());
                return retreatPos != null;
            }
            List<GrizzlyBearEntity> bears = wolf.getWorld().getEntitiesByClass(
                GrizzlyBearEntity.class, wolf.getBoundingBox().expand(10.0, 4.0, 10.0),
                b -> b.isAlive() && !b.isBaby() && (b.posture() == WildlifePosture.REARING || b.getTarget() == wolf)
            );
            if (bears.isEmpty()) return false;
            retreatPos = NoPenaltyTargeting.findFrom(wolf, 14, 6, bears.getFirst().getPos());
            return retreatPos != null;
        }

        @Override public void start() {
            wolf.setTarget(null);
            wolf.getNavigation().startMovingTo(retreatPos.x, retreatPos.y, retreatPos.z, speed);
        }

        @Override public boolean shouldContinue() { return !wolf.getNavigation().isIdle(); }
    }

    /** Vanilla wild predators scavenge dropped food offerings (Rain World truce) and heal. */
    public static final class VanillaScavengeAndTruceGoal extends Goal {
        private final PathAwareEntity mob;
        private final double speed;
        private final Predicate<ItemStack> filter;
        private ItemEntity foodItem;

        VanillaScavengeAndTruceGoal(PathAwareEntity mob, double speed, Predicate<ItemStack> filter) {
            this.mob = mob;
            this.speed = speed;
            this.filter = filter;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (mob instanceof WolfEntity w && w.isTamed()) return false;
            if ((mob.age + mob.getId()) % 24 != 0) return false;
            List<ItemEntity> items = mob.getWorld().getEntitiesByClass(
                ItemEntity.class, mob.getBoundingBox().expand(11.0, 4.0, 11.0),
                it -> it.isAlive() && filter.test(it.getStack())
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
            return foodItem != null && foodItem.isAlive() && mob.squaredDistanceTo(foodItem) < 196.0;
        }

        @Override public void tick() {
            mob.getLookControl().lookAt(foodItem, 30f, 30f);
            if (mob.squaredDistanceTo(foodItem) <= 2.6) {
                foodItem.getStack().decrement(1);
                if (foodItem.getStack().isEmpty()) foodItem.discard();
                mob.heal(4.0f);
                mob.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.85f, 0.95f);
                if (mob.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + 0.8, mob.getZ(), 2, 0.25, 0.2, 0.25, 0.02);
                }
                foodItem = null;
            } else if (mob.getNavigation().isIdle()) {
                mob.getNavigation().startMovingTo(foodItem, speed);
            }
        }

        @Override public void stop() { foodItem = null; }
    }

    /** Wild wolves, foxes, and polar bears follow LivingWorldEcology scent trails, converge on kill sites, and howl at dusk. */
    public static final class VanillaTrackAndScavengeGoal extends Goal {
        private final PathAwareEntity mob;
        private final double speed;
        private final boolean howlAtDusk;
        private Vec3d trackTarget;
        private LivingWorldEcology.KillSite killSite;
        private int cooldown;

        VanillaTrackAndScavengeGoal(PathAwareEntity mob, double speed, boolean howlAtDusk) {
            this.mob = mob;
            this.speed = speed;
            this.howlAtDusk = howlAtDusk;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override public boolean canStart() {
            if (mob instanceof WolfEntity w && w.isTamed()) return false;
            if (mob.getTarget() != null) return false;
            // Atmospheric dusk wolf chorus howl using registered mcmax2:entity.wolf.howl!
            if (howlAtDusk && mob instanceof WolfEntity && mob.age % 320 == 0
                && LivingWorldEcology.isWaterholeHour(mob.getWorld()) && mob.getRandom().nextInt(5) == 0) {
                mob.playSound(dev.mcmax.wilds.WildSounds.WOLF_HOWL, 0.85f, 0.90f + mob.getRandom().nextFloat() * 0.20f);
            }
            if (cooldown > 0) { cooldown--; return false; }
            if ((mob.age + mob.getId()) % 12 != 0) return false;

            // 1. Smell a fresh kill site up to 44 blocks away
            LivingWorldEcology.KillSite site = LivingWorldEcology.findNearestKillSite(mob.getWorld(), mob.getPos(), 44.0);
            if (site != null) {
                killSite = site;
                trackTarget = new Vec3d(site.x, site.y, site.z);
                return true;
            }

            // 2. Otherwise track a live prey scent trail!
            LivingWorldEcology.ScentNode scent = LivingWorldEcology.findFreshestScent(mob.getWorld(), mob.getPos(), 32.0, 16.0);
            if (scent != null) {
                killSite = null;
                trackTarget = new Vec3d(scent.x(), scent.y(), scent.z());
                return true;
            }
            return false;
        }

        @Override public void start() {
            mob.getNavigation().startMovingTo(trackTarget.x, trackTarget.y, trackTarget.z, speed);
        }

        @Override public boolean shouldContinue() {
            if (mob.getTarget() != null || trackTarget == null) return false;
            if (killSite != null && mob.squaredDistanceTo(trackTarget) <= 5.0) {
                if (killSite.consumeMeal()) {
                    mob.heal(4.0f);
                    mob.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.8f, 0.9f);
                }
                return false;
            }
            return !mob.getNavigation().isIdle();
        }

        @Override public void stop() {
            cooldown = 120 + mob.getRandom().nextInt(120);
            trackTarget = null;
            killSite = null;
        }
    }
}
