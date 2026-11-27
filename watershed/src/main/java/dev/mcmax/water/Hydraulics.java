package dev.mcmax.water;

import java.util.*;

/** Routes dams, dug canals, and elevated player-built aqueducts on the drainage graph without loading chunks. */
public final class Hydraulics {
    public record Dam(long reach, int base, int crest, long builtAt, long position) {}
    public record Diversion(long from, long to) {}
    /** Built artificial channel or aqueduct column: open floor Y and retaining wall rim Y. */
    public record Conduit(int floor, int rim) {}
    public static final int MAX_CONDUIT_WIDTH = 4;

    /** Result of a world-space 2D hydraulic dam seal survey across a river reach. */
    public record DamSeal(boolean sealed, int crest, int gapCount, int gapX, int gapY, int gapZ, int spillwayX, int spillwayZ) {
        public static final DamSeal NONE = new DamSeal(false, -1, 0, 0, 0, 0, 0, 0);
    }

    /** Block/channel query abstraction for world-space dam seal surveys. */
    public interface DamProbe {
        boolean isLoaded(int x, int z);
        boolean isChannel(int x, int z);
        int channelBed(int x, int z);
        int channelLevel(int x, int z);
        boolean blocksWater(int x, int y, int z);
    }

    /**
     * World-space 2D hydraulic seal check: supports straight, diagonal, curved, stepped, U-shaped,
     * and wing-walled dams across rivers and mountain streams without rotation aliasing.
     * Returns null if any required chunk is unloaded.
     */
    public static DamSeal surveyDamSeal(int ox, int oz, double ux, double uz, int halfSpan, DamProbe probe) {
        int r = Math.clamp(halfSpan, 10, 26);
        int size = r * 2 + 1;
        // 0 = dry bank, 1 = open channel, 2 = sealed barrier
        byte[] kind = new byte[size * size];
        int[] barrierCrest = new int[size * size];
        int[] openGapY = new int[size * size];
        double[] along = new double[size * size];

        double minAlong = Double.POSITIVE_INFINITY, maxAlong = Double.NEGATIVE_INFINITY;
        int barrierCount = 0;

        for (int gz = 0; gz < size; gz++) {
            int z = oz + gz - r;
            for (int gx = 0; gx < size; gx++) {
                int x = ox + gx - r;
                if (!probe.isLoaded(x, z)) return null;
                int idx = gz * size + gx;
                if (!probe.isChannel(x, z)) continue;

                int bed = probe.channelBed(x, z);
                int level = probe.channelLevel(x, z);
                int lowY = Math.min(bed + 1, level);
                int gapY = Integer.MIN_VALUE;
                for (int y = lowY; y <= level; y++) {
                    if (!probe.blocksWater(x, y, z)) {
                        gapY = y;
                        break;
                    }
                }
                double proj = (x - ox) * ux + (z - oz) * uz;
                along[idx] = proj;
                if (gapY != Integer.MIN_VALUE) {
                    kind[idx] = 1;
                    openGapY[idx] = gapY;
                    if (proj < minAlong) minAlong = proj;
                    if (proj > maxAlong) maxAlong = proj;
                } else {
                    kind[idx] = 2;
                    barrierCount++;
                    int top = level;
                    while (top < level + 7 && probe.blocksWater(x, top + 1, z)) top++;
                    barrierCrest[idx] = top + 1;
                }
            }
        }
        if (barrierCount < 2 || minAlong >= maxAlong - 2.0) return DamSeal.NONE;

        boolean[] visited = new boolean[size * size];
        boolean[] downstreamTarget = new boolean[size * size];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int upstreamSeeds = 0, downstreamCount = 0;
        double upstreamCut = Math.min(-1.0, minAlong + 2.5);
        double downstreamCut = Math.max(1.0, maxAlong - 2.5);

        for (int i = 0; i < kind.length; i++) {
            if (kind[i] != 1) continue;
            if (along[i] <= upstreamCut) {
                visited[i] = true;
                queue.add(i);
                upstreamSeeds++;
            } else if (along[i] >= downstreamCut) {
                downstreamTarget[i] = true;
                downstreamCount++;
            }
        }
        if (upstreamSeeds == 0 || downstreamCount == 0) return DamSeal.NONE;

        boolean reachedDownstream = false;
        int minCrest = Integer.MAX_VALUE;
        int spillwayX = ox, spillwayZ = oz;
        int sealedContacts = 0;
        final int[] DX = {1, -1, 0, 0}, DZ = {0, 0, 1, -1};

        while (!queue.isEmpty()) {
            int cur = queue.removeFirst();
            if (downstreamTarget[cur]) {
                reachedDownstream = true;
                break;
            }
            int cx = cur % size, cz = cur / size;
            for (int d = 0; d < 4; d++) {
                int nx = cx + DX[d], nz = cz + DZ[d];
                if (nx < 0 || nx >= size || nz < 0 || nz >= size) continue;
                int next = nz * size + nx;
                if (kind[next] == 1) {
                    if (!visited[next]) {
                        visited[next] = true;
                        queue.add(next);
                    }
                } else if (kind[next] == 2) {
                    sealedContacts++;
                    if (barrierCrest[next] < minCrest) {
                        minCrest = barrierCrest[next];
                        spillwayX = ox + nx - r;
                        spillwayZ = oz + nz - r;
                    }
                }
            }
        }

        if (!reachedDownstream && sealedContacts >= 2 && minCrest != Integer.MAX_VALUE) {
            return new DamSeal(true, minCrest, 0, 0, 0, 0, spillwayX, spillwayZ);
        }

        // Not yet sealed: if the player has placed a substantial dam wall, report small remaining gaps (1..3 cells)
        // flanked on opposing sides by barrier/bank blocks (including underwater breaches).
        if (barrierCount >= 3) {
            int gaps = 0, sampleX = 0, sampleY = 0, sampleZ = 0;
            for (int gz = 1; gz < size - 1; gz++) {
                for (int gx = 1; gx < size - 1; gx++) {
                    int idx = gz * size + gx;
                    if (kind[idx] != 1) continue;
                    boolean flankedEW = kind[idx - 1] != 1 && kind[idx + 1] != 1
                        && (kind[idx - 1] == 2 || kind[idx + 1] == 2)
                        && kind[idx - size] == 1 && kind[idx + size] == 1;
                    boolean flankedNS = kind[idx - size] != 1 && kind[idx + size] != 1
                        && (kind[idx - size] == 2 || kind[idx + size] == 2)
                        && kind[idx - 1] == 1 && kind[idx + 1] == 1;
                    if (!flankedEW && !flankedNS) continue;
                    gaps++;
                    if (gaps == 1) {
                        sampleX = ox + gx - r;
                        sampleY = openGapY[idx];
                        sampleZ = oz + gz - r;
                    }
                }
            }
            if (gaps >= 1 && gaps <= 3) {
                return new DamSeal(false, -1, gaps, sampleX, sampleY, sampleZ, 0, 0);
            }
        }
        return DamSeal.NONE;
    }

