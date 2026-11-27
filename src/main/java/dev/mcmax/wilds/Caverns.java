package dev.mcmax.wilds;

import dev.mcmax.water.Field;
import net.minecraft.block.*;
import net.minecraft.block.enums.Thickness;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.Chunk;

/**
 * Multi-level 3D geological cave system with strict surface protection:
 * <ul>
 *   <li>Two interwoven 3D dual-ridge tunnel networks (upper exploration tubes &amp; deep deepslate arteries)</li>
 *   <li>Naturally spaced, domain-warped cavern chambers across four underground habitats
 *       (Fern Grottoes, Calcite &amp; Dripstone Galleries, Basalt Organ Halls, Glacier Blueways)</li>
 *   <li>Rare, compact, sloped hillside cave mouths tucked into steep dry slopes (zero giant vertical surface holes)</li>
 *   <li>Strict rock overburden protection beneath plains, oceans, rivers, lakes, and volcanoes</li>
 * </ul>
 */
public final class Caverns {
    public enum Habitat {
        CALCITE("calcite_galleries"),
        FERN("fern_grottoes"),
        BASALT("basalt_organ_halls"),
        ICE("glacier_blueways");

        public final String id;
        Habitat(String id) { this.id = id; }
    }

    public record Section(
        int floor,
        int roof,
        Habitat habitat,
        double chamber,
        double texture,
        int liquidLevel,
        int bridge,
        int courtDepth,
        boolean rimstone
    ) {}

    /** Descriptor of a rare, compact hillside cave mouth descending smoothly into the upper tunnel stratum. */
    public record Entrance(
        int anchorX,
        int anchorZ,
        int mouthY,
        double dirX,
        double dirZ,
        double phase,
        double radius
    ) {}

    private static final int CHAMBER_CELL = 288;
    private static final int ENTRANCE_CELL = 512;
    private static final int ENTRANCE_MAX_LEN = 66;
    private static final int MIN_OVERBURDEN_DRY = 12;
    private static final int MIN_OVERBURDEN_ICE = 6;

