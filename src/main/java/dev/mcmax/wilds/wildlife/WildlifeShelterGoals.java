package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildlifeHomeBlock;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

/**
 * Physical shelter-building, nesting, egg incubation, beaver lodge construction, boar truffle rooting,
 * rattlesnake defensive coiling, and beaver tail-slap alarm goals.
 */
public final class WildlifeShelterGoals {
    private WildlifeShelterGoals() {}

    private static boolean hasHomeBlockNearby(World world, BlockPos center, Block target, int radius) {
        BlockPos.Mutable m = new BlockPos.Mutable();
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        for (int dx = -radius; dx <= radius; dx += 3) {
            for (int dz = -radius; dz <= radius; dz += 3) {
                for (int dy = -4; dy <= 5; dy += 2) {
                    m.set(cx + dx, cy + dy, cz + dz);
                    if (world.getBlockState(m).isOf(target)) return true;
                }
            }
        }
        return false;
    }

    /** Birds construct woven physical Bird Nests, lay 1-2 wild eggs, incubate them, and hatch baby chicks! */
    public static final class BuildNestAndIncubateGoal extends Goal {
        private final EcosystemAnimal bird;
        private final double speed;
        private final boolean prefersHighCanopy;
        private BlockPos targetPos;
        private boolean buildingNew;
        private int actionTicks, cooldown;

        public BuildNestAndIncubateGoal(EcosystemAnimal bird, double speed, boolean prefersHighCanopy) {
            this.bird = bird;
            this.speed = speed;
            this.prefersHighCanopy = prefersHighCanopy;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (bird.isBaby() || bird.isAlert() || bird.getTarget() != null || bird.getRandom().nextInt(140) != 0) return false;
            World world = bird.getWorld();

            // 1. Return to incubate existing nest with eggs!
            BlockPos home = bird.homePos();
            if (home != null && world.getBlockState(home).isOf(WildlifeHomeBlock.BIRD_NEST)
                && bird.squaredDistanceTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) < 900.0) {
                targetPos = home;
                buildingNew = false;
                return true;
            }

