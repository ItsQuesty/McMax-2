package dev.mcmax.wilds.nautical;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Custom block-built ship blueprint, flood-fill shipwright assembler, 90-degree docking re-placer
 * (preserving chest/barrel/furnace block entity data), and 5 handcrafted starter vessel blueprints.
 */
public final class ShipBlueprint {
    public static final int MAX_SHIP_BLOCKS = 1400;
    public static final int MAX_EXTENT = 24;

    public record Part(int dx, int dy, int dz, BlockState state, NbtCompound blockEntityNbt) {
        public Part rotated(BlockRotation rotation) {
            int rx, rz;
            switch (rotation) {
                case CLOCKWISE_90 -> { rx = -dz; rz = dx; }
                case CLOCKWISE_180 -> { rx = -dx; rz = -dz; }
                case COUNTERCLOCKWISE_90 -> { rx = dz; rz = -dx; }
                default -> { rx = dx; rz = dz; }
            }
            return new Part(rx, dy, rz, state.rotate(rotation), blockEntityNbt);
        }
    }

    public record Survey(
        boolean valid,
        String reason,
        VesselClass vesselClass,
        List<Part> parts,
        int length,
        int beam,
        int height,
        int sailBlocks,
        double effectiveSailArea,
        boolean hasAnchor,
        int cargoContainers,
        int minYOffset,
        Direction bowFacing
    ) {
        public static Survey invalid(String reason) {
            return new Survey(false, reason, VesselClass.CUTTER, List.of(), 0, 0, 0, 0, 0, false, 0, 0, Direction.NORTH);
        }
    }

