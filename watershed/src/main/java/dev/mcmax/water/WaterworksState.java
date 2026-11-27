package dev.mcmax.water;

import java.util.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.PersistentState;

final class WaterworksState extends PersistentState {
    static final int CANAL_WATER = 1 << 8;
    private static final int Y_OFFSET = 2048;
    static final Type<WaterworksState> TYPE = new Type<>(WaterworksState::new, WaterworksState::read, null);

    final Map<Long, Hydraulics.Dam> dams = new HashMap<>();
    final Map<Long, Integer> cuts = new HashMap<>();
    // Built artificial channels & elevated aqueducts: column -> packed(floorY, rimY).
    final Map<Long, Integer> conduits = new HashMap<>();
    final Map<Long, Integer> mouthMasks = new HashMap<>();
    // Original and last applied water units are paired so removing a dam can restore that block.
    final Map<Long, Integer> managed = new HashMap<>();
    final Map<Long, Integer> sleepingEdges = new HashMap<>();
    final Map<Long, Integer> advancedIce = new HashMap<>();
    final Set<Long> protectedIce = new HashSet<>();

    static int packConduit(int floor, int rim) {
        return ((floor + Y_OFFSET) & 0xFFF) | (((rim + Y_OFFSET) & 0xFFF) << 12);
    }

    static int conduitFloor(int packed) {
        return (packed & 0xFFF) - Y_OFFSET;
    }

    static int conduitRim(int packed) {
        return ((packed >>> 12) & 0xFFF) - Y_OFFSET;
    }

    Map<Long, Hydraulics.Conduit> unpackedConduits() {
        if (conduits.isEmpty()) return Map.of();
        Map<Long, Hydraulics.Conduit> out = new HashMap<>(conduits.size());
        for (var e : conduits.entrySet()) {
            int p = e.getValue();
            out.put(e.getKey(), new Hydraulics.Conduit(conduitFloor(p), conduitRim(p)));
        }
        return out;
    }

    @Override public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup registries) {
        long[] saved = new long[dams.size() * 5];
        int i = 0;
        for (var d : dams.values()) {
            saved[i++] = d.position();
            saved[i++] = d.reach();
            saved[i++] = d.base();
            saved[i++] = d.crest();
            saved[i++] = d.builtAt();
        }
        n.putLongArray("dams_v2", saved);
        n.putLongArray("cuts", pairs(cuts));
        n.putLongArray("conduits", pairs(conduits));
        n.putLongArray("mouth_masks", pairs(mouthMasks));
        n.putLongArray("managed", pairs(managed));
        n.putLongArray("sleeping_edges", pairs(sleepingEdges));
        n.putLongArray("ice_margins", pairs(advancedIce));
        n.putLongArray("ice_edits", protectedIce.stream().mapToLong(Long::longValue).toArray());
        return n;
    }

    private static long[] pairs(Map<Long, Integer> values) {
        long[] data = new long[values.size() * 2];
        int i = 0;
        for (var e : values.entrySet()) {
            data[i++] = e.getKey();
            data[i++] = e.getValue();
        }
        return data;
    }

    private static void unpack(long[] values, Map<Long, Integer> map) {
        for (int i = 0; i + 1 < values.length; i += 2) map.put(values[i], (int) values[i + 1]);
    }

    private static WaterworksState read(NbtCompound n, RegistryWrapper.WrapperLookup registries) {
        WaterworksState s = new WaterworksState();
        long[] d = n.getLongArray("dams");
        for (int i = 0; i + 3 < d.length; i += 4)
            s.dams.put(d[i], new Hydraulics.Dam(d[i + 1], Integer.MIN_VALUE, (int) d[i + 2], d[i + 3], d[i]));
        long[] next = n.getLongArray("dams_v2");
        for (int i = 0; i + 4 < next.length; i += 5)
            s.dams.put(next[i], new Hydraulics.Dam(next[i + 1], (int) next[i + 2], (int) next[i + 3], next[i + 4], next[i]));
        unpack(n.getLongArray("cuts"), s.cuts);
        unpack(n.getLongArray("conduits"), s.conduits);
        unpack(n.getLongArray("mouth_masks"), s.mouthMasks);
        unpack(n.getLongArray("managed"), s.managed);
        unpack(n.getLongArray("sleeping_edges"), s.sleepingEdges);
        unpack(n.getLongArray("ice_margins"), s.advancedIce);
        for (long col : n.getLongArray("ice_edits")) s.protectedIce.add(col);
        return s;
    }
}
