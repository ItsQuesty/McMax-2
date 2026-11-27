package dev.mcmax.water;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.slf4j.LoggerFactory;

/** Join two natural reaches on the fixed playtest seed using real player block-break events. */
final class CanalGameChecks {
    private record Trench(int west,int east,int z,int waterline,Map<Long,Integer> floor) {}
    private static Trench survey(WatershedLandscape land) {
        var net=land.rivers();
        for(int[] origin:new int[][]{{-800,-756},{-1150,-1030},{5909,6383},{-350,-800},{0,0}})
        for(int line=0;line<=144;line++) {
            int z=origin[1]+(line%2==0 ? line/2 : -(line+1)/2)*2;
            int west=0;
            var inlet=RiverNetwork.DRY;
            for(int x=origin[0]-224;x<=origin[0]+224;x++) {
                var water=net.sample(x,z,land.ground(x,z).y());
                if(!water.wet())continue;
                int span=x-west;
                if(inlet.wet() && span>=7 && span<=80 && water.reach()!=inlet.reach() && water.level()!=inlet.level()) {
                    int head=Math.max(inlet.level(),water.level());
                    Map<Long,Integer> cuts=new LinkedHashMap<>();
                    for(int xx=west+1;xx<x;xx++) {
                        int ground=land.ground(xx,z).y();
                        if(ground-head>6)break;
                        cuts.put(Field.key(xx,z),Math.min(ground-1,head-1));
                    }
                    if(cuts.size()==span-1){
                        var plan=Hydraulics.surveyCanals(net,cuts);
                        long from=water.level()>inlet.level()?water.reach():inlet.reach();
                        long to=from==water.reach()?inlet.reach():water.reach();
                        if(plan.levels().size()==cuts.size() && plan.diversions().contains(new Hydraulics.Diversion(from,to)))
                            return new Trench(west,x,z,head,cuts);
                    }
                }
                west=x;inlet=water;
            }
        }
        throw new AssertionError("No usable canal crossing in the survey area");
    }
    static void verify(ServerWorld world,ServerPlayerEntity player,WatershedLandscape land) {
        Trench trench=survey(land);
        int west=trench.west,east=trench.east,z=trench.z;
        Map<Long,Integer> planned=trench.floor;
        LoggerFactory.getLogger("mcmax-check").info("Surveyed canal at X {} to {}, Z {}, head {}",west,east,z,trench.waterline);
        var runtime=WatershedMod.runtime(world);
        var state=world.getPersistentStateManager().getOrCreate(WaterworksState.TYPE,"mcmax_watersheds");
        var columns=new java.util.ArrayList<>(planned.entrySet());
        if(land.rivers().sample(west,z,land.ground(west,z).y()).level()<trench.waterline)
            java.util.Collections.reverse(columns);
        int dug=0;
        for(var cut:columns){
            int x=Field.x(cut.getKey());
            world.getChunk(x>>4,z>>4);
            int top=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)-1;
            int floor=Math.min(top-1,cut.getValue());
            player.teleport(world,x+1.5,top+2,z+.5,90,45);
            for(int y=top;y>=floor;y--){
                var p=new BlockPos(x,y,z);
                var block=world.getBlockState(p);
                if(!block.isAir() && !block.isOf(Blocks.WATER))player.interactionManager.tryBreakBlock(p);
            }
            if(++dug==3) {
                long until=System.nanoTime()+10_000_000_000L;
                BlockPos tip=new BlockPos(x,floor,z);
                while(world.getFluidState(tip).isEmpty() && System.nanoTime()<until){
                    runtime.tick();LockSupport.parkNanos(150_000);
                }
                if(world.getFluidState(tip).isEmpty())throw new AssertionError("Blind canal failed to fill at "+tip);
                LoggerFactory.getLogger("mcmax-check").info("Verified a three-column blind canal filled through actual excavations at {}",tip);
            }
        }
        long deadline=System.nanoTime()+30_000_000_000L;
        do {
            runtime.tick();
            if(state.cuts.keySet().containsAll(planned.keySet())){
                String report=runtime.report(west,z);
                if(!report.contains(" • 0 routed canals • ")){
                    long wet=planned.entrySet().stream().filter(e->!world.getFluidState(
                        new BlockPos(Field.x(e.getKey()),state.cuts.get(e.getKey()),Field.z(e.getKey()))).isEmpty()).count();
                    if(wet<planned.size())continue;
                    var saved=WaterworksState.TYPE.deserializer().apply(state.writeNbt(new NbtCompound(),world.getRegistryManager()),world.getRegistryManager());
                    if(!saved.cuts.equals(state.cuts) || !saved.mouthMasks.equals(state.mouthMasks)
                        || !saved.managed.equals(state.managed))throw new AssertionError("Canal beds, intakes or stored water failed saved-state round trip");
                    LoggerFactory.getLogger("mcmax-check").info("Player dug a {}-column diversion between natural channels at {},{} and {},{}; server reports {}",planned.size(),west,z,east,z,report);
                    return;
                }
            }
            LockSupport.parkNanos(150_000);
        } while(System.nanoTime()<deadline);
        throw new AssertionError("Excavated canal failed. Recorded "+state.cuts.size()+" columns. "+runtime.report(west,z));
    }
    private CanalGameChecks() {}
}
