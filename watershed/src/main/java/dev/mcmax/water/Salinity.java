package dev.mcmax.water;

import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import net.minecraft.world.biome.Biome;

/**
 * Classifies water as Freshwater, Brackish Estuary, or Marine Saltwater.
 * Oceans, deep seas, reefs, and abyssal trenches are saltwater (35 PSU) and cannot irrigate farmland;
 * rivers, mountain streams, lakes, rainwater, and inland aqueducts remain freshwater (0 PSU).
 */
public final class Salinity {
    public enum WaterType {
        FRESHWATER("Freshwater (0 PSU)"),
        BRACKISH("Brackish Estuary (14 PSU)"),
        SALTWATER("Saltwater (35 PSU Marine)");

        private final String label;
        WaterType(String label) { this.label = label; }
        public String label() { return label; }
        public boolean isSalty() { return this == SALTWATER; }
    }

    public static final TagKey<Biome> SALTWATER_BIOMES = TagKey.of(RegistryKeys.BIOME, Identifier.of("mcmax2", "saltwater_biomes"));
    public static final TagKey<Biome> ABYSSAL_BIOMES = TagKey.of(RegistryKeys.BIOME, Identifier.of("mcmax2", "abyssal_biomes"));
    public static final TagKey<Biome> VOLCANIC_BIOMES = TagKey.of(RegistryKeys.BIOME, Identifier.of("mcmax2", "volcanic_biomes"));

    public static WaterType classify(WorldView world, BlockPos pos) {
        // Water above mean sea level (rivers, highland tarns, coastal rain cisterns, canals, and aqueducts) is freshwater.
        if (pos.getY() > RiverNetwork.SEA) {
            return WaterType.FRESHWATER;
        }
        var biome = world.getBiome(pos);
        if (world instanceof ServerWorld sw) {
            var runtime = WatershedMod.runtime(sw);
            if (runtime != null) {
                if (runtime.hasFreshCanalAt(pos)) {
                    return pos.getY() <= RiverNetwork.SEA ? WaterType.BRACKISH : WaterType.FRESHWATER;
                }
                var ground = runtime.land.ground(pos.getX(), pos.getZ());
                var river = runtime.land.rivers().sample(pos.getX(), pos.getZ(), ground.y());
                if (river.wet() && pos.getY() <= RiverNetwork.SEA && (ground.y() <= RiverNetwork.SEA
                    || biome.isIn(SALTWATER_BIOMES) || biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_BEACH))) {
                    return WaterType.BRACKISH;
                }
                if (pos.getY() <= RiverNetwork.SEA && ground.y() <= RiverNetwork.SEA) {
                    return WaterType.SALTWATER;
                }
            }
        }
        if (biome.isIn(SALTWATER_BIOMES) || biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_DEEP_OCEAN)) {
            return WaterType.SALTWATER;
        }
        if (biome.isIn(BiomeTags.IS_BEACH) && pos.getY() <= RiverNetwork.SEA) {
            return WaterType.SALTWATER;
        }
        return WaterType.FRESHWATER;
    }

    public static boolean isSaltwater(WorldView world, BlockPos pos) {
        return classify(world, pos) == WaterType.SALTWATER;
    }

    public static boolean isAbyssal(WorldView world, BlockPos pos) {
        return pos.getY() <= 24 && world.getBiome(pos).isIn(ABYSSAL_BIOMES);
    }

    public static String depthZone(int y) {
        if (y > RiverNetwork.SEA) return "Surface";
        if (y >= 40) return "Sunlit Epipelagic";
        if (y >= 16) return "Twilight Mesopelagic";
        if (y >= -6) return "Midnight Bathypelagic";
        return "Abyssal Trench";
    }

    private Salinity() {}
}
