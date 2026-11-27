package dev.mcmax.wilds.nautical;

import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;
import dev.mcmax.water.WatershedMod;
import dev.mcmax.wilds.ContinentalSource;
import dev.mcmax.wilds.WildSounds;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

/**
 * Live rideable, multi-passenger, custom block-built sailing vessel.
 * - Preserves every custom hull/mast/sail/lantern/chest block and renders them in 3D with dynamic
 *   yaw, wind-heeling roll, and ocean-swell pitch.
 * - Driven by real McMax 2 Atmosphere wind vectors (points of sail) & Watershed river currents.
 * - Docks cleanly back into editable world blocks (with all chest/barrel inventories intact!).
 */
public final class VesselEntity extends Entity {
    private static final TrackedData<NbtCompound> STRUCTURE = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);
    private static final TrackedData<Float> SAIL_TRIM = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> ANCHORED = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Float> HEEL_DEG = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> PITCH_DEG = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> KNOTS = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> CLASS_ORD = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> POS_ORD = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HULL_HP = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> WIND_X = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> WIND_Z = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> MIN_Y_OFF = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> HELM_ABOVE_WATER = DataTracker.registerData(VesselEntity.class, TrackedDataHandlerRegistry.FLOAT);

    private List<ShipBlueprint.Part> parts = List.of();
    private double effectiveSailArea = 12.0;
    private boolean hasAnchor = true;
    private int hullLength = 8;
    private int hullBeam = 3;
    private int inputSteer = 0;
    private int inputThrottle = 0;
    private long lastInputTick = 0;
    private double currentSpeedBpt = 0.0;
    private double yawVelocity = 0.0;
    private double currentHeel = 0.0;
    private double currentPitch = 0.0;
    private long lastSoundTick = 0;
    private int unmannedTicks = 0;

    // Client-side smooth position/rotation + roll/pitch interpolation (144 FPS silky wave motion!)
    private int lerpTicks = 0;
    private double lerpX, lerpY, lerpZ;
    private double lerpYaw, lerpPitch;
    private float prevRenderHeel = 0f, renderHeel = 0f;
    private float prevRenderPitch = 0f, renderPitch = 0f;

    // Client & server decoded render + flat zero-boxing spatial collision/ladder/interior grids
    private NbtCompound lastDecodedNbt;
    private List<RenderPart> renderParts = List.of();
    private VisiblePart[] visibleParts = new VisiblePart[0];
    private RenderPart[] interactiveParts = new RenderPart[0];
    private VesselCollision.SolidBlock[] flatCollision = new VesselCollision.SolidBlock[0];
    private boolean[] flatLadders = new boolean[0];
    private boolean[] flatInterior = new boolean[0];
    private int gridMinX, gridMinY, gridMinZ, gridSizeX, gridSizeY, gridSizeZ;
    private boolean hasCollisionFlag, hasLaddersFlag, hasDryInteriorFlag;
    private int localMinX, localMaxX, localMinY, localMaxY, localMinZ, localMaxZ;
    private double hullCollisionRadius = 6.0;

    public record RenderPart(int dx, int dy, int dz, BlockState state, boolean isSail) {}
    public record VisiblePart(int dx, int dy, int dz, BlockState state, boolean isSail,
                              int exposedFaceMask, boolean entityRendered, int luminance) {}

    public VesselEntity(EntityType<? extends VesselEntity> type, World world) {
        super(type, world);
        this.intersectionChecked = false;
        this.ignoreCameraFrustum = true;
        this.noClip = true;
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(STRUCTURE, new NbtCompound());
        builder.add(SAIL_TRIM, 0.0f);
        builder.add(ANCHORED, true);
        builder.add(HEEL_DEG, 0.0f);
        builder.add(PITCH_DEG, 0.0f);
        builder.add(KNOTS, 0.0f);
        builder.add(CLASS_ORD, VesselClass.SLOOP.ordinal());
        builder.add(POS_ORD, SailingPhysics.PointOfSail.ANCHORED.ordinal());
        builder.add(HULL_HP, 100.0f);
        builder.add(WIND_X, 4.0f);
        builder.add(WIND_Z, 1.0f);
        builder.add(MIN_Y_OFF, -2);
        builder.add(HELM_ABOVE_WATER, 1.25f);
    }

    /** Assembles a surveyed custom ship from world blocks and spawns the live VesselEntity safely anchored. */
    public static VesselEntity launch(ServerWorld world, BlockPos helmPos, ShipBlueprint.Survey survey) {
        VesselEntity ship = new VesselEntity(NauticalBlocks.VESSEL, world);
        ship.parts = new ArrayList<>(survey.parts());
        ship.effectiveSailArea = survey.effectiveSailArea();
        ship.hasAnchor = survey.hasAnchor();
        ship.hullLength = survey.length();
        ship.hullBeam = survey.beam();
        ship.setVesselClass(survey.vesselClass());
        ship.dataTracker.set(MIN_Y_OFF, survey.minYOffset());
        ship.dataTracker.set(HULL_HP, maxHullHp(survey.vesselClass()));
        // Start safely ANCHORED with sails furled so the ship never bolts away before the captain is ready!
        ship.dataTracker.set(ANCHORED, true);
        ship.dataTracker.set(SAIL_TRIM, 0.0f);

        // Compute authentic hydrodynamic waterline height:
        // Seat the keel 1.05..2.55 blocks BELOW the water surface while keeping the main deck dry above waves!
        // (Enclosed lower cabins stay 100% dry via VesselDryHullMixin + VesselDryCameraMixin.)
        int waterY = detectWaterSurface(world, helmPos.getX(), helmPos.getY(), helmPos.getZ());
        float aboveWater = computeHelmAboveWater(survey.minYOffset());
        ship.dataTracker.set(HELM_ABOVE_WATER, aboveWater);
        ship.syncStructureNbt();

        float yaw = ShipBlueprint.directionToYaw(survey.bowFacing());
        double launchY = waterY + aboveWater;
        ship.refreshPositionAndAngles(helmPos.getX() + 0.5, launchY, helmPos.getZ() + 0.5, yaw, 0f);
        // Activate walkable per-block collision BEFORE clearing world blocks so animals & crew on deck never drop!
        ship.ensureCollisionGrid();
        VesselCollision.track(ship);
        ShipBlueprint.clearFromWorld(world, helmPos, survey.bowFacing(), survey.parts());
        world.spawnEntity(ship);
        world.playSound(null, helmPos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 0.9f, 0.9f);
        return ship;
    }

    private static int detectWaterSurface(ServerWorld sw, int x, int refY, int z) {
        if (sw.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource land) {
            var g = land.ground(x, z);
            if (g.y() <= RiverNetwork.SEA) return RiverNetwork.SEA;
            var r = land.rivers().sample(x, z, g.y());
            if (r.wet()) return r.level();
        }
        for (int dy = 1; dy >= -10; dy--) {
            if (sw.getFluidState(new BlockPos(x, refY + dy, z)).isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
                return refY + dy;
            }
        }
        return RiverNetwork.SEA;
    }

    /**
     * Computes realistic helm elevation above the water surface block (`waterY`) so the keel sits
     * authentically submerged (1.05..2.55 blocks below water top `waterY + 0.89`) while the main deck stays dry!
     */
    public static float computeHelmAboveWater(int minYOffset) {
        return SailingPhysics.computeHelmAboveWater(minYOffset);
    }

    public static float maxHullHp(VesselClass cls) {
        return switch (cls) {
            case CUTTER -> 80f;
            case SLOOP -> 140f;
            case BRIGANTINE -> 220f;
            case FRIGATE -> 320f;
            case GALLEON -> 480f;
        };
    }

    public VesselClass vesselClass() {
        int ord = Math.clamp(dataTracker.get(CLASS_ORD), 0, VesselClass.values().length - 1);
        return VesselClass.values()[ord];
    }

    private void setVesselClass(VesselClass cls) {
        dataTracker.set(CLASS_ORD, cls.ordinal());
    }

    public float sailTrim() { return dataTracker.get(SAIL_TRIM); }
    public boolean anchored() { return dataTracker.get(ANCHORED); }
    public float heelDeg() { return dataTracker.get(HEEL_DEG); }
    public float pitchDeg() { return dataTracker.get(PITCH_DEG); }
    public float interpHeel(float tickDelta) { return MathHelper.lerp(tickDelta, prevRenderHeel, renderHeel); }
    public float interpPitch(float tickDelta) { return MathHelper.lerp(tickDelta, prevRenderPitch, renderPitch); }
    public float knots() { return dataTracker.get(KNOTS); }
    public float hullHp() { return dataTracker.get(HULL_HP); }
    public float windX() { return dataTracker.get(WIND_X); }
    public float windZ() { return dataTracker.get(WIND_Z); }
    public int minYOffset() { return dataTracker.get(MIN_Y_OFF); }

    public SailingPhysics.PointOfSail pointOfSail() {
        int ord = Math.clamp(dataTracker.get(POS_ORD), 0, SailingPhysics.PointOfSail.values().length - 1);
        return SailingPhysics.PointOfSail.values()[ord];
    }

    /** Client & server decoded list of ship blocks for 3D rendering and walkable deck collision. */
    public List<RenderPart> renderParts() {
        ensureCollisionGrid();
        return renderParts;
    }

    /** Pre-culled visible render parts with 6-bit exposed-face occlusion mask for fast client rendering. */
    public VisiblePart[] visibleParts() {
        ensureCollisionGrid();
        return visibleParts;
    }

    /** Pre-filtered interactive ship blocks (doors, chests, beds, helm) for O(k) raycasting. */
    public RenderPart[] interactiveParts() {
        ensureCollisionGrid();
        return interactiveParts;
    }

    public boolean hasCollisionGrid() {
        ensureCollisionGrid();
        return hasCollisionFlag;
    }

    public VesselCollision.SolidBlock collisionBlockAt(int dx, int dy, int dz) {
        int ix = dx - gridMinX, iy = dy - gridMinY, iz = dz - gridMinZ;
        if (ix < 0 || ix >= gridSizeX || iy < 0 || iy >= gridSizeY || iz < 0 || iz >= gridSizeZ) return null;
        return flatCollision[(iy * gridSizeX + ix) * gridSizeZ + iz];
    }

    public boolean hasLadders() {
        ensureCollisionGrid();
        return hasLaddersFlag;
    }

    public boolean hasLadderAt(int dx, int dy, int dz) {
        if (!hasLaddersFlag) return false;
        int ix = dx - gridMinX, iy = dy - gridMinY, iz = dz - gridMinZ;
        if (ix < 0 || ix >= gridSizeX || iy < 0 || iy >= gridSizeY || iz < 0 || iz >= gridSizeZ) return false;
        return flatLadders[(iy * gridSizeX + ix) * gridSizeZ + iz];
    }

    public boolean hasDryInterior() {
        ensureCollisionGrid();
        return hasDryInteriorFlag;
    }

    public boolean isInteriorCell(int dx, int dy, int dz) {
        if (!hasDryInteriorFlag) return false;
        int ix = dx - gridMinX, iy = dy - gridMinY, iz = dz - gridMinZ;
        if (ix < 0 || ix >= gridSizeX || iy < 0 || iy >= gridSizeY || iz < 0 || iz >= gridSizeZ) return false;
        return flatInterior[(iy * gridSizeX + ix) * gridSizeZ + iz];
    }

    public int localMinX() { return localMinX; }
    public int localMaxX() { return localMaxX; }
    public int localMinY() { return localMinY; }
    public int localMaxY() { return localMaxY; }
    public int localMinZ() { return localMinZ; }
    public int localMaxZ() { return localMaxZ; }
    public double hullCollisionRadius() { return hullCollisionRadius; }

    private void ensureCollisionGrid() {
        NbtCompound cur = dataTracker.get(STRUCTURE);
        if (cur != lastDecodedNbt) {
            lastDecodedNbt = cur;
            renderParts = decodeRenderParts(cur);
            rebuildCollisionGrid(renderParts);
        }
    }

    private void rebuildCollisionGrid(List<RenderPart> decoded) {
        if (decoded.isEmpty()) {
            visibleParts = new VisiblePart[0];
            interactiveParts = new RenderPart[0];
            flatCollision = new VesselCollision.SolidBlock[0];
            flatLadders = new boolean[0];
            flatInterior = new boolean[0];
            gridSizeX = gridSizeY = gridSizeZ = 0;
            hasCollisionFlag = hasLaddersFlag = hasDryInteriorFlag = false;
            hullCollisionRadius = 4.0;
            return;
        }
        int rawMinX = Integer.MAX_VALUE, rawMaxX = Integer.MIN_VALUE;
        int rawMinY = Integer.MAX_VALUE, rawMaxY = Integer.MIN_VALUE;
        int rawMinZ = Integer.MAX_VALUE, rawMaxZ = Integer.MIN_VALUE;
        for (int i = 0; i < decoded.size(); i++) {
            RenderPart p = decoded.get(i);
            if (p.state() == null || p.state().isAir()) continue;
            if (p.dx() < rawMinX) rawMinX = p.dx();
            if (p.dx() > rawMaxX) rawMaxX = p.dx();
            if (p.dy() < rawMinY) rawMinY = p.dy();
            if (p.dy() > rawMaxY) rawMaxY = p.dy();
            if (p.dz() < rawMinZ) rawMinZ = p.dz();
            if (p.dz() > rawMaxZ) rawMaxZ = p.dz();
        }
        if (rawMinX > rawMaxX) {
            visibleParts = new VisiblePart[0];
            interactiveParts = new RenderPart[0];
            flatCollision = new VesselCollision.SolidBlock[0];
            flatLadders = new boolean[0];
            flatInterior = new boolean[0];
            gridSizeX = gridSizeY = gridSizeZ = 0;
            hasCollisionFlag = hasLaddersFlag = hasDryInteriorFlag = false;
            hullCollisionRadius = 4.0;
            return;
        }

        int sx = rawMaxX - rawMinX + 1;
        int sy = rawMaxY - rawMinY + 1;
        int sz = rawMaxZ - rawMinZ + 1;
        int vol = sx * sy * sz;

        boolean[] allShipCells = new boolean[vol];
        boolean[] occupied = new boolean[vol];
        boolean[] opaqueOccluder = new boolean[vol];
        boolean[] ladders = new boolean[vol];
        boolean anyLadder = false;
        List<RenderPart> interactList = new ArrayList<>(16);

        for (int i = 0; i < decoded.size(); i++) {
            RenderPart p = decoded.get(i);
            BlockState st = p.state();
            if (st == null || st.isAir()) continue;
            int idx = ((p.dy() - rawMinY) * sx + (p.dx() - rawMinX)) * sz + (p.dz() - rawMinZ);
            allShipCells[idx] = true;
            var b = st.getBlock();
            if (b instanceof net.minecraft.block.LadderBlock || b instanceof net.minecraft.block.VineBlock
                || b instanceof net.minecraft.block.ScaffoldingBlock) {
                ladders[idx] = true;
                anyLadder = true;
            }
            if (st.blocksMovement()) {
                occupied[idx] = true;
            }
            // Non-sail opaque full cubes occlude adjacent faces cleanly (sails billow dynamically so never occlude!).
            if (!p.isSail() && st.getRenderType() == net.minecraft.block.BlockRenderType.MODEL
                && st.isOpaqueFullCube(net.minecraft.world.EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) {
                opaqueOccluder[idx] = true;
            }
            if (VesselCollision.isInteractiveShipBlock(st)) {
                interactList.add(p);
            }
        }

        VesselCollision.SolidBlock[] grid = new VesselCollision.SolidBlock[vol];
        boolean anyCollision = false;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        List<VisiblePart> visList = new ArrayList<>(decoded.size());

        for (int i = 0; i < decoded.size(); i++) {
            RenderPart p = decoded.get(i);
            BlockState st = p.state();
            if (st == null || st.isAir()) continue;
            int ix = p.dx() - rawMinX, iy = p.dy() - rawMinY, iz = p.dz() - rawMinZ;
            int idx = (iy * sx + ix) * sz + iz;

            boolean aboveOccupied = (iy + 1 < sy) && occupied[((iy + 1) * sx + ix) * sz + iz];
            VesselCollision.SolidBlock sb = VesselCollision.classifyBlock(st, !aboveOccupied);
            if (sb != null) {
                grid[idx] = sb;
                anyCollision = true;
                if (p.dx() < minX) minX = p.dx();
                if (p.dx() > maxX) maxX = p.dx();
                if (p.dy() < minY) minY = p.dy();
                if (p.dy() > maxY) maxY = p.dy();
                if (p.dz() < minZ) minZ = p.dz();
                if (p.dz() > maxZ) maxZ = p.dz();
            }

            // Compute 6-bit exposed-face mask (bit d = 1 means Direction.values()[d] is NOT hidden by an opaque full cube).
            int faceMask;
            if (p.isSail() || st.getRenderType() != net.minecraft.block.BlockRenderType.MODEL) {
                faceMask = 0x3F;
            } else {
                faceMask = 0;
                // Direction ordinals: 0=DOWN, 1=UP, 2=NORTH(-Z), 3=SOUTH(+Z), 4=WEST(-X), 5=EAST(+X)
                if (iy == 0 || !opaqueOccluder[((iy - 1) * sx + ix) * sz + iz]) faceMask |= (1 << Direction.DOWN.ordinal());
                if (iy + 1 >= sy || !opaqueOccluder[((iy + 1) * sx + ix) * sz + iz]) faceMask |= (1 << Direction.UP.ordinal());
                if (iz == 0 || !opaqueOccluder[(iy * sx + ix) * sz + (iz - 1)]) faceMask |= (1 << Direction.NORTH.ordinal());
                if (iz + 1 >= sz || !opaqueOccluder[(iy * sx + ix) * sz + (iz + 1)]) faceMask |= (1 << Direction.SOUTH.ordinal());
                if (ix == 0 || !opaqueOccluder[(iy * sx + (ix - 1)) * sz + iz]) faceMask |= (1 << Direction.WEST.ordinal());
                if (ix + 1 >= sx || !opaqueOccluder[(iy * sx + (ix + 1)) * sz + iz]) faceMask |= (1 << Direction.EAST.ordinal());
            }
            // Skip completely buried interior solid blocks that have zero exposed faces!
            if (faceMask == 0 && opaqueOccluder[idx]) continue;

            boolean entityRendered = st.getRenderType() != net.minecraft.block.BlockRenderType.MODEL
                || st.getBlock() instanceof net.minecraft.block.AbstractChestBlock<?>
                || st.getBlock() instanceof net.minecraft.block.BedBlock
                || st.getBlock() instanceof net.minecraft.block.AbstractBannerBlock
                || st.getBlock() instanceof net.minecraft.block.AbstractSignBlock;
            visList.add(new VisiblePart(p.dx(), p.dy(), p.dz(), st, p.isSail(), faceMask, entityRendered, st.getLuminance()));
        }

        this.gridMinX = rawMinX;
        this.gridMinY = rawMinY;
        this.gridMinZ = rawMinZ;
        this.gridSizeX = sx;
        this.gridSizeY = sy;
        this.gridSizeZ = sz;
        this.flatCollision = grid;
        this.flatLadders = ladders;
        this.hasCollisionFlag = anyCollision;
        this.hasLaddersFlag = anyLadder;
        this.visibleParts = visList.toArray(VisiblePart[]::new);
        this.interactiveParts = interactList.toArray(RenderPart[]::new);

        if (!anyCollision) {
            this.hullCollisionRadius = 4.0;
            this.flatInterior = new boolean[0];
            this.hasDryInteriorFlag = false;
        } else {
            this.localMinX = Math.min(minX, rawMinX);
            this.localMaxX = Math.max(maxX, rawMaxX);
            this.localMinY = Math.min(minY, rawMinY);
            this.localMaxY = Math.max(maxY, rawMaxY);
            this.localMinZ = Math.min(minZ, rawMinZ);
            this.localMaxZ = Math.max(maxZ, rawMaxZ);
            int maxAbsX = Math.max(Math.abs(localMinX), Math.abs(localMaxX));
            int maxAbsZ = Math.max(Math.abs(localMinZ), Math.abs(localMaxZ));
            this.hullCollisionRadius = Math.hypot(maxAbsX + 1.5, maxAbsZ + 1.5);
            boolean[] interior = new boolean[vol];
            this.hasDryInteriorFlag = computeEnclosedInterior(allShipCells, interior, rawMinX, rawMaxX, rawMinY, rawMaxY, rawMinZ, rawMaxZ);
            this.flatInterior = this.hasDryInteriorFlag ? interior : new boolean[0];
        }
    }

    /** Precomputes enclosed below-deck / cabin interior local cells into a flat boolean grid (zero boxing!). */
    private static boolean computeEnclosedInterior(boolean[] hullCells, boolean[] interiorOut,
                                                   int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        if (maxY - minY < 1) return false;
        int origSx = maxX - minX + 1;
        int origSz = maxZ - minZ + 1;
        int sx = origSx + 2;
        int sz = origSz + 2;
        if (sx <= 2 || sz <= 2 || sx * sz > 4096) return false;

        boolean any = false;
        int topCheckY = Math.min(maxY, 1);
        boolean[] outside = new boolean[sx * sz];
        int[] queue = new int[sx * sz];
        for (int y = minY + 1; y <= topCheckY; y++) {
            Arrays.fill(outside, false);
            int head = 0, tail = 0;
            for (int x = 0; x < sx; x++) {
                for (int z = 0; z < sz; z++) {
                    if (x != 0 && x != sx - 1 && z != 0 && z != sz - 1) continue;
                    int idx = x * sz + z;
                    outside[idx] = true;
                    queue[tail++] = idx;
                }
            }
            int iy = y - minY;
            while (head < tail) {
                int idx = queue[head++];
                int cx = idx / sz, cz = idx % sz;
                for (int d = 0; d < 4; d++) {
                    int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0);
                    int nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0);
                    if (nx < 0 || nx >= sx || nz < 0 || nz >= sz) continue;
                    int nIdx = nx * sz + nz;
                    if (outside[nIdx]) continue;
                    int hx = nx - 1, hz = nz - 1;
                    if (hx >= 0 && hx < origSx && hz >= 0 && hz < origSz
                        && hullCells[(iy * origSx + hx) * origSz + hz]) {
                        continue;
                    }
                    outside[nIdx] = true;
                    queue[tail++] = nIdx;
                }
            }
            for (int x = 1; x < sx - 1; x++) {
                for (int z = 1; z < sz - 1; z++) {
                    if (outside[x * sz + z]) continue;
                    int hIdx = (iy * origSx + (x - 1)) * origSz + (z - 1);
                    if (!hullCells[hIdx]) {
                        interiorOut[hIdx] = true;
                        any = true;
                    }
                }
            }
        }
        return any;
    }

    public void applyControl(PlayerEntity captain, int steer, int throttle, byte action) {
        boolean isCaptain = getCaptain() == captain;
        double reach = hullCollisionRadius() + 4.5;
        boolean nearShip = !isCaptain && captain != null && captain.squaredDistanceTo(getX(), getY(), getZ()) <= reach * reach;
        if (!isCaptain && !nearShip) return;
        if (isCaptain) {
            this.inputSteer = Math.clamp(steer, -1, 1);
            this.inputThrottle = Math.clamp(throttle, -1, 1);
            this.lastInputTick = getWorld().getTime();
        }

        if (action == ShipControlPayload.ACTION_TOGGLE_ANCHOR || action == ShipControlPayload.ACTION_DOCK) {
            // Unified Anchor / Dock: tries to moor into editable blocks (with smart shoreline nudging!).
            // Only falls back to in-place anchor if completely wedged in solid terrain, telling you why!
            if (!tryDock(captain)) {
                dataTracker.set(ANCHORED, true);
                dataTracker.set(SAIL_TRIM, 0.0f);
                getWorld().playSound(null, getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.7f, 0.65f);
            }
        } else if (action == ShipControlPayload.ACTION_LIFEBOAT) {
            deployLifeboat(captain);
        } else if (action == ShipControlPayload.ACTION_FURL_SAILS) {
            furlSails(captain);
        }
    }

    /**
     * Handles live interaction with functional blocks aboard a sailing vessel:
     * - Bed: sleep through night/storms right in your cabin & claim mobile ship respawn!
     * - Chest / Barrel: open & edit the live cargo inventory (saved directly into ship NBT & restored on dock)!
     * - Crafting Table: open a live crafting grid aboard ship!
     * - Ship's Helm: take the wheel!
     */
    public void interactShipBlock(net.minecraft.server.network.ServerPlayerEntity player, int dx, int dy, int dz) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        if (parts.isEmpty()) decodeFullPartsFromTracker(sw);
        int partIdx = -1;
        ShipBlueprint.Part targetPart = null;
        for (int i = 0; i < parts.size(); i++) {
            ShipBlueprint.Part p = parts.get(i);
            if (p.dx() == dx && p.dy() == dy && p.dz() == dz) {
                partIdx = i;
                targetPart = p;
                break;
            }
        }
        if (targetPart == null) return;
        var block = targetPart.state().getBlock();

        if (block instanceof ShipHelmBlock) {
            if (canAddPassenger(player)) player.startRiding(this);
            return;
        }

        if (block instanceof net.minecraft.block.DoorBlock) {
            boolean nextOpen = !targetPart.state().get(net.minecraft.block.DoorBlock.OPEN);
            parts.set(partIdx, new ShipBlueprint.Part(dx, dy, dz,
                targetPart.state().with(net.minecraft.block.DoorBlock.OPEN, nextOpen), targetPart.blockEntityNbt()));
            // Toggle matching upper/lower door half too!
            int partnerDy = targetPart.state().get(net.minecraft.block.DoorBlock.HALF) == net.minecraft.block.enums.DoubleBlockHalf.LOWER
                ? dy + 1 : dy - 1;
            for (int i = 0; i < parts.size(); i++) {
                ShipBlueprint.Part other = parts.get(i);
                if (other.dx() == dx && other.dy() == partnerDy && other.dz() == dz
                    && other.state().getBlock() instanceof net.minecraft.block.DoorBlock) {
                    parts.set(i, new ShipBlueprint.Part(dx, partnerDy, dz,
                        other.state().with(net.minecraft.block.DoorBlock.OPEN, nextOpen), other.blockEntityNbt()));
                    break;
                }
            }
            syncStructureNbt();
            lastDecodedNbt = null;
            ensureCollisionGrid();
            sw.playSound(null, player.getBlockPos(),
                nextOpen ? SoundEvents.BLOCK_WOODEN_DOOR_OPEN : SoundEvents.BLOCK_WOODEN_DOOR_CLOSE,
                SoundCategory.BLOCKS, 0.85f, 1.0f);
            return;
        }

        if (block instanceof net.minecraft.block.TrapdoorBlock) {
            boolean nextOpen = !targetPart.state().get(net.minecraft.block.TrapdoorBlock.OPEN);
            parts.set(partIdx, new ShipBlueprint.Part(dx, dy, dz,
                targetPart.state().with(net.minecraft.block.TrapdoorBlock.OPEN, nextOpen), targetPart.blockEntityNbt()));
            syncStructureNbt();
            lastDecodedNbt = null;
            ensureCollisionGrid();
            sw.playSound(null, player.getBlockPos(),
                nextOpen ? SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN : SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE,
                SoundCategory.BLOCKS, 0.85f, 1.0f);
            return;
        }

        if (block instanceof net.minecraft.block.FenceGateBlock) {
            boolean nextOpen = !targetPart.state().get(net.minecraft.block.FenceGateBlock.OPEN);
            parts.set(partIdx, new ShipBlueprint.Part(dx, dy, dz,
                targetPart.state().with(net.minecraft.block.FenceGateBlock.OPEN, nextOpen), targetPart.blockEntityNbt()));
            syncStructureNbt();
            lastDecodedNbt = null;
            ensureCollisionGrid();
            sw.playSound(null, player.getBlockPos(),
                nextOpen ? SoundEvents.BLOCK_FENCE_GATE_OPEN : SoundEvents.BLOCK_FENCE_GATE_CLOSE,
                SoundCategory.BLOCKS, 0.85f, 1.0f);
            return;
        }

        if (block instanceof net.minecraft.block.BedBlock) {
            // Claim respawn at the ship's current position and sleep through night/thunderstorms!
            BlockPos bunkPos = BlockPos.ofFloored(getX(), Math.ceil(getY()) + 1, getZ());
            player.setSpawnPoint(sw.getRegistryKey(), bunkPos, getYaw(), true, false);
            boolean canSleep = sw.isNight() || sw.isThundering();
            if (canSleep) {
                long dayTime = sw.getTimeOfDay();
                long nextMorning = ((dayTime / 24000L) + 1L) * 24000L;
                sw.setTimeOfDay(nextMorning);
                if (sw.isRaining() || sw.isThundering()) {
                    sw.setWeather(24000, 0, false, false);
                }
                player.resetStat(net.minecraft.stat.Stats.CUSTOM.getOrCreateStat(net.minecraft.stat.Stats.TIME_SINCE_REST));
                player.heal(4.0f);
                sw.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_WOOL_PLACE, SoundCategory.PLAYERS, 0.9f, 0.95f);
                player.sendMessage(Text.literal("Slept soundly in your ship's cabin until dawn! (Respawn set aboard)")
                    .formatted(Formatting.AQUA), false);
            } else {
                sw.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_WOOL_PLACE, SoundCategory.PLAYERS, 0.7f, 1.05f);
                player.sendMessage(Text.literal("Cabin bunk claimed — respawn set aboard your " + vesselClass().displayName
                    + " (use at night or in storms to sleep).").formatted(Formatting.AQUA), true);
            }
            return;
        }

        if (block instanceof net.minecraft.block.CraftingTableBlock) {
            player.openHandledScreen(new net.minecraft.screen.SimpleNamedScreenHandlerFactory(
                (syncId, inv, p) -> new net.minecraft.screen.CraftingScreenHandler(syncId, inv,
                    net.minecraft.screen.ScreenHandlerContext.create(sw, getBlockPos())) {
                    @Override public boolean canUse(PlayerEntity user) { return !VesselEntity.this.isRemoved() && user.squaredDistanceTo(VesselEntity.this) < 625.0; }
                },
                Text.literal("Ship's Workbench")
            ));
            return;
        }

        if (block instanceof net.minecraft.block.EnderChestBlock) {
            sw.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.75f, 1.0f);
            player.openHandledScreen(new net.minecraft.screen.SimpleNamedScreenHandlerFactory(
                (syncId, inv, p) -> net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(syncId, inv, p.getEnderChestInventory()),
                Text.literal("Ender Chest")
            ));
            return;
        }

        if (block instanceof net.minecraft.block.ChestBlock || block instanceof net.minecraft.block.BarrelBlock) {
            final int idx = partIdx;
            final ShipBlueprint.Part orig = targetPart;
            net.minecraft.inventory.SimpleInventory cargoInv = new net.minecraft.inventory.SimpleInventory(27);
            if (orig.blockEntityNbt() != null) {
                net.minecraft.util.collection.DefaultedList<ItemStack> stacks =
                    net.minecraft.util.collection.DefaultedList.ofSize(27, ItemStack.EMPTY);
                net.minecraft.inventory.Inventories.readNbt(orig.blockEntityNbt(), stacks, sw.getRegistryManager());
                for (int s = 0; s < 27; s++) cargoInv.setStack(s, stacks.get(s));
            }
            cargoInv.addListener(sender -> {
                NbtCompound beNbt = orig.blockEntityNbt() != null ? orig.blockEntityNbt().copy() : new NbtCompound();
                beNbt.putString("id", block instanceof net.minecraft.block.BarrelBlock ? "minecraft:barrel" : "minecraft:chest");
                net.minecraft.util.collection.DefaultedList<ItemStack> stacks =
                    net.minecraft.util.collection.DefaultedList.ofSize(27, ItemStack.EMPTY);
                for (int s = 0; s < 27; s++) stacks.set(s, cargoInv.getStack(s));
                beNbt.remove("Items");
                net.minecraft.inventory.Inventories.writeNbt(beNbt, stacks, sw.getRegistryManager());
                if (idx >= 0 && idx < parts.size()) {
                    ShipBlueprint.Part cur = parts.get(idx);
                    parts.set(idx, new ShipBlueprint.Part(cur.dx(), cur.dy(), cur.dz(), cur.state(), beNbt));
                }
            });
            sw.playSound(null, player.getBlockPos(),
                block instanceof net.minecraft.block.BarrelBlock ? SoundEvents.BLOCK_BARREL_OPEN : SoundEvents.BLOCK_CHEST_OPEN,
                SoundCategory.PLAYERS, 0.75f, 1.0f);
            player.openHandledScreen(new net.minecraft.screen.SimpleNamedScreenHandlerFactory(
                (syncId, inv, p) -> net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(syncId, inv, cargoInv),
                Text.literal(block instanceof net.minecraft.block.BarrelBlock ? "Ship's Cargo Barrel" : "Ship's Cargo Chest")
            ));
        }
    }

    public void furlSails(PlayerEntity captain) {
        dataTracker.set(SAIL_TRIM, 0.0f);
        getWorld().playSound(null, getBlockPos(), WildSounds.SAIL_BILLOW, SoundCategory.PLAYERS, 0.65f, 0.85f);
        if (captain != null) {
            captain.sendMessage(Text.literal("Sails furled to 0% — gliding to a stop (use W/S for gentle oars or G to anchor/dock).")
                .formatted(Formatting.AQUA), true);
        }
    }

    public void toggleAnchor(PlayerEntity captain) {
        boolean next = !anchored();
        dataTracker.set(ANCHORED, next);
        if (next) dataTracker.set(SAIL_TRIM, 0.0f);
        getWorld().playSound(null, getBlockPos(),
            next ? SoundEvents.BLOCK_ANVIL_LAND : SoundEvents.BLOCK_CHAIN_BREAK,
            SoundCategory.PLAYERS, 0.7f, next ? 0.65f : 1.15f);
        if (captain != null) {
            captain.sendMessage(Text.literal(next ? "Anchor dropped — vessel holding position." : "Anchor weighed — ready to set sail!")
                .formatted(next ? Formatting.GOLD : Formatting.AQUA), true);
        }
    }

    public boolean tryDock(PlayerEntity captain) {
        if (!(getWorld() instanceof ServerWorld sw)) return false;
        if (parts.isEmpty()) {
            decodeFullPartsFromTracker(sw);
        }
        if (parts.isEmpty()) return false;
        Direction facing = ShipBlueprint.yawToCardinal(getYaw());
        BlockPos origin = BlockPos.ofFloored(getX(), Math.round(getY()), getZ());

        // Smart docking search: try exact position, vertical lifts (over sandbars), and gentle horizontal
        // offsets (1..4 blocks away from a pier/beach) so pressing [G] almost ALWAYS moors into editable blocks!
        List<BlockPos> candidates = new ArrayList<>(40);
        candidates.add(origin);
        candidates.add(origin.up());
        candidates.add(origin.down());
        candidates.add(origin.up(2));
        Direction back = facing.getOpposite();
        Direction left = facing.rotateYCounterclockwise();
        Direction right = facing.rotateYClockwise();
        for (int dist = 1; dist <= 4; dist++) {
            candidates.add(origin.offset(back, dist));
            candidates.add(origin.offset(left, dist));
            candidates.add(origin.offset(right, dist));
            candidates.add(origin.offset(facing, dist));
            candidates.add(origin.offset(back, dist).up());
            candidates.add(origin.offset(left, dist).up());
            candidates.add(origin.offset(right, dist).up());
            candidates.add(origin.offset(back, dist).offset(left, dist));
            candidates.add(origin.offset(back, dist).offset(right, dist));
        }

        for (BlockPos cand : candidates) {
            if (ShipBlueprint.dockIntoWorld(sw, cand, facing, parts)) {
                removeAllPassengers();
                sw.playSound(null, cand, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.7f, 0.7f);
                sw.playSound(null, cand, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 1.0f, 0.85f);
                if (captain != null) {
                    captain.sendMessage(Text.literal("Anchored & docked as editable blocks (" + parts.size() + " blocks restored).")
                        .formatted(Formatting.GREEN), true);
                }
                discard();
                return true;
            }
        }
        if (captain != null) {
            BlockState blocker = ShipBlueprint.findDockObstacle(sw, origin, facing, parts);
            String bName = blocker != null ? blocker.getBlock().getName().getString() : "solid terrain";
            captain.sendMessage(Text.literal("Anchored in place — " + bName + " blocked mooring; steer into clearer water & press [G] to edit blocks.")
                .formatted(Formatting.YELLOW), true);
        }
        return false;
    }

    /** Launches a vanilla Minecraft boat alongside the vessel as an emergency / shore-landing lifeboat. */
    public void deployLifeboat(PlayerEntity captain) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        dataTracker.set(ANCHORED, true);
        dataTracker.set(SAIL_TRIM, 0.0f);
        double rad = Math.toRadians(getYaw() + 90.0);
        double off = Math.max(3.5, hullBeam * 0.65 + 2.0);
        double lx = getX() - Math.sin(rad) * off;
        double lz = getZ() + Math.cos(rad) * off;
        BoatEntity lifeboat = new BoatEntity(sw, lx, getY() + 0.2, lz);
        lifeboat.setVariant(BoatEntity.Type.OAK);
        lifeboat.setYaw(getYaw());
        sw.spawnEntity(lifeboat);
        sw.playSound(null, lifeboat.getBlockPos(), SoundEvents.ENTITY_GENERIC_SPLASH, SoundCategory.PLAYERS, 0.9f, 0.95f);
        if (captain != null) {
            captain.stopRiding();
            captain.startRiding(lifeboat, true);
            captain.sendMessage(Text.literal("Lifeboat launched! Your " + vesselClass().displayName + " remains safely anchored offshore.")
                .formatted(Formatting.AQUA), true);
        }
    }

    @Override public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYaw = yaw;
        this.lerpPitch = pitch;
        this.lerpTicks = 3;
    }

    @Override public void onRemoved() {
        super.onRemoved();
        VesselCollision.untrack(this);
    }

    @Override public void tick() {
        super.tick();
        ensureCollisionGrid();
        VesselCollision.track(this);
        double prevTickX = getX(), prevTickY = getY(), prevTickZ = getZ();
        float prevTickYaw = getYaw();

        if (getWorld().isClient) {
            // Smooth per-tick roll/pitch tracking for silky 60–144 FPS wave motion
            this.prevRenderHeel = this.renderHeel;
            this.prevRenderPitch = this.renderPitch;
            this.renderHeel += (heelDeg() - this.renderHeel) * 0.35f;
            this.renderPitch += (pitchDeg() - this.renderPitch) * 0.35f;

            if (this.lerpTicks > 0) {
                double nx = getX() + (this.lerpX - getX()) / this.lerpTicks;
                double ny = getY() + (this.lerpY - getY()) / this.lerpTicks;
                double nz = getZ() + (this.lerpZ - getZ()) / this.lerpTicks;
                double dYaw = MathHelper.wrapDegrees(this.lerpYaw - getYaw());
                float stepYaw = (float) (dYaw / this.lerpTicks);
                float nYaw = getYaw() + stepYaw;
                float nPitch = (float) (getPitch() + (this.lerpPitch - getPitch()) / this.lerpTicks);
                this.lerpTicks--;
                setPosition(nx, ny, nz);
                setRotation(nYaw, nPitch);
                // Gently turn seated passengers' view along with the ship's rudder just like vanilla boats!
                if (Math.abs(stepYaw) > 1e-4f) {
                    for (Entity rider : getPassengerList()) {
                        rider.setYaw(rider.getYaw() + stepYaw);
                        rider.setHeadYaw(rider.getHeadYaw() + stepYaw);
                    }
                }
                VesselCollision.carryDeckEntities(this, prevTickX, prevTickY, prevTickZ, prevTickYaw);
            }
            return;
        }
        ServerWorld sw = (ServerWorld) getWorld();
        if (parts.isEmpty()) decodeFullPartsFromTracker(sw);

        long now = sw.getTime();
        PlayerEntity captain = getCaptain();
        if (now - lastInputTick > 8 || captain == null) {
            inputSteer = 0;
            inputThrottle = 0;
        }
        // Keep sailing smoothly when the captain steps off the wheel to walk, jump, climb ladders, or enter the cabin!
        // Only if ALL players truly leave the ship (man overboard / swam away for 4 full seconds), cleanly moor it so it never sails off!
        boolean someoneAboard = captain != null || VesselCollision.hasPlayerOnDeck(this);
        if (someoneAboard) {
            unmannedTicks = 0;
        } else {
            if (++unmannedTicks > 80) {
                if (tryDock(null)) return;
                dataTracker.set(ANCHORED, true);
                dataTracker.set(SAIL_TRIM, 0.0f);
                this.currentSpeedBpt *= 0.6;
                this.yawVelocity = 0.0;
                unmannedTicks = 0;
            }
        }

        VesselClass cls = vesselClass();

        // 1. Update sail trim smoothly from captain throttle input with tactile rigging audio cues
        float trim = sailTrim();
        if (inputThrottle > 0) {
            if (anchored()) {
                dataTracker.set(ANCHORED, false);
                sw.playSound(null, getBlockPos(), SoundEvents.BLOCK_CHAIN_BREAK, SoundCategory.PLAYERS, 0.55f, 1.1f);
            }
            float prevTrim = trim;
            trim = Math.min(1.0f, trim + 0.030f);
            dataTracker.set(SAIL_TRIM, trim);
            if ((prevTrim < 0.25f && trim >= 0.25f) || (prevTrim < 0.98f && trim >= 0.98f)) {
                sw.playSound(null, getBlockPos(), WildSounds.SAIL_BILLOW, SoundCategory.PLAYERS,
                    trim >= 0.98f ? 0.9f : 0.65f, 0.92f + sw.random.nextFloat() * 0.14f);
            } else if ((prevTrim < 0.50f && trim >= 0.50f) || (prevTrim < 0.75f && trim >= 0.75f)) {
                sw.playSound(null, getBlockPos(), SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundCategory.PLAYERS, 0.35f, 0.75f);
            }
        } else if (inputThrottle < 0) {
            float prevTrim = trim;
            trim = Math.max(0.0f, trim - 0.045f);
            dataTracker.set(SAIL_TRIM, trim);
            if (prevTrim > 0.02f && trim <= 0.02f) {
                sw.playSound(null, getBlockPos(), WildSounds.SAIL_BILLOW, SoundCategory.PLAYERS, 0.55f, 0.80f);
            }
        }

        // 2. Steer rudder with smooth angular inertia (crisp & predictable, never twitchy)
        double targetYawVel = 0.0;
        if (inputSteer != 0 && !anchored()) {
            double turnScale = 0.55 + 0.45 * Math.min(1.0, Math.abs(currentSpeedBpt) / 0.18);
            targetYawVel = inputSteer * cls.turnRateDeg * turnScale;
        }
        yawVelocity += (targetYawVel - yawVelocity) * 0.24;
        if (Math.abs(yawVelocity) < 0.01) yawVelocity = 0.0;
        if (yawVelocity != 0.0) {
            float nextYaw = MathHelper.wrapDegrees(getYaw() + (float) yawVelocity);
            setYaw(nextYaw);
            setHeadYaw(nextYaw);
        }

        // 3. Query live McMax 2 wind & storm conditions
        WatershedMod.Forcing forcing = WatershedMod.weather.at(sw, getBlockX(), getBlockZ());
        dataTracker.set(WIND_X, (float) forcing.windX());
        dataTracker.set(WIND_Z, (float) forcing.windZ());
        double windMag = Math.hypot(forcing.windX(), forcing.windZ());
        double stormSev = Field.clamp((windMag - 12.0) / 34.0 + forcing.runoff() * 0.35 + (forcing.tropical() ? 0.35 : 0.0), 0.0, 1.0);

        SailingPhysics.Step step = SailingPhysics.evaluate(
            cls, effectiveSailArea, trim, anchored(), getYaw(),
            forcing.windX(), forcing.windZ(), now, stormSev
        );
        dataTracker.set(POS_ORD, step.pointOfSail().ordinal());

        // Smooth speed inertia (larger ships accelerate & glide smoothly)
        double targetSpeed = step.forwardSpeedBpt();
        // Gentle auxiliary oar propulsion when sails are furled and player taps W/S for docking
        if (!anchored() && trim < 0.05 && inputThrottle != 0) {
            targetSpeed = inputThrottle * 0.10;
        }
        double accel = 0.035 + 0.035 / cls.tier;
        currentSpeedBpt += (targetSpeed - currentSpeedBpt) * accel;
        if (anchored()) {
            currentSpeedBpt *= 0.65;
            if (Math.abs(currentSpeedBpt) < 0.004) currentSpeedBpt = 0.0;
        }

        // 4. Add Watershed river current drift when sailing on rivers
        double driftX = 0.0, driftZ = 0.0;
        int waterSurfaceY = RiverNetwork.SEA;
        boolean overWater = false;
        if (sw.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource land) {
            var g = land.ground(getBlockX(), getBlockZ());
            if (g.y() <= RiverNetwork.SEA) {
                overWater = true;
                waterSurfaceY = RiverNetwork.SEA;
            } else {
                var r = land.rivers().sample(getBlockX(), getBlockZ(), g.y());
                if (r.wet()) {
                    overWater = true;
                    waterSurfaceY = r.level();
                    if (!anchored()) {
                        driftX = r.dx() * r.current() * 0.25;
                        driftZ = r.dz() * r.current() * 0.25;
                    }
                }
            }
        }
        // Fallback live water check for custom ponds/canals or Field Atlas
        if (!overWater) {
            for (int dy = 1; dy >= -6; dy--) {
                BlockPos probe = BlockPos.ofFloored(getX(), getY() + dy, getZ());
                if (sw.getFluidState(probe).isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
                    overWater = true;
                    waterSurfaceY = probe.getY();
                    break;
                }
            }
        }

        double rad = Math.toRadians(getYaw());
        double vx = -Math.sin(rad) * currentSpeedBpt + driftX;
        double vz = Math.cos(rad) * currentSpeedBpt + driftZ;

        // 5. Shoal & coastline collision guard (keeps big hulls from driving inland onto dry land!)
        double nextX = getX() + vx;
        double nextZ = getZ() + vz;
        double probeAhead = Math.max(2.0, hullLength * 0.42);
        double bowProbeX = nextX - Math.sin(rad) * probeAhead;
        double bowProbeZ = nextZ + Math.cos(rad) * probeAhead;
        boolean bowClear = isNavigableWater(sw, bowProbeX, waterSurfaceY, bowProbeZ, cls);
        if (!bowClear && Math.hypot(vx, vz) > 0.01) {
            vx *= -0.10;
            vz *= -0.10;
            currentSpeedBpt *= 0.20;
            if (captain != null && now % 35 == 0) {
                captain.sendMessage(Text.literal("Shoal water ahead — steer clear, press [G] to dock, or [B] for a lifeboat!")
                    .formatted(Formatting.GOLD), true);
            }
        }

        // Preserve the player's built helm elevation above the water so tall decks NEVER dunk underwater.
        double targetY = waterSurfaceY + dataTracker.get(HELM_ABOVE_WATER);
        double vy = overWater ? Field.clamp((targetY - getY()) * 0.20, -0.18, 0.18) : 0.0;

        // Keep velocity zeroed on the entity so Minecraft never applies knockback/fling spikes to passengers!
        setVelocity(Vec3d.ZERO);
        this.velocityModified = false;
        setPosition(getX() + vx, getY() + vy, getZ() + vz);
        VesselCollision.carryDeckEntities(this, prevTickX, prevTickY, prevTickZ, prevTickYaw);

        // Smooth heel & wave pitch
        currentHeel += (step.targetHeelDeg() - currentHeel) * 0.10;
        currentPitch += (step.targetPitchDeg() - currentPitch) * 0.14;
        dataTracker.set(HEEL_DEG, (float) currentHeel);
        dataTracker.set(PITCH_DEG, (float) currentPitch);
        dataTracker.set(KNOTS, (float) (Math.hypot(vx, vz) * 20.0 * 1.94384));

        // 6. Storm wear on undersized vessels in extreme hurricanes (Galleons & Frigates shrug off most storms!)
        if (windMag > cls.stormRatingMs && overWater && now % 40 == 0) {
            float wear = (float) Math.min(3.5, (windMag - cls.stormRatingMs) * 0.15);
            float hp = Math.max(10f, hullHp() - wear);
            dataTracker.set(HULL_HP, hp);
            if (captain != null && now % 120 == 0) {
                captain.sendMessage(Text.literal(String.format(
                    "Heavy storm pounding the %s hull (%.0f/%.0f HP) — press [X] to furl sails or repair with planks!",
                    cls.displayName, hp, maxHullHp(cls)
                )).formatted(Formatting.RED), true);
            }
        }

        // 7. V-shaped Kelvin bow wake, stern foam trail & spatial timber creak / bow wave audio
        double speedMag = Math.hypot(vx, vz);
        if (overWater && speedMag > 0.06 && now % 2 == 0) {
            double fwdX = -Math.sin(rad), fwdZ = Math.cos(rad);
            double rightX = -fwdZ, rightZ = fwdX;
            double bowDist = hullLength * 0.48;
            double sternDist = hullLength * 0.48;
            double cheekSpread = Math.max(0.9, hullBeam * 0.38);

            // Bow cutwater spray + twin port & starboard Kelvin wake ribbons
            double bowX = getX() + fwdX * bowDist;
            double bowZ = getZ() + fwdZ * bowDist;
            double portX = getX() + fwdX * (bowDist * 0.55) - rightX * cheekSpread;
            double portZ = getZ() + fwdZ * (bowDist * 0.55) - rightZ * cheekSpread;
            double stbdX = getX() + fwdX * (bowDist * 0.55) + rightX * cheekSpread;
            double stbdZ = getZ() + fwdZ * (bowDist * 0.55) + rightZ * cheekSpread;
            double sternX = getX() - fwdX * sternDist;
            double sternZ = getZ() - fwdZ * sternDist;

            int sprays = Math.min(8, 2 + (int) (speedMag * 12.0));
            sw.spawnParticles(ParticleTypes.SPLASH, bowX, waterSurfaceY + 1.03, bowZ, sprays, 0.35, 0.12, 0.35, 0.08);
            sw.spawnParticles(ParticleTypes.SPLASH, portX, waterSurfaceY + 1.01, portZ, Math.max(1, sprays / 2), 0.25, 0.06, 0.25, 0.05);
            sw.spawnParticles(ParticleTypes.SPLASH, stbdX, waterSurfaceY + 1.01, stbdZ, Math.max(1, sprays / 2), 0.25, 0.06, 0.25, 0.05);
            sw.spawnParticles(ParticleTypes.BUBBLE_POP, sternX, waterSurfaceY + 0.99, sternZ, sprays, hullBeam * 0.28, 0.04, hullBeam * 0.28, 0.03);
            if (speedMag > 0.26) {
                sw.spawnParticles(ParticleTypes.CLOUD, portX, waterSurfaceY + 1.06, portZ, 1, 0.18, 0.03, 0.18, 0.015);
                sw.spawnParticles(ParticleTypes.CLOUD, stbdX, waterSurfaceY + 1.06, stbdZ, 1, 0.18, 0.03, 0.18, 0.015);
            }
        }
        if (overWater && now - lastSoundTick >= 68) {
            lastSoundTick = now;
            if (speedMag > 0.22) {
                sw.playSound(null, getBlockPos(), WildSounds.BOW_WAKE, SoundCategory.AMBIENT,
                    (float) Math.min(0.85, 0.28 + speedMag * 0.65), 0.92f + sw.random.nextFloat() * 0.16f);
            } else if (stormSev > 0.25 || Math.abs(currentHeel) > 4.0) {
                sw.playSound(null, getBlockPos(), WildSounds.HULL_CREAK, SoundCategory.AMBIENT,
                    0.48f, 0.88f + sw.random.nextFloat() * 0.2f);
            }
        }
    }

    private boolean isNavigableWater(ServerWorld sw, double wx, int surfaceY, double wz, VesselClass cls) {
        BlockPos pos = BlockPos.ofFloored(wx, surfaceY, wz);
        if (!sw.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return true;
        if (sw.getFluidState(pos).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return true;
        if (sw.getFluidState(pos.down()).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return true;
        if (sw.getFluidState(pos.up()).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return true;
        return false;
    }

    @Override public ActionResult interact(PlayerEntity player, Hand hand) {
        if (getWorld().isClient) return ActionResult.SUCCESS;
        ItemStack stack = player.getStackInHand(hand);
        // Right-click with planks repairs hull damage.
        if (stack.isIn(ItemTags.PLANKS) && hullHp() < maxHullHp(vesselClass())) {
            float healed = Math.min(maxHullHp(vesselClass()), hullHp() + 25f);
            dataTracker.set(HULL_HP, healed);
            if (!player.getAbilities().creativeMode) stack.decrement(1);
            getWorld().playSound(null, getBlockPos(), SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 0.8f, 1.1f);
            player.sendMessage(Text.literal(String.format("Hull repaired (%.0f/%.0f HP)", healed, maxHullHp(vesselClass())))
                .formatted(Formatting.GREEN), true);
            return ActionResult.SUCCESS;
        }
        // Sneak + Right-click when not riding docks the vessel cleanly back into solid blocks!
        if (player.isSneaking()) {
            tryDock(player);
            return ActionResult.SUCCESS;
        }
        if (canAddPassenger(player)) {
            player.startRiding(this);
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    @Override public boolean damage(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || getWorld().isClient) return false;
        if (source.getAttacker() instanceof PlayerEntity p && p.isSneaking()) {
            tryDock(p);
            return true;
        }
        float hp = Math.max(0f, hullHp() - amount);
        dataTracker.set(HULL_HP, hp);
        getWorld().playSound(null, getBlockPos(), WildSounds.HULL_CREAK, SoundCategory.PLAYERS, 0.8f, 0.75f);
        if (hp <= 0f) {
            tryDock(null);
            if (!isRemoved()) discard();
        }
        return true;
    }

    @Override public boolean isCollidable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canHit() { return !isRemoved(); }
    @Override public boolean shouldDismountUnderwater() { return false; }

    @Override protected boolean canAddPassenger(Entity passenger) {
        return getPassengerList().size() < vesselClass().maxPassengers;
    }

    /**
     * Intentionally returns null so Minecraft's ClientPlayerEntity does NOT take client-side
     * VehicleMoveC2SPacket authority and fight our server-side wind/sailing physics (which causes
     * rubberbanding and flinging!). Use {@link #getCaptain()} for helm authority instead.
     */
    @Override public LivingEntity getControllingPassenger() {
        return null;
    }

    public PlayerEntity getCaptain() {
        return getFirstPassenger() instanceof PlayerEntity p ? p : null;
    }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // Ship intentionally keeps its sail trim & heading when you step off the wheel onto the deck!
        // The man-overboard guard in tick() will gently halt it only if nobody remains aboard.
    }

    @Override public Vec3d updatePassengerForDismount(LivingEntity passenger) {
        passenger.setVelocity(Vec3d.ZERO);
        passenger.fallDistance = 0f;
        double wx = VesselCollision.localToWorldX(getX(), getYaw(), 0.0, -0.85);
        double wz = VesselCollision.localToWorldZ(getZ(), getYaw(), 0.0, -0.85);
        return new Vec3d(wx, getY() + 0.08, wz);
    }

    @Override protected void updatePassengerPosition(Entity passenger, PositionUpdater positionUpdater) {
        if (!hasPassenger(passenger)) return;
        int idx = getPassengerList().indexOf(passenger);
        double rad = Math.toRadians(getYaw());
        double localZ = idx == 0 ? -0.75 : -1.5 - (idx / 2) * 1.4;
        double localX = idx == 0 ? 0.0 : ((idx & 1) == 0 ? -1.1 : 1.1);
        double wx = getX() + localX * Math.cos(rad) - localZ * Math.sin(rad);
        double wz = getZ() + localX * Math.sin(rad) + localZ * Math.cos(rad);
        positionUpdater.accept(passenger, wx, getY() + 0.15, wz);
    }

    // ------------------------------------------------------------------
    // COMPACT PALETTE SERIALIZATION (Syncs full custom ship over DataTracker + Disk NBT)
    // ------------------------------------------------------------------
    private void syncStructureNbt() {
        NbtCompound root = new NbtCompound();
        Map<BlockState, Integer> paletteIndex = new LinkedHashMap<>();
        NbtList paletteList = new NbtList();
        int[] packed = new int[parts.size()];
        for (int i = 0; i < parts.size(); i++) {
            ShipBlueprint.Part p = parts.get(i);
            int idx = paletteIndex.computeIfAbsent(p.state(), s -> {
                int id = paletteList.size();
                paletteList.add(NbtHelper.fromBlockState(s));
                return id;
            });
            // Pack dx, dy, dz in [-64..63] (7 bits each) + 11-bit palette index (up to 2047 block states)
            int ux = (p.dx() + 64) & 0x7F;
            int uy = (p.dy() + 64) & 0x7F;
            int uz = (p.dz() + 64) & 0x7F;
            packed[i] = (ux << 25) | (uy << 18) | (uz << 11) | (idx & 0x7FF);
        }
        root.put("palette", paletteList);
        root.putIntArray("blocks", packed);
        dataTracker.set(STRUCTURE, root);
    }

    private List<RenderPart> decodeRenderParts(NbtCompound root) {
        if (root == null || !root.contains("palette") || !root.contains("blocks")) return List.of();
        NbtList palList = root.getList("palette", NbtElement.COMPOUND_TYPE);
        var lookup = getWorld().createCommandRegistryWrapper(RegistryKeys.BLOCK);
        BlockState[] palette = new BlockState[palList.size()];
        boolean[] isSail = new boolean[palList.size()];
        for (int i = 0; i < palList.size(); i++) {
            palette[i] = NbtHelper.toBlockState(lookup, palList.getCompound(i));
            isSail[i] = ShipBlueprint.sailWeight(palette[i]) > 0.0;
        }
        int[] packed = root.getIntArray("blocks");
        List<RenderPart> out = new ArrayList<>(packed.length);
        for (int code : packed) {
            int dx = ((code >>> 25) & 0x7F) - 64;
            int dy = ((code >>> 18) & 0x7F) - 64;
            int dz = ((code >>> 11) & 0x7F) - 64;
            int idx = code & 0x7FF;
            if (idx >= 0 && idx < palette.length) {
                out.add(new RenderPart(dx, dy, dz, palette[idx], isSail[idx]));
            }
        }
        return out;
    }

    private void decodeFullPartsFromTracker(ServerWorld sw) {
        List<RenderPart> decoded = decodeRenderParts(dataTracker.get(STRUCTURE));
        if (decoded.isEmpty()) return;
        List<ShipBlueprint.Part> rebuilt = new ArrayList<>(decoded.size());
        for (RenderPart rp : decoded) {
            rebuilt.add(new ShipBlueprint.Part(rp.dx, rp.dy, rp.dz, rp.state, null));
        }
        this.parts = rebuilt;
    }

    @Override protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.put("Structure", dataTracker.get(STRUCTURE));
        nbt.putFloat("SailTrim", sailTrim());
        nbt.putBoolean("Anchored", anchored());
        nbt.putInt("VesselClass", vesselClass().ordinal());
        nbt.putFloat("HullHp", hullHp());
        nbt.putDouble("EffectiveSail", effectiveSailArea);
        nbt.putBoolean("HasAnchor", hasAnchor);
        nbt.putInt("HullLength", hullLength);
        nbt.putInt("HullBeam", hullBeam);
        nbt.putInt("MinYOff", minYOffset());
        nbt.putFloat("HelmAboveWater", dataTracker.get(HELM_ABOVE_WATER));
        // Persist block entity data (chests, barrels, signs, etc.)
        NbtList beList = new NbtList();
        for (int i = 0; i < parts.size(); i++) {
            var p = parts.get(i);
            if (p.blockEntityNbt() != null) {
                NbtCompound entry = new NbtCompound();
                entry.putInt("idx", i);
                entry.put("data", p.blockEntityNbt());
                beList.add(entry);
            }
        }
        if (!beList.isEmpty()) nbt.put("BlockEntities", beList);
    }

    @Override protected void readCustomDataFromNbt(NbtCompound nbt) {
        if (nbt.contains("Structure", NbtElement.COMPOUND_TYPE)) {
            dataTracker.set(STRUCTURE, nbt.getCompound("Structure"));
        }
        dataTracker.set(SAIL_TRIM, nbt.getFloat("SailTrim"));
        dataTracker.set(ANCHORED, nbt.getBoolean("Anchored"));
        dataTracker.set(CLASS_ORD, Math.clamp(nbt.getInt("VesselClass"), 0, VesselClass.values().length - 1));
        dataTracker.set(HULL_HP, nbt.contains("HullHp") ? nbt.getFloat("HullHp") : maxHullHp(vesselClass()));
        this.effectiveSailArea = nbt.contains("EffectiveSail") ? nbt.getDouble("EffectiveSail") : 12.0;
        this.hasAnchor = nbt.getBoolean("HasAnchor");
        this.hullLength = Math.max(4, nbt.getInt("HullLength"));
        this.hullBeam = Math.max(3, nbt.getInt("HullBeam"));
        int savedMinY = nbt.contains("MinYOff") ? nbt.getInt("MinYOff") : -2;
        dataTracker.set(MIN_Y_OFF, savedMinY);
        // Always apply calibrated keel draft so existing saved ships also settle cleanly into the water!
        dataTracker.set(HELM_ABOVE_WATER, computeHelmAboveWater(savedMinY));

        List<RenderPart> decoded = decodeRenderParts(dataTracker.get(STRUCTURE));
        Map<Integer, NbtCompound> beMap = new HashMap<>();
        if (nbt.contains("BlockEntities", NbtElement.LIST_TYPE)) {
            NbtList beList = nbt.getList("BlockEntities", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < beList.size(); i++) {
                NbtCompound e = beList.getCompound(i);
                beMap.put(e.getInt("idx"), e.getCompound("data"));
            }
        }
        List<ShipBlueprint.Part> rebuilt = new ArrayList<>(decoded.size());
        boolean strippedTerrain = false;
        int cleanMinY = 0;
        for (int i = 0; i < decoded.size(); i++) {
            RenderPart rp = decoded.get(i);
            // Auto-heal older saved vessels that accidentally absorbed kelp/seagrass/wild flora before exclusion!
            if (ShipBlueprint.isTerrainExcluded(rp.state)) {
                strippedTerrain = true;
                continue;
            }
            if (rp.dy < cleanMinY) cleanMinY = rp.dy;
            rebuilt.add(new ShipBlueprint.Part(rp.dx, rp.dy, rp.dz, rp.state, beMap.get(i)));
        }
        this.parts = rebuilt;
        if (strippedTerrain && !rebuilt.isEmpty()) {
            dataTracker.set(MIN_Y_OFF, cleanMinY);
            dataTracker.set(HELM_ABOVE_WATER, computeHelmAboveWater(cleanMinY));
            syncStructureNbt();
            lastDecodedNbt = null;
        }
    }
}