    /** Block-query abstraction for deterministic 1..4-block-wide trough & corner detection. */
    public interface ConduitProbe {
        boolean openForWater(int x, int y, int z);
        boolean blocksWater(int x, int y, int z);
        boolean isChannelOrWater(int x, int y, int z);
        boolean isOpenSkyOrCulvert(int x, int y, int z);
        boolean hasNearbyConduit(int x, int y, int z);
    }

    /**
     * Detects a player-built walled artificial channel or elevated aqueduct trough (1 to 4 blocks wide,
     * including straight spans, dead-ends, 90-degree bends, and T-junctions) near `refY`.
     * Rejects un-walled floors, wide room interiors (> 4 blocks wide), and natural underground caves.
     */
    public static Conduit detectConduit(int x, int z, int refY, int groundY, int minY, int maxY, ConduitProbe probe) {
        for (int dy = 0; dy <= 3; dy++) {
            for (int sign : dy == 0 ? new int[]{0} : new int[]{1, -1}) {
                int y = refY + dy * sign;
                if (y < minY || y > maxY) continue;
                if (!probe.openForWater(x, y, z) || !probe.blocksWater(x, y - 1, z)) continue;

                // Prevent natural underground cave passages from registering as player aqueducts.
                if (y <= groundY && !probe.isOpenSkyOrCulvert(x, y, z) && !probe.hasNearbyConduit(x, y, z)) continue;

                int west = scanWallDistance(probe, x, y, z, -1, 0, MAX_CONDUIT_WIDTH);
                int east = scanWallDistance(probe, x, y, z, 1, 0, MAX_CONDUIT_WIDTH);
                int north = scanWallDistance(probe, x, y, z, 0, -1, MAX_CONDUIT_WIDTH);
                int south = scanWallDistance(probe, x, y, z, 0, 1, MAX_CONDUIT_WIDTH);

                boolean boundedEW = west > 0 && east > 0 && (west + east - 1) <= MAX_CONDUIT_WIDTH;
                boolean boundedNS = north > 0 && south > 0 && (north + south - 1) <= MAX_CONDUIT_WIDTH;
                boolean valid = boundedEW || boundedNS;

                if (!valid) {
                    // Check for a 90-degree bend or T-junction of a 1..4-wide channel:
                    // no un-walled drop-offs (-1), at least 2 walls within MAX_CONDUIT_WIDTH,
                    // and every non-walled cardinal arm connects to an existing channel or water intake within MAX_CONDUIT_WIDTH.
                    if (west >= 0 && east >= 0 && north >= 0 && south >= 0) {
                        int walls = (west > 0 ? 1 : 0) + (east > 0 ? 1 : 0) + (north > 0 ? 1 : 0) + (south > 0 ? 1 : 0);
                        if (walls >= 2) {
                            boolean linksOk = (west > 0 || armLinksToChannel(probe, x, y, z, -1, 0, MAX_CONDUIT_WIDTH))
                                && (east > 0 || armLinksToChannel(probe, x, y, z, 1, 0, MAX_CONDUIT_WIDTH))
                                && (north > 0 || armLinksToChannel(probe, x, y, z, 0, -1, MAX_CONDUIT_WIDTH))
                                && (south > 0 || armLinksToChannel(probe, x, y, z, 0, 1, MAX_CONDUIT_WIDTH));
                            valid = linksOk;
                        }
                    }
                }
                if (!valid) continue;

                int rim = y + 3;
                if (west > 0) rim = Math.min(rim, wallTop(probe, x - west, y, z, rim));
                if (east > 0) rim = Math.min(rim, wallTop(probe, x + east, y, z, rim));
                if (north > 0) rim = Math.min(rim, wallTop(probe, x, y, z - north, rim));
                if (south > 0) rim = Math.min(rim, wallTop(probe, x, y, z + south, rim));
                return new Conduit(y, Math.max(y, rim));
            }
        }
        return null;
    }

