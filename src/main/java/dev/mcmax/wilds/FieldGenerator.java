package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mcmax.water.Field;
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

public final class FieldGenerator extends ChunkGenerator {
    public static final MapCodec<FieldGenerator> CODEC=RecordCodecBuilder.mapCodec(i->
        i.group(RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)).apply(i,FieldGenerator::new));
    private final FieldAtlas atlas;
    private FieldGenerator(RegistryEntryLookup<Biome> lookup){super(new FieldAtlas(lookup));atlas=(FieldAtlas)getBiomeSource();}
    @Override protected MapCodec<FieldGenerator> getCodec(){return CODEC;}
    @Override public int getWorldHeight(){return 384;}
    @Override public int getMinimumY(){return -64;}
    @Override public int getSeaLevel(){return 66;}
    private record Column(int floor,int water,BiomeAtlas.Palette palette,BlockState surface) {
        BlockState at(int y){
            if(y==-64)return Blocks.BEDROCK.getDefaultState();
            if(y<floor-4)return Blocks.STONE.getDefaultState();
            if(y<floor-2)return palette.rock();
            if(y<floor)return palette.soil();
            if(y==floor)return surface;
            return (y<=water?Blocks.WATER:Blocks.AIR).getDefaultState();
        }
    }
    private Column column(int x,int z){
        var p=atlas.palette(x,z);
        var profile=atlas.surface(x,z,p);
        double streak=Field.noise(793,x+.45*z,.55*z,12), region=Field.noise(839,x,z,30);
        boolean accent=p.accented(profile.bed(),streak,region);
        BlockState top=accent && !p.id().equals("red_dune_sea")?p.accent():p.top();
        if(p.id().equals("granite_tors") && region<.44 && streak>.32)
            top=p.torGround(streak);
        if(p.group().equals("lake") && profile.bed()<profile.water())
            top=p.lakeBed(profile.water()-profile.bed(),streak,region);
        if(profile.bed()<profile.water() && top.isOf(Blocks.GRASS_BLOCK))top=p.soil();
        return new Column(profile.bed(),profile.water(),p,top);
    }
    @Override public CompletableFuture<Chunk> populateNoise(Blender blender,NoiseConfig noise,StructureAccessor structures,Chunk chunk){
        var pos=new BlockPos.Mutable();
        Heightmap floorMap=chunk.getHeightmap(Heightmap.Type.OCEAN_FLOOR_WG);
        Heightmap surfaceMap=chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE_WG);
        for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++){
            int x=chunk.getPos().getStartX()+dx,z=chunk.getPos().getStartZ()+dz;
            Column c=column(x,z);
            int top=Math.max(c.floor,c.water);
            for(int y=chunk.getBottomY();y<=top;y++)chunk.setBlockState(pos.set(x,y,z),c.at(y),false);
            floorMap.trackUpdate(dx,c.floor,dz,c.surface);
            surfaceMap.trackUpdate(dx,top,dz,c.at(top));
        }
        return CompletableFuture.completedFuture(chunk);
    }
    @Override public int getHeight(int x,int z,Heightmap.Type type,HeightLimitView limit,NoiseConfig noise){
        Column c=column(x,z);
        return 1+(type.getBlockPredicate().test(Blocks.WATER.getDefaultState())?Math.max(c.floor,c.water):c.floor);
    }
    @Override public VerticalBlockSample getColumnSample(int x,int z,HeightLimitView limit,NoiseConfig noise){
        Column c=column(x,z);
        BlockState[] states=new BlockState[limit.getHeight()];
        Arrays.setAll(states,i->c.at(limit.getBottomY()+i));
        return new VerticalBlockSample(limit.getBottomY(),states);
    }
    @Override public void carve(ChunkRegion region,long seed,NoiseConfig noise,BiomeAccess access,StructureAccessor structures,Chunk chunk,GenerationStep.Carver step){}
    @Override public void buildSurface(ChunkRegion region,StructureAccessor structures,NoiseConfig noise,Chunk chunk){}
    @Override public void populateEntities(ChunkRegion region){
        var chunk=region.getCenterPos();
        var biome=region.getBiome(chunk.getStartPos().withY(region.getTopY()-1));
        var random=new net.minecraft.util.math.random.ChunkRandom(new net.minecraft.util.math.random.CheckedRandom(0));
        random.setPopulationSeed(region.getSeed(),chunk.getStartX(),chunk.getStartZ());
        SpawnHelper.populateEntities(region,biome,chunk,random);
    }
    @Override public void getDebugHudText(List<String> lines,NoiseConfig noise,BlockPos pos){
        lines.add("Field Atlas · "+atlas.palette(pos.getX(),pos.getZ()).id().replace('_',' '));
    }
}
