package dev.mcmax.water;

import java.util.concurrent.locks.StampedLock;
import java.util.function.LongFunction;

/**
 * A bounded, striped 4-way set-associative cache keyed by primitive longs.
 * Cache hits use lock-free optimistic reads with zero Long boxing; slow terrain
 * inference always executes outside every stripe lock.
 */
public final class TileCache<T> {
    private static final int STRIPES = 32;
    private static final int STRIPE_MASK = STRIPES - 1;
    private static final int WAYS = 4;

    private final int setMask;
    private final long[] keys;
    private final Object[] values;
    private final byte[] clock;
    private final StampedLock[] locks;

    public TileCache(int capacity) {
        // Maintain ~0.75 effective load factor headroom so 4-way set-associative conflict misses stay minimal.
        int targetSlots = Math.max(STRIPES * WAYS, (capacity * 4 + 2) / 3);
        int sets = Integer.highestOneBit(Math.max(STRIPES, (targetSlots + WAYS - 1) / WAYS));
        if (sets * WAYS < targetSlots) sets <<= 1;
        this.setMask = sets - 1;
        this.keys = new long[sets * WAYS];
        this.values = new Object[sets * WAYS];
        this.clock = new byte[sets];
        this.locks = new StampedLock[STRIPES];
        for (int i = 0; i < STRIPES; i++) this.locks[i] = new StampedLock();
    }

    private static int mix(long key) {
        long h = key * 0x9e3779b97f4a7c15L;
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        return (int) (h ^ (h >>> 27));
    }

    @SuppressWarnings("unchecked")
    private T readLocked(StampedLock lock, int base, long key) {
        long stamp = lock.readLock();
        try {
            for (int i = 0; i < WAYS; i++) {
                int slot = base + i;
                Object v = values[slot];
                if (v != null && keys[slot] == key) return (T) v;
            }
            return null;
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @SuppressWarnings("unchecked")
    public T get(long key, LongFunction<T> make) {
        int set = mix(key) & setMask;
        int base = set << 2;
        StampedLock lock = locks[set & STRIPE_MASK];

        long stamp = lock.tryOptimisticRead();
        if (stamp != 0L) {
            Object found = null;
            for (int i = 0; i < WAYS; i++) {
                int slot = base + i;
                Object v = values[slot];
                if (v != null && keys[slot] == key) {
                    found = v;
                    break;
                }
            }
            if (lock.validate(stamp)) {
                if (found != null) return (T) found;
            } else {
                T hit = readLocked(lock, base, key);
                if (hit != null) return hit;
            }
        } else {
            T hit = readLocked(lock, base, key);
            if (hit != null) return hit;
        }

        T made = make.apply(key);
        if (made == null) return null;

        long ws = lock.writeLock();
        try {
            int empty = -1;
            for (int i = 0; i < WAYS; i++) {
                int slot = base + i;
                Object v = values[slot];
                if (v == null) {
                    if (empty < 0) empty = slot;
                } else if (keys[slot] == key) {
                    return (T) v;
                }
            }
            int target = empty >= 0 ? empty : base + (clock[set]++ & (WAYS - 1));
            keys[target] = key;
            values[target] = made;
            return made;
        } finally {
            lock.unlockWrite(ws);
        }
    }
}
