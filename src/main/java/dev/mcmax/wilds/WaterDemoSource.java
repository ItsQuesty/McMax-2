package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;
import dev.mcmax.water.WatershedLandscape;
import java.util.*;
import java.util.stream.Stream;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

/**
 * Deterministic alpine-valley-to-coast watershed engineered to demonstrate every McMax 2 water mechanic:
 * finite water, volume-conserving buckets/bottles, dams & reservoirs, elevated stone aqueducts,
 * excavated canals, redstone sluice gates, farmland irrigation, glaciers, and coastal estuaries.
 */
public final class WaterDemoSource extends BiomeSource implements WatershedLandscape {
    public static final long SEED = 731947L;
    public static final MapCodec<WaterDemoSource> CODEC = RecordCodecBuilder.mapCodec(i ->
        i.group(RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)).apply(i, WaterDemoSource::new));

    private static final List<String> USED_BIOMES = List.of(
        "alder_riverlands", "oxbow_meadows", "bluebell_oakwood", "sedge_carr",
        "dolomite_spires", "striated_glacier", "seagrass_lagoon", "coral_sand_cays", "reed_fringe_lake"
    );

    private final Map<String, RegistryEntry<Biome>> biomes = new LinkedHashMap<>();
    private final RiverNetwork rivers;

    public WaterDemoSource(RegistryEntryLookup<Biome> lookup) {
        for (String id : USED_BIOMES) {
            biomes.put(id, lookup.getOrThrow(RegistryKey.of(RegistryKeys.BIOME, Identifier.of("mcmax2", id))));
        }
        this.rivers = new RiverNetwork(SEED, this::ground);
    }

    @Override public RiverNetwork rivers() { return rivers; }

    @Override public RiverNetwork.Ground ground(int x, int z) {
        // West-to-east sloping highland valley draining into an eastern turquoise lagoon (Y <= 62).
        double slope = 92.0 - x * 0.145;
        // Gentle V-shaped valley drains tributaries toward the main river along z ~ 0.
        double valleyWalls = Math.min(20.0, Math.abs(z) * 0.20);
        double rolling = 1.6 * (Field.noise(SEED + 503, x, z, 36) - 0.5);

        // Deep southern gorge (centered near x=10, z=42) spanned by the elevated Roman-style stone aqueduct.
        double gx = (x - 10.0) / 28.0;
        double gz = (z - 42.0) / 14.0;
        double gorge = 15.0 * Math.exp(-(gx * gx + gz * gz));

        // Lowered northern terrace basin (near x=38, z=-52) receiving the excavated diversion canal.
        double nx = (x - 42.0) / 26.0;
        double nz = (z + 52.0) / 18.0;
        double northBasin = 9.0 * Math.exp(-(nx * nx + nz * nz));

        // Northwest glacier ridge (x < -120, z < -60) so glacier snow compaction & meltwater work too.
        double glacierRise = 0.0;
        if (x < -100 && z < -40) {
            double fx = Field.smooth(Field.clamp((-x - 100.0) / 70.0, 0, 1));
            double fz = Field.smooth(Field.clamp((-z - 40.0) / 60.0, 0, 1));
            glacierRise = 36.0 * fx * fz;
        }

        // Smooth coastal drop into the eastern lagoon & ocean beyond x = 195.
        double seaDrop = 0.0;
        if (x > 165) {
            seaDrop = 14.0 * Field.smooth(Field.clamp((x - 165.0) / 75.0, 0, 1));
        }

        int y = (int) Math.round(slope + valleyWalls + rolling - gorge - northBasin + glacierRise - seaDrop);
        y = Math.clamp(y, 54, 175);

        int climate;
        if (y <= RiverNetwork.SEA) climate = 41; // Warm turquoise lagoon
        else if (glacierRise > 16.0) climate = 32; // Glacier ice
        else if (y >= 114) climate = 35; // Dolomite alpine
        else climate = 8; // Temperate meadow & woodland

        return new RiverNetwork.Ground(y, climate);
    }

    @Override public boolean glacial(int x, int z) {
        return ground(x, z).climate() == 32;
    }

    BiomeAtlas.Palette palette(int x, int z) {
        var g = ground(x, z);
        if (g.y() <= RiverNetwork.SEA) return ContinentalSource.ATLAS.entries.get("seagrass_lagoon");
        if (g.climate() == 32) return ContinentalSource.ATLAS.entries.get("striated_glacier");
        if (g.climate() == 35) return ContinentalSource.ATLAS.entries.get("dolomite_spires");
        if (g.y() <= RiverNetwork.SEA + 4 && x > 160) return ContinentalSource.ATLAS.entries.get("coral_sand_cays");
        var w = rivers.sample(x, z, g.y());
        if (w.wet()) {
            return ContinentalSource.ATLAS.entries.get(w.kind() == RiverNetwork.Kind.LAKE ? "reed_fringe_lake" : "alder_riverlands");
        }
        if (w.kind() != RiverNetwork.Kind.DRY && w.distance() < w.width() + 7 && Math.abs(g.y() - w.level()) <= 3) {
            return ContinentalSource.ATLAS.entries.get("sedge_carr");
        }
        if (Math.abs(z) > 68 && x > -90 && x < 160) return ContinentalSource.ATLAS.entries.get("bluebell_oakwood");
        return ContinentalSource.ATLAS.entries.get("oxbow_meadows");
    }

    @Override protected MapCodec<? extends BiomeSource> getCodec() { return CODEC; }

    @Override protected Stream<RegistryEntry<Biome>> biomeStream() { return biomes.values().stream(); }

    @Override public RegistryEntry<Biome> getBiome(int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler sampler) {
        return biomes.get(palette(x * 4, z * 4).id());
    }
}