    // -------------------------------------------------------------------------
    // Fast zero-allocation 3D smooth value noise in [-1, 1]
    // -------------------------------------------------------------------------
    static double unit3(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x9e3779b97f4a7c15L) ^ (y * 0xc2b2ae3d27d4eb4fL) ^ (z * 0x165667b19e3779f9L);
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
    }

    static double noise3(long seed, double x, double y, double z, double scaleXZ, double scaleY) {
        double ux = x / scaleXZ, uy = y / scaleY, uz = z / scaleXZ;
        int ix = (int) Math.floor(ux), iy = (int) Math.floor(uy), iz = (int) Math.floor(uz);
        double fx = Field.smooth(ux - ix), fy = Field.smooth(uy - iy), fz = Field.smooth(uz - iz);

        double c000 = unit3(seed, ix, iy, iz);
        double c100 = unit3(seed, ix + 1, iy, iz);
        double c010 = unit3(seed, ix, iy + 1, iz);
        double c110 = unit3(seed, ix + 1, iy + 1, iz);
        double c001 = unit3(seed, ix, iy, iz + 1);
        double c101 = unit3(seed, ix + 1, iy, iz + 1);
        double c011 = unit3(seed, ix, iy + 1, iz + 1);
        double c111 = unit3(seed, ix + 1, iy + 1, iz + 1);

        double x00 = Field.lerp(c000, c100, fx);
        double x10 = Field.lerp(c010, c110, fx);
        double x01 = Field.lerp(c001, c101, fx);
        double x11 = Field.lerp(c011, c111, fx);

        double y0 = Field.lerp(x00, x10, fy);
        double y1 = Field.lerp(x01, x11, fy);
        return Field.lerp(y0, y1, fz) * 2.0 - 1.0;
    }

    /**
     * Vertical column-cached 3D smooth value noise evaluator: precomputes horizontal (ix, iz, fx, fz) ONCE
     * per (x, z) column and only recomputes the 4 corner hashes when `iy` crosses a `scaleY` boundary,
     * producing bit-for-bit equivalent noise ~10x faster inside `carveColumn`.
     */
    private static final class ColumnNoise3 {
        private long seed;
        private int ix, iz;
        private double fx, fz, invScaleY;
        private int cachedIy = Integer.MIN_VALUE;
        private double z0Low, z1Low, z0High, z1High;

        void reset(long seed, double x, double z, double scaleXZ, double scaleY) {
            this.seed = seed;
            double ux = x / scaleXZ, uz = z / scaleXZ;
            this.ix = (int) Math.floor(ux);
            this.iz = (int) Math.floor(uz);
            this.fx = Field.smooth(ux - ix);
            this.fz = Field.smooth(uz - iz);
            this.invScaleY = 1.0 / scaleY;
            this.cachedIy = Integer.MIN_VALUE;
        }

        double sample(double y) {
            double uy = y * invScaleY;
            int iy = (int) Math.floor(uy);
            if (iy != cachedIy) {
                cachedIy = iy;
                z0Low = Field.lerp(unit3(seed, ix, iy, iz), unit3(seed, ix + 1, iy, iz), fx);
                z1Low = Field.lerp(unit3(seed, ix, iy, iz + 1), unit3(seed, ix + 1, iy, iz + 1), fx);
                z0High = Field.lerp(unit3(seed, ix, iy + 1, iz), unit3(seed, ix + 1, iy + 1, iz), fx);
                z1High = Field.lerp(unit3(seed, ix, iy + 1, iz + 1), unit3(seed, ix + 1, iy + 1, iz + 1), fx);
            }
            double fy = Field.smooth(uy - iy);
            double y0 = Field.lerp(z0Low, z0High, fy);
            double y1 = Field.lerp(z1Low, z1High, fy);
            return Field.lerp(y0, y1, fz) * 2.0 - 1.0;
        }
    }

    private static final ThreadLocal<ColumnNoise3[]> COLUMN_NOISE_POOL = ThreadLocal.withInitial(() -> new ColumnNoise3[]{
        new ColumnNoise3(), new ColumnNoise3(), new ColumnNoise3(), new ColumnNoise3()
    });

    // -------------------------------------------------------------------------
    // Major underground geological cavern chambers (strictly below rockCeiling)
    // -------------------------------------------------------------------------
    public static Section sample(long seed, int x, int z, int terrain) {
        int safeCeiling = terrain - MIN_OVERBURDEN_DRY;
        if (safeCeiling < -38) return null;

        // Smooth domain warp breaks any regularity while keeping chunk boundaries seamless.
        double wx = x + 36.0 * (Field.noise(seed + 4013, x, z, 130) - 0.5)
                      + 10.0 * (Field.noise(seed + 4014, x, z, 41) - 0.5);
        double wz = z + 36.0 * (Field.noise(seed + 4015, x, z, 138) - 0.5)
                      + 10.0 * (Field.noise(seed + 4016, x, z, 43) - 0.5);

        int cx = Math.floorDiv((int) Math.floor(wx), CHAMBER_CELL);
        int cz = Math.floorDiv((int) Math.floor(wz), CHAMBER_CELL);

        // Only ~52% of macro-cells contain a grand chamber so finding one feels special.
        if (Field.unit(seed + 4201, cx, cz) > 0.52) return null;

        double centerX = (cx + 0.5) * CHAMBER_CELL + (Field.unit(seed + 4211, cx, cz) - 0.5) * 96.0;
        double centerZ = (cz + 0.5) * CHAMBER_CELL + (Field.unit(seed + 4217, cx, cz) - 0.5) * 96.0;

        double dx = wx - centerX;
        double dz = wz - centerZ;

        // Rotate each chamber organically so ellipses never align with cardinal axes.
        double angle = Field.unit(seed + 4229, cx, cz) * Math.PI;
        double ca = Math.cos(angle), sa = Math.sin(angle);
        double localX = dx * ca + dz * sa;
        double localZ = -dx * sa + dz * ca;

        double geology = Field.unit(seed + 4041, cx, cz);
        Habitat habitat = geology < 0.34 ? Habitat.FERN : geology > 0.68 ? Habitat.BASALT : Habitat.CALCITE;

        double scale = 0.78 + 0.44 * Field.unit(seed + 4901, cx, cz);
        double radiusX = switch (habitat) {
            case FERN -> 25.0 * scale;
            case CALCITE -> 27.0 * scale;
            case BASALT -> 19.0 * scale;
            default -> throw new AssertionError(habitat);
        };
        double radiusZ = switch (habitat) {
            case FERN -> 21.0 * scale;
            case CALCITE -> 32.0 * scale;
            case BASALT -> 38.0 * scale;
            default -> throw new AssertionError(habitat);
        };

        double dist = Math.hypot(localX / radiusX, localZ / radiusZ);
        if (dist >= 1.0) return null;

        double chamber = Field.smooth(1.0 - dist);
        double texture = Field.noise(seed + 4073, x, z, 11);
        double undulation = Field.noise(seed + 4051, x, z, 36);

        int baseFloor;
        int vaultHeight;
        int liquidLevel = Integer.MIN_VALUE;
        int bridge = Integer.MIN_VALUE;
        boolean rimstone = false;

        switch (habitat) {
            case FERN -> {
                // Lush subterranean fern & moss grotto strictly underground (zero giant surface holes).
                int targetBase = 2 + (int) Math.round(20.0 * Field.unit(seed + 4301, cx, cz));
                int maxBase = Math.min(28, safeCeiling - 14);
                baseFloor = Math.max(-24, Math.min(targetBase, maxBase));
                baseFloor += (int) Math.round((undulation - 0.5) * 4.0 + (1.0 - chamber) * 3.0);
                vaultHeight = 6 + (int) Math.round(Math.sqrt(chamber) * 14.0 + texture * 2.5);
                // Shallow underground spring basin in the center of the grotto.
                if (dist < 0.46 && Field.unit(seed + 4309, cx, cz) < 0.75) {
                    int springLevel = baseFloor + 1;
                    double dip = Field.smooth((0.46 - dist) / 0.46);
                    baseFloor -= (int) Math.round(1.0 + dip * 2.5);
                    liquidLevel = springLevel;
                }
            }
            case CALCITE -> {
                // Vaulted karst & dripstone cathedral with terraced calcite rimstone pools.
                int targetBase = -24 + (int) Math.round(30.0 * Field.unit(seed + 4313, cx, cz));
                int maxBase = Math.min(14, safeCeiling - 16);
                baseFloor = Math.max(-36, Math.min(targetBase, maxBase));
                baseFloor += (int) Math.round((undulation - 0.5) * 3.0 + (1.0 - chamber) * 3.5);
                vaultHeight = 7 + (int) Math.round(Math.sqrt(chamber) * 18.0 + texture * 3.0);

                double bowl = Math.hypot((localX + 3.0 * Math.sin(localZ * 0.1)) / (radiusX * 0.62),
                                         localZ / (radiusZ * 0.62)) + 0.08 * (texture - 0.5);
                int stage = baseFloor + 1;
                if (bowl < 1.12 && Field.unit(seed + 4933, cx, cz) < 0.76) {
                    rimstone = bowl < 0.92;
                    int lip = bowl < 0.48 ? stage - 2 : bowl < 0.58 ? stage : bowl < 0.84 ? stage - 3 : stage - 1;
                    double mix = Field.smooth(Field.clamp((1.12 - bowl) / 0.28, 0.0, 1.0));
                    baseFloor = (int) Math.round(Field.lerp(baseFloor, lip, mix));
                    if (bowl < 0.48) liquidLevel = stage - 1;
                    else if (bowl >= 0.58 && bowl < 0.84) liquidLevel = stage - 2;
                }
            }
            case BASALT -> {
                // Deep volcanic basalt organ-pipe rift with glowing lava fissure & natural rock bridge.
                int shoulderBase = -32 + (int) Math.round(14.0 * Field.unit(seed + 4327, cx, cz));
                shoulderBase = Math.min(shoulderBase, safeCeiling - 16);
                double cleft = Math.max(0.0, 1.0 - Math.abs(localX) / (radiusX * 0.44)) * Math.min(1.0, chamber * 2.5);
                baseFloor = Math.max(-54, shoulderBase - (int) Math.round(18.0 * cleft) + (int) Math.round((texture - 0.5) * 2.0));
                vaultHeight = 8 + (int) Math.round(Math.sqrt(chamber) * 19.0 + texture * 2.0);
                if (cleft > 0.25 && shoulderBase - baseFloor >= 8) {
                    liquidLevel = Math.max(baseFloor + 2, -46 + (int) (5 * Field.unit(seed + 4941, cx, cz)));
                }
                if (Field.unit(seed + 4937, cx, cz) < 0.82 && cleft > 0.05
                    && Math.abs(localZ - 4.0 * Math.sin(localX * 0.14)) < 2.6 + texture * 1.4) {
                    bridge = shoulderBase;
                }
            }
            default -> throw new AssertionError(habitat);
        }

        int floor = Math.max(-55, baseFloor);
        int roof = Math.min(floor + vaultHeight, safeCeiling);
        if (roof - floor < 4) return null;
        return new Section(floor, roof, habitat, chamber, texture, liquidLevel, bridge, 0, rimstone);
    }

    // -------------------------------------------------------------------------
    // Rare, compact, sloped hillside cave entrances (never on flat plains/water)
    // -------------------------------------------------------------------------
    static Entrance resolveChunkEntrance(ContinentalSource source, long seed, int chunkCenterX, int chunkCenterZ) {
        int gx = Math.floorDiv(chunkCenterX, ENTRANCE_CELL);
        int gz = Math.floorDiv(chunkCenterZ, ENTRANCE_CELL);

        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = gx + dx, cz = gz + dz;
                if (Field.unit(seed + 8821, cx, cz) >= 0.36) continue;
                int ex = cx * ENTRANCE_CELL + 96 + (int) (Field.unit(seed + 8831, cx, cz) * (ENTRANCE_CELL - 192));
                int ez = cz * ENTRANCE_CELL + 96 + (int) (Field.unit(seed + 8837, cx, cz) * (ENTRANCE_CELL - 192));
                if (Math.abs(chunkCenterX - ex) > ENTRANCE_MAX_LEN + 24 || Math.abs(chunkCenterZ - ez) > ENTRANCE_MAX_LEN + 24) {
                    continue;
                }
                int hCenter = source.ground(ex, ez).y();
                if (hCenter < 70 || hCenter > 185) continue;
                if (VolcanoField.sampleVolcano(seed, ex, ez).active()) continue;

                int hEast = source.ground(ex + 6, ez).y();
                int hWest = source.ground(ex - 6, ez).y();
                int hSouth = source.ground(ex, ez + 6).y();
                int hNorth = source.ground(ex, ez - 6).y();
                double gradX = (hEast - hWest) * 0.5;
                double gradZ = (hSouth - hNorth) * 0.5;
                double slope = Math.hypot(gradX, gradZ);
                // Strictly require a real hillside/bluff slope so flat meadows & plains NEVER get holes.
                if (slope < 4.5) continue;

                double dirX = gradX / slope;
                double dirZ = gradZ / slope;
                // Ensure the downhill approach outside the mouth is above sea level and dry.
                int frontY = source.ground(ex - (int) Math.round(dirX * 8), ez - (int) Math.round(dirZ * 8)).y();
                if (frontY <= 65) continue;

                double phase = Field.unit(seed + 8849, cx, cz) * Math.PI * 2.0;
                double radius = 2.8 + 0.9 * Field.unit(seed + 8861, cx, cz);
                return new Entrance(ex, ez, hCenter - 2, dirX, dirZ, phase, radius);
            }
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // Sub-glacial blue-ice meltwater tunnels (strictly >= 6 blocks below glacier surface)
    // -------------------------------------------------------------------------
    public static Section glacial(long seed, int x, int z, int ground) {
        if (ground < 82) return null;
        double lateral = x + 0.42 * z + 54.0 * (Field.noise(seed + 5011, x, z, 96) - 0.5);
        double spacing = 108.0;
        double band = Math.abs(lateral - spacing * Math.rint(lateral / spacing));
        double pocket = Field.noise(seed + 5021, x, z, 46);
        double radius = 3.5 + 7.5 * pocket;
        if (band >= radius) return null;

        double arch = Math.sqrt(1.0 - (band * band) / (radius * radius));
        int roof = ground - MIN_OVERBURDEN_ICE - (int) Math.round((1.0 - arch) * 3.0);
        int height = 4 + (int) Math.round(arch * (5.0 + 4.0 * pocket));
        int floor = roof - height;
        if (floor <= -48 || roof > ground - MIN_OVERBURDEN_ICE) return null;
        return new Section(floor, roof, Habitat.ICE, arch, pocket, Integer.MIN_VALUE, Integer.MIN_VALUE, 0, false);
    }

    static void carveIce(Chunk chunk, BlockPos.Mutable pos, Section s, int x, int z, int ground, long seed) {
        if (s == null || s.roof() > ground - MIN_OVERBURDEN_ICE || s.floor() <= chunk.getBottomY() + 6) return;
        double fold = Field.noise(seed + 5033, x, z, 11);
        double scatter = Field.unit(seed + 5051, x, z);

        for (int y = s.floor(); y <= s.roof() + 2; y++) {
            pos.set(x, y, z);
            var old = chunk.getBlockState(pos);
            if (!old.getFluidState().isEmpty() || old.isOf(Blocks.BEDROCK)) continue;
            if (!isCarvableIceOrRock(old)) continue;

            Block material;
            if (y == s.floor()) {
                material = fold > 0.62 ? Blocks.GRAVEL : Blocks.BLUE_ICE;
            } else if (y < s.roof()) {
                material = Blocks.CAVE_AIR;
            } else if (y == s.roof()) {
                material = fold > 0.50 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE;
            } else {
                // Keep permanent packed/blue ice arch above the tunnel; never melt the surface.
                material = (s.chamber() > 0.72 && fold > 0.66 && y <= ground - MIN_OVERBURDEN_ICE)
                    ? Blocks.ICE : Blocks.PACKED_ICE;
            }
            chunk.setBlockState(pos, material.getDefaultState(), false);
        }

        // Hanging blue-ice icicle pendants from the glacier arch.
        if (s.roof() - s.floor() >= 5 && scatter < 0.09) {
            int len = 1 + (int) (3 * fold);
            for (int i = 1; i <= len; i++) {
                pos.set(x, s.roof() - i, z);
                if (!chunk.getBlockState(pos).isAir()) break;
                chunk.setBlockState(pos, (i == len ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState(), false);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Unified 3D Column Carver (Tunnels + Cavern Chambers + Rare Hillside Mouths)
    // -------------------------------------------------------------------------
    static void carveColumn(
        Chunk chunk,
        BlockPos.Mutable pos,
        Section chamber,
        Entrance entrance,
        int x,
        int z,
        int surface,
        int rockCeiling,
        boolean allowEntrance,
        long seed
    ) {
        int minY = chunk.getBottomY() + 6;
        int maxTunnelY = Math.min(rockCeiling, 50);

        // 1. Evaluate rare sloped hillside cave mouth along this column (if any).
        int entFloor = Integer.MAX_VALUE, entRoof = Integer.MIN_VALUE;
        boolean inEntrance = false;
        if (allowEntrance && entrance != null) {
            double rx = x - entrance.anchorX();
            double rz = z - entrance.anchorZ();
            double along = rx * entrance.dirX() + rz * entrance.dirZ();
            if (along >= -4.0 && along <= ENTRANCE_MAX_LEN) {
                double perp = -rx * entrance.dirZ() + rz * entrance.dirX();
                double meander = 4.2 * Math.sin(along * 0.085 + entrance.phase());
                double lat = perp - meander;
                double halfW = entrance.radius() * (along < 8.0 ? 1.05 : 1.0 + 0.15 * Math.sin(along * 0.12));
                if (Math.abs(lat) < halfW) {
                    double arch = Math.sqrt(Math.max(0.0, 1.0 - (lat * lat) / (halfW * halfW)));
                    double centerY = entrance.mouthY() - 0.54 * Math.max(0.0, along);
                    int ef = (int) Math.floor(centerY - 1.4 * arch);
                    int er = (int) Math.ceil(centerY + (2.3 + 1.2 * arch));
                    // Never blow open the hilltop above the entrance; only open horizontally right at the hillside mouth (along <= 2).
                    int capY = along <= 2.0 ? Math.min(surface, entrance.mouthY() + 2) : Math.min(surface - 4, er);
                    er = Math.min(er, capY);
                    if (er - ef >= 3 && ef > minY) {
                        entFloor = ef;
                        entRoof = er;
                        inEntrance = true;
                    }
                }
            }
        }

        // 2. Fast 2D pre-check for 3D tunnels + chambers.
        boolean hasChamber = chamber != null && chamber.roof() <= rockCeiling && chamber.floor() > minY;
        double upperRegion = Field.noise(seed + 6109, x, z, 196);
        double deepRegion = Field.noise(seed + 6209, x, z, 224);
        boolean tryUpper = maxTunnelY >= -24 && upperRegion > 0.24;
        boolean tryDeep = Math.min(rockCeiling, -4) >= minY + 4 && deepRegion > 0.20;

        if (!hasChamber && !inEntrance && !tryUpper && !tryDeep) return;

        // Precompute chamber structural pillars/stalactites if inside a chamber.
        int chamberFoot = 0, chamberPendant = 0;
        if (hasChamber && chamber.chamber() > 0.14) {
            double rib = Field.noise(seed + 4111, x, z, 13);
            chamberFoot = (int) (Math.max(0.0, rib - 0.60) * 28.0 * chamber.chamber());
            chamberPendant = (int) (Math.max(0.0, rib - 0.56) * 34.0 * chamber.chamber());
            if (chamber.habitat() == Habitat.BASALT) {
                int row = Math.floorDiv(z, 4), col = Math.floorDiv(x + 2 * (row & 1), 4);
                double prism = Field.unit(seed + 4121, col, row);
                double bank = Math.max(0.0, 1.0 - Math.abs(chamber.chamber() - 0.46) * 2.7);
                chamberFoot = (int) ((chamber.roof() - chamber.floor()) * bank * Math.max(0.0, rib - 0.44) * (0.9 + prism * 2.0));
                chamberPendant = (int) (bank * prism * 4.5);
            }
        }

        int scanBottom = minY;
        int scanTop = Math.max(maxTunnelY, inEntrance ? entRoof : minY);
        if (hasChamber) scanTop = Math.max(scanTop, chamber.roof());
        scanTop = Math.min(scanTop, chunk.getTopY() - 2);
        if (scanTop <= scanBottom) return;

        // Domain warp for 3D tunnel coordinates (organic meandering without boxy grid feel).
        double twx = x + 14.0 * (Field.noise(seed + 6301, x, z, 74) - 0.5);
        double twz = z + 14.0 * (Field.noise(seed + 6302, x, z, 74) - 0.5);
        double upperThresh = 0.011 + 0.015 * Field.clamp((upperRegion - 0.24) / 0.76, 0.0, 1.0);
        double deepThresh = 0.014 + 0.018 * Field.clamp((deepRegion - 0.20) / 0.80, 0.0, 1.0);
        ColumnNoise3[] pool = COLUMN_NOISE_POOL.get();
        ColumnNoise3 upper1 = null;
        if (tryUpper) { upper1 = pool[0]; upper1.reset(seed + 6101, twx, twz, 54.0, 25.0); }
        ColumnNoise3 upper2 = null;
        ColumnNoise3 deep1 = null;
        if (tryDeep) { deep1 = pool[2]; deep1.reset(seed + 6201, twx - 193.0, twz + 409.0, 72.0, 29.0); }
        ColumnNoise3 deep2 = null;
        int deepCap = Math.min(rockCeiling, -4);
        int lastUpperSy = Integer.MIN_VALUE, lastDeepSy = Integer.MIN_VALUE;
        double lastUpperVal = 1.0, lastDeepVal = 1.0;

        int prevCarvedY = Integer.MIN_VALUE;
        int tunnelFloorY = Integer.MIN_VALUE;
        int tunnelRoofY = Integer.MIN_VALUE;
        boolean carvedAnyTunnel = false;

        for (int y = scanBottom; y <= scanTop; y++) {
            boolean carveHere = false;
            boolean inThisChamber = false;
            boolean chamberSupport = false;

            if (hasChamber && y > chamber.floor() && y < chamber.roof()) {
                inThisChamber = true;
                boolean span = chamber.bridge() != Integer.MIN_VALUE && y <= chamber.bridge() && y >= chamber.bridge() - 3;
                if (span || y <= chamber.floor() + chamberFoot || y >= chamber.roof() - chamberPendant) {
                    chamberSupport = true;
                } else {
                    carveHere = true;
                }
            }

            if (!carveHere && inEntrance && y >= entFloor && y <= entRoof) {
                carveHere = true;
            }

            // System 1: Upper & Mid 3D winding spaghetti tunnels (strictly <= maxTunnelY, 2-block vertical stride cached).
            if (!carveHere && upper1 != null && y >= -26 && y <= maxTunnelY) {
                double edgeFade = 1.0;
                if (maxTunnelY - y < 6) edgeFade *= (maxTunnelY - y) / 6.0;
                if (y - (-26) < 4) edgeFade *= (y + 26) / 4.0;
                if (edgeFade > 0.15) {
                    int sy = y & ~1;
                    double limit = upperThresh * edgeFade;
                    if (sy != lastUpperSy) {
                        lastUpperSy = sy;
                        double n1 = upper1.sample(sy);
                        double sq1 = n1 * n1;
                        if (sq1 < upperThresh) {
                            if (upper2 == null) { upper2 = pool[1]; upper2.reset(seed + 6102, twx + 317.0, twz - 211.0, 54.0, 25.0); }
                            double n2 = upper2.sample(sy);
                            lastUpperVal = sq1 + n2 * n2;
                        } else {
                            lastUpperVal = sq1;
                        }
                    }
                    if (lastUpperVal < limit) {
                        carveHere = true;
                        carvedAnyTunnel = true;
                    }
                }
            }

            // System 2: Deep deepslate arterial passages connecting deep chambers (slab-cached + 2-block vertical stride).
            if (!carveHere && deep1 != null && y >= minY + 1 && y <= deepCap) {
                double edgeFade = 1.0;
                if (deepCap - y < 5) edgeFade *= (deepCap - y) / 5.0;
                if (y - minY < 4) edgeFade *= (y - minY) / 4.0;
                if (edgeFade > 0.15) {
                    int sy = y & ~1;
                    double limit = deepThresh * edgeFade;
                    if (sy != lastDeepSy) {
                        lastDeepSy = sy;
                        double n3 = deep1.sample(sy);
                        double sq3 = n3 * n3;
                        if (sq3 < deepThresh) {
                            if (deep2 == null) { deep2 = pool[3]; deep2.reset(seed + 6202, twx + 521.0, twz + 127.0, 72.0, 29.0); }
                            double n4 = deep2.sample(sy);
                            lastDeepVal = sq3 + n4 * n4;
                        } else {
                            lastDeepVal = sq3;
                        }
                    }
                    if (lastDeepVal < limit) {
                        carveHere = true;
                        carvedAnyTunnel = true;
                    }
                }
            }

            if (!carveHere && !chamberSupport) {
                // Mathematical 2-stride fast skip: at even y, y+1 shares the exact same (y & ~1) tunnel slab;
                // if neither tunnel can hit even at edgeFade=1.0 and y+1 isn't in a chamber/entrance, skip y+1 safely!
                int ny = y + 1;
                if ((y & 1) == 0
                    && (!hasChamber || ny <= chamber.floor() || ny >= chamber.roof())
                    && (!inEntrance || ny < entFloor || ny > entRoof)
                    && (upper1 == null || ny < -26 || ny > maxTunnelY || (lastUpperSy == y && lastUpperVal >= upperThresh))
                    && (deep1 == null || ny < minY + 1 || ny > deepCap || (lastDeepSy == y && lastDeepVal >= deepThresh))) {
                    y = ny;
                }
                continue;
            }

            pos.set(x, y, z);
            var state = chunk.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.isOf(Blocks.BEDROCK)) continue;
            if (!isCarvable(state, inEntrance)) continue;

            if (chamberSupport && inThisChamber) {
                // Keep natural pillars & rock bridges intact using habitat stone (never erasing ores!).
                if (!isOre(state)) {
                    chunk.setBlockState(pos, stone(chamber, y).getDefaultState(), false);
                }
            } else if (carveHere) {
                chunk.setBlockState(pos, Blocks.CAVE_AIR.getDefaultState(), false);
                if (!inThisChamber) {
                    if (tunnelFloorY == Integer.MIN_VALUE) tunnelFloorY = y - 1;
                    tunnelRoofY = y + 1;
                    prevCarvedY = y;
                }
            }
        }

        double scatter = Field.unit(seed + 4139, x, z);

        // 3. Dress cavern chamber floor, ceiling, liquids, dripstone, and lush flora.
        if (hasChamber) {
            dressChamber(chunk, pos, chamber, x, z, scatter, seed);
        }

        // 4. Dress 3D tunnels & hillside entrance thresholds with natural rock accents, dripstone, and subtle glow lichen.
        if (carvedAnyTunnel && prevCarvedY != Integer.MIN_VALUE && (!hasChamber || tunnelFloorY < chamber.floor() || tunnelFloorY > chamber.roof())) {
            dressTunnel(chunk, pos, x, z, tunnelFloorY, tunnelRoofY, scatter, seed);
        }
        if (inEntrance && entFloor > minY) {
            pos.set(x, entFloor - 1, z);
            if (chunk.getBlockState(pos).isIn(BlockTags.BASE_STONE_OVERWORLD) && scatter < 0.38) {
                chunk.setBlockState(pos, (scatter < 0.16 ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE).getDefaultState(), false);
            }
            pos.set(x, entRoof + 1, z);
            if (entRoof < surface - 2 && chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.down()).isAir()) {
                if (scatter > 0.88) {
                    chunk.setBlockState(pos.down(), Blocks.GLOW_LICHEN.getDefaultState()
                        .with(MultifaceGrowthBlock.getProperty(Direction.UP), true), false);
                }
            }
        }
    }

    private static void dressChamber(Chunk chunk, BlockPos.Mutable pos, Section s, int x, int z, double scatter, long seed) {
        int floor = s.floor(), roof = s.roof();
        for (int pass = 0; pass < 2; pass++) {
            int y = pass == 0 ? floor : roof;
            pos.set(x, y, z);
            var st = chunk.getBlockState(pos);
            if (st.isIn(BlockTags.BASE_STONE_OVERWORLD) && !isOre(st)) {
                chunk.setBlockState(pos, stone(s, y).getDefaultState(), false);
            }
        }

        // Deep basalt lava margin crust (obsidian / magma along rift floor).
        if (s.habitat() == Habitat.BASALT && s.liquidLevel() > floor && scatter < 0.28) {
            pos.set(x, floor, z);
            if (chunk.getBlockState(pos).isSolidBlock(chunk, pos)) {
                chunk.setBlockState(pos, (scatter < 0.12 ? Blocks.MAGMA_BLOCK : Blocks.OBSIDIAN).getDefaultState(), false);
            }
        }

        // Fill supported basin with clear spring water (FERN/CALCITE) or deep rift lava (BASALT).
        if (s.liquidLevel() > floor && chunk.getBlockState(pos.set(x, floor, z)).isSolidBlock(chunk, pos)) {
            Block liquid = s.habitat() == Habitat.BASALT ? Blocks.LAVA : Blocks.WATER;
            for (int y = floor + 1; y <= Math.min(s.liquidLevel(), roof - 2); y++) {
                pos.set(x, y, z);
                if (!chunk.getBlockState(pos).isAir()) break;
                chunk.setBlockState(pos, liquid.getDefaultState(), false);
            }
        }

        // Submerged glow lichen in calcite rimstone pools & fern springs.
        if ((s.rimstone() || s.habitat() == Habitat.FERN) && s.liquidLevel() > floor && s.texture() > 0.48 && scatter < 0.42) {
            pos.set(x, floor + 1, z);
            if (chunk.getBlockState(pos).isOf(Blocks.WATER) && chunk.getBlockState(pos.down()).isSolidBlock(chunk, pos.down())) {
                chunk.setBlockState(pos, Blocks.GLOW_LICHEN.getDefaultState()
                    .with(MultifaceGrowthBlock.getProperty(Direction.DOWN), true)
                    .with(Properties.WATERLOGGED, true), false);
            }
        }

        // Floor flora & stalagmites.
        pos.set(x, floor, z);
        if (chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.up()).isAir()) {
            if (s.habitat() == Habitat.FERN && s.texture() > 0.36 && scatter < 0.24) {
                Block plant = scatter < 0.018 ? Blocks.FLOWERING_AZALEA
                    : scatter < 0.036 ? Blocks.AZALEA
                    : scatter < 0.090 ? Blocks.FERN
                    : scatter < 0.125 ? WildPlant.SWORD_FERN
                    : Blocks.MOSS_CARPET;
                chunk.setBlockState(pos.up(), plant.getDefaultState(), false);
            } else if (s.habitat() == Habitat.CALCITE && !s.rimstone() && scatter < 0.065) {
                placeDripstone(chunk, pos, x, floor + 1, z, Direction.UP, 1 + (int) (3 * s.texture()));
            }
        }

        // Ceiling stalactites, hanging glow-berry vines, spore blossoms, and lichen.
        pos.set(x, roof, z);
        if (chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.down()).isAir()) {
            if (s.habitat() == Habitat.FERN) {
                if (scatter > 0.992) {
                    chunk.setBlockState(pos.down(), Blocks.SPORE_BLOSSOM.getDefaultState(), false);
                } else if (scatter < 0.105) {
                    int len = 1 + (int) (5 * s.texture());
                    for (int i = 1; i <= len && chunk.getBlockState(pos.down(i)).isAir(); i++) {
                        boolean tip = (i == len || !chunk.getBlockState(pos.down(i + 1)).isAir());
                        chunk.setBlockState(pos.down(i), tip
                            ? Blocks.CAVE_VINES.getDefaultState().with(CaveVines.BERRIES, scatter < 0.065)
                            : Blocks.CAVE_VINES_PLANT.getDefaultState(), false);
                    }
                } else if (scatter < 0.145) {
                    chunk.setBlockState(pos.down(), Blocks.GLOW_LICHEN.getDefaultState()
                        .with(MultifaceGrowthBlock.getProperty(Direction.UP), true), false);
                }
            } else if (s.habitat() == Habitat.CALCITE) {
                if (scatter < 0.115) {
                    placeDripstone(chunk, pos, x, roof - 1, z, Direction.DOWN, 1 + (int) (4 * s.texture()));
                } else if (scatter < 0.145) {
                    chunk.setBlockState(pos.down(), Blocks.GLOW_LICHEN.getDefaultState()
                        .with(MultifaceGrowthBlock.getProperty(Direction.UP), true), false);
                }
            } else if (s.habitat() == Habitat.BASALT && scatter < 0.025) {
                chunk.setBlockState(pos.down(), Blocks.GLOW_LICHEN.getDefaultState()
                    .with(MultifaceGrowthBlock.getProperty(Direction.UP), true), false);
            }
        }
    }

    private static void dressTunnel(Chunk chunk, BlockPos.Mutable pos, int x, int z, int floorY, int roofY, double scatter, long seed) {
        if (roofY - floorY < 3) return;
        double damp = Field.noise(seed + 6411, x, z, 34);
        // Occasional stalactites / stalagmites in damp tunnels.
        if (damp > 0.58 && scatter < 0.032) {
            pos.set(x, roofY, z);
            if (chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.down()).isAir()) {
                placeDripstone(chunk, pos, x, roofY - 1, z, Direction.DOWN, 1 + (int) (2 * damp));
            }
        } else if (damp > 0.62 && scatter > 0.968) {
            pos.set(x, floorY, z);
            if (chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.up()).isAir()) {
                placeDripstone(chunk, pos, x, floorY + 1, z, Direction.UP, 1 + (int) (2 * damp));
            }
        } else if (scatter > 0.935 && scatter <= 0.952) {
            pos.set(x, roofY, z);
            if (chunk.getBlockState(pos).isSolidBlock(chunk, pos) && chunk.getBlockState(pos.down()).isAir()) {
                chunk.setBlockState(pos.down(), Blocks.GLOW_LICHEN.getDefaultState()
                    .with(MultifaceGrowthBlock.getProperty(Direction.UP), true), false);
            }
        }
    }

    private static void placeDripstone(Chunk chunk, BlockPos.Mutable pos, int x, int startY, int z, Direction dir, int maxLen) {
        int step = dir == Direction.UP ? 1 : -1;
        int actual = 0;
        for (int i = 0; i < maxLen; i++) {
            pos.set(x, startY + i * step, z);
            if (!chunk.getBlockState(pos).isAir()) break;
            actual++;
        }
        if (actual == 0) return;
        // Leave at least 2 blocks of headroom so stalactites never block walkable tunnels.
        pos.set(x, startY + actual * step, z);
        if (!chunk.getBlockState(pos).isAir() && actual > 1) actual--;
        for (int i = 0; i < actual; i++) {
            int rem = actual - 1 - i;
            Thickness thickness = rem == 0 ? Thickness.TIP
                : rem == 1 ? Thickness.FRUSTUM
                : i == 0 ? Thickness.BASE : Thickness.MIDDLE;
            pos.set(x, startY + i * step, z);
            chunk.setBlockState(pos, Blocks.POINTED_DRIPSTONE.getDefaultState()
                .with(PointedDripstoneBlock.VERTICAL_DIRECTION, dir)
                .with(PointedDripstoneBlock.THICKNESS, thickness), false);
        }
    }

    private static boolean isOre(BlockState state) {
        return state.isIn(BlockTags.COAL_ORES)
            || state.isIn(BlockTags.IRON_ORES)
            || state.isIn(BlockTags.COPPER_ORES)
            || state.isIn(BlockTags.GOLD_ORES)
            || state.isIn(BlockTags.REDSTONE_ORES)
            || state.isIn(BlockTags.LAPIS_ORES)
            || state.isIn(BlockTags.DIAMOND_ORES)
            || state.isIn(BlockTags.EMERALD_ORES)
            || state.isOf(Blocks.RAW_IRON_BLOCK)
            || state.isOf(Blocks.RAW_COPPER_BLOCK);
    }

    private static boolean isCarvable(BlockState state, boolean allowSurfaceSoil) {
        if (state.isIn(BlockTags.BASE_STONE_OVERWORLD)
            || state.isOf(Blocks.TUFF)
            || state.isOf(Blocks.CALCITE)
            || state.isOf(Blocks.DRIPSTONE_BLOCK)
            || state.isOf(Blocks.GRAVEL)
            || state.isOf(Blocks.DIRT)
            || state.isOf(Blocks.COARSE_DIRT)
            || state.isOf(Blocks.ROOTED_DIRT)
            || state.isOf(Blocks.SANDSTONE)
            || state.isOf(Blocks.RED_SANDSTONE)
            || state.isOf(Blocks.TERRACOTTA)
            || state.isOf(Blocks.BASALT)
            || state.isOf(Blocks.SMOOTH_BASALT)
            || state.isOf(Blocks.BLACKSTONE)
            || state.isOf(Wilderness.FIELDSTONE)
            || state.isOf(Wilderness.DOLOMITE)) {
            return true;
        }
        return allowSurfaceSoil && (state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.PODZOL) || state.isOf(Blocks.MOSS_BLOCK));
    }

    private static boolean isCarvableIceOrRock(BlockState state) {
        return state.isIn(BlockTags.BASE_STONE_OVERWORLD)
            || state.isIn(BlockTags.ICE)
            || state.isOf(Blocks.GRAVEL)
            || state.isOf(Blocks.SNOW_BLOCK)
            || state.isOf(Blocks.DIRT)
            || state.isOf(Blocks.COARSE_DIRT);
    }

    private static Block stone(Section s, int y) {
        return switch (s.habitat()) {
            case ICE -> Blocks.BLUE_ICE;
            case FERN -> y == s.floor() && s.texture() > 0.28 ? Blocks.MOSS_BLOCK
                : y == s.floor() ? Blocks.ROOTED_DIRT
                : s.texture() > 0.62 ? Blocks.MOSSY_COBBLESTONE : Blocks.TUFF;
            case CALCITE -> s.rimstone() && y == s.floor() ? Blocks.CALCITE
                : Math.floorMod(y + (int) (s.texture() * 8), 9) < 4 ? Blocks.CALCITE : Blocks.DRIPSTONE_BLOCK;
            case BASALT -> s.texture() > 0.48 ? Blocks.BASALT : Blocks.SMOOTH_BASALT;
        };
    }

    private Caverns() {}
}
