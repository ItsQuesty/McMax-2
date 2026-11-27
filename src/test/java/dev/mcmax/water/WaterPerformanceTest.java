package dev.mcmax.water;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterPerformanceTest {
    private static RiverNetwork.Terrain slopingValley() {
        return (x, z) -> new RiverNetwork.Ground(
            Math.max(59, 132 - Math.floorDiv(x, 24) + Math.abs(Math.floorMod(z + 110, 220) - 110) / 18), 8
        );
    }

    @Test void tileCacheIsThreadSafeAndAccurateUnderContention() throws Exception {
        var cache = new TileCache<Long>(512);
        var computed = new AtomicInteger();
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                futures.add(pool.submit(() -> {
                    for (int i = 0; i < 4000; i++) {
                        long key = Field.key((i + tid * 17) & 127, (i >>> 7) & 3);
                        Long value = cache.get(key, k -> {
                            computed.incrementAndGet();
                            return k ^ 0x5A5A5A5A5A5A5A5AL;
                        });
                        assertEquals(key ^ 0x5A5A5A5A5A5A5A5AL, value.longValue());
                    }
                }));
            }
            for (var f : futures) f.get();
            // 512 distinct keys across 32,000 reads should hit the cache overwhelmingly.
            assertTrue(computed.get() < 4000, "Expected high cache hit rate, got misses=" + computed.get());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void concurrentRiverSamplingMatchesSingleThreadedBaseline() throws Exception {
        var terrain = slopingValley();
        var single = new RiverNetwork(147, terrain);
        var shared = new RiverNetwork(147, terrain);

        RiverNetwork.Water[][] expected = new RiverNetwork.Water[64][64];
        for (int z = 0; z < 64; z++) for (int x = 0; x < 64; x++) {
            int wx = x * 4 - 128, wz = z * 4 - 128;
            expected[z][x] = single.sample(wx, wz, terrain.at(wx, wz).y());
        }

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                final int startZ = t * 16;
                futures.add(pool.submit(() -> {
                    for (int pass = 0; pass < 3; pass++) {
                        for (int z = startZ; z < startZ + 16; z++) for (int x = 0; x < 64; x++) {
                            int wx = x * 4 - 128, wz = z * 4 - 128;
                            var got = shared.sample(wx, wz, terrain.at(wx, wz).y());
                            assertEquals(expected[z][x], got, "Mismatch at " + wx + "," + wz);
                        }
                    }
                }));
            }
            for (var f : futures) f.get();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void warmedSlopingValleySamplingBenchmarkIsFast() {
        var terrain = slopingValley();
        var net = new RiverNetwork(147, terrain);
        int[][] heights = new int[512][512];
        for (int z = 0; z < 512; z++) for (int x = 0; x < 512; x++) {
            heights[z][x] = terrain.at(x - 256, z - 256).y();
        }

        // 3 warm-up traversals + median of 9 measured traversals (same methodology as README).
        long sink = 0;
        long[] timings = new long[9];
        for (int run = 0; run < 12; run++) {
            long start = System.nanoTime();
            int wet = 0;
            for (int z = 0; z < 512; z++) for (int x = 0; x < 512; x++) {
                var w = net.sample(x - 256, z - 256, heights[z][x]);
                if (w.wet()) wet++;
            }
            long elapsed = System.nanoTime() - start;
            sink += wet;
            if (run >= 3) timings[run - 3] = elapsed;
        }
        Arrays.sort(timings);
        double medianMs = timings[timings.length / 2] / 1_000_000.0;
        System.out.printf(Locale.ROOT, "RiverNetwork 512x512 warmed median: %.2f ms (wet checksum %d)%n", medianMs, sink);
        assertTrue(sink > 0, "Expected wet valley cells");
        assertTrue(medianMs < 150.0, "Expected fast 512x512 sampling, measured " + medianMs + " ms");
    }
}
