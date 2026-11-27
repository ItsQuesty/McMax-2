package dev.mcmax.water;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The same globally addressed reaches are sampled by worldgen, boats and waterworks.
 * A node drains along a decreasing potential, so natural routes cannot form cycles. */
public final class RiverNetwork {
    public static final int CELL = 64, SEA = 62;
    private static final long[] EMPTY_LONGS = new long[0];
    private static final Edge[] EMPTY_EDGES = new Edge[0];

    public interface Terrain { Ground at(int x, int z); }
    public record Ground(int y, int climate) {}
    public record Node(long key, int x, int z, int y, double potential, double rain, int climate) {
        public Node(long key, int x, int z, int y, double potential, double rain) {
            this(key, x, z, y, potential, rain, 8);
        }
    }
    public enum Kind { DRY, STREAM, RIVER, LAKE }
    public enum FlowRegime { STILL, TRANQUIL, GLIDE, RAPIDS, CASCADE, WATERFALL, PLUNGE_POOL }
    public record Water(Kind kind, long reach, int level, int bed, double dx, double dz,
                        double width, double distance, double current, boolean riffle, boolean inletFan,
                        FlowRegime regime, double turbulence) {
        public Water(Kind kind, long reach, int level, int bed, double dx, double dz,
                     double width, double distance, double current, boolean riffle, boolean inletFan) {
            this(kind, reach, level, bed, dx, dz, width, distance, current, riffle, inletFan,
                kind == Kind.DRY ? FlowRegime.STILL
                    : kind == Kind.LAKE ? (inletFan ? FlowRegime.TRANQUIL : FlowRegime.STILL)
                    : riffle ? FlowRegime.RAPIDS : FlowRegime.GLIDE,
                riffle ? 0.55 : (kind == Kind.RIVER ? 0.18 : 0.0));
        }
        public Water(Kind kind, long reach, int level, int bed, double dx, double dz, double width, double distance) {
            this(kind, reach, level, bed, dx, dz, width, distance, kind == Kind.RIVER ? .095 : kind == Kind.STREAM ? .045 : 0, false, false);
        }
        public boolean wet() { return kind != Kind.DRY && bed < level; }
        public boolean whitewater() {
            return wet() && (regime == FlowRegime.RAPIDS || regime == FlowRegime.CASCADE
                || regime == FlowRegime.WATERFALL || regime == FlowRegime.PLUNGE_POOL || riffle);
        }
    }
    public static final Water DRY = new Water(Kind.DRY, 0, 0, 0, 0, 0, 0, Double.POSITIVE_INFINITY, 0, false, false, FlowRegime.STILL, 0);

    private static final class Edge {
        final Node a, b;
        final long reach;
        final int startLevel, endLevel, fall;
        final double flow, width, bend, sBend, dropT;
        final LakeShape lake;
        final boolean basin, backwater, hasWaterfall, secondDrop;
        final double vx, vz, length, invLenSq, invLength, ux, uz, slope;
        final double maxDistSq, minX, maxX, minZ, maxZ;

        Edge(Node a, Node b, long reach, int start, int end, double flow, double width, double bend, double sBend,
             double dropT, LakeShape lake, boolean backwater) {
            this.a = a;
            this.b = b;
            this.reach = reach;
            this.startLevel = start;
            this.endLevel = end;
            this.flow = flow;
            this.width = width;
            this.bend = bend;
            this.sBend = sBend;
            this.lake = lake;
            this.basin = a.key == b.key;
            this.backwater = backwater;
            this.fall = basin ? 0 : Math.max(0, start - end);
            this.vx = b.x - a.x;
            this.vz = b.z - a.z;
            this.length = Math.sqrt(vx * vx + vz * vz);
            double denom = Math.max(1.0, length);
            this.invLength = 1.0 / denom;
            this.invLenSq = basin ? 0.0 : 1.0 / (length * length);
            this.ux = vx * invLength;
            this.uz = vz * invLength;
            this.slope = basin ? 0.0 : (start - end) / length;
            this.hasWaterfall = !basin && !backwater && fall >= 5 && slope >= 0.095 && fall <= length * 0.85;
            this.dropT = hasWaterfall ? dropT : -1.0;
            this.secondDrop = hasWaterfall && fall >= 13 && flow < 16;
            double maxReachWidth = hasWaterfall ? width * 1.55 : width;
            double maxDist = (basin ? 1.85 : 2.05) * maxReachWidth;
            this.maxDistSq = maxDist * maxDist;
            double margin = lake == null
                ? 2.05 * maxReachWidth + Math.abs(bend) + Math.abs(sBend)
                : 1.85 * width;
            this.minX = Math.min(a.x, b.x) - margin;
            this.maxX = Math.max(a.x, b.x) + margin;
            this.minZ = Math.min(a.z, b.z) - margin;
            this.maxZ = Math.max(a.z, b.z) + margin;
        }

