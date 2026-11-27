package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.block.*;
import net.minecraft.registry.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.*;
import net.minecraft.world.gen.chunk.*;
import net.minecraft.world.gen.noise.NoiseConfig;

/** Fast deterministic terrain generator for the Waterworks Proving Ground preset, backed by live RiverNetwork hydrology. */
public final class WaterDemoGenerator extends ChunkGenerator {
    public static final MapCodec<WaterDemoGenerator> CODEC = RecordCodecBuilder.mapCodec(i ->
        i.group(RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)).apply(i, WaterDemoGenerator::new));

    private final WaterDemoSource source;

    private WaterDemoGenerator(RegistryEntryLookup<Biome> lookup) {
        super(new WaterDemoSource(lookup));
        this.source = (WaterDemoSource) getBiomeSource();
    }

    @Override protected MapCodec<WaterDemoGenerator> getCodec() { return CODEC; }
    @Override public int getWorldHeight() { return 384; }
    @Override public int getMinimumY() { return -64; }
    @Override public int getSeaLevel() { return RiverNetwork.SEA; }

    private record Column(int floor, int water, BiomeAtlas.Palette palette, BlockState surface, BlockState sub) {
        BlockState at(int y) {
            if (y == -64) return Blocks.BEDROCK.getDefaultState();
            if (y < floor - 4) return Blocks.STONE.getDefaultState();
            if (y < floor - 2) return palette.rock();
            if (y < floor) return sub;
            if (y == floor) return surface;
            return (y <= water ? Blocks.WATER : Blocks.AIR).getDefaultState();
        }
    }

    private Column column(int x, int z) {
        var g = source.ground(x, z);
        var p = source.palette(x, z);
        double streak = Field.noise(WaterDemoSource.SEED + 793, x + 0.45 * z, 0.55 * z, 12);
        double region = Field.noise(WaterDemoSource.SEED + 839, x, z, 30);

        if (g.y() <= RiverNetwork.SEA) {
            BlockState bed = (streak > 0.5 ? Blocks.SAND : Blocks.CLAY).getDefaultState();
            return new Column(g.y(), RiverNetwork.SEA, p, bed, Blocks.SANDSTONE.getDefaultState());
        }
        var w = source.rivers().sample(x, z, g.y());
        if (w.wet()) {
            int level = Math.clamp(w.level(), -60, 316);
            int bed = Math.clamp(w.bed(), -62, level - 1);
            BlockState sediment = w.riffle() ? Blocks.GRAVEL.getDefaultState()
                : (level - bed <= 2 ? (streak > 0.45 ? Blocks.SAND : Blocks.GRAVEL).getDefaultState()
                : (region > 0.55 ? Blocks.CLAY : Blocks.GRAVEL).getDefaultState());
            return new Column(bed, level, p, sediment, Blocks.GRAVEL.getDefaultState());
        }
        int floor = g.y();
        if (w.kind() != RiverNetwork.Kind.DRY && w.bed() < floor) {
            floor = w.bed();
        }
        BlockState top = p.accented(floor, streak, region) ? p.accent() : p.top();
        if (w.kind() != RiverNetwork.Kind.DRY && floor <= w.level() + 1 && Math.abs(w.distance() - w.width()) < 2.2) {
            top = (region > 0.5 ? Blocks.GRAVEL : Blocks.SAND).getDefaultState();
        }
        BlockState sub = p.group().equals("ice") ? Blocks.PACKED_ICE.getDefaultState() : p.soil();
        return new Column(floor, floor - 1, p, top, sub);
    }

    @Override public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noise, StructureAccessor structures, Chunk chunk) {
        var pos = new BlockPos.Mutable();
        Heightmap floorMap = chunk.getHeightmap(Heightmap.Type.OCEAN_FLOOR_WG);
        Heightmap surfaceMap = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE_WG);
        int startX = chunk.getPos().getStartX(), startZ = chunk.getPos().getStartZ();
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            int x = startX + dx, z = startZ + dz;
            Column c = column(x, z);
            int top = Math.max(c.floor, c.water);
            for (int y = chunk.getBottomY(); y <= top; y++) {
                chunk.setBlockState(pos.set(x, y, z), c.at(y), false);
            }
            floorMap.trackUpdate(dx, c.floor, dz, c.surface);
            surfaceMap.trackUpdate(dx, top, dz, c.at(top));
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public int getHeight(int x, int z, Heightmap.Type type, HeightLimitView limit, NoiseConfig noise) {
        Column c = column(x, z);
        return 1 + (type.getBlockPredicate().test(Blocks.WATER.getDefaultState()) ? Math.max(c.floor, c.water) : c.floor);
    }

    @Override public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView limit, NoiseConfig noise) {
        Column c = column(x, z);
        BlockState[] states = new BlockState[limit.getHeight()];
        Arrays.setAll(states, i -> c.at(limit.getBottomY() + i));
        return new VerticalBlockSample(limit.getBottomY(), states);
    }

    @Override public void carve(ChunkRegion region, long seed, NoiseConfig noise, BiomeAccess access, StructureAccessor structures, Chunk chunk, GenerationStep.Carver step) {}
    @Override public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk) {}

    @Override public void populateEntities(ChunkRegion region) {
        var chunk = region.getCenterPos();
        var biome = region.getBiome(chunk.getStartPos().withY(region.getTopY() - 1));
        var random = new net.minecraft.util.math.random.ChunkRandom(new net.minecraft.util.math.random.CheckedRandom(0));
        random.setPopulationSeed(region.getSeed(), chunk.getStartX(), chunk.getStartZ());
        SpawnHelper.populateEntities(region, biome, chunk, random);
    }

    @Override public void getDebugHudText(List<String> lines, NoiseConfig noise, BlockPos pos) {
        lines.add("Waterworks Proving Ground · " + source.palette(pos.getX(), pos.getZ()).id().replace('_', ' '));
    }
}