            // 2. Otherwise pick a quiet site to weave a new nest if none exists nearby
            BlockPos base = bird.getBlockPos();
            if (hasHomeBlockNearby(world, base, WildlifeHomeBlock.BIRD_NEST, 18)) return false;
            for (int i = 0; i < 14; i++) {
                BlockPos c = base.add(bird.getRandom().nextInt(13) - 6,
                    prefersHighCanopy ? bird.getRandom().nextInt(7) : bird.getRandom().nextInt(3) - 1,
                    bird.getRandom().nextInt(13) - 6);
                if (!world.isAir(c)) continue;
                BlockState floor = world.getBlockState(c.down());
                boolean goodFloor = prefersHighCanopy
                    ? (floor.isIn(BlockTags.LEAVES) || floor.isIn(BlockTags.LOGS) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.CALCITE))
                    : (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT)
                        || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SAND));
                if (goodFloor && world.getFluidState(c).isEmpty()) {
                    targetPos = c;
                    buildingNew = true;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            actionTicks = buildingNew ? 55 : 95;
            bird.getNavigation().startMovingTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            return targetPos != null && actionTicks > 0 && !bird.isAlert() && bird.getTarget() == null;
        }

        @Override public void tick() {
            double dSq = bird.squaredDistanceTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
            if (dSq <= 3.5) {
                bird.getNavigation().stop();
                actionTicks--;
                if (buildingNew) {
                    bird.setPosture(WildlifePosture.BUILDING);
                    if (actionTicks == 28) bird.playSound(SoundEvents.BLOCK_GRASS_PLACE, 0.35f, 1.15f);
                    if (actionTicks % 14 == 0 && bird.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.getDefaultState()),
                            targetPos.getX() + 0.5, targetPos.getY() + 0.25, targetPos.getZ() + 0.5, 4, 0.25, 0.1, 0.25, 0.02);
                    }
                    if (actionTicks == 1 && bird.getWorld().isAir(targetPos)) {
                        int eggs = 1 + bird.getRandom().nextInt(2);
                        bird.getWorld().setBlockState(targetPos,
                            WildlifeHomeBlock.BIRD_NEST.getDefaultState().with(WildlifeHomeBlock.EGGS, eggs), Block.NOTIFY_LISTENERS);
                        bird.setHomePos(targetPos);
                    }
                } else {
                    bird.setPosture(WildlifePosture.RESTING);
                    if (actionTicks == 1 && bird.getWorld() instanceof ServerWorld sw) {
                        BlockState st = sw.getBlockState(targetPos);
                        if (st.isOf(WildlifeHomeBlock.BIRD_NEST) && st.get(WildlifeHomeBlock.EGGS) > 0) {
                            // Hatch a chick if local density isn't crowded!
                            List<? extends EcosystemAnimal> nearbySame = sw.getEntitiesByClass(
                                bird.getClass(), bird.getBoundingBox().expand(24.0), Entity::isAlive);
                            if (nearbySame.size() < 5) {
                                PassiveEntity chick = bird.createChild(sw, bird);
                                if (chick != null) {
                                    chick.setBaby(true);
                                    chick.refreshPositionAndAngles(targetPos.getX() + 0.5, targetPos.getY() + 0.2, targetPos.getZ() + 0.5, 0f, 0f);
                                    sw.spawnEntity(chick);
                                    sw.setBlockState(targetPos, st.with(WildlifeHomeBlock.EGGS, st.get(WildlifeHomeBlock.EGGS) - 1), Block.NOTIFY_LISTENERS);
                                    sw.spawnParticles(ParticleTypes.HEART, targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5, 4, 0.25, 0.2, 0.25, 0.02);
                                }
                            }
                        }
                    }
                }
            } else if (bird.getNavigation().isIdle()) {
                actionTicks = 0;
            }
        }

        @Override public void stop() {
            if (bird.posture() == WildlifePosture.BUILDING || bird.posture() == WildlifePosture.RESTING) {
                bird.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 500 + bird.getRandom().nextInt(400);
            targetPos = null;
        }
    }

    /** River Beavers build waterlogged-safe stick-and-mud Beaver Lodges along riverbanks and shelter beside them. */
    public static final class BuildBeaverLodgeGoal extends Goal {
        private final RiverBeaverEntity beaver;
        private BlockPos targetPos;
        private boolean buildingNew;
        private int timer, cooldown;

        public BuildBeaverLodgeGoal(RiverBeaverEntity beaver) {
            this.beaver = beaver;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (beaver.isBaby() || beaver.isAlert()) return false;
            World world = beaver.getWorld();

            // 1. Return to existing lodge at night or in storms
            BlockPos home = beaver.homePos();
            if (home != null && world.getBlockState(home).isOf(WildlifeHomeBlock.BEAVER_LODGE)
                && (world.isNight() || beaver.inSevereWeather())) {
                targetPos = home;
                buildingNew = false;
                return true;
            }

            // 2. Otherwise build a new lodge on a quiet riverbank
            if (beaver.getRandom().nextInt(120) != 0) return false;
            BlockPos base = beaver.getBlockPos();
            if (hasHomeBlockNearby(world, base, WildlifeHomeBlock.BEAVER_LODGE, 24)) return false;
            for (int i = 0; i < 16; i++) {
                BlockPos c = base.add(beaver.getRandom().nextInt(15) - 7, beaver.getRandom().nextInt(3) - 1, beaver.getRandom().nextInt(15) - 7);
                boolean waterAdj = false;
                for (Direction d : Direction.Type.HORIZONTAL) {
                    if (world.getFluidState(c.offset(d)).isIn(FluidTags.WATER)) { waterAdj = true; break; }
                }
                if (waterAdj && (world.isAir(c) || world.getBlockState(c).isOf(Blocks.WATER))
                    && world.getBlockState(c.down()).isSolidBlock(world, c.down())) {
                    targetPos = c;
                    buildingNew = true;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            timer = buildingNew ? 65 : 100;
            beaver.getNavigation().startMovingTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0);
        }

        @Override public boolean shouldContinue() {
            return targetPos != null && timer > 0 && !beaver.isAlert();
        }

        @Override public void tick() {
            if (beaver.squaredDistanceTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5) <= 4.5) {
                beaver.getNavigation().stop();
                timer--;
                if (buildingNew) {
                    beaver.setPosture(WildlifePosture.BUILDING);
                    if (timer == 30) beaver.playSound(SoundEvents.BLOCK_WOOD_PLACE, 0.42f, 0.9f);
                    if (timer % 15 == 0 && beaver.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.OAK_LOG.getDefaultState()),
                            targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0.04);
                    }
                    if (timer == 1) {
                        boolean wet = beaver.getWorld().getFluidState(targetPos).isIn(FluidTags.WATER);
                        beaver.getWorld().setBlockState(targetPos,
                            WildlifeHomeBlock.BEAVER_LODGE.getDefaultState().with(Properties.WATERLOGGED, wet), Block.NOTIFY_LISTENERS);
                        beaver.setHomePos(targetPos);
                    }
                } else {
                    beaver.setPosture(WildlifePosture.RESTING);
                }
            } else if (beaver.getNavigation().isIdle()) {
                timer = 0;
            }
        }

        @Override public void stop() {
            if (beaver.posture() == WildlifePosture.BUILDING || beaver.posture() == WildlifePosture.RESTING) {
                beaver.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 420 + beaver.getRandom().nextInt(320);
            targetPos = null;
        }
    }

    /** River Beaver slaps its wide flat paddle tail on the water surface as a splash alarm when predators draw near! */
    public static final class BeaverTailSlapAlarmGoal extends Goal {
        private final RiverBeaverEntity beaver;
        private LivingEntity threat;
        private int slapTicks, cooldown;

        public BeaverTailSlapAlarmGoal(RiverBeaverEntity beaver) {
            this.beaver = beaver;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if ((beaver.age + beaver.getId()) % 12 != 0) return false;
            List<EcosystemAnimal> preds = beaver.getWorld().getEntitiesByClass(
                EcosystemAnimal.class, beaver.getBoundingBox().expand(14.0, 5.0, 14.0),
                p -> p.isAlive() && p.isPredator() && !p.isPacified()
            );
            if (preds.isEmpty()) return false;
            threat = preds.getFirst();
            return true;
        }

        @Override public void start() {
            slapTicks = 22;
            beaver.getNavigation().stop();
            beaver.setPosture(WildlifePosture.SLAPPING);
        }

        @Override public boolean shouldContinue() {
            return slapTicks > 0 && threat != null && threat.isAlive();
        }

        @Override public void tick() {
            slapTicks--;
            beaver.getLookControl().lookAt(threat, 30f, 30f);
            if (slapTicks == 10) {
                beaver.playSound(dev.mcmax.wilds.WildSounds.BEAVER_SLAP, 0.95f, 0.95f);
                beaver.broadcastAlarm(24.0);
                if (beaver.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.SPLASH, beaver.getX(), beaver.getY() + 0.35, beaver.getZ(),
                        18, 0.6, 0.45, 0.6, 0.20);
                }
                Vec3d flee = NoPenaltyTargeting.findFrom(beaver, 16, 6, threat.getPos());
                if (flee != null) beaver.getNavigation().startMovingTo(flee.x, flee.y, flee.z, 1.45);
            }
        }

        @Override public void stop() {
            if (beaver.posture() == WildlifePosture.SLAPPING) beaver.setPosture(WildlifePosture.IDLE);
            cooldown = 160;
            threat = null;
        }
    }

    /** Burrowing mammals & desert reptiles dig a real Animal Burrow den and return to it in storms or harsh sun/night. */
    public static final class DigBurrowAndShelterGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private BlockPos burrowPos;
        private boolean diggingNew;
        private int timer, cooldown;

        public DigBurrowAndShelterGoal(EcosystemAnimal mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private boolean wantsShelterNow() {
            if (mob.inSevereWeather()) return true;
            long tod = mob.getWorld().getTimeOfDay() % 24000L;
            return mob.isDiurnal() ? mob.getWorld().isNight() : (tod > 3500L && tod < 9500L);
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.isBaby() || mob.isAlert() || mob.getTarget() != null) return false;
            World world = mob.getWorld();

            BlockPos home = mob.homePos();
            if (home != null && world.getBlockState(home).isOf(WildlifeHomeBlock.ANIMAL_BURROW) && wantsShelterNow()) {
                burrowPos = home;
                diggingNew = false;
                return true;
            }

            if (mob.getRandom().nextInt(150) != 0) return false;
            BlockPos base = mob.getBlockPos();
            if (hasHomeBlockNearby(world, base, WildlifeHomeBlock.ANIMAL_BURROW, 24)) return false;
            for (int i = 0; i < 12; i++) {
                BlockPos c = base.add(mob.getRandom().nextInt(11) - 5, mob.getRandom().nextInt(3) - 1, mob.getRandom().nextInt(11) - 5);
                BlockState floor = world.getBlockState(c.down());
                if (world.isAir(c) && (floor.isOf(Blocks.GRASS_BLOCK) || floor.isOf(Blocks.DIRT) || floor.isOf(Blocks.COARSE_DIRT)
                    || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.GRAVEL))) {
                    burrowPos = c;
                    diggingNew = true;
                    return true;
                }
            }
            return false;
        }

        @Override public void start() {
            timer = diggingNew ? 55 : 110;
            mob.getNavigation().startMovingTo(burrowPos.getX() + 0.5, burrowPos.getY(), burrowPos.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            return burrowPos != null && timer > 0 && !mob.isAlert() && mob.getTarget() == null;
        }

        @Override public void tick() {
            if (mob.squaredDistanceTo(burrowPos.getX() + 0.5, burrowPos.getY(), burrowPos.getZ() + 0.5) <= 3.5) {
                mob.getNavigation().stop();
                timer--;
                if (diggingNew) {
                    mob.setPosture(WildlifePosture.BUILDING);
                    if (timer == 28) mob.playSound(SoundEvents.BLOCK_GRAVEL_BREAK, 0.35f, 0.95f);
                    if (timer % 12 == 0 && mob.getWorld() instanceof ServerWorld sw) {
                        BlockState soil = sw.getBlockState(burrowPos.down());
                        sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, soil),
                            burrowPos.getX() + 0.5, burrowPos.getY() + 0.2, burrowPos.getZ() + 0.5, 6, 0.25, 0.15, 0.25, 0.05);
                    }
                    if (timer == 1 && mob.getWorld().isAir(burrowPos)) {
                        mob.getWorld().setBlockState(burrowPos, WildlifeHomeBlock.ANIMAL_BURROW.getDefaultState(), Block.NOTIFY_LISTENERS);
                        mob.setHomePos(burrowPos);
                    }
                } else {
                    mob.setPosture(WildlifePosture.RESTING);
                }
            } else if (mob.getNavigation().isIdle()) {
                timer = 0;
            }
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.BUILDING || mob.posture() == WildlifePosture.RESTING) {
                mob.setPosture(WildlifePosture.IDLE);
            }
            cooldown = 450 + mob.getRandom().nextInt(350);
            burrowPos = null;
        }
    }

    /** Wild Boars root through forest floors and occasionally unearth fresh Morels or Golden Chanterelles! */
    public static final class BoarRootingForFungiGoal extends Goal {
        private final WildBoarEntity boar;
        private int rootTicks, cooldown;

        public BoarRootingForFungiGoal(WildBoarEntity boar) {
            this.boar = boar;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (boar.getTarget() != null || boar.isAlert() || !boar.isOnGround() || boar.getRandom().nextInt(70) != 0) return false;
            BlockState below = boar.getWorld().getBlockState(boar.getBlockPos().down());
            return below.isOf(Blocks.PODZOL) || below.isOf(Blocks.MOSS_BLOCK) || below.isOf(Blocks.COARSE_DIRT)
                || below.isOf(Blocks.ROOTED_DIRT) || below.isOf(Blocks.GRASS_BLOCK);
        }

        @Override public void start() {
            rootTicks = 56;
            boar.getNavigation().stop();
            boar.setPosture(WildlifePosture.GRAZING);
        }

        @Override public boolean shouldContinue() {
            return rootTicks > 0 && boar.getTarget() == null && !boar.isAlert();
        }

        @Override public void tick() {
            rootTicks--;
            if (rootTicks == 32) {
                boar.playSound(dev.mcmax.wilds.WildSounds.BOAR_GRUNT, 0.42f, 0.95f);
            }
            if (rootTicks % 12 == 0 && boar.getWorld() instanceof ServerWorld sw) {
                BlockState floor = sw.getBlockState(boar.getBlockPos().down());
                sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, floor),
                    boar.getX(), boar.getY() + 0.15, boar.getZ(), 5, 0.3, 0.1, 0.3, 0.04);
            }
            if (rootTicks == 1 && boar.getWorld() instanceof ServerWorld sw) {
                boar.satisfyHunger(35f);
                // 28% chance to unearth prized woodland fungi or wild bulbs (Morel, Chanterelle, Porcini, Wild Onion)!
                if (boar.getRandom().nextInt(7) < 2) {
                    int roll = boar.getRandom().nextInt(10);
                    net.minecraft.item.Item found = roll < 3 ? WildFood.MOREL
                        : (roll < 6 ? WildFood.CHANTERELLE
                        : (roll < 9 ? WildFood.PORCINI : WildFood.WILD_ONION));
                    boar.dropStack(new ItemStack(found));
                }
            }
        }

        @Override public void stop() {
            if (boar.posture() == WildlifePosture.GRAZING) boar.setPosture(WildlifePosture.IDLE);
            cooldown = 240 + boar.getRandom().nextInt(180);
        }
    }

    /**
     * Rattlesnake defensive coil & rattle warning:
     * Coils tightly (COILING) and vibrates its rattle when approached; lets respectful players pass,
     * or strikes with Venom (Poison) if crowded!
     */
    public static final class RattlesnakeCoilWarningGoal extends Goal {
        private final RattlesnakeEntity snake;
        private PlayerEntity intruder;
        private int warnTicks, cooldown;

        public RattlesnakeCoilWarningGoal(RattlesnakeEntity snake) {
            this.snake = snake;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if ((snake.age + snake.getId()) % 6 != 0) return false;
            if (snake.getTarget() != null || snake.isPacified() || snake.isBadlyInjured()) return false;
            PlayerEntity p = snake.getWorld().getClosestPlayer(snake, 7.5);
            if (p == null || p.isCreative() || p.isSpectator() || p.isSneaking()) return false;
            intruder = p;
            return true;
        }

        @Override public void start() {
            warnTicks = 55;
            snake.getNavigation().stop();
            snake.setPosture(WildlifePosture.COILING);
        }

        @Override public boolean shouldContinue() {
            if (intruder == null || !intruder.isAlive() || intruder.isCreative() || intruder.isSpectator()) return false;
            double dSq = snake.squaredDistanceTo(intruder);
            if (dSq > 81.0) return false; // Player backed off respectfully!
            if (dSq < 11.0 || warnTicks <= 0) {
                snake.setTarget(intruder);
                return false;
            }
            return true;
        }

        @Override public void tick() {
            warnTicks--;
            snake.getLookControl().lookAt(intruder, 40f, 40f);
            // Authentic dry segmented tail-rattle buzz spaced cleanly so clips never stutter!
            if (warnTicks % 18 == 0) {
                snake.playSound(dev.mcmax.wilds.WildSounds.RATTLESNAKE_RATTLE, 0.55f, 0.96f + snake.getRandom().nextFloat() * 0.10f);
            }
        }

        @Override public void stop() {
            if (snake.posture() == WildlifePosture.COILING) snake.setPosture(WildlifePosture.IDLE);
            cooldown = 60;
            intruder = null;
        }
    }

    /** Venomous strike helper for Rattlesnake. */
    public static boolean venomousBite(RattlesnakeEntity snake, Entity target) {
        boolean hit = snake.tryAttack(target);
        if (hit && target instanceof LivingEntity living) {
            living.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 120, 0));
            snake.playSound(dev.mcmax.wilds.WildSounds.RATTLESNAKE_RATTLE, 0.65f, 1.12f);
        }
        return hit;
    }
}
