package dev.mcmax.water;

import java.util.*;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.slf4j.LoggerFactory;

/** Trace a level route and check the hull and headroom against generated blocks, including turns. */
public final class HydrologyPass {
    public record View(int x,int y,int z,float yaw) {}
    private record Site(RiverNetwork.Node node,RiverNetwork.Water water) {}
    private record Path(int x,int z,int length) {}
    private static final int[] DX={1,-1,0,0},DZ={0,0,1,-1};

    public static View check(ServerWorld world,WatershedLandscape land) {
        var net=land.rivers();
        for(int[] origin:new int[][]{{5909,6383},{-800,-756},{0,0},{2518,-1701},{-4228,1358},{-7300,-4100}}) {
            long near=RiverNetwork.cell(origin[0],origin[1]);
            List<Site> sites=new ArrayList<>();
            for(int dz=-10;dz<=10;dz++)for(int dx=-10;dx<=10;dx++){
                var n=net.node(Field.key(Field.x(near)+dx,Field.z(near)+dz));
                if(n.y()<=RiverNetwork.SEA || net.outlet(n.key()).key()!=n.key())continue;
                var w=net.sample(n.x(),n.z(),n.y());
                if(w.kind()==RiverNetwork.Kind.LAKE && w.wet() && w.width()>=65)sites.add(new Site(n,w));
            }
            sites.sort(Comparator.comparingDouble((Site s)->s.water.width()).reversed());
            LoggerFactory.getLogger("mcmax-check").info("Hydrology survey around {},{} has {} large basins",origin[0],origin[1],sites.size());
            for(var site:sites) {
                if(trace(null,net,site)==null)continue;
                var path=trace(world,net,site);
                if(path==null)continue;
                int cx=site.node.x(),cz=site.node.z(),y=site.water.level(),x=path.x,z=path.z;
                int span=0;
                for(int[] dir:new int[][]{{1,0},{0,1},{1,1},{1,-1}}) {
                    int steps=1;
                    for(int sign:new int[]{1,-1})for(int d=1;d<256;d++){
                        int px=cx+sign*d*dir[0],pz=cz+sign*d*dir[1];
                        var w=net.sample(px,pz,net.terrainAt(px,pz).y());
                        if(w.kind()!=RiverNetwork.Kind.LAKE || w.reach()!=site.water.reach() || !w.wet()
                            || !world.getFluidState(new BlockPos(px,y,pz)).isIn(FluidTags.WATER))break;
                        steps++;
                    }
                    span=Math.max(span,(int)(steps*Math.hypot(dir[0],dir[1])));
                }
                LoggerFactory.getLogger("mcmax-check").info("MCMAX_SAILING_ROUTE river {},{} lake {},{} openSpan={} Y={} route={} width>=3 depth>=2",
                    x,z,cx,cz,span,y,path.length);
                double dist=Math.hypot(cx-x,cz-z);
                int vx=x-(int)(20*(cx-x)/dist),vz=z-(int)(20*(cz-z)/dist);
                int eye=Math.max(y+10,world.getTopY(Heightmap.Type.WORLD_SURFACE,vx,vz)+5);
                return new View(vx,eye,vz,(float)-Math.toDegrees(Math.atan2(cx-vx,cz-vz)));
            }
        }
        throw new AssertionError("No open river-to-lake route found on the survey seed");
    }

    private static Path trace(ServerWorld world,RiverNetwork net,Site site) {
        int cx=site.node.x(),cz=site.node.z(),y=site.water.level();
        Map<Long,Boolean> clearance=new HashMap<>();
        Map<Long,Integer> visited=new HashMap<>();
        ArrayDeque<Long> queue=new ArrayDeque<>();
        long start=Field.key(cx,cz);
        queue.add(start);visited.put(start,0);
        while(!queue.isEmpty()){
            long col=queue.removeFirst();
            int x=Field.x(col),z=Field.z(col),length=visited.get(col);
            var water=net.sample(x,z,net.terrainAt(x,z).y());
            if(!water.wet() || water.level()!=y || y-water.bed()<2)continue;
            if(water.kind()==RiverNetwork.Kind.RIVER && water.width()>=6 && water.distance()<water.width()*.70
                && Math.hypot(x-cx,z-cz)>=64)return new Path(x,z,length);
            for(int i=0;i<4;i++){
                int dx=DX[i],dz=DZ[i],px=x+4*dx,pz=z+4*dz;
                long next=Field.key(px,pz);
                if(Math.abs(px-cx)>210 || Math.abs(pz-cz)>210 || visited.containsKey(next))continue;
                if(world!=null){
                    boolean clear=true;
                    for(int j=-1;j<=5 && clear;j++)for(int k=-1;k<=1 && clear;k++){
                        int tx=x+j*dx+k*dz,tz=z+j*dz-k*dx;
                        clear=clearance.computeIfAbsent(Field.key(tx,tz),key->{
                            var at=new BlockPos(tx,y,tz);
                            return world.getFluidState(at).isIn(FluidTags.WATER) && world.getFluidState(at.down()).isIn(FluidTags.WATER)
                                && world.isAir(at.up()) && world.isAir(at.up(2));
                        });
                    }
                    if(!clear)continue;
                }
                visited.put(next,length+4);queue.add(next);
            }
        }
        return null;
    }
    private HydrologyPass() {}
}
