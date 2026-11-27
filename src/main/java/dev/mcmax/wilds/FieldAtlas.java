package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mcmax.water.Field;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

/** Repeatable field plots in the optional study world. All plots use the release biome registries. */
final class FieldAtlas extends BiomeSource {
    static final MapCodec<FieldAtlas> CODEC=RecordCodecBuilder.mapCodec(i->
        i.group(RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)).apply(i,FieldAtlas::new));
    static final int SIZE=192, WIDTH=8;
    private final List<BiomeAtlas.Palette> plots=List.copyOf(ContinentalSource.ATLAS.entries.values());
    private final List<RegistryEntry.Reference<Biome>> biomes;
    FieldAtlas(RegistryEntryLookup<Biome> registry) {
        biomes=plots.stream().map(p->registry.getOrThrow(RegistryKey.of(RegistryKeys.BIOME,
            Identifier.of("mcmax2",p.id())))).toList();
    }
    private int index(int x,int z) {
        int row=Math.floorMod(Math.floorDiv(z,SIZE),(plots.size()+WIDTH-1)/WIDTH);
        return (WIDTH*row+Math.floorMod(Math.floorDiv(x,SIZE),WIDTH))%plots.size();
    }
    BiomeAtlas.Palette palette(int x,int z) {return plots.get(index(x,z));}
    double treeCover(int x,int z) {
        double across=Math.floorMod(x,SIZE)/(double)SIZE;
        return Field.smooth(Math.clamp(1.15-1.35*across+.24*(Field.noise(511,x,z,28)-.5),0,1));
    }
    BlockPos center(String id) {
        for(int i=0;i<plots.size();i++) if(plots.get(i).id().equals(id))
            return new BlockPos((i%WIDTH)*SIZE+SIZE/2,0,(i/WIDTH)*SIZE+SIZE/2);
        throw new IllegalArgumentException(id);
    }
    @Override protected MapCodec<? extends BiomeSource> getCodec(){return CODEC;}
    @Override protected Stream<RegistryEntry<Biome>> biomeStream(){return biomes.stream().map(b->b);}
    @Override public RegistryEntry<Biome> getBiome(int x,int y,int z,MultiNoiseUtil.MultiNoiseSampler sampler) {
        return biomes.get(index(x*4,z*4));
    }
    record Surface(int bed,int water) {}
    Surface surface(int x,int z,BiomeAtlas.Palette p) {
        double u=Math.floorMod(x,SIZE)-SIZE*.5, v=Math.floorMod(z,SIZE)-SIZE*.5;
        double edge=Field.smooth(Math.clamp((SIZE*.5-Math.max(Math.abs(u),Math.abs(v)))/28,0,1));
        double rolling=Field.noise(1337,x,z,52)*2-1;
        double detail=Field.noise(721,x,z,17)*2-1;
        double rise=switch(p.group()) {
            case "sea","warmsea","polarsea" -> switch(p.id()) {
                case "seagrass_lagoon" -> -6+2*rolling+detail;
                case "outer_reef_slope" -> -23+.09*u+3*rolling;
                default -> -18+7*rolling;
            };
            case "deepsea" -> p.id().equals("sunken_seamount")
                ? -24+16*Field.smooth(Math.clamp(1-Math.hypot(u,v)/72,0,1))+3*rolling
                : -34+6*rolling+2*detail;
            case "abyss" -> p.id().equals("hydrothermal_vents")
                ? -56+5*rolling+3*detail
                : -68+6*rolling+2*detail;
            case "volcano" -> {
                double r=Math.hypot(u,v)/88.0;
                if(p.id().equals("volcanic_caldera")) yield r<.25 ? 28+3*detail : 44*Field.smooth(Math.clamp(1-(r-.25)/.75,0,1))+4*rolling;
                yield 22*Field.smooth(Math.clamp(1-r,0,1))+9*rolling+3*detail;
            }
            case "coast","warmcoast","coldcoast" -> p.id().equals("tidal_estuary_flats")
                ? u*.12+2.5*rolling+detail : u*.22+4*rolling;
            case "river","stream" -> Math.min(12,Math.abs(u-18*Math.sin(v/32))*.65)-6+detail;
            case "lake" -> p.id().equals("glacial_tarn")
                ? Math.min(20,Math.hypot(u*.66,v+8*Math.sin(u/29))*.42)-13+detail
                : Math.min(13,Math.hypot(u+.30*v,v*.78+8*rolling)*.25)-7+2*detail;
            case "marsh" -> 6*rolling+2*detail;
            case "alpine","upland","ice" -> p.id().equals("geothermal_geyser_basin")
                ? 8+7*rolling+2*detail : 19+21*rolling+7*detail;
            case "arid" -> p.id().equals("oasis_palm_wadi")
                ? Math.min(10,Math.abs(u-14*Math.sin(v/30))*.45)-1+3*rolling : 12+9*rolling+4*Math.sin((u+.4*v)/9);
            case "grass" -> 6+4*rolling+detail;
            case "transition" -> switch(p.id()) {
                case "sedge_carr" -> Math.min(9,Math.abs(u-16*Math.sin(v/34))*.37)-4+2*rolling;
                case "alpine_treeline" -> 18+.15*u+7*rolling+2*detail;
                default -> 7+5*rolling+detail;
            };
            default -> 8+7*rolling+2*detail;
        };
        double form=LocalRelief.offset(p.id(),x,z,Field.noise(793,x+.45*z,.55*z,12),Field.noise(839,x,z,30));
        return new Surface(68+(int)Math.round(edge*(rise+form)),66);
    }
}