    /** True for natural ground/terrain/water/kelp/seagrass/flora blocks that must NEVER be absorbed into a ship. */
    public static boolean isTerrainExcluded(BlockState state) {
        if (state == null || state.isAir()) return true;
        Block b = state.getBlock();
        if (!state.getFluidState().isEmpty() && (b instanceof FluidBlock || b instanceof KelpBlock
            || b instanceof KelpPlantBlock || b instanceof SeagrassBlock || b instanceof TallSeagrassBlock
            || b instanceof SeaPickleBlock || b instanceof CoralParentBlock)) return true;
        if (b instanceof KelpBlock || b instanceof KelpPlantBlock || b instanceof SeagrassBlock
            || b instanceof TallSeagrassBlock || b instanceof SeaPickleBlock || b instanceof CoralParentBlock
            || b instanceof PlantBlock || b instanceof LilyPadBlock || b instanceof SnowBlock) return true;
        if (state.isOf(Blocks.BEDROCK) || state.isOf(Blocks.STONE) || state.isOf(Blocks.DEEPSLATE)
            || state.isOf(Blocks.GRANITE) || state.isOf(Blocks.DIORITE) || state.isOf(Blocks.ANDESITE)
            || state.isOf(Blocks.TUFF) || state.isOf(Blocks.CALCITE) || state.isOf(Blocks.BASALT)
            || state.isOf(Blocks.BLACKSTONE) || state.isOf(Blocks.OBSIDIAN)
            || state.isOf(Blocks.DIRT) || state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.COARSE_DIRT)
            || state.isOf(Blocks.ROOTED_DIRT) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MUD)
            || state.isOf(Blocks.CLAY) || state.isOf(Blocks.SAND) || state.isOf(Blocks.RED_SAND)
            || state.isOf(Blocks.SANDSTONE) || state.isOf(Blocks.RED_SANDSTONE) || state.isOf(Blocks.GRAVEL)
            || state.isOf(Blocks.SNOW) || state.isOf(Blocks.SNOW_BLOCK) || state.isOf(Blocks.ICE)
            || state.isOf(Blocks.PACKED_ICE) || state.isOf(Blocks.BLUE_ICE) || state.isOf(Blocks.MOSS_BLOCK)
            || state.isOf(Blocks.TERRACOTTA) || state.isOf(Blocks.MAGMA_BLOCK)
            || state.isOf(Blocks.DRIPSTONE_BLOCK) || state.isOf(Blocks.POINTED_DRIPSTONE)
            || state.isOf(Blocks.MANGROVE_ROOTS) || state.isOf(Blocks.MUDDY_MANGROVE_ROOTS)
            || state.isOf(Blocks.MYCELIUM) || state.isOf(Blocks.FARMLAND) || state.isOf(Blocks.DIRT_PATH)) return true;
        if (state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.SAND) || state.isIn(BlockTags.BASE_STONE_OVERWORLD)
            || state.isIn(BlockTags.LEAVES) || state.isIn(BlockTags.FLOWERS) || state.isIn(BlockTags.SMALL_FLOWERS)
            || state.isIn(BlockTags.CORALS) || state.isIn(BlockTags.CORAL_BLOCKS) || state.isIn(BlockTags.CORAL_PLANTS)
            || state.isIn(BlockTags.WALL_CORALS) || state.isIn(BlockTags.REPLACEABLE) || state.isIn(BlockTags.SAPLINGS)
            || state.isIn(BlockTags.CROPS) || state.isIn(BlockTags.SNOW) || state.isIn(BlockTags.ICE)) return true;
        // Exclude McMax natural geology & wild marine/land flora blocks (never exclude nautical/player blocks!)
        var id = net.minecraft.registry.Registries.BLOCK.getId(b);
        if ("mcmax2".equals(id.getNamespace())) {
            String path = id.getPath();
            if (!path.equals("ship_helm") && !path.equals("canvas_sail") && !path.equals("ship_anchor")
                && !path.equals("sluice_gate")) {
                return true;
            }
        }
        return false;
    }

    /** Wind-capture sail weight of a block (Canvas Sail = 1.6, Wool = 1.0, Banner/Carpet = 0.5). */
    public static double sailWeight(BlockState state) {
        if (NauticalBlocks.CANVAS_SAIL != null && state.isOf(NauticalBlocks.CANVAS_SAIL)) return 1.6;
        if (state.isIn(BlockTags.WOOL)) return 1.0;
        if (state.isIn(BlockTags.BANNERS) || state.isIn(BlockTags.WOOL_CARPETS)) return 0.5;
        return 0.0;
    }

    public static boolean isCargoBlock(BlockState state) {
        return state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST)
            || state.isOf(Blocks.BARREL) || state.isOf(Blocks.ENDER_CHEST)
            || state.getBlock() instanceof ShulkerBoxBlock;
    }

    /**
     * Scans a player-built ship connected to the Ship's Helm at `helmPos` via 6-neighbor flood-fill.
     * Coordinates in the returned `Survey.parts()` are canonicalized so that the bow faces SOUTH (+Z, yaw=0)
     * in ship-local space and the helm sits at (0, 0, 0).
     */
    public static Survey assembleFromWorld(World world, BlockPos helmPos, Direction bowFacing) {
        BlockState helmState = world.getBlockState(helmPos);
        if (isTerrainExcluded(helmState)) return Survey.invalid("No Ship's Helm found.");

        Set<BlockPos> visited = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(helmPos);
        queue.add(helmPos);

        while (!queue.isEmpty()) {
            BlockPos cur = queue.removeFirst();
            for (Direction d : Direction.values()) {
                BlockPos next = cur.offset(d);
                if (visited.contains(next)) continue;
                if (Math.abs(next.getX() - helmPos.getX()) > MAX_EXTENT
                    || Math.abs(next.getY() - helmPos.getY()) > MAX_EXTENT
                    || Math.abs(next.getZ() - helmPos.getZ()) > MAX_EXTENT) continue;
                BlockState bs = world.getBlockState(next);
                if (isTerrainExcluded(bs)) continue;
                visited.add(next);
                if (visited.size() > MAX_SHIP_BLOCKS) {
                    return Survey.invalid("Vessel exceeds " + MAX_SHIP_BLOCKS + " blocks (check that hull isn't touching a wooden dock!)");
                }
                queue.add(next);
            }
        }

        if (visited.size() < VesselClass.CUTTER.minBlocks) {
            return Survey.invalid("Hull too small (" + visited.size() + " blocks). Build at least "
                + VesselClass.CUTTER.minBlocks + " connected blocks around the Ship's Helm.");
        }

        // Rotate world offsets into canonical ship-local frame where bow faces SOUTH (+Z, yaw 0).
        BlockRotation toCanonical = rotationToSouth(bowFacing);
        RegistryWrapper.WrapperLookup registries = world.getRegistryManager();
        List<Part> parts = new ArrayList<>(visited.size());
        for (BlockPos pos : visited) {
            BlockState bs = world.getBlockState(pos);
            NbtCompound beNbt = null;
            BlockEntity be = world.getBlockEntity(pos);
            if (be != null) {
                beNbt = be.createNbtWithIdentifyingData(registries);
                beNbt.remove("x");
                beNbt.remove("y");
                beNbt.remove("z");
            }
            Part raw = new Part(pos.getX() - helmPos.getX(), pos.getY() - helmPos.getY(), pos.getZ() - helmPos.getZ(), bs, beNbt);
            parts.add(raw.rotated(toCanonical));
        }

        return analyzeParts(parts, bowFacing);
    }

    /** Pure analysis of a canonical ship-local block list (bow faces +Z). Directly unit-testable! */
    public static Survey analyzeParts(List<Part> canonicalParts, Direction bowFacing) {
        if (canonicalParts.size() < VesselClass.CUTTER.minBlocks) {
            return Survey.invalid("Hull too small (" + canonicalParts.size() + " blocks).");
        }
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        int sailBlocks = 0, cargo = 0;
        double effectiveSail = 0.0;
        boolean hasAnchor = false;
        for (Part part : canonicalParts) {
            minX = Math.min(minX, part.dx);
            maxX = Math.max(maxX, part.dx);
            minY = Math.min(minY, part.dy);
            maxY = Math.max(maxY, part.dy);
            minZ = Math.min(minZ, part.dz);
            maxZ = Math.max(maxZ, part.dz);
            double sw = sailWeight(part.state);
            if (sw > 0.0) {
                sailBlocks++;
                effectiveSail += sw;
            }
            if (NauticalBlocks.SHIP_ANCHOR != null && part.state.isOf(NauticalBlocks.SHIP_ANCHOR)) hasAnchor = true;
            if (isCargoBlock(part.state)) cargo++;
        }
        int beam = maxX - minX + 1;
        int height = maxY - minY + 1;
        int length = maxZ - minZ + 1;
        VesselClass cls = VesselClass.classify(canonicalParts.size(), Math.max(length, beam), effectiveSail);
        return new Survey(true, "Seaworthy " + cls.displayName, cls, List.copyOf(canonicalParts),
            length, beam, height, sailBlocks, effectiveSail, hasAnchor, cargo, minY, bowFacing);
    }

    /**
     * Removes all assembled ship blocks from the world cleanly with zero item dupes:
     * 1. Clears all block entities first (so chests/barrels never spill).
     * 2. Clears non-full-cube & double blocks (doors, beds, ladders, torches, banners) top-down with FORCE_STATE | SKIP_DROPS
     *    so removing a door/bed half NEVER triggers neighbor breaks or spawns duplicate door/bed items!
     * 3. Clears solid hull/deck blocks with FORCE_STATE | SKIP_DROPS.
     */
    public static void clearFromWorld(World world, BlockPos helmPos, Direction bowFacing, List<Part> canonicalParts) {
        BlockRotation toWorld = rotationFromSouth(bowFacing);
        int clearFlags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;

        List<Part> rotated = new ArrayList<>(canonicalParts.size());
        for (Part p : canonicalParts) {
            Part wp = p.rotated(toWorld);
            rotated.add(wp);
            world.removeBlockEntity(helmPos.add(wp.dx, wp.dy, wp.dz));
        }
        // Sort top-down so upper halves of doors, lanterns, torches, ladders, and beds are cleared before supports.
        rotated.sort((a, b) -> Integer.compare(b.dy, a.dy));

        // Pass 1: non-full-cube blocks (doors, beds, ladders, banners, torches, chests, trapdoors)
        for (Part wp : rotated) {
            BlockPos target = helmPos.add(wp.dx, wp.dy, wp.dz);
            if (wp.state.isOpaqueFullCube(world, target)) continue;
            BlockState replacement = target.getY() <= dev.mcmax.water.RiverNetwork.SEA
                ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
            world.setBlockState(target, replacement, clearFlags);
        }
        // Pass 2: solid hull/deck/mast cubes
        for (Part wp : rotated) {
            BlockPos target = helmPos.add(wp.dx, wp.dy, wp.dz);
            if (!wp.state.isOpaqueFullCube(world, target)) continue;
            BlockState replacement = target.getY() <= dev.mcmax.water.RiverNetwork.SEA
                ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
            world.setBlockState(target, replacement, clearFlags);
        }
    }

    /**
     * Finds the first solid obstacle block preventing docking at `origin`, or null if the space is clear.
     * Ignores water, air, kelp, seagrass, snow layers, and other non-solid/replaceable flora.
     */
    public static BlockState findDockObstacle(World world, BlockPos origin, Direction targetFacing, List<Part> canonicalParts) {
        BlockRotation toWorld = rotationFromSouth(targetFacing);
        for (Part p : canonicalParts) {
            Part wp = p.rotated(toWorld);
            BlockPos target = origin.add(wp.dx, wp.dy, wp.dz);
            if (world.isOutOfHeightLimit(target)) return Blocks.BEDROCK.getDefaultState();
            BlockState existing = world.getBlockState(target);
            if (!existing.isAir() && !existing.isOf(Blocks.WATER) && !existing.isReplaceable()
                && existing.blocksMovement() && !existing.getCollisionShape(world, target).isEmpty()) {
                return existing;
            }
        }
        return null;
    }

    /**
     * Re-places an assembled vessel back into the world as solid editable blocks snapped to the
     * nearest cardinal heading (`targetFacing`), using a 2-pass placement so ladders, doors, beds,
     * and lanterns never pop off, and restoring all chest/barrel inventories!
     */
    public static boolean dockIntoWorld(World world, BlockPos origin, Direction targetFacing, List<Part> canonicalParts) {
        if (findDockObstacle(world, origin, targetFacing, canonicalParts) != null) return false;
        BlockRotation toWorld = rotationFromSouth(targetFacing);
        RegistryWrapper.WrapperLookup registries = world.getRegistryManager();
        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;

        List<Part> rotated = new ArrayList<>(canonicalParts.size());
        for (Part p : canonicalParts) rotated.add(p.rotated(toWorld));
        // Bottom-up order ensures lower door/bed halves & floors are placed before upper halves and attachments.
        rotated.sort(Comparator.comparingInt(Part::dy));

        // Pass 1: place solid structural hull/deck/mast blocks first
        for (Part wp : rotated) {
            BlockPos target = origin.add(wp.dx, wp.dy, wp.dz);
            if (!wp.state.isOpaqueFullCube(world, target)) continue;
            world.setBlockState(target, wp.state, flags);
            restoreBlockEntity(world, target, wp.blockEntityNbt, registries);
        }
        // Pass 2: place attachments, stairs, fences, doors, ladders, beds, lanterns & chests cleanly
        for (Part wp : rotated) {
            BlockPos target = origin.add(wp.dx, wp.dy, wp.dz);
            if (wp.state.isOpaqueFullCube(world, target)) continue;
            world.setBlockState(target, wp.state, flags);
            restoreBlockEntity(world, target, wp.blockEntityNbt, registries);
        }
        clearEnclosedInteriorWater(world, origin, targetFacing, canonicalParts);
        return true;
    }

    private static void restoreBlockEntity(World world, BlockPos target, NbtCompound beNbt, RegistryWrapper.WrapperLookup registries) {
        if (beNbt == null) return;
        BlockEntity be = world.getBlockEntity(target);
        if (be != null) {
            NbtCompound copy = beNbt.copy();
            copy.putInt("x", target.getX());
            copy.putInt("y", target.getY());
            copy.putInt("z", target.getZ());
            be.read(copy, registries);
            be.markDirty();
        }
    }

    /**
     * Automatically pumps out any ocean/river water trapped strictly inside a docked or spawned
     * ship hull (below deck/gunwale, sealed from the outside ocean by hull blocks).
     */
    public static int clearEnclosedInteriorWater(World world, BlockPos origin, Direction targetFacing, List<Part> canonicalParts) {
        if (canonicalParts.isEmpty()) return 0;
        BlockRotation toWorld = rotationFromSouth(targetFacing);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        Set<BlockPos> hullBlocks = new HashSet<>(canonicalParts.size() * 2);
        for (Part p : canonicalParts) {
            Part wp = p.rotated(toWorld);
            int wx = origin.getX() + wp.dx;
            int wy = origin.getY() + wp.dy;
            int wz = origin.getZ() + wp.dz;
            hullBlocks.add(new BlockPos(wx, wy, wz));
            minX = Math.min(minX, wx); maxX = Math.max(maxX, wx);
            minY = Math.min(minY, wy); maxY = Math.max(maxY, wy);
            minZ = Math.min(minZ, wz); maxZ = Math.max(maxZ, wz);
        }
        int padMinX = minX - 1, padMaxX = maxX + 1;
        int padMinZ = minZ - 1, padMaxZ = maxZ + 1;
        int topWaterY = Math.min(maxY, dev.mcmax.water.RiverNetwork.SEA);
        int cleared = 0;

        // Layer-by-layer outside-in 2D flood fill: any water cell at y <= SEA inside the hull
        // that cannot reach the outside ocean horizontally without crossing hull walls is bilge water!
        for (int y = minY + 1; y <= topWaterY; y++) {
            int sx = padMaxX - padMinX + 1;
            int sz = padMaxZ - padMinZ + 1;
            boolean[] outside = new boolean[sx * sz];
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int x = 0; x < sx; x++) {
                for (int z = 0; z < sz; z++) {
                    if (x != 0 && x != sx - 1 && z != 0 && z != sz - 1) continue;
                    int idx = x * sz + z;
                    outside[idx] = true;
                    q.add(idx);
                }
            }
            while (!q.isEmpty()) {
                int idx = q.removeFirst();
                int cx = idx / sz, cz = idx % sz;
                for (int d = 0; d < 4; d++) {
                    int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0);
                    int nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0);
                    if (nx < 0 || nx >= sx || nz < 0 || nz >= sz) continue;
                    int nIdx = nx * sz + nz;
                    if (outside[nIdx]) continue;
                    BlockPos pos = new BlockPos(padMinX + nx, y, padMinZ + nz);
                    if (hullBlocks.contains(pos)) continue;
                    outside[nIdx] = true;
                    q.add(nIdx);
                }
            }
            for (int x = 1; x < sx - 1; x++) {
                for (int z = 1; z < sz - 1; z++) {
                    if (outside[x * sz + z]) continue;
                    BlockPos pos = new BlockPos(padMinX + x, y, padMinZ + z);
                    if (hullBlocks.contains(pos)) continue;
                    if (world.getBlockState(pos).isOf(Blocks.WATER)) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                        cleared++;
                    }
                }
            }
        }
        return cleared;
    }

    public static BlockRotation rotationToSouth(Direction facing) {
        return switch (facing) {
            case SOUTH -> BlockRotation.NONE;
            case WEST -> BlockRotation.COUNTERCLOCKWISE_90;
            case NORTH -> BlockRotation.CLOCKWISE_180;
            case EAST -> BlockRotation.CLOCKWISE_90;
            default -> BlockRotation.NONE;
        };
    }

    public static BlockRotation rotationFromSouth(Direction facing) {
        return switch (facing) {
            case SOUTH -> BlockRotation.NONE;
            case WEST -> BlockRotation.CLOCKWISE_90;
            case NORTH -> BlockRotation.CLOCKWISE_180;
            case EAST -> BlockRotation.COUNTERCLOCKWISE_90;
            default -> BlockRotation.NONE;
        };
    }

    public static float directionToYaw(Direction facing) {
        return switch (facing) {
            case SOUTH -> 0f;
            case WEST -> 90f;
            case NORTH -> 180f;
            case EAST -> 270f;
            default -> 0f;
        };
    }

    public static Direction yawToCardinal(float yaw) {
        float norm = ((yaw % 360f) + 360f) % 360f;
        if (norm >= 315f || norm < 45f) return Direction.SOUTH;
        if (norm < 135f) return Direction.WEST;
        if (norm < 225f) return Direction.NORTH;
        return Direction.EAST;
    }

    // ------------------------------------------------------------------
    // HANDCRAFTED STARTER VESSEL BLUEPRINTS (ALL 5 CLASSES)
    // Built in canonical space (bow = +Z, helm = 0,0,0) so players can
    // inspect, customize, or launch them right on the water!
    // ------------------------------------------------------------------
    public static List<Part> starterBlueprint(VesselClass cls) {
        Map<BlockPos, BlockState> map = new LinkedHashMap<>();
        BlockState hull = switch (cls) {
            case CUTTER -> Blocks.SPRUCE_PLANKS.getDefaultState();
            case SLOOP -> Blocks.OAK_PLANKS.getDefaultState();
            case BRIGANTINE -> Blocks.DARK_OAK_PLANKS.getDefaultState();
            case FRIGATE -> Blocks.DARK_OAK_PLANKS.getDefaultState();
            case GALLEON -> Blocks.SPRUCE_PLANKS.getDefaultState();
        };
        BlockState trim = switch (cls) {
            case CUTTER, SLOOP -> Blocks.SPRUCE_LOG.getDefaultState();
            case BRIGANTINE, FRIGATE, GALLEON -> Blocks.DARK_OAK_LOG.getDefaultState();
        };
        BlockState deck = Blocks.OAK_PLANKS.getDefaultState();
        BlockState rail = Blocks.SPRUCE_FENCE.getDefaultState();
        BlockState mast = Blocks.SPRUCE_LOG.getDefaultState();
        BlockState sail = (NauticalBlocks.CANVAS_SAIL != null ? NauticalBlocks.CANVAS_SAIL : Blocks.WHITE_WOOL).getDefaultState();
        BlockState accentSail = switch (cls) {
            case CUTTER -> Blocks.LIGHT_BLUE_WOOL.getDefaultState();
            case SLOOP -> Blocks.CYAN_WOOL.getDefaultState();
            case BRIGANTINE -> Blocks.RED_WOOL.getDefaultState();
            case FRIGATE -> Blocks.BLUE_WOOL.getDefaultState();
            case GALLEON -> Blocks.GOLD_BLOCK.getDefaultState();
        };
        BlockState helm = (NauticalBlocks.SHIP_HELM != null
            ? NauticalBlocks.SHIP_HELM.getDefaultState().with(ShipHelmBlock.FACING, Direction.SOUTH)
            : Blocks.LECTERN.getDefaultState());
        BlockState anchor = (NauticalBlocks.SHIP_ANCHOR != null ? NauticalBlocks.SHIP_ANCHOR : Blocks.IRON_BLOCK).getDefaultState();

        int halfLen = switch (cls) {
            case CUTTER -> 4;
            case SLOOP -> 6;
            case BRIGANTINE -> 9;
            case FRIGATE -> 12;
            case GALLEON -> 15;
        };
        int halfBeam = switch (cls) {
            case CUTTER -> 1;
            case SLOOP -> 2;
            case BRIGANTINE -> 3;
            case FRIGATE -> 4;
            case GALLEON -> 5;
        };
        int hullDepth = switch (cls) {
            case CUTTER -> 1;
            case SLOOP -> 2;
            case BRIGANTINE -> 2;
            case FRIGATE -> 3;
            case GALLEON -> 4;
        };

        // 1. Sculpt tapered hydrodynamic hull & flat deck (deck sits at y = -1, helm at y = 0).
        for (int z = -halfLen; z <= halfLen + 2; z++) {
            double normZ = (double) z / halfLen;
            // Taper gracefully toward the bow (+Z) and slightly at the stern (-Z).
            double taper = z > 0
                ? Math.max(0.0, 1.0 - Math.pow(normZ / 1.25, 1.8))
                : Math.max(0.45, 1.0 - Math.pow(-normZ, 2.4) * 0.45);
            int wAtZ = (int) Math.round(halfBeam * taper);
            for (int y = -hullDepth; y <= -1; y++) {
                double depthTaper = y == -hullDepth ? 0.60 : 1.0;
                int w = Math.max(0, (int) Math.round(wAtZ * depthTaper));
                for (int x = -w; x <= w; x++) {
                    boolean shell = (y == -hullDepth) || (Math.abs(x) == w) || (z == -halfLen) || (z >= halfLen);
                    if (y == -1) {
                        map.put(new BlockPos(x, y, z), Math.abs(x) == w ? trim : deck);
                    } else if (shell) {
                        map.put(new BlockPos(x, y, z), hull);
                    }
                }
            }
            // Gunwale railings on y = 0
            if (wAtZ >= 1 && z < halfLen) {
                map.put(new BlockPos(-wAtZ, 0, z), z == -halfLen ? trim : rail);
                map.put(new BlockPos(wAtZ, 0, z), z == -halfLen ? trim : rail);
            }
        }
        // Stern transom & bowsprit spar
        for (int x = -Math.max(1, halfBeam - 1); x <= Math.max(1, halfBeam - 1); x++) {
            map.put(new BlockPos(x, 0, -halfLen), trim);
        }
        int spritLen = cls.tier + 1;
        BlockState horizMast = mast.contains(net.minecraft.state.property.Properties.AXIS)
            ? mast.with(net.minecraft.state.property.Properties.AXIS, Direction.Axis.Z) : mast;
        for (int s = 0; s <= spritLen; s++) {
            int sy = s / 2;
            int sz = halfLen + 1 + s;
            map.put(new BlockPos(0, sy, sz), horizMast);
            if (s > 0 && (s / 2) > ((s - 1) / 2)) {
                // Continuous timber step-join so the bowsprit never floats disconnected in mid-air
                map.put(new BlockPos(0, sy - 1, sz), Blocks.SPRUCE_STAIRS.getDefaultState()
                    .with(net.minecraft.block.StairsBlock.FACING, Direction.NORTH)
                    .with(net.minecraft.block.StairsBlock.HALF, net.minecraft.block.enums.BlockHalf.TOP));
            }
        }
        // Raised quarterdeck / stern cabin on Brigantine, Frigate & Galleon
        if (cls.tier >= 3) {
            int qStart = -halfLen, qEnd = -halfLen / 2;
            int qW = Math.max(2, halfBeam - 1);
            for (int z = qStart; z <= qEnd; z++) {
                for (int x = -qW; x <= qW; x++) {
                    if (Math.abs(x) == qW || z == qStart) map.put(new BlockPos(x, 1, z), hull);
                    map.put(new BlockPos(x, 2, z), deck);
                    if (Math.abs(x) == qW || z == qStart) map.put(new BlockPos(x, 3, z), rail);
                }
            }
            map.put(new BlockPos(-qW + 1, 3, qStart), Blocks.LANTERN.getDefaultState());
            map.put(new BlockPos(qW - 1, 3, qStart), Blocks.LANTERN.getDefaultState());
        }

        // 2. Masts, cross-yards & billowing sails
        int[] mastZs = switch (cls) {
            case CUTTER -> new int[]{1};
            case SLOOP -> new int[]{1};
            case BRIGANTINE -> new int[]{-1, 4};
            case FRIGATE -> new int[]{-4, 2, 7};
            case GALLEON -> new int[]{-6, 1, 8};
        };
        int mastH = 5 + cls.tier * 2;
        int yardHalf = Math.min(halfBeam + 1, 2 + cls.tier);
        for (int mIdx = 0; mIdx < mastZs.length; mIdx++) {
            int mz = mastZs[mIdx];
            int mh = mIdx == 1 || mastZs.length == 1 ? mastH : mastH - 2;
            for (int y = 0; y <= mh; y++) map.put(new BlockPos(0, y, mz), mast);
            int sailBot = 3;
            int sailTop = mh - 1;
            for (int y = sailBot; y <= sailTop; y++) {
                boolean stripe = (y == (sailBot + sailTop) / 2);
                int ySpan = (y == sailBot || y == sailTop) ? Math.max(1, yardHalf - 1) : yardHalf;
                for (int x = -ySpan; x <= ySpan; x++) {
                    int curveZ = (Math.abs(x) < ySpan && y > sailBot && y < sailTop) ? 1 : 0;
                    map.put(new BlockPos(x, y, mz + curveZ), (stripe && cls != VesselClass.GALLEON) ? accentSail : sail);
                }
            }
            // Crow's nest + climbable mast ladder on mainmast for Sloop+
            if (cls.tier >= 2 && (mIdx == 1 || mastZs.length == 1)) {
                for (int y = 0; y <= mh - 2; y++) {
                    map.put(new BlockPos(0, y, mz - 1), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.NORTH));
                }
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    if (x == 0 && z == -1) continue; // ladder entry hatch into crow's nest
                    map.put(new BlockPos(x, mh - 1, mz + z), rail);
                }
            }
        }

        // 3. Ship's Helm at (0, 0, 0), Iron Anchor at bow, cargo barrels & lanterns
        int helmY = cls.tier >= 3 ? 0 : 0;
        map.put(new BlockPos(0, helmY, 0), helm);
        map.put(new BlockPos(Math.min(1, halfBeam), 0, Math.max(1, halfLen - 1)), anchor);
        if (halfBeam >= 2) {
            map.put(new BlockPos(-1, 0, -1), Blocks.BARREL.getDefaultState());
            map.put(new BlockPos(1, 0, -1), Blocks.CHEST.getDefaultState());
        }
        map.put(new BlockPos(0, 1, -halfLen), Blocks.LANTERN.getDefaultState());

        List<Part> parts = new ArrayList<>(map.size());
        for (var e : map.entrySet()) {
            parts.add(new Part(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ(), e.getValue(), null));
        }
        return parts;
    }

    private ShipBlueprint() {}
}
