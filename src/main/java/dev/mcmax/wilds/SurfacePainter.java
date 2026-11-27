package dev.mcmax.wilds;

import dev.mcmax.water.*;
import net.minecraft.block.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.Chunk;

public final class SurfacePainter {
    private static final ThreadLocal<int[]> SLOPE_GRID = ThreadLocal.withInitial(() -> new int[22 * 22]);
    private SurfacePainter() {}
    public static void apply(ContinentalSource source, Chunk chunk, long seed) {
        var pos=new BlockPos.Mutable();
        int ox=chunk.getPos().getStartX(), oz=chunk.getPos().getStartZ();
        var chunkEntrance=Caverns.resolveChunkEntrance(source,seed,ox+8,oz+8);
        boolean chunkVolcano=VolcanoField.chunkHasVolcano(seed,ox,oz);
        int[] heightGrid=SLOPE_GRID.get();
        source.fillFastGroundGrid(ox-3,oz-3,22,heightGrid);
        for(int z=oz;z<oz+16;z++) for(int x=ox;x<ox+16;x++) {
            var column=source.column(x,z);
            var p=column.palette();
            var w=column.water();
            int original=chunk.sampleHeightmap(Heightmap.Type.OCEAN_FLOOR_WG,x & 15,z & 15);
            if(original<=chunk.getBottomY()+4) continue;
            var volcano=chunkVolcano ? VolcanoField.sampleVolcano(seed,x,z) : VolcanoField.VolcanoSample.NONE;
            int targetGround=Math.clamp(column.ground().y(), chunk.getBottomY()+6, chunk.getTopY()-3);
            if(volcano.active() && targetGround>original) {
                for(int y=original+1;y<=targetGround;y++) put(chunk,pos,x,y,z,p.rock());
                original=targetGround;
            } else if(!volcano.active() && targetGround<original && targetGround<=RiverNetwork.SEA) {
                // Carve deep-sea basins and abyssal trenches cleanly down to sculpted bathymetry and fill with saltwater.
                for(int y=original;y>targetGround;y--) put(chunk,pos,x,y,z,y<=RiverNetwork.SEA?Blocks.WATER.getDefaultState():Blocks.AIR.getDefaultState());
                original=targetGround;
            } else if(!volcano.active() && targetGround>RiverNetwork.SEA && targetGround<original) {
                // Carve sculpted tectonic valleys and steep escarpment bases cleanly down to targetGround.
                for(int y=original;y>targetGround;y--) put(chunk,pos,x,y,z,Blocks.AIR.getDefaultState());
                original=targetGround;
            } else if(!volcano.active() && targetGround>original) {
                // Build amplified hills, tectonic cliffs, ridges, and seal any shallow noise-cave surface breaches.
                for(int y=original+1;y<=targetGround;y++) put(chunk,pos,x,y,z,p.rock());
                original=targetGround;
            }
            double streak=Field.noise(seed+793,x+z*.45,z*.55,12);
            double weathering=Field.noise(seed+839,x,z,30);
            if(volcano.active() && volcano.inCrater() && original>RiverNetwork.SEA+6) {
                int rimY=original+volcano.craterFloorDrop();
                int lavaY=Math.min(rimY-5, original+Math.max(2, volcano.craterFloorDrop()/2));
                for(int y=original-2;y<=original;y++) {
                    put(chunk,pos,x,y,z,(weathering>.55?Blocks.MAGMA_BLOCK:Blocks.OBSIDIAN).getDefaultState());
                }
                for(int y=original+1;y<=lavaY;y++) put(chunk,pos,x,y,z,Blocks.LAVA.getDefaultState());
                for(int y=lavaY+1;y<=rimY+2;y++) put(chunk,pos,x,y,z,Blocks.AIR.getDefaultState());
                int deepCeiling=Math.min(original-20,-14);
                Caverns.carveColumn(chunk,pos,source.cavern(x,z,deepCeiling+12),null,x,z,original,deepCeiling,false,seed);
                continue;
            }
            if(w.kind()==RiverNetwork.Kind.DRY && original>RiverNetwork.SEA+1
                && chunk.getFluidState(pos.set(x,original+1,z)).isEmpty()) {
                double relief=LocalRelief.offset(p.id(),x,z,streak,weathering);
                int offset=(int)Math.round(relief*Math.min(1,(original-RiverNetwork.SEA-1)/5.0));
                int floor=Math.clamp(original+offset, Math.max(chunk.getBottomY()+4,RiverNetwork.SEA+1),chunk.getTopY()-2);
                for(int y=original+1;y<=floor;y++)put(chunk,pos,x,y,z,p.soil());
                for(int y=original;y>floor;y--)put(chunk,pos,x,y,z,Blocks.AIR.getDefaultState());
                original=floor;
            }
            if(!w.wet() && w.kind()!=RiverNetwork.Kind.DRY && w.bed()<original) {
                for(int y=original;y>w.bed();y--) put(chunk,pos,x,y,z,Blocks.AIR.getDefaultState());
                original=w.bed();
            }
            // A coarse spill saddle may sit a block or two above a dip in the sampled bank.
            // Give that dry shoreline a tapered lip; the mapped spill channel stays open.
            if(w.kind()==RiverNetwork.Kind.LAKE && !w.wet() && original<w.level() && original>=w.level()-3) {
                double margin=Math.max(0,w.distance()-w.width());
                int rise=(int)Math.round((w.level()-original)*Math.max(0,1-margin/4));
                for(int y=original+1;y<=original+rise;y++)put(chunk,pos,x,y,z,p.soil());
                original+=rise;
            }
            if(w.kind()==RiverNetwork.Kind.LAKE && !w.wet() && w.distance()<w.width()) {
                for(int y=original+1;y<=w.bed();y++)put(chunk,pos,x,y,z,p.rock());
                original=Math.max(original,w.bed());
            }
            if(w.wet()) {
                int level=Math.clamp(w.level(),chunk.getBottomY()+2,chunk.getTopY()-2);
                int bed=Math.clamp(w.bed(),chunk.getBottomY()+1,level-1);
                for(int y=original;y>level;y--) put(chunk,pos,x,y,z,Blocks.AIR.getDefaultState());
                var regime=w.regime();
                BlockState sediment;
                if(w.inletFan()) sediment=(streak>.45?Blocks.GRAVEL:Blocks.SAND).getDefaultState();
                else if(w.kind()==RiverNetwork.Kind.LAKE) sediment=p.lakeBed(level-bed,streak,weathering);
                else if(regime==RiverNetwork.FlowRegime.WATERFALL || regime==RiverNetwork.FlowRegime.PLUNGE_POOL) {
                    sediment=(weathering>.64?Blocks.MOSSY_COBBLESTONE:streak>.48?Blocks.ANDESITE:Blocks.COBBLESTONE).getDefaultState();
                } else if(regime==RiverNetwork.FlowRegime.CASCADE || regime==RiverNetwork.FlowRegime.RAPIDS || w.riffle()) {
                    sediment=(weathering>.66?Blocks.MOSSY_COBBLESTONE:streak>.52?Blocks.ANDESITE:Blocks.GRAVEL).getDefaultState();
                } else if(level-bed<=2) sediment=(streak>.42?Blocks.SAND:Blocks.GRAVEL).getDefaultState();
                else sediment=(weathering>.55?Blocks.CLAY:Blocks.GRAVEL).getDefaultState();
                for(int y=Math.min(original,bed);y<=bed;y++) put(chunk,pos,x,y,z,sediment);
                // Occasional river-worn mossy boulders breaking the surface of whitewater rapids & cascades.
                boolean rapidBoulder=(regime==RiverNetwork.FlowRegime.RAPIDS || regime==RiverNetwork.FlowRegime.CASCADE)
                    && level-bed>=1 && level-bed<=3 && w.distance()>1.2 && w.distance()<w.width()-1.0
                    && streak>.79 && weathering>.72;
                for(int y=bed+1;y<=level;y++) put(chunk,pos,x,y,z,rapidBoulder?sediment:Blocks.WATER.getDefaultState());
                // Seal shallow vanilla 3D noise-cave air pockets directly beneath river/lake beds.
                sealShallowVoids(chunk,pos,x,z,bed-5,bed-1,p.rock());
                int wetCeiling=Math.min(original,bed)-14;
                Caverns.carveColumn(chunk,pos,source.cavern(x,z,Math.min(original,bed)),null,x,z,Math.min(original,bed),wetCeiling,false,seed);
                continue;
            }
            BlockState top=p.top(), soil=p.soil(), rock=p.rock();
            if(p.group().equals("ice") && !p.motif().equals("moraine")) {
                int bands=3+(int)(7*streak);
                for(int k=1;k<=bands;k++) put(chunk,pos,x,original-k,z,k>3?Blocks.BLUE_ICE.getDefaultState():soil);
                if(p.motif().equals("crevasse") && streak>.66 && streak<.70) {
                    for(int k=0;k<3;k++) put(chunk,pos,x,original-k,z,Blocks.AIR.getDefaultState());
                    Caverns.carveIce(chunk,pos,source.iceCavern(x,z),x,z,original-3,seed);
                    int iceRockCeiling=original-16;
                    Caverns.carveColumn(chunk,pos,source.cavern(x,z,original),null,x,z,original,iceRockCeiling,false,seed);
                    continue;
                }
            } else {
                for(int k=1;k<=2;k++) put(chunk,pos,x,original-k,z,soil);
            }
            int gx=(x-ox)+3, gz=(z-oz)+3;
            int gE=heightGrid[gz*22+(gx+3)], gW=heightGrid[gz*22+(gx-3)];
            int gS=heightGrid[(gz+3)*22+gx], gN=heightGrid[(gz-3)*22+gx];
            int slopeSpan=Math.max(Math.abs(gE-gW),Math.abs(gS-gN));
            boolean cliff=column.ground().y()>67 && slopeSpan>4;
            if(cliff) {
                top=rock;
                // Expose solid layered bedrock on sheer cliff faces instead of dirt stripes.
                if(slopeSpan>7 && !p.group().equals("ice")) {
                    for(int k=1;k<=3;k++) put(chunk,pos,x,original-k,z,rock);
                }
            } else if(streak>.78 && weathering>.58 && p.top().isOf(Blocks.GRASS_BLOCK)) {
                top=Blocks.COARSE_DIRT.getDefaultState();
            }
            if(cliff && p.group().equals("arid")){
                int band=Math.floorMod(original+(int)(weathering*4),18);
                if(p.motif().equals("hoodoo") || p.motif().equals("butte")) {
                    top=(band<2?Blocks.WHITE_TERRACOTTA:band<5?Blocks.YELLOW_TERRACOTTA
                        :band<9?Blocks.ORANGE_TERRACOTTA:band<13?Blocks.RED_TERRACOTTA
                        :band<16?Blocks.TERRACOTTA:Blocks.SMOOTH_RED_SANDSTONE).getDefaultState();
                    if(slopeSpan>7) {
                        for(int k=1;k<=2;k++) put(chunk,pos,x,original-k,z,top);
                    }
                }
            } else if(cliff && p.id().equals("dolomite_spires")) {
                int band=Math.floorMod(original+(int)(weathering*3),12);
                top=(band<4?Wilderness.DOLOMITE:band<8?Blocks.CALCITE:Blocks.DIORITE).getDefaultState();
            } else if(!cliff) {
                if(p.id().equals("red_dune_sea")) {
                    top=(weathering<.24 && streak>.64)
                        ? (streak>.78?Blocks.SMOOTH_RED_SANDSTONE:Blocks.ORANGE_TERRACOTTA).getDefaultState()
                        : Blocks.RED_SAND.getDefaultState();
                } else if(p.id().equals("rainshadow_steppe") && Math.abs(streak-.48-(weathering-.5)*.30)<.09)
                    top=(weathering>.55?Blocks.GRAVEL:Blocks.COARSE_DIRT).getDefaultState();
                else if(p.id().equals("fernwood_ravines") && streak>.58)
                    top=(weathering>.55?Blocks.ROOTED_DIRT:Blocks.MOSS_BLOCK).getDefaultState();
                else if(p.id().equals("copper_beech_hollows") && weathering>.48 && streak>.46)
                    top=(streak>.68?Blocks.PODZOL:weathering>.68?Blocks.ROOTED_DIRT:Blocks.COARSE_DIRT).getDefaultState();
                else if(p.id().equals("aspen_parkland") && weathering>.62 && streak>.54)
                    top=(streak>.74?Blocks.PODZOL:Blocks.ROOTED_DIRT).getDefaultState();
                else if(p.id().equals("bluebell_oakwood") && weathering>.56 && streak>.52)
                    top=(streak>.68?Blocks.MOSS_BLOCK:Blocks.ROOTED_DIRT).getDefaultState();
                else if(p.id().equals("giant_redwood_groves") && weathering>.44)
                    top=(streak>.66?Blocks.MOSS_BLOCK:weathering>.68?Blocks.ROOTED_DIRT:Blocks.PODZOL).getDefaultState();
                else if(p.id().equals("geothermal_geyser_basin")) {
                    top=(weathering>.68?Blocks.ORANGE_TERRACOTTA:weathering>.54?Blocks.YELLOW_TERRACOTTA
                        :streak>.62?Blocks.SMOOTH_SANDSTONE:Blocks.CALCITE).getDefaultState();
                } else if(p.id().equals("mediterranean_maquis") && weathering>.60 && streak>.56)
                    top=(streak>.74?Blocks.CALCITE:Blocks.COARSE_DIRT).getDefaultState();
                else if(p.id().equals("baobab_thornveld") && weathering>.64 && streak>.55)
                    top=(streak>.72?Blocks.COARSE_DIRT:Blocks.ROOTED_DIRT).getDefaultState();
                else if(p.id().equals("oasis_palm_wadi") && weathering<.38)
                    top=(streak>.58?Blocks.MOSS_BLOCK:Blocks.GRASS_BLOCK).getDefaultState();
                else if(p.id().equals("tidal_estuary_flats")) {
                    top=(original<=RiverNetwork.SEA+1 && streak>.68?MarineBlocks.SALT_CRUST
                        :weathering>.56?Blocks.MUD:streak>.46?Blocks.SAND:Blocks.CLAY).getDefaultState();
                } else if(p.id().equals("heather_highlands") && weathering>.54 && streak>.48)
                    top=(streak>.70?Blocks.PODZOL:weathering>.70?Blocks.MOSS_BLOCK:Blocks.COARSE_DIRT).getDefaultState();
                else if(p.group().equals("jungle") && weathering>.54 && streak>.48)
                    top=(streak>.66?Blocks.MOSS_BLOCK:weathering>.70?Blocks.PODZOL:Blocks.ROOTED_DIRT).getDefaultState();
                else if(p.group().equals("marsh") && weathering>.55)
                    top=(streak>.54?Blocks.MOSS_BLOCK:Blocks.ROOTED_DIRT).getDefaultState();
                else if(p.group().equals("tundra") && weathering>.56 && streak>.46)
                    top=(streak>.66?Blocks.MOSS_BLOCK:Blocks.COARSE_DIRT).getDefaultState();
                else if(p.group().equals("coldcoast") && original<=66 && streak>.36)
                    top=(weathering>.55?Blocks.STONE:Blocks.GRAVEL).getDefaultState();
                else if(p.group().equals("boreal") && weathering>.56 && streak>.40)
                    top=(streak>.60?Blocks.MOSS_BLOCK:Blocks.PODZOL).getDefaultState();
                else if(p.group().equals("upland") && p.motif().equals("tor") && streak>.64)
                    top=Blocks.GRANITE.getDefaultState();
                else if(p.id().equals("dolomite_spires") && original>150 && weathering>.66 && streak>.45)
                    top=Blocks.SNOW_BLOCK.getDefaultState();
                else if(p.group().equals("river") && !w.wet() && original>w.level()+1) {
                    // Lush vegetated river terraces instead of bare solid gravel walls.
                    top=(weathering>.60?Blocks.GRASS_BLOCK:streak>.52?Blocks.ROOTED_DIRT:Blocks.MOSS_BLOCK).getDefaultState();
                }
            }
            // Smooth accent blending (skip harsh checkerboard on dolomite_spires ledges).
            if(!p.id().equals("red_dune_sea") && !p.id().equals("dolomite_spires")
                && (!cliff || p.pattern()==BiomeAtlas.Pattern.LEDGE) && p.accented(original,streak,weathering))
                top=p.accent();
            if(!cliff && p.id().equals("dolomite_spires") && weathering>.48 && streak>.50)
                top=Wilderness.DOLOMITE.getDefaultState();
            if(!cliff && p.id().equals("granite_tors") && weathering<.44 && streak>.32)
                top=p.torGround(streak);
            if(w.kind()!=RiverNetwork.Kind.DRY && original<=w.level()+2 && !cliff
                && Math.abs(w.distance()-w.width())<.9+2.6*weathering) {
                var reg=w.regime();
                if(w.kind()==RiverNetwork.Kind.LAKE) top=p.lakeBed(1,streak,weathering);
                else if(reg==RiverNetwork.FlowRegime.WATERFALL || reg==RiverNetwork.FlowRegime.PLUNGE_POOL || reg==RiverNetwork.FlowRegime.CASCADE)
                    top=(weathering>.52?Blocks.MOSSY_COBBLESTONE:streak>.46?Blocks.MOSS_BLOCK:Blocks.ANDESITE).getDefaultState();
                else if(reg==RiverNetwork.FlowRegime.RAPIDS)
                    top=(weathering>.58?Blocks.MOSSY_COBBLESTONE:streak>.45?Blocks.GRAVEL:Blocks.COARSE_DIRT).getDefaultState();
                else if(original<=w.level()+1)
                    top=(weathering>.60?Blocks.MUD:streak>.48?Blocks.GRAVEL:Blocks.SAND).getDefaultState();
                else
                    top=(weathering>.55?Blocks.COARSE_DIRT:Blocks.GRAVEL).getDefaultState();
            }
            if(!cliff && p.id().equals("white_salt_pans") && Math.abs(streak-.47-(weathering-.5)*.20)<.035)
                top=(weathering>.54?MarineBlocks.SALT_CRUST:Blocks.SMOOTH_SANDSTONE).getDefaultState();
            if(!cliff && (p.group().equals("coast") || p.group().equals("warmcoast")) && original>=RiverNetwork.SEA && original<=RiverNetwork.SEA+2
                && streak>.73 && weathering>.58)
                top=MarineBlocks.SALT_CRUST.getDefaultState();
            if(p.id().equals("hydrothermal_vents") && streak>.66 && weathering>.54)
                top=Blocks.MAGMA_BLOCK.getDefaultState();
            if(p.id().equals("abyssal_trench") && streak>.72)
                top=(weathering>.55?Blocks.OBSIDIAN:Blocks.BLACKSTONE).getDefaultState();
            if(p.id().equals("basalt_lava_fields") && !cliff && streak>.76 && weathering>.52)
                top=Blocks.MAGMA_BLOCK.getDefaultState();
            if(p.id().equals("volcanic_caldera") && streak>.68)
                top=(weathering>.58?Blocks.MAGMA_BLOCK:Blocks.OBSIDIAN).getDefaultState();
            if(!cliff && !w.wet() && w.kind()==RiverNetwork.Kind.LAKE && original>=w.level() && original<=w.level()+2
                && w.distance()<=w.width()+5 && weathering>.38)
                top=(weathering>.62?Blocks.GRAVEL:streak>.48?Blocks.ROOTED_DIRT:Blocks.MUD).getDefaultState();
            put(chunk,pos,x,original,z,top);
            // Seal any shallow vanilla 3D noise-cave pockets directly beneath the surface so caves never peek through ground/hillsides.
            if (p.group().equals("ice")) {
                sealShallowVoids(chunk,pos,x,z,original-6,original-1,Blocks.PACKED_ICE.getDefaultState());
            } else {
                sealShallowVoids(chunk,pos,x,z,original-7,original-3,p.rock());
            }
            if(p.group().equals("ice") && !p.motif().equals("moraine"))
                Caverns.carveIce(chunk,pos,source.iceCavern(x,z),x,z,original,seed);
            int nearMin=Math.min(original,Math.min(Math.min(gE,gW),Math.min(gS,gN)));
            int rockCeiling=Math.min(nearMin-10,
                original<=RiverNetwork.SEA+2 ? original-14
                : volcano.active() ? Math.min(original-18,-8)
                : original-12);
            boolean allowEntrance=chunkEntrance!=null && !volcano.active() && w.kind()==RiverNetwork.Kind.DRY
                && original>=70 && !p.group().equals("ice") && !p.group().equals("marsh")
                && !p.group().equals("coast") && !p.group().equals("warmcoast") && !p.group().equals("coldcoast");
            Caverns.carveColumn(chunk,pos,source.cavern(x,z,original),chunkEntrance,x,z,original,rockCeiling,allowEntrance,seed);
        }
    }
    private static void sealShallowVoids(Chunk c,BlockPos.Mutable pos,int x,int z,int minY,int maxY,BlockState fill) {
        int lo=Math.max(c.getBottomY()+2,minY), hi=Math.min(c.getTopY()-2,maxY);
        for(int y=lo;y<=hi;y++) {
            pos.set(x,y,z);
            if(c.getBlockState(pos).isAir()) c.setBlockState(pos,fill,false);
        }
    }
    private static void put(Chunk c,BlockPos.Mutable pos,int x,int y,int z,BlockState value) {
        if(c.isOutOfHeightLimit(y)) return;
        pos.set(x,y,z);
        if(c.getBlockState(pos)!=value) c.setBlockState(pos,value,false);
    }
}
