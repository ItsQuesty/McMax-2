package dev.mcmax.wilds.nautical;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.enums.SlabType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * True per-block walkable 3D ship collision & moving-deck carry engine.
 * Projects every solid block of a live VesselEntity (deck planks, stairs, slabs, cabin roofs,
 * gunwale railings, masts, cargo) into real Minecraft VoxelShapes on BOTH client and server,
 * so players, crew, mobs, and items walk naturally across the entire ship without ever falling through.
 */
public final class VesselCollision {
    private static final Map<World, Set<VesselEntity>> ACTIVE = new WeakHashMap<>();
    private static final VesselEntity[] EMPTY_VESSELS = new VesselEntity[0];
    private static final WorldBucket[] EMPTY_BUCKETS = new WorldBucket[0];
    private static volatile WorldBucket[] SNAPSHOT = EMPTY_BUCKETS;
    private static volatile boolean ANY_ACTIVE = false;

    private record WorldBucket(World world, VesselEntity[] vessels) {}

    public record SolidBlock(float minY, float maxY, float halfWidth) {}

    private VesselCollision() {}

    private static void rebuildSnapshotLocked() {
        List<WorldBucket> list = null;
        var mapIt = ACTIVE.entrySet().iterator();
        while (mapIt.hasNext()) {
            var entry = mapIt.next();
            World w = entry.getKey();
            Set<VesselEntity> set = entry.getValue();
            set.removeIf(v -> v.isRemoved() || v.getWorld() != w);
            if (set.isEmpty()) {
                mapIt.remove();
            } else {
                if (list == null) list = new ArrayList<>(ACTIVE.size());
                list.add(new WorldBucket(w, set.toArray(VesselEntity[]::new)));
            }
        }
        if (list == null || list.isEmpty()) {
            SNAPSHOT = EMPTY_BUCKETS;
            ANY_ACTIVE = false;
        } else {
            SNAPSHOT = list.toArray(WorldBucket[]::new);
            ANY_ACTIVE = true;
        }
    }

