package dev.mcmax.wilds;

import com.github.xandergos.terraindiffusionmc.pipeline.BiomeClassifier;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;
import java.util.*;
import net.minecraft.util.math.BlockPos;

/** Coarse predictions only select travel regions. Every recorded biome is checked again in generated chunks. */
final class SurveyScout {
    record Region(String target,int x,int z,double score) {}
    private static final int SIDE=144;

    static List<Region> itinerary(long seed,BlockPos spawn) throws Exception {
        return itinerary(seed,spawn,false);
    }
    static int windowWidth() {
        return SIDE*32*WorldPipelineModelConfig.latentCompression()*WorldScaleManager.getCurrentScale();
    }
    static List<Region> itinerary(long seed,BlockPos spawn,boolean polarOnly) throws Exception {
        int scale=WorldScaleManager.getCurrentScale();
        int spacing=32*WorldPipelineModelConfig.latentCompression()*scale;
        int startX=Math.floorDiv(spawn.getX(),spacing)-SIDE/2;
        int startZ=Math.floorDiv(spawn.getZ(),spacing)-SIDE/2;
        int padded=SIDE+2;
        var coarse=LocalTerrainProvider.getPipelineCoarse(startZ-1,startX-1,startZ+SIDE+1,startX+SIDE+1);
        float[] elevations=new float[padded*padded], inner=new float[SIDE*SIDE], climate=new float[4*SIDE*SIDE];
        for(int i=0;i<elevations.length;i++) {
            float w=Math.max(1e-6f,coarse.data[i+6*elevations.length]);
            float root=coarse.data[i]/w;
            elevations[i]=Math.copySign(root*root,root);
        }
        for(int z=0;z<SIDE;z++)for(int x=0;x<SIDE;x++) {
            int idx=z*SIDE+x, pad=(z+1)*padded+x+1;
            inner[idx]=elevations[pad];
            for(int channel=0;channel<4;channel++)climate[idx+channel*inner.length]=
                coarse.data[pad+(channel+2)*elevations.length]/Math.max(1e-6f,coarse.data[pad+6*elevations.length]);
        }
        short[] types=BiomeClassifier.classify(inner,climate,startZ,startX,elevations,SIDE,SIDE,spacing*WorldPipelineModelConfig.nativeResolution()/scale);
        Map<String,List<Region>> targets=new LinkedHashMap<>();
        for(int z=1;z<SIDE-1;z++)for(int x=1;x<SIDE-1;x++) {
            int idx=z*SIDE+x;
            int bx=(startX+x)*spacing+spacing/2,bz=(startZ+z)*spacing+spacing/2;
            int y=HeightConverter.convertToMinecraftHeight((short)Math.round(inner[idx]),scale);
            if(polarOnly) {
                if(types[idx]==48 && y<=62) {
                    double priority=Field.unit(seed+577,bx,bz)-Math.min(0,y)*.04;
                    add(targets,"polar_sound",bx,bz,priority);
                }
                continue;
            }
            var ground=new RiverNetwork.Ground(y+ContinentalSource.mountainLift(y),types[idx]);
            double priority=Field.unit(seed+577,bx,bz)-.42*Math.hypot(x-SIDE*.5,z-SIDE*.5)/SIDE;
            var biome=ContinentalSource.ATLAS.select(seed,bx,bz,ground,RiverNetwork.DRY,false,4);
            add(targets,biome.id(),bx,bz,priority);
            if(y>62) {
                // Dry high-relief patches and treelines can sit inside one coarse cell.
                var slope=ContinentalSource.ATLAS.select(seed,bx,bz,ground,RiverNetwork.DRY,false,29);
                if(!biome.id().equals(slope.id()))add(targets,slope.id(),bx,bz,priority-.12);
            }
            for(int axis=0;axis<2;axis++) {
                int j=idx+(axis==0?1:SIDE);
                if((inner[idx]>0)==(inner[j]>0))continue;
                double fraction=inner[idx]/(inner[idx]-inner[j]);
                int cx=bx+(axis==0?(int)(fraction*spacing):0),cz=bz+(axis==1?(int)(fraction*spacing):0);
                int type=inner[idx]>0?types[idx]:types[j];
                var shore=ContinentalSource.ATLAS.select(seed,cx,cz,new RiverNetwork.Ground(64,type),RiverNetwork.DRY,true,2);
                add(targets,shore.id(),cx,cz,priority);
            }
        }
        var order=new ArrayList<>(targets.keySet());
        Collections.shuffle(order,new java.util.Random(seed));
        targets.values().forEach(list->list.sort(Comparator.comparingDouble(Region::score).reversed()));
        if(polarOnly) {
            List<Region> out=new ArrayList<>();
            for(var r:targets.getOrDefault("polar_sound",List.of())) {
                if(out.stream().noneMatch(v->Math.hypot(v.x-r.x,v.z-r.z)<spacing*2))out.add(r);
                if(out.size()==3)break;
            }
            return out;
        }
        List<Region> result=new ArrayList<>();
        result.add(new Region("spawn",spawn.getX(),spawn.getZ(),1));
        for(int round=0;round<3;round++)
            for(String target:order)if(targets.get(target).size()>round)result.add(targets.get(target).get(round));
        return result;
    }
    private static void add(Map<String,List<Region>> targets,String name,int x,int z,double score) {
        targets.computeIfAbsent(name,id->new ArrayList<>()).add(new Region(name,x,z,score));
    }

    static Map<String,List<BlockPos>> search(ContinentalSource land,Region region) {
        Map<String,List<BlockPos>> sites=new LinkedHashMap<>();
        // Keep groups of nearby waypoints together so one detailed inference serves a whole transect.
        for(int dz=-88;dz<=88;dz+=16)for(int dx=-88;dx<=88;dx+=16) {
            int x=region.x+dx,z=region.z+dz;
            var c=land.column(x,z);
            int y=c.water().wet()?c.water().level():c.ground().y();
            sites.computeIfAbsent(c.palette().id(),id->new ArrayList<>()).add(new BlockPos(x,y,z));
        }
        return sites;
    }
}
