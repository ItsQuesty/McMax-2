package dev.mcmax.water;

/** Smooth, coordinate-addressed fields. All inputs are world coordinates. */
public final class Field {
    private Field() {}

    public static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
    public static int x(long key) { return (int) (key >> 32); }
    public static int z(long key) { return (int) key; }
    public static double unit(long seed, int x, int z) {
        long h = seed ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xc2b2ae3d27d4eb4fL);
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-53;
    }
    public static double noise(long seed, double x, double z, double scale) {
        double u = x / scale, v = z / scale;
        int i = (int) Math.floor(u), j = (int) Math.floor(v);
        double a = smooth(u - i), b = smooth(v - j);
        return lerp(lerp(unit(seed, i, j), unit(seed, i + 1, j), a),
                    lerp(unit(seed, i, j + 1), unit(seed, i + 1, j + 1), a), b);
    }
    public static double smooth(double x) { return x * x * (3 - 2 * x); }
    public static double clamp(double x, double lo, double hi) { return Math.max(lo, Math.min(hi, x)); }
    public static double lerp(double a, double b, double f) { return a + (b - a) * f; }
}