        boolean near(int x, int z, int size) {
            return x + size >= minX && x <= maxX && z + size >= minZ && z <= maxZ;
        }
    }

    private record LakeShape(double axisX, double axisZ, double breadth, double invBreadth, double curve, double depth) {}
    private record Basin(int stage, Node saddle, Node escape, LakeShape shape) {}
    private record ChunkSlot(long key, Edge[] edges) {}

    private final long seed;
    private final Terrain terrain;
    private final TileCache<Node> nodes = new TileCache<>(24576);
    private final TileCache<Node> outlets = new TileCache<>(16384);
    private final TileCache<long[]> tributaries = new TileCache<>(16384);
    private final TileCache<Edge[]> reaches = new TileCache<>(8192);
    private final TileCache<Edge[]> chunks = new TileCache<>(8192);
    private final TileCache<Edge[]> neighborhoods = new TileCache<>(1024);
    private final TileCache<Double> discharges = new TileCache<>(8192);
    private final TileCache<Basin> basins = new TileCache<>(2048);
    private final TileCache<Integer> backwaterStages = new TileCache<>(8192);
    private final ThreadLocal<ChunkSlot> recentChunk = new ThreadLocal<>();

    public RiverNetwork(long seed, Terrain terrain) { this.seed = seed; this.terrain = terrain; }
    public Ground terrainAt(int x, int z) { return terrain.at(x, z); }
    public static long cell(int x, int z) { return Field.key(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)); }

    public Node node(long key) {
        return nodes.get(key, id -> {
            int cx = Field.x(id), cz = Field.z(id);
            int x = cx * CELL + 16 + (int) (32 * Field.unit(seed + 31, cx, cz));
            int z = cz * CELL + 16 + (int) (32 * Field.unit(seed + 47, cx, cz));
            Ground ground = terrain.at(x, z);
            double baseRain = switch (ground.climate) {
                case 5, 26 -> .08;
                case 17 -> .26;
                case 19, 29, 35, 108 -> .48;
                case 3, 16, 31, 116 -> .66;
                case 6, 23 -> 1.45;
                case 32, 33 -> 1.05;
                default -> .84;
            };
            // Orographic precipitation & alpine snowmelt: humid/alpine mountain ranges act as water towers
            // feeding raging rivers into valleys below (hot deserts and rainshadow steppes stay dry).
            double orographic = (ground.climate == 5 || ground.climate == 26 || ground.climate == 17)
                ? 0.0
                : 0.72 * Field.smooth(Field.clamp((ground.y - 125.0) / 115.0, 0.0, 1.0));
            return new Node(id, x, z, ground.y, ground.y + Field.unit(seed + 73, cx, cz) * .85,
                baseRain + orographic, ground.climate);
        });
    }

    public Node outlet(long key) {
        return outlets.get(key, id -> {
            Node a = node(id), best = a;
            if (a.y <= SEA) return a;
            double grade = 0;
            int ax = Field.x(id), az = Field.z(id);
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                if (i == 0 && j == 0) continue;
                Node b = node(Field.key(ax + i, az + j));
                double dx = a.x - b.x, dz = a.z - b.z;
                double slope = (a.potential - b.potential) / Math.sqrt(dx * dx + dz * dz);
                if (slope > grade) { best = b; grade = slope; }
            }
            return best;
        });
    }

    public double discharge(long key) { return discharges.get(key, id -> collect(id, 14)); }

    private Basin basin(long key) {
        return basins.get(key, id -> {
            Node center = node(id), saddle = center, escape = center;
            int crest = Integer.MAX_VALUE;
            int cx = Field.x(id), cz = Field.z(id);
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                if (i == 0 && j == 0) continue;
                Node rim = node(Field.key(cx + i, cz + j));
                int stage = Math.max(center.y, rim.y - 1);
                if (stage > center.y + 11 || stage > crest) continue;
                int rx = Field.x(rim.key), rz = Field.z(rim.key);
                for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) {
                    Node beyond = node(Field.key(rx + u, rz + v));
                    if (beyond.y >= center.y || (stage == crest && beyond.potential >= escape.potential)) continue;
                    crest = stage;
                    saddle = rim;
                    escape = beyond;
                }
            }
            double angle = saddle == center ? 2 * Math.PI * Field.unit(seed + 607, cx, cz)
                : Math.atan2(saddle.z - center.z, saddle.x - center.x);
            double breadth = .46 + .53 * Field.unit(seed + 613, cx, cz);
            double curve = (Field.unit(seed + 617, cx, cz) - .5) * .84;
            double depth = 3.0 + 5.0 * Field.unit(seed + 619, cx, cz);
            return new Basin(escape == center ? center.y : crest, saddle, escape,
                new LakeShape(Math.cos(angle), Math.sin(angle), breadth, 1.0 / breadth, curve, depth));
        });
    }

    /** Includes spill from a filled lake across its lowest reachable saddle. */
    public Node receiver(long key) {
        Node next = outlet(key);
        return next.key != key || next.y <= SEA ? next : basin(key).escape;
    }

    private double collect(long key, int generations) {
        Node center = node(key);
        double sum = center.rain;
        if (generations == 0 || center.y <= SEA) return sum;
        for (long upstream : tributaries.get(key, this::incoming)) sum += .955 * collect(upstream, generations - 1);
        return sum;
    }

    private long[] incoming(long key) {
        long[] result = null;
        int count = 0;
        double potential = node(key).potential;
        int cx = Field.x(key), cz = Field.z(key);
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
            if (i == 0 && j == 0) continue;
            long id = Field.key(cx + i, cz + j);
            Node upstream = node(id);
            if (upstream.y > SEA && upstream.potential > potential && receiver(id).key == key) {
                if (result == null) result = new long[8];
                else if (count == result.length) result = Arrays.copyOf(result, count * 2);
                result[count++] = id;
            }
        }
        return count == 0 ? EMPTY_LONGS : Arrays.copyOf(result, count);
    }

    private boolean broadBasinCandidate(long key) {
        return Field.unit(seed + 2089, Field.x(key), Field.z(key)) < .075;
    }

    private double lakeRadius(Node center, double flow) {
        long key = center.key;
        int cx = Field.x(key), cz = Field.z(key);
        if (broadBasinCandidate(key)) {
            // A wide, nearly level depression can hold a large lake even in a small catchment.
            int lowRim = 0;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                int rise = node(Field.key(cx + dx, cz + dz)).y - center.y;
                if (rise >= -2 && rise <= 9) lowRim++;
            }
            if (lowRim >= 10) return 180 + 76 * Field.unit(seed + 2099, cx, cz);
        }
        return Math.min(144, 12 + 2.7 * flow + Math.max(0, flow - 10) * 1.9);
    }

    private int backwaterStage(long id) {
        return backwaterStages.get(id, key -> {
            Node a = node(key), down = a;
            for (int i = 0; i < 5; i++) {
                Node next = outlet(down.key);
                if (next.key == down.key) {
                    if (down.y <= SEA) return Integer.MIN_VALUE;
                    int stage = basin(down.key).stage;
                    if (a.y < stage - 2 || a.y > stage + 7) return Integer.MIN_VALUE;
                    double radius = lakeRadius(down, discharge(down.key));
                    double dx = a.x - down.x, dz = a.z - down.z;
                    double reach = radius + 40;
                    if (radius >= 35 && dx * dx + dz * dz <= reach * reach) return stage;
                    break;
                }
                down = next;
            }
            return Integer.MIN_VALUE;
        });
    }

    /**
     * Computes the minimum accumulated discharge required for a cell to carve a surface channel.
     * Humid climates, marshes, and convergent fertile valley floors stay richly threaded with multiple
     * streams, whereas dry steppes, arid plateaus, and broad rainshadow interfluves suppress weak
     * headwaters so moving water across dry country via canals, aqueducts, and dams remains rewarding.
     */
    public double streamThreshold(long id) {
        Node a = node(id);
        return streamThreshold(id, a, outlet(id).key == id);
    }

    private double streamThreshold(long id, Node a, boolean lake) {
        double climateBase = switch (a.climate) {
            case 5, 26 -> 3.60;             // Arid desert: only major exotic rivers survive across the dunes
            case 17 -> 2.80;                // Steppe: sparse headwaters, long dry stretches between rivers
            case 19, 29, 108 -> 2.20;       // Dry uplands, rocky plateaus & dry woodlands
            case 6, 23 -> 1.25;             // Marshes & tropical rainforests: lush braided waterways
            case 32, 33 -> 1.45;            // Glacial meltwater basins
            default -> 1.55;                // Temperate valleys, boreal forests & plains
        };
        // Macro-scale 960-block regional moisture variation:
        // <0.38 = fertile multi-stream river valleys; >0.42 = drier interfluves/plateaus suited for long aqueducts.
        double dryness = Field.noise(seed + 3137, a.x, a.z, 960);
        double regionalShift;
        if (dryness < 0.38) {
            regionalShift = -0.30 * (1.0 - dryness / 0.38);
        } else {
            double t = Field.smooth(Field.clamp((dryness - 0.38) / 0.48, 0.0, 1.0));
            regionalShift = t * (a.climate == 6 || a.climate == 23 ? 0.55 : 2.35);
        }
        Node next = outlet(id);
        int drop = next.key == id ? 0 : Math.max(0, a.y - next.y);
        int feeders = tributaries.get(id, this::incoming).length;
        // Steep non-desert/non-steppe mountain valleys & convergent gorges focus runoff over bedrock into roaring streams.
        if (drop >= 6 && a.climate != 5 && a.climate != 26 && a.climate != 17) {
            double gorge = Field.smooth(Field.clamp((drop - 5.0) / 10.0, 0.0, 1.0));
            climateBase = Field.lerp(climateBase, 1.32, gorge * 0.78);
            regionalShift *= (1.0 - 0.72 * gorge);
        }
        if (feeders >= 2) regionalShift *= 0.32;
        else if (lake) regionalShift *= 0.50;
        else if (next.key != id && outlet(next.key).key == next.key) regionalShift *= 0.45;
        return Math.max(1.25, climateBase + regionalShift);
    }

    private Edge[] reachEdges(long id) {
        Node a = node(id), b = outlet(id);
        if (a.y <= SEA) return EMPTY_EDGES;
        boolean lake = a.key == b.key;
        double flow = discharge(id);
        double threshold = streamThreshold(id, a, lake);
        double oasisChance = (a.climate == 5 || a.climate == 26) ? .24 : .35;
        if (flow < threshold && (!lake || basin(id).escape.key != id ||
            Field.unit(seed + 2111, Field.x(id), Field.z(id)) > oasisChance)) return EMPTY_EDGES;
        // Width is a half-width. Headwaters have stepping stones; accumulated main stems grow into mighty rivers.
        double width = flow < 4 ? Math.max(1.2, 1.2 + .40 * (flow - 1.25))
            : Math.min(34, 4.4 + 1.65 * Math.pow(flow - 4, .78));
        int cx = Field.x(id), cz = Field.z(id);
        double bendAmp = Math.min(25.0, 13.5 + width * 0.65);
        double bend = (Field.unit(seed + 811, cx, cz) - .5) * bendAmp;
        double sBend = (Field.unit(seed + 823, cx, cz) - .5) * Math.min(16.0, 4.8 + width * 0.58);
        double dropT = 0.34 + 0.32 * Field.unit(seed + 857, cx, cz);
        if (lake) {
            Basin basin = basin(id);
            Edge lakeEdge = new Edge(a, a, id, basin.stage, basin.stage, flow, lakeRadius(a, flow), 0, 0, -1, basin.shape, false);
            if (basin.escape.key != id) {
                return new Edge[] {
                    lakeEdge,
                    new Edge(a, basin.saddle, id, basin.stage, basin.stage, flow, width, bend * .32, sBend * .25, -1, null, true),
                    new Edge(basin.saddle, basin.escape, id, basin.stage, Math.max(SEA, basin.escape.y - 1), flow, width, -bend * .40, -sBend * .35, dropT, null, false)
                };
            }
            return new Edge[] { lakeEdge };
        }
        boolean mouth = b.y <= SEA || outlet(b.key).key == b.key;
        int end = mouth && b.y > SEA ? basin(b.key).stage : Math.max(SEA, b.y - 1);
        int upstream = backwaterStage(id), downstream = backwaterStage(b.key);
        if (downstream != Integer.MIN_VALUE) end = downstream;
        int start = upstream == Integer.MIN_VALUE ? a.y - 1 : upstream;
        return new Edge[] {
            new Edge(a, b, id, Math.max(start, end), end, flow, width, bend, sBend, dropT, null,
                (mouth || downstream != Integer.MIN_VALUE) && start - end <= 8)
        };
    }

    private Edge[] neighborhood(long key) {
        int cx = Field.x(key), cz = Field.z(key);
        int baseX = cx * CELL, baseZ = cz * CELL;
        List<Edge> edges = null;
        for (int i = -8; i <= 8; i++) for (int j = -8; j <= 8; j++) {
            long id = Field.key(cx + i, cz + j);
            if ((Math.abs(i) > 4 || Math.abs(j) > 4) && !broadBasinCandidate(id)) continue;
            if ((Math.abs(i) > 2 || Math.abs(j) > 2) && outlet(id).key != id) continue;
            for (Edge edge : reaches.get(id, this::reachEdges)) {
                if (edge.near(baseX, baseZ, CELL - 1)) {
                    if (edges == null) edges = new ArrayList<>(8);
                    edges.add(edge);
                }
            }
        }
        return edges == null ? EMPTY_EDGES : edges.toArray(Edge[]::new);
    }

    private Edge[] chunkEdges(long key) {
        int x = Field.x(key) * 16, z = Field.z(key) * 16;
        Edge[] nearby = neighborhoods.get(cell(x, z), this::neighborhood);
        if (nearby.length == 0) return EMPTY_EDGES;
        int count = 0;
        for (Edge e : nearby) if (e.near(x, z, 15)) count++;
        if (count == 0) return EMPTY_EDGES;
        if (count == nearby.length) return nearby;
        Edge[] filtered = new Edge[count];
        int idx = 0;
        for (Edge e : nearby) if (e.near(x, z, 15)) filtered[idx++] = e;
        return filtered;
    }

    private Edge[] edgesForChunk(int cx, int cz) {
        long chunkKey = Field.key(cx, cz);
        ChunkSlot slot = recentChunk.get();
        if (slot != null && slot.key == chunkKey) return slot.edges;
        Edge[] edges = chunks.get(chunkKey, this::chunkEdges);
        recentChunk.set(new ChunkSlot(chunkKey, edges));
        return edges;
    }

    public Water sample(int x, int z, int ground) {
        Edge[] edges = edgesForChunk(x >> 4, z >> 4);
        if (edges.length == 0) return DRY;

        Water best = DRY;
        double bestWeight = -1;
        Edge feeder = null;
        double feederWeight = 0;
        for (Edge edge : edges) {
            Node a = edge.a;
            double width = edge.width;
            double ux = edge.ux, uz = edge.uz;
            double distance;
            double maxDepth;
            double bowl = 1, shoulder = 0, shoal = 0;
            boolean riffle = false;
            FlowRegime regime = FlowRegime.STILL;
            double turbulence = 0.0;
            double t = 0, runNoise = 0.5;

            if (edge.basin) {
                // Lake waterline is constant; skip noise & distance work when ground is outside the basin band.
                if (ground > edge.startLevel + 3 || (width >= 180 && ground < edge.startLevel - 6)) continue;
                double rx = x - a.x, rz = z - a.z;
                if (rx * rx + rz * rz > edge.maxDistSq) continue;
                LakeShape shape = edge.lake;
                double along = rx * shape.axisX + rz * shape.axisZ;
                double across = rz * shape.axisX - rx * shape.axisZ;
                // Bend the long axis and give the two banks different submarine slopes.
                double arc = shape.curve * Math.min(1, along * along / (width * width)) * width;
                double scaledAcross = (across - arc) * shape.invBreadth;
                distance = Math.sqrt(along * along + scaledAcross * scaledAcross);
                width *= .85 + .32 * Field.noise(seed + 41, x, z, Math.max(12, width * .52));
                maxDepth = (shape.depth + Math.max(0, width - 65) * .07) * (1 + .55 * Field.clamp(across / width, -1, 1));
                // Sheltered coves have a shallow littoral shelf; exposed shores drop off sooner.
                double shelter = Field.noise(seed + 1021, x, z, Math.max(18, width * .78));
                bowl = .62 + .86 * shelter;
                if (width > 30 && distance > width * .45)
                    width *= 1 - .28 * Field.smooth(Field.clamp((shelter - .52) / .31, 0, 1));
                // A shoulder of the original terrain can survive inundation as an off-centre islet.
                if (edge.width >= 42 && shape.curve > .06 && ground >= edge.startLevel - 1) {
                    double u = (along / edge.width + .34) / .24;
                    double v = (scaledAcross / edge.width - .27) / .18;
                    shoal = Field.smooth(Field.clamp(1 - u * u - v * v + (shelter - .5) * .35, 0, 1));
                }
            } else {
                t = Field.clamp(((x - a.x) * edge.vx + (z - a.z) * edge.vz) * edge.invLenSq, 0, 1);
                double bend4 = 4 * t * (1 - t);
                double sWave = 2.6 * bend4 * (1 - 2 * t);
                double offset = bend4 * edge.bend + sWave * edge.sBend;
                double nearX = a.x + t * edge.vx - uz * offset;
                double nearZ = a.z + t * edge.vz + ux * offset;
                double rx = x - nearX, rz = z - nearZ;
                double distSq = rx * rx + rz * rz;
                if (distSq > edge.maxDistSq) continue;
                distance = Math.sqrt(distSq);
                maxDepth = edge.flow < 4 ? 1.05 + width * .25 : Math.min(12, 2.8 + width * .32);
                double side = Field.clamp((-rx * uz + rz * ux) / width, -1, 1);
                double bendSide = Field.clamp((edge.bend * bend4 + edge.sBend * sWave) / 6.5, -1, 1) * side;
                // A bend scours the outside bank and deposits a low gravel/sand point bar on the inside.
                shoulder = Field.clamp(-bendSide * 2.6, 0, 1);
                maxDepth *= 1 + .76 * bendSide;
                double run = Field.noise(seed + 1907, x, z, 15);
                runNoise = run;
                width *= (0.89 + 0.22 * run) * (1 + .08 * (run - .5) * bend4);

                // Dramatic waterfall lips, deep carved plunge pools, raging rapids, cascades, and smooth glides.
                boolean inWaterfall = false, inPlungePool = false;
                if (edge.hasWaterfall) {
                    double dt = t - edge.dropT;
                    if (Math.abs(dt) <= 0.042) {
                        inWaterfall = true;
                        regime = FlowRegime.WATERFALL;
                        riffle = true;
                        turbulence = 1.0;
                    } else if (dt > 0.042 && dt <= 0.21) {
                        inPlungePool = true;
                        double u = Field.clamp((dt - 0.042) / 0.168, 0.0, 1.0);
                        double poolShape = 4.0 * u * (1.0 - u);
                        width *= 1.0 + 0.48 * poolShape;
                        maxDepth += (3.2 + Math.min(4.8, edge.fall * 0.34)) * poolShape;
                        regime = FlowRegime.PLUNGE_POOL;
                        riffle = true;
                        turbulence = 0.72 + 0.28 * poolShape;
                    }
                }
                if (!inWaterfall && !inPlungePool) {
                    double rapidEnergy = edge.slope * 18.0 + Math.min(1.0, edge.flow / 14.0) * 0.35;
                    if (edge.backwater || (edge.slope < 0.008 && edge.flow < 8)) {
                        regime = FlowRegime.TRANQUIL;
                        riffle = false;
                        turbulence = 0.08 * run;
                    } else if (edge.slope >= 0.085 && edge.fall >= 3) {
                        regime = FlowRegime.CASCADE;
                        riffle = run > 0.28;
                        turbulence = Field.clamp(0.68 + 0.32 * run, 0.0, 1.0);
                    } else if ((edge.slope >= 0.026 || (edge.slope >= 0.015 && edge.flow >= 9)) && run > 0.34) {
                        regime = FlowRegime.RAPIDS;
                        riffle = true;
                        turbulence = Field.clamp(0.48 + 0.45 * rapidEnergy * run, 0.42, 1.0);
                    } else {
                        regime = FlowRegime.GLIDE;
                        riffle = edge.slope > 0.024 && run > 0.54;
                        turbulence = Field.clamp(0.14 + 0.26 * rapidEnergy, 0.0, 0.48);
                    }
                    maxDepth *= .68 + .74 * (1 - run);
                }
                double dsWave = 10.4 * (1 - 6 * t + 6 * t * t);
                double tangent = (4 * (1 - 2 * t) * edge.bend + dsWave * edge.sBend) * edge.invLength;
                double invNorm = 1.0 / Math.sqrt(1 + tangent * tangent);
                double tx = (ux - uz * tangent) * invNorm;
                uz = (uz + ux * tangent) * invNorm;
                ux = tx;
            }

            double weight = 1 - distance / width;
            double minWeight = (!edge.basin && ground > edge.endLevel + 3 && width >= 4.5) ? -.75 : -.50;
            if (weight <= minWeight) continue;
            int level;
            if (edge.basin) {
                level = edge.startLevel;
            } else {
                // Organic curved riffle contour so 1-block elevation drops curve naturally across the channel instead of ruler-straight bars.
                double tStage = Field.clamp(t + (runNoise - 0.5) * 0.075, 0.0, 1.0);
                double stagePosition = edge.backwater ? Math.min(1, t * 1.9) : tStage;
                if (edge.hasWaterfall) {
                    // Sheer cliff waterfall drop into a level plunge pool, or twin-tier mountain cascade.
                    if (edge.secondDrop) {
                        int mid = (edge.startLevel + edge.endLevel) / 2;
                        double t1 = Math.max(0.22, edge.dropT - 0.16);
                        double t2 = Math.min(0.78, edge.dropT + 0.16);
                        if (tStage < t1) level = (int) Math.round(Field.lerp(edge.startLevel, edge.startLevel - 1, tStage / t1));
                        else if (tStage < t2) level = (int) Math.round(Field.lerp(mid, mid - 1, (tStage - t1) / (t2 - t1)));
                        else level = edge.endLevel;
                    } else {
                        if (tStage < edge.dropT - 0.025) {
                            level = (int) Math.round(Field.lerp(edge.startLevel, Math.max(edge.endLevel + 2, edge.startLevel - 1),
                                tStage / Math.max(0.05, edge.dropT - 0.025)));
                        } else if (tStage <= edge.dropT + 0.025) {
                            double frac = (tStage - (edge.dropT - 0.025)) / 0.05;
                            level = (int) Math.round(Field.lerp(edge.startLevel, edge.endLevel, frac));
                        } else {
                            level = edge.endLevel;
                        }
                    }
                } else {
                    level = (int) Math.round(Field.lerp(edge.startLevel, edge.endLevel, stagePosition));
                    // Steep streams below waterfall drop height descend in lively rocky ledges.
                    if (edge.flow < 10 && edge.slope > .12 && edge.fall >= 4 && edge.fall <= edge.length * .7) {
                        int steps = Math.max(2, (edge.fall + 1) / 2);
                        level = edge.startLevel - (int) Math.round(edge.fall * Math.floor(tStage * steps) / steps);
                    }
                }
                if (!edge.backwater || level - ground > 2) level = Math.min(ground, level);
            }
            int depth = Math.max(1, (int) Math.ceil((edge.basin ? Math.pow(Math.max(0, weight), bowl) : weight) * maxDepth));
            if (!edge.basin && a.key == edge.reach && weight > feederWeight) {
                feeder = edge;
                feederWeight = weight;
            }
            // A tributary entering standing water adopts the lake's common surface and loses its current.
            double priority = weight + (edge.basin && weight > 0 ? 2 : 0);
            if (priority > bestWeight || (priority == bestWeight && Long.compare(edge.reach, best.reach) < 0)) {
                bestWeight = priority;
                double baseSpeed = switch (regime) {
                    case STILL -> 0.0;
                    case TRANQUIL -> 0.042;
                    case GLIDE -> edge.flow >= 4 ? 0.092 : 0.058;
                    case RAPIDS -> edge.flow >= 4 ? 0.165 : 0.118;
                    case CASCADE -> 0.195;
                    case WATERFALL -> 0.235;
                    case PLUNGE_POOL -> 0.115;
                };
                double speed = edge.basin ? 0 : baseSpeed * (1 + Math.min(.75, 2.4 * edge.slope))
                    * (.28 + .72 * Math.max(0, weight)) * (1 - .44 * shoulder);
                int bed = weight <= 0 ? Math.max(level, (int) Math.round(Field.lerp(level + 1, ground - 1, Field.smooth(-weight / Math.abs(minWeight)))))
                    : edge.basin ? Math.min(ground - 1, level - depth) : level - depth;
                // Weathered V-shaped valley walls open out smoothly above incised mountain rivers and rock spurs.
                if (!edge.basin && weight <= 0 && ground > level + 3 && width >= 4.5) {
                    double bank = Field.clamp(-weight / Math.abs(minWeight), 0, 1);
                    bed = (int) Math.round(Field.lerp(level + 1, ground, bank * bank * (2 - bank)));
                }
                // Wide alluvial rivers naturally form occasional braided mid-channel gravel/shingle bars.
                if (!edge.basin && !edge.hasWaterfall && edge.width >= 10.5 && edge.slope < 0.025
                    && ground - level < 10 && weight > 0.28 && weight < 0.80) {
                    double bar = Field.noise(seed + 1951, x, z, Math.max(14, edge.width * 0.85));
                    if (bar > 0.78) {
                        double barHeight = Field.smooth(Field.clamp((bar - 0.78) / 0.14, 0, 1));
                        bed = (int) Math.round(Field.lerp(bed, level + 1, barHeight));
                    }
                }
                if (shoal > 0 && weight > 0) bed = (int) Math.round(Field.lerp(bed, level + 2, shoal));
                best = new Water(edge.basin ? Kind.LAKE : edge.flow >= 4 ? Kind.RIVER : Kind.STREAM,
                    edge.reach, level, bed, ux, uz, width, distance, speed, riffle, false, regime, turbulence);
            }
        }
        if (best.kind == Kind.LAKE && best.wet() && feeder != null && feeder.b.key == best.reach) {
            double shore = Field.clamp((best.distance / best.width - .45) / .45, 0, 1);
            double plume = shore * feederWeight;
            if (plume > .04) {
                int depth = best.level - best.bed;
                int deposit = (int) Math.round(Math.max(0, depth - 2) * plume);
                return new Water(Kind.LAKE, best.reach, best.level, best.bed + deposit, feeder.ux, feeder.uz,
                    best.width, best.distance, .040 * plume, false, true, FlowRegime.TRANQUIL, 0.12 * plume);
            }
        }
        return best;
    }
}
