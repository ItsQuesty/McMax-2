package dev.mcmax.wilds;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.infinitetensor.FloatTensor;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mcmax.water.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.stream.Stream;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.*;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

public final class ContinentalSource extends BiomeSource implements WatershedLandscape {
    public static final MapCodec<ContinentalSource> CODEC = RecordCodecBuilder.mapCodec(i ->
        i.group(RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)).apply(i, ContinentalSource::new));
    static final BiomeAtlas ATLAS = new BiomeAtlas();
    record Column(BiomeAtlas.Palette palette, RiverNetwork.Ground ground, RiverNetwork.Water water, double treeCover) {}
    private final Map<String, RegistryEntry<Biome>> biomes = new LinkedHashMap<>();
    private volatile Geography active;
    public ContinentalSource(RegistryEntryLookup<Biome> lookup) {
        for (String name : ATLAS.entries.keySet()) biomes.put(name, lookup.getOrThrow(
            RegistryKey.of(RegistryKeys.BIOME, Identifier.of("mcmax2",name))));
        for(var habitat:Caverns.Habitat.values())biomes.put(habitat.id,lookup.getOrThrow(
            RegistryKey.of(RegistryKeys.BIOME,Identifier.of("mcmax2",habitat.id))));
        for (RegistryKey<Biome> cave : List.of(BiomeKeys.LUSH_CAVES,BiomeKeys.DRIPSTONE_CAVES,BiomeKeys.DEEP_DARK))
            biomes.put(cave.getValue().getPath(),lookup.getOrThrow(cave));
    }
    private record Tile(int x, int z, LocalTerrainProvider.HeightmapData data) {}
    static int mountainLift(int baseY) {
        return LocalRelief.mountainLift(baseY);
    }

    static int sculptLandY(int scale, int baseY) {
        return LocalRelief.sculptLandY(scale, baseY);
    }
    public record Climate(double elevationMeters,double temperature,double annualRain) {}
    private static final class Geography {
        final long seed;
        final int scale, tileSize;
        // 4-slot thread-local ring avoids tile-boundary thrashing on relief/coast/ridge probes.
        final ThreadLocal<Tile[]> recent = ThreadLocal.withInitial(() -> new Tile[4]);
        final TileCache<AtomicReferenceArray<Column>> columns = new TileCache<>(1024);
        final TileCache<FloatTensor> climateTiles = new TileCache<>(96);
        final TileCache<Climate> chunkClimate = new TileCache<>(1024);
        final TileCache<Optional<Caverns.Section>> cavernCache = new TileCache<>(4096);
        final TileCache<Double> reliefGrid = new TileCache<>(8192);
        final TileCache<HabitatEdges> edgeGrid = new TileCache<>(4096);
        final TileCache<Double> ridgeGrid = new TileCache<>(4096);
        final TileCache<Double> shoreGrid = new TileCache<>(4096);
        final TileCache<Boolean> volcanoRegions = new TileCache<>(4096);
        // Two opposite flanks must fall away. The other axis can continue along the ridge.
        double crestAt(int x,int z) {
            return ridgeGrid.get(Field.key(x,z),key->{
                int y=ground(x,z).y();
                int acrossX=y-Math.max(ground(x-48,z).y(),ground(x+48,z).y());
                int acrossZ=y-Math.max(ground(x,z-48).y(),ground(x,z+48).y());
                int diagonal=y-Math.max(ground(x-34,z-34).y(),ground(x+34,z+34).y());
                int other=y-Math.max(ground(x-34,z+34).y(),ground(x+34,z-34).y());
                return (double)Math.max(Math.max(acrossX,acrossZ),Math.max(diagonal,other));
            });
        }
        double shelterAt(int x,int z) {
            return shoreGrid.get(Field.key(x,z),key->{
                int land=0;
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                    if((dx!=0 || dz!=0) && ground(x+dx*64,z+dz*64).y()>RiverNetwork.SEA)land++;
                }
                return (double)land;
            });
        }
        double landform(int x,int z,boolean ridge) {
            int gx=x & -32,gz=z & -32;
            double u=(x-gx)/32.0,v=(z-gz)/32.0;
            if(ridge)return Field.lerp(Field.lerp(crestAt(gx,gz),crestAt(gx+32,gz),u),
                Field.lerp(crestAt(gx,gz+32),crestAt(gx+32,gz+32),u),v);
            return Field.lerp(Field.lerp(shelterAt(gx,gz),shelterAt(gx+32,gz),u),
                Field.lerp(shelterAt(gx,gz+32),shelterAt(gx+32,gz+32),u),v);
        }
        final TileCache<RiverNetwork.Water> wetSamples = new TileCache<>(8192);
        final RiverNetwork rivers;
        RiverNetwork.Water nearbyWater(int x,int z,int height) {
            int left=x & -16, north=z & -16;
            RiverNetwork.Water nearest=RiverNetwork.DRY;
            int nearestSq=24*24;
            for(int dx=0;dx<=16;dx+=16)for(int dz=0;dz<=16;dz+=16) {
                int px=left+dx,pz=north+dz;
                var wet=wetSamples.get(Field.key(px,pz),key->{
                    int y=ground(px,pz).y();
                    return y>RiverNetwork.SEA?rivers.sample(px,pz,y):RiverNetwork.DRY;
                });
                int dist=(x-px)*(x-px)+(z-pz)*(z-pz);
                if(wet.wet() && Math.abs(wet.level()-height)<=3 && dist<nearestSq) {
                    nearest=wet;nearestSq=dist;
                }
            }
            return nearest;
        }
        Geography(long seed, int scale) {
            this.seed=seed; this.scale=scale; this.tileSize=TerrainDiffusionConfig.tileSize();
            rivers=new RiverNetwork(seed,this::ground);
        }
        RiverNetwork.Ground ground(int x, int z) {
            int tx = x & -tileSize, tz = z & -tileSize;
            Tile[] ring = recent.get();
            Tile t = null;
            for (int k = 0; k < ring.length; k++) {
                Tile cand = ring[k];
                if (cand != null && cand.x == tx && cand.z == tz) {
                    if (k > 0) {
                        System.arraycopy(ring, 0, ring, 1, k);
                        ring[0] = cand;
                    }
                    t = cand;
                    break;
                }
            }
            if (t == null) {
                var data = LocalTerrainProvider.getInstance().fetchHeightmap(tz, tx, tz + tileSize, tx + tileSize);
                t = new Tile(tx, tz, data);
                System.arraycopy(ring, 0, ring, 1, ring.length - 1);
                ring[0] = t;
            }
            int i = z - tz, j = x - tx;
            int baseY = HeightConverter.convertToMinecraftHeight(t.data.heightmap[i][j], scale);
            boolean mayHaveVolcano = volcanoRegions.get(Field.key(x >> 5, z >> 5),
                k -> VolcanoField.regionHasVolcano(seed, Field.x(k) << 5, Field.z(k) << 5, 32));
            var volcano = mayHaveVolcano ? VolcanoField.sampleVolcano(seed, x, z) : VolcanoField.VolcanoSample.NONE;
            int finalY;
            if (volcano.active()) {
                int anchor = Math.max(baseY, RiverNetwork.SEA - 6);
                int maxVolcanoY = scale <= 2 ? 360 : 520;
                finalY = Math.min(maxVolcanoY, anchor + volcano.lift());
            } else if (baseY <= RiverNetwork.SEA - 8) {
                var bathy = VolcanoField.sampleBathymetry(seed, x, z, baseY);
                finalY = Math.max(-42, baseY + bathy.floorOffset());
            } else {
                finalY = sculptLandY(scale, baseY);
            }
            return new RiverNetwork.Ground(finalY, t.data.biomeIds[i][j]);
        }
        Climate climate(int x,int z) {
            int spacing=32*WorldPipelineModelConfig.latentCompression()*scale;
            double u=(x+.5)/spacing-.5,v=(z+.5)/spacing-.5;
            int i=(int)Math.floor(u),j=(int)Math.floor(v),tx=i & -16,tz=j & -16;
            FloatTensor t=climateTiles.get(Field.key(tx,tz),k->{
                try{return LocalTerrainProvider.getPipelineCoarse(tz,tx,tz+17,tx+17);}
                catch(Exception ex){throw new IllegalStateException("Unable to sample regional climate",ex);}
            });
            double elevation=0,temp=0,rain=0;
            for(int dz=0;dz<=1;dz++) for(int dx=0;dx<=1;dx++){
                int at=(j-tz+dz)*17+i-tx+dx,plane=17*17;
                double w=t.data[6*plane+at];
                if(w<1e-6) continue;
                double factor=(dx==0?1-(u-i):u-i)*(dz==0?1-(v-j):v-j);
                double root=t.data[at]/w;
                elevation+=factor*Math.copySign(root*root,root);
                temp+=factor*t.data[2*plane+at]/w;
                rain+=factor*t.data[4*plane+at]/w;
            }
            return new Climate(elevation,temp,Math.max(0,rain));
        }
        double reliefAt(int x,int z) {
            return reliefGrid.get(Field.key(x,z),key->{
                int west=ground(x-20,z).y(), east=ground(x+20,z).y();
                int north=ground(x,z-20).y(), south=ground(x,z+20).y();
                int center=ground(x,z).y();
                return (double)(Math.max(center,Math.max(Math.max(west,east),Math.max(north,south)))
                    -Math.min(center,Math.min(Math.min(west,east),Math.min(north,south))));
            });
        }
        double relief(int x,int z) {
            int i=x & -32, j=z & -32;
            double u=(x-i)/32.0,v=(z-j)/32.0;
            return Field.lerp(Field.lerp(reliefAt(i,j),reliefAt(i+32,j),u),
                Field.lerp(reliefAt(i,j+32),reliefAt(i+32,j+32),u),v);
        }
        Column column(int x, int z) {
            AtomicReferenceArray<Column> chunk = columns.get(Field.key(x >> 4, z >> 4), k -> new AtomicReferenceArray<>(256));
            int slot = (z & 15) * 16 + (x & 15);
            Column hit = chunk.get(slot);
            if (hit != null) return hit;
            Column c = baseColumn(x, z);
            if (HabitatEdges.accepts(c.palette.group()) && !BiomeAtlas.bankHabitat(c.palette.id())) {
                int gx = x & -32, gz = z & -32;
                var corners = edgeGrid.get(Field.key(gx, gz), key -> new HabitatEdges(
                    baseColumn(gx, gz).palette.group(), baseColumn(gx + 32, gz).palette.group(),
                    baseColumn(gx, gz + 32).palette.group(), baseColumn(gx + 32, gz + 32).palette.group()));
                String edge = corners.transition(c.palette.group(), c.ground, c.water, (x - gx) / 32.0, (z - gz) / 32.0);
                if (edge != null) {
                    double trees = corners.cover(edge.equals("wood_pasture") ? "wood" : "conifers", (x - gx) / 32.0, (z - gz) / 32.0);
                    c = new Column(ATLAS.entries.get(edge), c.ground, c.water, trees);
                }
            }
            chunk.compareAndSet(slot, null, c);
            return chunk.get(slot);
        }
        /** Fast raw elevation check (skips deep-sea bathymetry noise) for coast/cliff/slope probes. */
        int rawGroundY(int x, int z) {
            int tx = x & -tileSize, tz = z & -tileSize;
            Tile[] ring = recent.get();
            Tile t = null;
            for (int k = 0; k < ring.length; k++) {
                Tile cand = ring[k];
                if (cand != null && cand.x == tx && cand.z == tz) {
                    t = cand;
                    break;
                }
            }
            if (t == null) return ground(x, z).y();
            int baseY = HeightConverter.convertToMinecraftHeight(t.data.heightmap[z - tz][x - tx], scale);
            return baseY > RiverNetwork.SEA ? sculptLandY(scale, baseY) : baseY;
        }
        /** Fast batch fill of raw ground elevations for a square region (e.g. 22x22 SurfacePainter slope grid). */
        void fillRawGroundGrid(int startX, int startZ, int size, int[] out) {
            Tile[] ring = recent.get();
            Tile last = ring[0];
            for (int dz = 0; dz < size; dz++) {
                int z = startZ + dz;
                int tz = z & -tileSize;
                int row = dz * size;
                for (int dx = 0; dx < size; dx++) {
                    int x = startX + dx;
                    int tx = x & -tileSize;
                    Tile t = (last != null && last.x == tx && last.z == tz) ? last : null;
                    if (t == null) {
                        for (int k = 0; k < ring.length; k++) {
                            Tile cand = ring[k];
                            if (cand != null && cand.x == tx && cand.z == tz) {
                                t = cand;
                                break;
                            }
                        }
                    }
                    if (t == null) {
                        out[row + dx] = ground(x, z).y();
                        last = ring[0];
                    } else {
                        last = t;
                        int baseY = HeightConverter.convertToMinecraftHeight(t.data.heightmap[z - tz][x - tx], scale);
                        out[row + dx] = baseY > RiverNetwork.SEA ? sculptLandY(scale, baseY) : baseY;
                    }
                }
            }
        }
        Climate chunkClimateAt(int x, int z) {
            return chunkClimate.get(Field.key(x >> 4, z >> 4),
                k -> climate(((x >> 4) << 4) + 8, ((z >> 4) << 4) + 8));
        }
        double localTemperature(int x, int z, int heightY) {
            var clim = chunkClimateAt(x, z);
            double zMeters = Math.max(0, heightY - 63) * (WorldPipelineModelConfig.nativeResolution() / (double) scale);
            return clim.temperature() + 0.0062 * (Math.max(0, clim.elevationMeters()) - zMeters);
        }
        private Column baseColumn(int x,int z) {
            RiverNetwork.Ground raw=ground(x,z);
            double tempC=localTemperature(x,z,raw.y());
            int smoothedClimate=BiomeAtlas.reconcileThermalClimate(raw.climate(),raw.y(),tempC);
            RiverNetwork.Ground g=smoothedClimate==raw.climate()?raw:new RiverNetwork.Ground(raw.y(),smoothedClimate);
            RiverNetwork.Water w=g.y()<=RiverNetwork.SEA ? RiverNetwork.DRY : rivers.sample(x,z,g.y());
            boolean coast=g.y()>RiverNetwork.SEA && g.y()<=73 &&
                (rawGroundY(x-36,z)<=62 || rawGroundY(x+36,z)<=62 || rawGroundY(x,z-36)<=62 || rawGroundY(x,z+36)<=62);
            double relief=!coast && !w.wet() && g.y()>RiverNetwork.SEA ? relief(x,z) : 0;
            var palette=ATLAS.select(seed,x,z,g,w,coast,relief);
            if(palette.id().equals("knife_edge_aretes") && landform(x,z,true)<6)
                palette=ATLAS.entries.get("blue_scree_amphitheatre");
            if(palette.id().equals("seagrass_lagoon") && landform(x,z,false)<1.5)
                palette=ATLAS.entries.get("barrier_reef");
            if(palette.id().equals("gravel_braidplain") && (relief > 8 || (relief == 0 && relief(x,z)>8)))
                palette=ATLAS.entries.get("alder_riverlands");
            if(!w.wet() && !coast && !palette.group().equals("lake") && g.y()>RiverNetwork.SEA
                && relief<=7 && BiomeAtlas.riparianClimate(g.climate()) && !BiomeAtlas.bankHabitat(palette.id())) {
                var near=nearbyWater(x,z,g.y());
                String fringe=BiomeAtlas.wetMargin(g.climate(),near.kind());
                if(fringe!=null)palette=ATLAS.entries.get(fringe);
            }
            return new Column(palette,g,w,0);
        }
    }
    private Geography geography() {
        long seed=LocalTerrainProvider.getSeed();
        int scale=WorldScaleManager.getCurrentScale();
        Geography g=active;
        if(g!=null && g.seed==seed && g.scale==scale) return g;
        synchronized(this) {
            g=active;
            if(g==null || g.seed!=seed || g.scale!=scale) active=g=new Geography(seed,scale);
            return g;
        }
    }
    @Override public RiverNetwork rivers() { return geography().rivers; }
    @Override public RiverNetwork.Ground ground(int x,int z) { return geography().ground(x,z); }
    @Override public boolean glacial(int x,int z) {
        Geography g=geography();
        Column c=g.column(x,z);
        int climate=c.ground.climate();
        return (climate==32 || climate==33) && c.palette.group().equals("ice");
    }
    public Climate climate(int x,int z) { return geography().climate(x,z); }
    public double metersPerBlock(){return WorldPipelineModelConfig.nativeResolution()/geography().scale;}
    public Caverns.Section cavern(int x,int z,int terrain){
        Geography g=geography();
        return g.cavernCache.get(Field.key(x,z),k->Optional.ofNullable(Caverns.sample(g.seed,x,z,terrain))).orElse(null);
    }
    int fastGroundY(int x, int z) { return geography().rawGroundY(x, z); }
    void fillFastGroundGrid(int startX, int startZ, int size, int[] out) { geography().fillRawGroundGrid(startX, startZ, size, out); }
    private Caverns.Section iceCavern(Column c,int x,int z){
        if(!c.palette.group().equals("ice") || c.palette.motif().equals("moraine") || c.water.wet())return null;
        return Caverns.glacial(geography().seed,x,z,c.ground.y());
    }
    public Caverns.Section iceCavern(int x,int z){return iceCavern(column(x,z),x,z);}
    Column column(int x,int z) { return geography().column(x,z); }
    @Override protected MapCodec<? extends BiomeSource> getCodec() { return CODEC; }
    @Override protected Stream<RegistryEntry<Biome>> biomeStream() { return biomes.values().stream(); }
    @Override public RegistryEntry<Biome> getBiome(int x,int y,int z,MultiNoiseUtil.MultiNoiseSampler sampler) {
        Geography g=geography();
        int bx=x*4,bz=z*4,by=y*4;
        Column c=g.column(bx,bz);
        if(by>=c.ground.y()-30 && by<=c.ground.y()-6){
            var ice=iceCavern(c,bx,bz);
            if(ice!=null && by>=ice.floor()-3 && by<=ice.roof()+1)return biomes.get(Caverns.Habitat.ICE.id);
        }
        if(by>=-60 && by<=60 && by<c.ground.y()-10){
            var cave=cavern(bx,bz,c.ground.y());
            if(cave!=null && by>=cave.floor()-4 && by<=cave.roof()+4)return biomes.get(cave.habitat().id);
        }
        if(by<c.ground.y()-36) {
            double cave=Field.noise(g.seed+409,bx,bz,230);
            if(by < -23 && cave>.66) return biomes.get("deep_dark");
            if(cave<.23) return biomes.get("lush_caves");
            if(cave>.76) return biomes.get("dripstone_caves");
        }
        return biomes.get(c.palette.id());
    }
}