    /**
     * Returns step distance (1..maxSteps) to a retaining wall along (dx, dz),
     * 0 if open floored space continues past maxSteps, or -1 if an un-walled drop-off/obstruction is hit.
     */
    private static int scanWallDistance(ConduitProbe probe, int x, int y, int z, int dx, int dz, int maxSteps) {
        for (int step = 1; step <= maxSteps; step++) {
            int wx = x + dx * step, wz = z + dz * step;
            if (probe.blocksWater(wx, y, wz)) return step;
            if (!probe.openForWater(wx, y, wz) || !probe.blocksWater(wx, y - 1, wz)) return -1;
        }
        return 0;
    }

    private static boolean armLinksToChannel(ConduitProbe probe, int x, int y, int z, int dx, int dz, int maxSteps) {
        for (int step = 1; step <= maxSteps; step++) {
            if (probe.isChannelOrWater(x + dx * step, y, z + dz * step)) return true;
        }
        return false;
    }

    private static int wallTop(ConduitProbe probe, int wx, int baseY, int wz, int maxRim) {
        int top = baseY;
        while (top < maxRim && probe.blocksWater(wx, top + 1, wz)) top++;
        return top;
    }
    public record CanalPlan(List<Diversion> diversions, Map<Long, Integer> levels) {
        public static final CanalPlan EMPTY = new CanalPlan(List.of(), Map.of());
    }
    public record Gate(Dam dam, boolean filling) {}
    public record Solution(Map<Long, Double> flowChange, Map<Long, Integer> pools, Map<Long, Gate> gates, List<Diversion> canals) {
        public static final Solution EMPTY = new Solution(Map.of(), Map.of(), Map.of(), List.of());
        public boolean near(long cell) {
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                long key = Field.key(Field.x(cell) + i, Field.z(cell) + j);
                if (flowChange.containsKey(key) || pools.containsKey(key)) return true;
            }
            return false;
        }
    }
    private record Mouth(long reach, int level) {}
    private record Front(long column, Mouth inlet, int head) {}
    private static final Comparator<Mouth> BY_HEAD = Comparator.comparingInt(Mouth::level).thenComparingLong(Mouth::reach);
    static final int[] EAST = {1, -1, 0, 0, 0}, SOUTH = {0, 0, 1, -1, 0};

    public static List<Diversion> canals(RiverNetwork network, Map<Long, Integer> cuts) {
        return surveyCanals(network, cuts).diversions();
    }

    public static CanalPlan surveyCanals(RiverNetwork network, Map<Long, Integer> cuts) {
        return surveyCanals(network, cuts, Map.of(), Map.of(), Map.of());
    }

    static CanalPlan surveyCanals(RiverNetwork network, Map<Long, Integer> cuts, Map<Long, Integer> mouthMasks) {
        return surveyCanals(network, cuts, Map.of(), mouthMasks, Map.of());
    }

    static RiverNetwork.Water supply(RiverNetwork network, int x, int z) {
        return supply(network, x, z, Map.of());
    }

    static RiverNetwork.Water supply(RiverNetwork network, int x, int z, Map<Long, Integer> pools) {
        int y = network.terrainAt(x, z).y();
        if (y <= RiverNetwork.SEA) return new RiverNetwork.Water(RiverNetwork.Kind.LAKE, RiverNetwork.cell(x, z),
            RiverNetwork.SEA, Math.min(y, RiverNetwork.SEA - 1), 0, 0, 0, 0);
        var natural = network.sample(x, z, y);
        if (!pools.isEmpty()) {
            long reach = natural.kind() != RiverNetwork.Kind.DRY ? natural.reach() : RiverNetwork.cell(x, z);
            Integer pool = pools.get(reach);
            if (pool != null) {
                int capped = natural.wet() ? Math.min(natural.level() + 8, pool) : pool;
                if (natural.wet() && capped > natural.level()) {
                    return new RiverNetwork.Water(natural.kind(), natural.reach(), capped, natural.bed(),
                        natural.dx(), natural.dz(), natural.width(), natural.distance(),
                        natural.current(), natural.riffle(), natural.inletFan(),
                        natural.regime(), natural.turbulence());
                }
                if (!natural.wet() && capped >= y - 1) {
                    return new RiverNetwork.Water(RiverNetwork.Kind.LAKE, reach, capped, y - 1, 0, 0, 1, 0);
                }
            }
        }
        return natural;
    }

    /**
     * Surveys both excavated surface canals (`cuts`) and walled artificial channels/aqueducts (`conduits`),
     * optionally tapping elevated dam reservoirs (`reservoirPools`).
     * Elevated aqueducts preserve their hydraulic head using their wall rim height across valleys.
     */
    public static CanalPlan surveyCanals(RiverNetwork network, Map<Long, Integer> cuts, Map<Long, Conduit> conduits,
                                         Map<Long, Integer> mouthMasks, Map<Long, Integer> reservoirPools) {
        if (cuts.isEmpty() && conduits.isEmpty()) return CanalPlan.EMPTY;
        Set<Long> allCols = new LinkedHashSet<>(cuts.size() + conduits.size());
        allCols.addAll(cuts.keySet());
        allCols.addAll(conduits.keySet());

        Map<Long, RiverNetwork.Water> water = new HashMap<>();
        Map<Long, List<Mouth>> contacts = new HashMap<>();
        Map<Long, Integer> floors = new HashMap<>(allCols.size());
        Map<Long, Integer> banks = new HashMap<>(allCols.size());
        Queue<Front> frontier = new PriorityQueue<>(Comparator.comparingInt(Front::head).reversed()
            .thenComparing(Front::inlet, BY_HEAD.reversed())
            .thenComparingLong(Front::column));

        for (long col : allCols) {
            int cx = Field.x(col), cz = Field.z(col);
            Integer cutFloor = cuts.get(col);
            Conduit conduit = conduits.get(col);
            int floor, bank;
            if (conduit != null && cutFloor != null) {
                int terrainY = network.terrainAt(cx, cz).y();
                if (conduit.floor() > terrainY) {
                    floor = conduit.floor();
                    bank = conduit.rim();
                } else {
                    floor = Math.min(cutFloor, conduit.floor());
                    bank = Math.max(Math.max(floor, Math.max(RiverNetwork.SEA, terrainY)), conduit.rim());
                }
            } else if (conduit != null) {
                floor = conduit.floor();
                bank = conduit.rim();
            } else {
                floor = cutFloor;
                bank = Math.max(floor, Math.max(RiverNetwork.SEA, network.terrainAt(cx, cz).y()));
            }
            floors.put(col, floor);
            banks.put(col, bank);

            List<Mouth> mouths = new ArrayList<>(2);
            Mouth highest = null;
            int mask = mouthMasks.getOrDefault(col, 31);
            int channelNeighbors = 0;
            boolean hasEast = false, hasWest = false, hasSouth = false, hasNorth = false;
            if (conduit != null) {
                hasEast = allCols.contains(Field.key(cx + 1, cz));
                hasWest = allCols.contains(Field.key(cx - 1, cz));
                hasSouth = allCols.contains(Field.key(cx, cz + 1));
                hasNorth = allCols.contains(Field.key(cx, cz - 1));
                channelNeighbors = (hasEast ? 1 : 0) + (hasWest ? 1 : 0) + (hasSouth ? 1 : 0) + (hasNorth ? 1 : 0);
            }
            boolean straightBridge = (hasEast && hasWest) || (hasNorth && hasSouth);
            boolean terminalSpout = conduit != null && (channelNeighbors <= 1 || !straightBridge);
            for (int d = 0; d < 5; d++) {
                if ((mask & (1 << d)) == 0) continue;
                int x = cx + EAST[d], z = cz + SOUTH[d];
                var w = water.computeIfAbsent(Field.key(x, z), k -> supply(network, x, z, reservoirPools));
                if (!w.wet()) continue;
                // A mid-span elevated aqueduct bridge carries water over lower rivers without leaking through its floor.
                if (conduit != null && !terminalSpout && w.level() < floor - 3) continue;
                var mouth = new Mouth(w.reach(), w.level());
                mouths.add(mouth);
                if (floor <= mouth.level && (highest == null || BY_HEAD.compare(mouth, highest) > 0)) {
                    highest = mouth;
                }
            }
            if (!mouths.isEmpty()) contacts.put(col, mouths);
            if (highest != null) frontier.add(new Front(col, highest, Math.min(bank, highest.level)));
        }

        // Flood only connected channels/aqueducts below each inlet's waterline.
        // Aqueducts carry head across lower valleys bounded by their wall rim; drops over sills/waterfalls lose head.
        Map<Long, Integer> levels = new LinkedHashMap<>();
        Map<Long, Mouth> destinations = new HashMap<>();
        while (!frontier.isEmpty()) {
            Front front = frontier.remove();
            if (levels.putIfAbsent(front.column, front.head) != null) continue;
            Mouth inlet = front.inlet;
            for (Mouth outlet : contacts.getOrDefault(front.column, List.of())) {
                if (outlet.level > front.head || outlet.level >= inlet.level || inlet.reach == outlet.reach
                    || network.node(inlet.reach).potential() <= network.node(outlet.reach).potential()
                    || network.receiver(inlet.reach).key() == outlet.reach) continue;
                destinations.merge(inlet.reach, outlet, (a, b) -> BY_HEAD.compare(a, b) <= 0 ? a : b);
            }
            int fx = Field.x(front.column), fz = Field.z(front.column);
            for (int d = 0; d < 4; d++) {
                long next = Field.key(fx + EAST[d], fz + SOUTH[d]);
                Integer nextFloor = floors.get(next);
                if (nextFloor != null && nextFloor <= front.head && !levels.containsKey(next)) {
                    frontier.add(new Front(next, inlet, Math.min(front.head, banks.get(next))));
                }
            }
        }
        var diversions = destinations.entrySet().stream()
            .map(e -> new Diversion(e.getKey(), e.getValue().reach))
            .sorted(Comparator.comparingLong(Diversion::from).thenComparingLong(Diversion::to))
            .toList();
        return new CanalPlan(diversions, Collections.unmodifiableMap(levels));
    }

    public static Solution route(RiverNetwork net, Collection<Dam> dams, List<Diversion> canals, long time) {
        Map<Long, Dam> barriers = new HashMap<>();
        for (Dam d : dams) barriers.merge(d.reach, d, (a, b) -> a.crest >= b.crest ? a : b);
        Map<Long, Long> channels = new HashMap<>();
        for (Diversion d : canals) channels.putIfAbsent(d.from, d.to);
        Set<Long> changed = new HashSet<>(barriers.keySet());
        changed.addAll(channels.keySet());
        List<Long> ordered = new ArrayList<>(changed);
        ordered.sort(Comparator.<Long>comparingDouble(k -> net.node(k).potential()).reversed().thenComparingLong(k -> k));
        Map<Long, Double> delta = new HashMap<>();
        Map<Long, Integer> pools = new HashMap<>();
        Map<Long, Gate> gates = new HashMap<>();
        for (long k : ordered) {
            double supply = Math.max(0, net.discharge(k) + delta.getOrDefault(k, 0.));
            var node = net.node(k);
            double passed = supply;
            Dam dam = barriers.get(k);
            if (dam != null) {
                int base = dam.base == Integer.MIN_VALUE ? node.y() - 1 : dam.base;
                int rise = Math.max(1, dam.crest - base);
                // Reservoir storage scales with valley width/supply (~9-13s per vertical block of rise).
                double storageDivisor = 140.0 + 160.0 * Math.max(0.5, supply);
                double stored = Math.min(rise, Math.max(0, time - dam.builtAt) * Math.max(0.5, supply) / storageDivisor);
                if (stored < rise) {
                    // Downstream discharge falls rapidly once the dam seals.
                    double impounded = Field.clamp((time - dam.builtAt + 1) / 60.0, 0, 1);
                    passed = supply * (1 - impounded);
                }
                gates.put(k, new Gate(dam, stored < rise));
                int head = (int) Math.floor(base + stored);
                ArrayDeque<Long> upstream = new ArrayDeque<>();
                upstream.add(k);
                while (!upstream.isEmpty()) {
                    long reach = upstream.removeFirst();
                    if (pools.getOrDefault(reach, Integer.MIN_VALUE) >= head) continue;
                    pools.put(reach, head);
                    for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                        if (i == 0 && j == 0) continue;
                        long n = Field.key(Field.x(reach) + i, Field.z(reach) + j);
                        if (net.node(n).y() - 1 <= head && net.outlet(n).key() == reach) upstream.add(n);
                    }
                }
            }
            long natural = net.receiver(k).key();
            long dest = channels.getOrDefault(k, natural);
            if (dest != natural) {
                double diverted = Math.min(2.5, passed * .40);
                if (natural != k) propagate(net, delta, natural, passed - supply - diverted);
                propagate(net, delta, dest, diverted);
            } else if (natural != k && passed != supply) propagate(net, delta, natural, passed - supply);
        }
        delta.entrySet().removeIf(e -> Math.abs(e.getValue()) < 1e-7);
        return new Solution(Map.copyOf(delta), Map.copyOf(pools), Map.copyOf(gates), List.copyOf(canals));
    }

    private static void propagate(RiverNetwork net, Map<Long, Double> delta, long reach, double flow) {
        if (flow == 0) return;
        while (true) {
            delta.merge(reach, flow, Double::sum);
            long next = net.receiver(reach).key();
            if (next == reach) return;
            reach = next;
        }
    }

    private Hydraulics() {}
}
