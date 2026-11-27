package dev.mcmax.wilds.wildlife;

import dev.mcmax.wilds.WildFood;
import dev.mcmax.wilds.WildSounds;
import java.util.*;
import net.minecraft.block.entity.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.*;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

/**
 * Exposed-storage food-raiding AI for Woodland Raccoons and Field Mice!
 * Fair & counterable:
 * - Only raids exposed outdoor/porch containers (sky visible on/adjacent to container) — sealed indoor storage is safe.
 * - Pet Cats, Ocelots, and tamed Wolves within 14 blocks completely deter raids.
 * - Stolen food is visibly carried in hand/mouth; startling or catching the thief drops the snack back!
 * - Raccoons even wash their stolen food at the nearest riverbank before munching!
 */
public final class StorageRaiderGoals {
    private StorageRaiderGoals() {}

    public static boolean isStealableFood(ItemStack stack, boolean allowSeeds) {
        if (stack.isEmpty()) return false;
        if (stack.contains(DataComponentTypes.FOOD)) return true;
        if (allowSeeds) {
            return stack.isOf(Items.WHEAT) || stack.isOf(Items.WHEAT_SEEDS)
                || stack.isOf(Items.BEETROOT_SEEDS) || stack.isOf(WildFood.FORAGE_FODDER);
        }
        return false;
    }

    public static boolean isGuardedByPet(World world, BlockPos pos) {
        Box box = new Box(pos).expand(14.0, 6.0, 14.0);
        if (!world.getEntitiesByClass(CatEntity.class, box, Entity::isAlive).isEmpty()) return true;
        if (!world.getEntitiesByClass(OcelotEntity.class, box, Entity::isAlive).isEmpty()) return true;
        return !world.getEntitiesByClass(WolfEntity.class, box, w -> w.isAlive() && w.isTamed()).isEmpty();
    }

    public static boolean isExposedStorage(World world, BlockPos pos) {
        return isExposedStorageEntity(world, pos, world.getBlockEntity(pos));
    }