    public static void track(VesselEntity vessel) {
        if (vessel == null || vessel.isRemoved()) return;
        World w = vessel.getWorld();
        if (w == null) return;
        synchronized (ACTIVE) {
            if (ACTIVE.computeIfAbsent(w, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(vessel)) {
                rebuildSnapshotLocked();
            }
        }
    }

    public static void untrack(VesselEntity vessel) {
        if (vessel == null) return;
        World w = vessel.getWorld();
        if (w == null) return;
        synchronized (ACTIVE) {
            Set<VesselEntity> set = ACTIVE.get(w);
            if (set != null && set.remove(vessel)) {
                if (set.isEmpty()) ACTIVE.remove(w);
                rebuildSnapshotLocked();
            }
        }
    }

    /** Zero-allocation, lock-free snapshot lookup called on every entity collision/water/ladder check! */
    public static VesselEntity[] activeArray(World world) {
        if (!ANY_ACTIVE || world == null) return EMPTY_VESSELS;
        WorldBucket[] buckets = SNAPSHOT;
        for (int i = 0; i < buckets.length; i++) {
            if (buckets[i].world == world) return buckets[i].vessels;
        }
        return EMPTY_VESSELS;
    }

    public static List<VesselEntity> activeIn(World world) {
        VesselEntity[] arr = activeArray(world);
        return arr.length == 0 ? List.of() : Arrays.asList(arr);
    }

    /** Classifies a ship block into its physical collision box, or null if passable (torches, banners, helm). */
    @Nullable
    public static SolidBlock classifyBlock(BlockState state, boolean walkableTop) {
        if (state == null || state.isAir()) return null;
        Block b = state.getBlock();
        // Keep the Ship's Helm wheel, lanterns, torches, banners, carpets, signs, buttons & open doors passable
        // so players never get snagged while boarding, dismounting, or walking through doorways.
        if (b instanceof ShipHelmBlock || b instanceof TorchBlock || b instanceof LanternBlock
            || b instanceof AbstractBannerBlock || b instanceof AbstractSignBlock
            || b instanceof CarpetBlock || b instanceof LadderBlock || b instanceof AbstractPressurePlateBlock
            || b instanceof ButtonBlock || b instanceof LeverBlock) {
            return null;
        }
        if (b instanceof DoorBlock && state.get(DoorBlock.OPEN)) return null;
        if (b instanceof TrapdoorBlock && state.get(TrapdoorBlock.OPEN)) return null;
        if (b instanceof FenceGateBlock && state.get(FenceGateBlock.OPEN)) return null;

        float hw = walkableTop ? 0.54f : 0.48f;
        if (b instanceof SlabBlock) {
            SlabType type = state.get(SlabBlock.TYPE);
            return switch (type) {
                case BOTTOM -> new SolidBlock(0.0f, 0.5f, hw);
                case TOP -> new SolidBlock(0.5f, 1.0f, hw);
                case DOUBLE -> new SolidBlock(0.0f, 1.0f, hw);
            };
        }
        if (b instanceof StairsBlock) {
            // 0.52 height lets players walk smoothly up stairs onto full 1.0 blocks via Minecraft's 0.6 step height!
            return new SolidBlock(0.0f, 0.52f, hw);
        }
        if (b instanceof BedBlock) {
            return new SolidBlock(0.0f, 0.5625f, hw);
        }
        if (b instanceof FenceBlock || b instanceof WallBlock || state.isIn(BlockTags.FENCES) || state.isIn(BlockTags.WALLS)) {
            return new SolidBlock(0.0f, 1.45f, 0.44f);
        }
        if (b instanceof TrapdoorBlock) {
            return new SolidBlock(0.0f, 0.22f, hw);
        }
        if (b instanceof FluidBlock || !state.blocksMovement()) {
            return null;
        }
        return new SolidBlock(0.0f, 1.0f, hw);
    }

    /** Transforms ship-local offset (dx, dz) to world (wx, wz) matching VesselRenderer's -yaw rotation. */
    public static double localToWorldX(double shipX, double yawDeg, double lx, double lz) {
        double rad = Math.toRadians(yawDeg);
        return shipX + lx * Math.cos(rad) - lz * Math.sin(rad);
    }

    public static double localToWorldZ(double shipZ, double yawDeg, double lx, double lz) {
        double rad = Math.toRadians(yawDeg);
        return shipZ + lx * Math.sin(rad) + lz * Math.cos(rad);
    }

    /** Transforms world (wx, wz) into ship-local (lx, lz). */
    public static double worldToLocalX(double shipX, double shipZ, double yawDeg, double wx, double wz) {
        double rad = Math.toRadians(yawDeg);
        double dx = wx - shipX, dz = wz - shipZ;
        return dx * Math.cos(rad) + dz * Math.sin(rad);
    }

    public static double worldToLocalZ(double shipX, double shipZ, double yawDeg, double wx, double wz) {
        double rad = Math.toRadians(yawDeg);
        double dx = wx - shipX, dz = wz - shipZ;
        return -dx * Math.sin(rad) + dz * Math.cos(rad);
    }

    /**
     * Collects exact world-space VoxelShapes for all solid ship blocks overlapping `queryBox`.
     * Runs identically on BOTH ClientWorld and ServerWorld via EntityView.getEntityCollisions.
     */
    public static List<VoxelShape> collectCollisions(World world, @Nullable Entity entity, Box queryBox) {
        VesselEntity[] vessels = activeArray(world);
        if (vessels.length == 0) return List.of();

        List<VoxelShape> out = null;
        for (int i = 0; i < vessels.length; i++) {
            VesselEntity ship = vessels[i];
            if (ship.isRemoved() || (entity != null && (entity == ship || entity.getVehicle() == ship))) continue;
            if (!ship.hasCollisionGrid()) continue;

            double sx = ship.getX(), sy = ship.getY(), sz = ship.getZ();
            double r = ship.hullCollisionRadius();
            if (queryBox.maxX < sx - r || queryBox.minX > sx + r
                || queryBox.maxZ < sz - r || queryBox.minZ > sz + r
                || queryBox.maxY < sy + ship.localMinY() - 0.5
                || queryBox.minY > sy + ship.localMaxY() + 2.0) {
                continue;
            }

            double rad = Math.toRadians(ship.getYaw());
            double cos = Math.cos(rad), sin = Math.sin(rad);

            // Transform the 4 horizontal corners of queryBox into ship-local coordinates without array allocation.
            double dx0 = queryBox.minX - sx, dx1 = queryBox.maxX - sx;
            double dz0 = queryBox.minZ - sz, dz1 = queryBox.maxZ - sz;
            double lx00 = dx0 * cos + dz0 * sin, lz00 = -dx0 * sin + dz0 * cos;
            double lx10 = dx1 * cos + dz0 * sin, lz10 = -dx1 * sin + dz0 * cos;
            double lx01 = dx0 * cos + dz1 * sin, lz01 = -dx0 * sin + dz1 * cos;
            double lx11 = dx1 * cos + dz1 * sin, lz11 = -dx1 * sin + dz1 * cos;
            double minLx = Math.min(Math.min(lx00, lx10), Math.min(lx01, lx11));
            double maxLx = Math.max(Math.max(lx00, lx10), Math.max(lx01, lx11));
            double minLz = Math.min(Math.min(lz00, lz10), Math.min(lz01, lz11));
            double maxLz = Math.max(Math.max(lz00, lz10), Math.max(lz01, lz11));

            int x0 = Math.max(ship.localMinX(), MathHelper.floor(minLx) - 1);
            int x1 = Math.min(ship.localMaxX(), MathHelper.ceil(maxLx) + 1);
            int y0 = Math.max(ship.localMinY(), MathHelper.floor(queryBox.minY - sy) - 1);
            int y1 = Math.min(ship.localMaxY(), MathHelper.ceil(queryBox.maxY - sy) + 1);
            int z0 = Math.max(ship.localMinZ(), MathHelper.floor(minLz) - 1);
            int z1 = Math.min(ship.localMaxZ(), MathHelper.ceil(maxLz) + 1);
            if (x0 > x1 || y0 > y1 || z0 > z1) continue;

            for (int dy = y0; dy <= y1; dy++) {
                double baseWy = sy + dy;
                for (int dx = x0; dx <= x1; dx++) {
                    double dxCos = dx * cos, dxSin = dx * sin;
                    for (int dz = z0; dz <= z1; dz++) {
                        SolidBlock sb = ship.collisionBlockAt(dx, dy, dz);
                        if (sb == null) continue;
                        double minWy = baseWy + sb.minY;
                        double maxWy = baseWy + sb.maxY;
                        if (maxWy <= queryBox.minY - 0.01 || minWy >= queryBox.maxY + 0.01) continue;

                        double wx = sx + dxCos - dz * sin;
                        double wz = sz + dxSin + dz * cos;
                        double hw = sb.halfWidth;
                        if (wx + hw <= queryBox.minX - 0.01 || wx - hw >= queryBox.maxX + 0.01
                            || wz + hw <= queryBox.minZ - 0.01 || wz - hw >= queryBox.maxZ + 0.01) {
                            continue;
                        }
                        if (out == null) out = new ArrayList<>(16);
                        out.add(VoxelShapes.cuboid(wx - hw, minWy, wz - hw, wx + hw, maxWy, wz + hw));
                    }
                }
            }
        }
        return out == null ? List.of() : out;
    }

    /** True if `entity` is standing on or directly supported by a solid block of `ship`. */
    public static boolean isStandingOnDeck(VesselEntity ship, Entity entity, double refX, double refY, double refZ, double refYaw) {
        if (entity == null || entity == ship || entity.getVehicle() == ship || !ship.hasCollisionGrid()) return false;
        Box box = entity.getBoundingBox();
        double rad = Math.toRadians(refYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double ddx = entity.getX() - refX, ddz = entity.getZ() - refZ;
        double lx = ddx * cos + ddz * sin;
        double lz = -ddx * sin + ddz * cos;
        int cx = Math.round((float) lx);
        int cz = Math.round((float) lz);
        int footDy = MathHelper.floor(box.minY - refY - 0.15);
        double halfEnt = (box.maxX - box.minX) * 0.55;

        for (int ox = -1; ox <= 1; ox++) {
            int gx = cx + ox;
            double gxCos = gx * cos, gxSin = gx * sin;
            for (int oz = -1; oz <= 1; oz++) {
                int gz = cz + oz;
                for (int oy = 0; oy >= -1; oy--) {
                    SolidBlock sb = ship.collisionBlockAt(gx, footDy + oy, gz);
                    if (sb == null) continue;
                    double topY = refY + (footDy + oy) + sb.maxY;
                    if (Math.abs(box.minY - topY) <= 0.45) {
                        double wx = refX + gxCos - gz * sin;
                        double wz = refZ + gxSin + gz * cos;
                        double reach = sb.halfWidth + halfEnt;
                        if (Math.abs(entity.getX() - wx) <= reach && Math.abs(entity.getZ() - wz) <= reach) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** Finds a VesselEntity that `player` is standing on, climbing on, or swimming right beside (for G Anchor/Dock). */
    @Nullable
    public static VesselEntity findDeckUnder(PlayerEntity player) {
        if (player == null) return null;
        VesselEntity[] vessels = activeArray(player.getWorld());
        if (vessels.length == 0) return null;
        VesselEntity nearest = null;
        double bestDistSq = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vessels.length; i++) {
            VesselEntity ship = vessels[i];
            if (ship.isRemoved()) continue;
            if (isStandingOnDeck(ship, player, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())
                || isOnShipLadderAt(ship, player, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())) {
                return ship;
            }
            double reach = ship.hullCollisionRadius() + 3.5;
            double dSq = player.squaredDistanceTo(ship.getX(), ship.getY(), ship.getZ());
            if (dSq <= reach * reach && dSq < bestDistSq) {
                bestDistSq = dSq;
                nearest = ship;
            }
        }
        return nearest;
    }

    /** True if `entity` is jumping or airborne directly over a solid deck/hull block of `ship` (up to 3.2 blocks above deck). */
    public static boolean isInDeckAirspace(VesselEntity ship, Entity entity, double refX, double refY, double refZ, double refYaw) {
        if (entity == null || entity == ship || entity.getVehicle() == ship || !ship.hasCollisionGrid()) return false;
        if (entity.isTouchingWater() && !isInsideDryHull(entity)) return false;
        Box box = entity.getBoundingBox();
        double rad = Math.toRadians(refYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double ddx = entity.getX() - refX, ddz = entity.getZ() - refZ;
        double lx = ddx * cos + ddz * sin;
        double lz = -ddx * sin + ddz * cos;
        if (lx < ship.localMinX() - 0.85 || lx > ship.localMaxX() + 0.85
            || lz < ship.localMinZ() - 0.85 || lz > ship.localMaxZ() + 0.85) {
            return false;
        }
        int cx = Math.round((float) lx);
        int cz = Math.round((float) lz);
        int footDy = MathHelper.floor(box.minY - refY);
        int minSearchY = Math.max(ship.localMinY(), footDy - 4);
        int maxSearchY = Math.min(ship.localMaxY(), footDy);
        for (int ox = -1; ox <= 1; ox++) {
            int gx = cx + ox;
            for (int oz = -1; oz <= 1; oz++) {
                int gz = cz + oz;
                for (int gy = maxSearchY; gy >= minSearchY; gy--) {
                    SolidBlock sb = ship.collisionBlockAt(gx, gy, gz);
                    if (sb == null) continue;
                    double topY = refY + gy + sb.maxY;
                    double clearance = box.minY - topY;
                    if (clearance >= -0.35 && clearance <= 3.25) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** True if `entity` is inside the ship's local 3D hull/deck bounding box (riding, walking, jumping, or in cabin). */
    public static boolean isWithinShipFootprint(VesselEntity ship, Entity entity, double refX, double refY, double refZ, double refYaw) {
        if (entity == null || entity == ship || !ship.hasCollisionGrid()) return false;
        if (entity.getVehicle() == ship) return true;
        Box box = entity.getBoundingBox();
        if (box.maxY < refY + ship.localMinY() - 0.35 || box.minY > refY + ship.localMaxY() + 3.5) return false;
        double rad = Math.toRadians(refYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double ddx = entity.getX() - refX, ddz = entity.getZ() - refZ;
        double lx = ddx * cos + ddz * sin;
        double lz = -ddx * sin + ddz * cos;
        return lx >= ship.localMinX() - 1.0 && lx <= ship.localMaxX() + 1.0
            && lz >= ship.localMinZ() - 1.0 && lz <= ship.localMaxZ() + 1.0;
    }

    /**
     * Smoothly carries players, crew, mobs, and items standing on, climbing, or jumping above the moving ship deck
     * by the vessel's per-tick translation and yaw rotation so jumping never throws you overboard!
     */
    public static void carryDeckEntities(VesselEntity ship, double prevX, double prevY, double prevZ, float prevYaw) {
        double moveX = ship.getX() - prevX;
        double moveY = ship.getY() - prevY;
        double moveZ = ship.getZ() - prevZ;
        double dYaw = MathHelper.wrapDegrees(ship.getYaw() - prevYaw);
        if (Math.abs(moveX) + Math.abs(moveY) + Math.abs(moveZ) + Math.abs(dYaw) < 1e-6) return;

        double r = ship.hullCollisionRadius() + 1.8;
        Box search = new Box(
            prevX - r, prevY + ship.localMinY() - 0.5, prevZ - r,
            prevX + r, prevY + ship.localMaxY() + 3.8, prevZ + r
        );
        List<Entity> candidates = ship.getWorld().getOtherEntities(ship, search,
            e -> e != ship && e.getVehicle() != ship && !e.noClip && !(e instanceof VesselEntity));
        if (candidates.isEmpty()) return;

        double dRad = Math.toRadians(dYaw);
        double cos = Math.cos(dRad), sin = Math.sin(dRad);
        for (Entity e : candidates) {
            boolean onLadder = e instanceof net.minecraft.entity.LivingEntity le && isOnShipLadderAt(ship, le, prevX, prevY, prevZ, prevYaw);
            boolean onDeck = !onLadder && isStandingOnDeck(ship, e, prevX, prevY, prevZ, prevYaw);
            boolean inAirspace = !onLadder && !onDeck && isInDeckAirspace(ship, e, prevX, prevY, prevZ, prevYaw);
            if (!onLadder && !onDeck && !inAirspace) continue;

            double relX = e.getX() - prevX;
            double relZ = e.getZ() - prevZ;
            double rotX = relX * cos - relZ * sin;
            double rotZ = relX * sin + relZ * cos;
            // In mid-air jump, carry X/Z + ship yaw so your jump arc rides with the deck without stomping gravity!
            double nextY = (onDeck || onLadder) ? (e.getY() + moveY) : e.getY();
            e.setPosition(ship.getX() + rotX, nextY, ship.getZ() + rotZ);
            if (Math.abs(dYaw) > 1e-4) {
                e.setYaw(e.getYaw() + (float) dYaw);
                e.setHeadYaw(e.getHeadYaw() + (float) dYaw);
            }
            if (onDeck) {
                if (e instanceof net.minecraft.entity.mob.MobEntity mob && mob.getVelocity().y < 0.0) {
                    var v = mob.getVelocity();
                    mob.setVelocity(v.x, 0.0, v.z);
                }
                e.fallDistance = 0.0f;
                // Only mark grounded when not actively jumping upward!
                if (e.getVelocity().y <= 0.02) {
                    e.setOnGround(true);
                }
            } else if (onLadder) {
                e.fallDistance = 0.0f;
            }
        }
    }

    /** True if `entity` is touching any ladder/vine/scaffolding block aboard an active VesselEntity. */
    public static boolean isOnShipLadder(net.minecraft.entity.LivingEntity entity) {
        if (entity == null || entity.getVehicle() != null) return false;
        VesselEntity[] vessels = activeArray(entity.getWorld());
        if (vessels.length == 0) return false;
        for (int i = 0; i < vessels.length; i++) {
            VesselEntity ship = vessels[i];
            if (!ship.isRemoved() && isOnShipLadderAt(ship, entity, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())) return true;
        }
        return false;
    }

    public static boolean isOnShipLadderAt(VesselEntity ship, net.minecraft.entity.LivingEntity entity,
                                           double refX, double refY, double refZ, double refYaw) {
        if (ship == null || !ship.hasLadders()) return false;
        double r = ship.hullCollisionRadius() + 1.0;
        if (Math.abs(entity.getX() - refX) > r || Math.abs(entity.getZ() - refZ) > r) return false;
        Box box = entity.getBoundingBox();
        if (box.maxY < refY + ship.localMinY() - 0.5 || box.minY > refY + ship.localMaxY() + 1.5) return false;

        double rad = Math.toRadians(refYaw);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double ddx = entity.getX() - refX, ddz = entity.getZ() - refZ;
        int cx = Math.round((float) (ddx * cos + ddz * sin));
        int cz = Math.round((float) (-ddx * sin + ddz * cos));
        int y0 = MathHelper.floor(box.minY - refY - 0.15);
        int y1 = MathHelper.floor(box.maxY - refY + 0.15);

        for (int dy = y0; dy <= y1; dy++) {
            for (int ox = -1; ox <= 1; ox++) {
                int gx = cx + ox;
                double gxCos = gx * cos, gxSin = gx * sin;
                for (int oz = -1; oz <= 1; oz++) {
                    int gz = cz + oz;
                    if (!ship.hasLadderAt(gx, dy, gz)) continue;
                    double wx = refX + gxCos - gz * sin;
                    double wz = refZ + gxSin + gz * cos;
                    if (Math.abs(entity.getX() - wx) <= 0.68 && Math.abs(entity.getZ() - wz) <= 0.68) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** True if `entity` is inside the enclosed dry lower hull/cabin of an active VesselEntity (zero chunk mutations!). */
    public static boolean isInsideDryHull(Entity entity) {
        if (entity == null || entity instanceof VesselEntity) return false;
        VesselEntity[] vessels = activeArray(entity.getWorld());
        if (vessels.length == 0) return false;
        for (int i = 0; i < vessels.length; i++) {
            VesselEntity ship = vessels[i];
            if (ship.isRemoved() || !ship.hasDryInterior()) continue;
            double sx = ship.getX(), sy = ship.getY(), sz = ship.getZ();
            double r = ship.hullCollisionRadius();
            if (Math.abs(entity.getX() - sx) > r || Math.abs(entity.getZ() - sz) > r) continue;
            double rad = Math.toRadians(ship.getYaw());
            double cos = Math.cos(rad), sin = Math.sin(rad);
            double ddx = entity.getX() - sx, ddz = entity.getZ() - sz;
            int dx = Math.round((float) (ddx * cos + ddz * sin));
            int dz = Math.round((float) (-ddx * sin + ddz * cos));
            int dyFeet = MathHelper.floor(entity.getY() - sy + 0.15);
            int dyEye = MathHelper.floor(entity.getEyeY() - sy);
            if (ship.isInteriorCell(dx, dyFeet, dz) || ship.isInteriorCell(dx, dyEye, dz)) {
                return true;
            }
        }
        return false;
    }

    /** True if world point `pt` (e.g., player camera eye position) is inside an active vessel's enclosed dry cabin/hold. */
    public static boolean isPointInsideDryHull(World world, net.minecraft.util.math.Vec3d pt) {
        if (world == null || pt == null) return false;
        VesselEntity[] vessels = activeArray(world);
        if (vessels.length == 0) return false;
        for (int i = 0; i < vessels.length; i++) {
            VesselEntity ship = vessels[i];
            if (ship.isRemoved() || !ship.hasDryInterior()) continue;
            double sx = ship.getX(), sy = ship.getY(), sz = ship.getZ();
            double r = ship.hullCollisionRadius();
            if (Math.abs(pt.x - sx) > r || Math.abs(pt.z - sz) > r) continue;
            double rad = Math.toRadians(ship.getYaw());
            double cos = Math.cos(rad), sin = Math.sin(rad);
            double ddx = pt.x - sx, ddz = pt.z - sz;
            int dx = Math.round((float) (ddx * cos + ddz * sin));
            int dz = Math.round((float) (-ddx * sin + ddz * cos));
            int dy = MathHelper.floor(pt.y - sy);
            if (ship.isInteriorCell(dx, dy, dz)) return true;
        }
        return false;
    }

    /** True if any player is currently riding, standing on, climbing, jumping over, or inside the cabin of `ship`. */
    public static boolean hasPlayerOnDeck(VesselEntity ship) {
        if (ship == null || !ship.hasCollisionGrid()) return false;
        double r = ship.hullCollisionRadius() + 2.0;
        Box search = new Box(
            ship.getX() - r, ship.getY() + ship.localMinY() - 0.5, ship.getZ() - r,
            ship.getX() + r, ship.getY() + ship.localMaxY() + 4.0, ship.getZ() + r
        );
        List<PlayerEntity> players = ship.getWorld().getEntitiesByClass(PlayerEntity.class, search,
            p -> !p.isSpectator() && (p.getVehicle() == ship
                || isStandingOnDeck(ship, p, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())
                || isOnShipLadderAt(ship, p, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())
                || isInsideDryHull(p)
                || (isWithinShipFootprint(ship, p, ship.getX(), ship.getY(), ship.getZ(), ship.getYaw())
                    && !p.isTouchingWater())));
        return !players.isEmpty();
    }

    public record BlockHit(VesselEntity ship, int dx, int dy, int dz, BlockState state) {}

    /** True for functional cabin/deck blocks players can use directly while sailing. */
    public static boolean isInteractiveShipBlock(BlockState state) {
        if (state == null || state.isAir()) return false;
        Block b = state.getBlock();
        return b instanceof BedBlock || b instanceof ChestBlock || b instanceof BarrelBlock
            || b instanceof EnderChestBlock || b instanceof CraftingTableBlock || b instanceof ShipHelmBlock
            || b instanceof DoorBlock || b instanceof TrapdoorBlock || b instanceof FenceGateBlock;
    }

    /**
     * Raycasts from `eyePos` along `lookVec` up to `maxDist` against interactive blocks
     * (beds, chests, barrels, crafting tables, doors, helm) on any active VesselEntity in `world`.
     */
    @Nullable
    public static BlockHit raycastInteractiveBlock(World world, net.minecraft.util.math.Vec3d eyePos,
                                                   net.minecraft.util.math.Vec3d lookVec, double maxDist) {
        VesselEntity[] vessels = activeArray(world);
        if (vessels.length == 0) return null;

        BlockHit best = null;
        double bestDist = maxDist;
        net.minecraft.util.math.Vec3d dir = lookVec.normalize();

        for (int v = 0; v < vessels.length; v++) {
            VesselEntity ship = vessels[v];
            if (ship.isRemoved()) continue;
            double sx = ship.getX(), sy = ship.getY(), sz = ship.getZ();
            double r = ship.hullCollisionRadius() + maxDist + 2.0;
            if (eyePos.squaredDistanceTo(sx, sy, sz) > r * r) continue;
            VesselEntity.RenderPart[] parts = ship.interactiveParts();
            if (parts.length == 0) continue;

            double rad = Math.toRadians(ship.getYaw());
            double cos = Math.cos(rad), sin = Math.sin(rad);
            net.minecraft.util.math.Vec3d rayEnd = eyePos.add(dir.multiply(bestDist));
            for (int i = 0; i < parts.length; i++) {
                VesselEntity.RenderPart p = parts[i];
                double wx = sx + p.dx() * cos - p.dz() * sin;
                double wy = sy + p.dy();
                double wz = sz + p.dx() * sin + p.dz() * cos;
                Box b = new Box(wx - 0.52, wy, wz - 0.52, wx + 0.52, wy + 1.0, wz + 0.52);
                var hitOpt = b.raycast(eyePos, rayEnd);
                if (hitOpt.isPresent()) {
                    double d = hitOpt.get().distanceTo(eyePos);
                    if (d < bestDist) {
                        bestDist = d;
                        rayEnd = eyePos.add(dir.multiply(bestDist));
                        best = new BlockHit(ship, p.dx(), p.dy(), p.dz(), p.state());
                    }
                }
            }
        }
        return best;
    }
}