    private static boolean isExposedStorageEntity(World world, BlockPos pos, BlockEntity be) {
        if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof SmokerBlockEntity)) {
            return false;
        }
        // Exposed if open sky sits directly above or within 2 horizontal blocks (outdoor camp, open shed, or porch)
        if (world.isSkyVisible(pos.up())) return true;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (Direction d : Direction.Type.HORIZONTAL) {
            m.set(pos.getX() + d.getOffsetX(), pos.getY(), pos.getZ() + d.getOffsetZ());
            if (world.isAir(m)) {
                m.setY(pos.getY() + 1);
                if (world.isSkyVisible(m)) return true;
            }
        }
        return false;
    }

    private static boolean hasStealableFood(Inventory inv, boolean allowSeeds) {
        for (int i = 0; i < inv.size(); i++) {
            if (isStealableFood(inv.getStack(i), allowSeeds)) return true;
        }
        return false;
    }

    /** Sneaks up to an exposed food container, steals 1-2 food items, carries them away, and eats them in safety. */
    public static final class RaidExposedStorageGoal extends Goal {
        private final EcosystemAnimal mob;
        private final double speed;
        private final boolean isRaccoon;
        private BlockPos targetChest;
        private Vec3d escapePos;
        private int phase; // 0=approaching, 1=prying, 2=fleeing/washing, 3=eating
        private int timer, cooldown;

        public RaidExposedStorageGoal(EcosystemAnimal mob, double speed, boolean isRaccoon) {
            this.mob = mob;
            this.speed = speed;
            this.isRaccoon = isRaccoon;
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override public boolean canStart() {
            if (cooldown > 0) { cooldown--; return false; }
            if (mob.isBaby() || mob.isAlert() || mob.isPacified() || !mob.getMainHandStack().isEmpty()) return false;
            // Raccoons love dusk/night raids; mice raid anytime they're hungry
            int chance = isRaccoon ? (mob.getWorld().isNight() ? 35 : 95) : 55;
            if (mob.getRandom().nextInt(chance) != 0) return false;
            World world = mob.getWorld();
            if (isGuardedByPet(world, mob.getBlockPos())) {
                cooldown = 200;
                return false;
            }
            // Scan ONLY existing block entities in overlapping loaded chunks (O(containers) instead of 4,375 block probes!)
            BlockPos base = mob.getBlockPos();
            int bx = base.getX(), by = base.getY(), bz = base.getZ();
            int minCx = (bx - 12) >> 4, maxCx = (bx + 12) >> 4;
            int minCz = (bz - 12) >> 4, maxCz = (bz + 12) >> 4;
            BlockPos best = null;
            double bestDist = Double.MAX_VALUE;
            var chunkManager = world.getChunkManager();
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    if (!chunkManager.isChunkLoaded(cx, cz)) continue;
                    var chunk = world.getChunk(cx, cz);
                    for (var entry : chunk.getBlockEntities().entrySet()) {
                        BlockPos probe = entry.getKey();
                        if (Math.abs(probe.getX() - bx) > 12 || Math.abs(probe.getZ() - bz) > 12
                            || Math.abs(probe.getY() - by) > 3) {
                            continue;
                        }
                        BlockEntity be = entry.getValue();
                        if (!(be instanceof Inventory inv)) continue;
                        if (!isExposedStorageEntity(world, probe, be)) continue;
                        if (hasStealableFood(inv, !isRaccoon)) {
                            double d = mob.squaredDistanceTo(probe.getX() + 0.5, probe.getY(), probe.getZ() + 0.5);
                            if (d < bestDist && !isGuardedByPet(world, probe)) {
                                bestDist = d;
                                best = probe.toImmutable();
                            }
                        }
                    }
                }
            }
            if (best == null) {
                cooldown = 140;
                return false;
            }
            targetChest = best;
            return true;
        }

        @Override public void start() {
            phase = 0;
            timer = 160;
            mob.setPosture(WildlifePosture.STALKING);
            mob.getNavigation().startMovingTo(targetChest.getX() + 0.5, targetChest.getY(), targetChest.getZ() + 0.5, speed);
        }

        @Override public boolean shouldContinue() {
            if (mob.isAlert() || timer <= 0) return false;
            if (phase <= 1 && targetChest == null) return false;
            return phase < 4;
        }

        @Override public void tick() {
            timer--;
            World world = mob.getWorld();
            if (phase == 0) {
                if (mob.squaredDistanceTo(targetChest.getX() + 0.5, targetChest.getY(), targetChest.getZ() + 0.5) <= 4.2) {
                    mob.getNavigation().stop();
                    mob.getLookControl().lookAt(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5);
                    mob.setPosture(WildlifePosture.BUILDING);
                    if (isRaccoon) mob.playSound(SoundEvents.BLOCK_CHEST_OPEN, 0.35f, 1.15f);
                    phase = 1;
                    timer = 26;
                } else if (mob.getNavigation().isIdle()) {
                    timer = 0;
                }
            } else if (phase == 1) {
                mob.getLookControl().lookAt(targetChest.getX() + 0.5, targetChest.getY() + 0.5, targetChest.getZ() + 0.5);
                if (timer <= 1) {
                    ItemStack stolen = stealOneStack(world, targetChest);
                    if (!stolen.isEmpty()) {
                        mob.equipStack(EquipmentSlot.MAINHAND, stolen);
                        mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, 1.0f);
                        if (isRaccoon) {
                            mob.playSound(SoundEvents.BLOCK_CHEST_CLOSE, 0.35f, 1.15f);
                            mob.playSound(WildSounds.RACCOON_CHITTER, 0.55f, 1.05f);
                        } else {
                            mob.playSound(WildSounds.MOUSE_SQUEAK, 0.45f, 1.12f);
                        }
                        // Raccoons seek nearby water to wash their prize; mice bolt to cover/burrow!
                        escapePos = isRaccoon ? findNearbyWaterBank(world, mob.getBlockPos()) : null;
                        if (escapePos == null) {
                            escapePos = NoPenaltyTargeting.findFrom(mob, 12, 5, Vec3d.ofCenter(targetChest));
                        }
                        mob.setPosture(WildlifePosture.IDLE);
                        if (escapePos != null) {
                            mob.getNavigation().startMovingTo(escapePos.x, escapePos.y, escapePos.z, speed * 1.28);
                        }
                        phase = 2;
                        timer = 150;
                    } else {
                        phase = 4;
                    }
                }
            } else if (phase == 2) {
                // Startled by a sprinting player? Drop the stolen loot and run!
                PlayerEntity chaser = world.getClosestPlayer(mob, 3.2);
                if (chaser != null && chaser.isSprinting() && !mob.getMainHandStack().isEmpty()) {
                    mob.dropStack(mob.getMainHandStack().copy());
                    mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    mob.triggerAlert(120);
                    phase = 4;
                    return;
                }
                if (escapePos == null || mob.squaredDistanceTo(escapePos) < 4.0 || mob.getNavigation().isIdle()) {
                    mob.getNavigation().stop();
                    mob.setPosture(WildlifePosture.GRAZING);
                    phase = 3;
                    timer = 45;
                }
            } else if (phase == 3) {
                ItemStack held = mob.getMainHandStack();
                if (held.isEmpty()) { phase = 4; return; }
                if (timer % 12 == 0 && world instanceof ServerWorld sw) {
                    sw.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, held),
                        mob.getX(), mob.getY() + 0.35, mob.getZ(), 4, 0.15, 0.1, 0.15, 0.04);
                    if (timer == 24) mob.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.45f, isRaccoon ? 1.05f : 1.35f);
                }
                if (timer <= 1) {
                    mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    mob.satisfyHunger(45f);
                    phase = 4;
                }
            }
        }

        private ItemStack stealOneStack(World world, BlockPos pos) {
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof Inventory inv)) return ItemStack.EMPTY;
            for (int i = 0; i < inv.size(); i++) {
                ItemStack s = inv.getStack(i);
                if (isStealableFood(s, !isRaccoon)) {
                    int take = isRaccoon ? Math.min(2, s.getCount()) : 1;
                    ItemStack taken = s.split(take);
                    inv.markDirty();
                    return taken;
                }
            }
            return ItemStack.EMPTY;
        }

        private Vec3d findNearbyWaterBank(World world, BlockPos origin) {
            for (int i = 0; i < 16; i++) {
                BlockPos c = origin.add(mob.getRandom().nextInt(17) - 8, mob.getRandom().nextInt(5) - 2, mob.getRandom().nextInt(17) - 8);
                if (world.getFluidState(c).isIn(FluidTags.WATER)) {
                    for (Direction d : Direction.Type.HORIZONTAL) {
                        BlockPos b = c.offset(d);
                        if (world.isAir(b) && world.getBlockState(b.down()).isSolidBlock(world, b.down())) {
                            return Vec3d.ofBottomCenter(b);
                        }
                    }
                }
            }
            return null;
        }

        @Override public void stop() {
            if (mob.posture() == WildlifePosture.STALKING || mob.posture() == WildlifePosture.BUILDING || mob.posture() == WildlifePosture.GRAZING) {
                mob.setPosture(WildlifePosture.IDLE);
            }
            cooldown = isRaccoon ? (850 + mob.getRandom().nextInt(450)) : (950 + mob.getRandom().nextInt(500));
            targetChest = null;
            escapePos = null;
        }
    }
}
