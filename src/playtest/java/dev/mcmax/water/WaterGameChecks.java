package dev.mcmax.water;

import net.minecraft.block.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.LoggerFactory;

public final class WaterGameChecks {
    public static BlockPos checkLake(ServerWorld world,WatershedLandscape land) {
        var network=land.rivers();
        long region=RiverNetwork.cell(5888,6400);
        for(int ring=0;ring<=5;ring++) for(int i=-ring;i<=ring;i++) for(int j=-ring;j<=ring;j++) {
            if(Math.max(Math.abs(i),Math.abs(j))!=ring)continue;
            var n=network.node(Field.key(Field.x(region)+i,Field.z(region)+j));
            if(n.y()<=RiverNetwork.SEA || network.outlet(n.key()).key()!=n.key())continue;
            var lake=network.sample(n.x(),n.z(),n.y());
            if(lake.kind()!=RiverNetwork.Kind.LAKE || lake.width()<12)continue;
            BlockPos surface=new BlockPos(n.x(),lake.level(),n.z());
            world.getChunk(n.x()>>4,n.z()>>4);
            if(!world.getBlockState(surface).isOf(Blocks.WATER) || !world.isAir(surface.up()))continue;
            var weather=WatershedMod.weather;
            var runtime=WatershedMod.runtime(world);
            try {
                WatershedMod.weather=(w,x,z)->new WatershedMod.Forcing(1,18,0,0,1008,false);
                runtime.adjust(n.x(),n.z());
                if(!world.getBlockState(surface.up(3)).isOf(Blocks.WATER))throw new AssertionError("No storm rise on wet lake");
                WatershedMod.weather=(w,x,z)->WatershedMod.Forcing.CALM;
                runtime.adjust(n.x(),n.z());
                if(!world.isAir(surface.up()) || !world.isAir(surface.up(3)))throw new AssertionError("Storm rise did not recede");
                world.setBlockState(surface,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
                WatershedMod.weather=(w,x,z)->new WatershedMod.Forcing(1,18,0,0,1008,false);
                runtime.adjust(n.x(),n.z());
                if(!world.isAir(surface.up()))throw new AssertionError("Storm placed water above drained surface");
                world.setBlockState(surface,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
            } finally {WatershedMod.weather=weather;}
            LoggerFactory.getLogger("mcmax-check").info("Verified lake at {} depth {}, storm rise and recession, and drained-surface guard",
                surface,lake.level()-lake.bed());
            return surface;
        }
        throw new AssertionError("No open lake in the test region");
    }
    public static BlockPos prepareVessel(ServerWorld world,ServerPlayerEntity player) {
        BlockPos spawn=player.getBlockPos();
        BlockPos a=new BlockPos((spawn.getX() & -16)+8,spawn.getY()+48,(spawn.getZ() & -16)+8);
        for(int x=-1;x<=2;x++) for(int z=-1;z<=1;z++) {
            BlockPos q=a.add(x,0,z);
            world.setBlockState(q.down(),Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
            world.setBlockState(q,z==0 && (x==0 || x==1)?Blocks.AIR.getDefaultState():Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        BlockPos cross=a.south(5);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            BlockPos q=cross.add(x,0,z);
            world.setBlockState(q.down(),Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
            world.setBlockState(q,Math.abs(x)+Math.abs(z)<=1?Blocks.AIR.getDefaultState():Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        world.setBlockState(cross,FiniteWater.state(8),Block.NOTIFY_LISTENERS);
        world.scheduleFluidTick(cross,world.getFluidState(cross).getFluid(),1);
        // Emulate a dormant water block from disk without triggering placement or neighbour callbacks.
        var suspended=a.up(3);
        var chunk=world.getWorldChunk(a);
        chunk.getSection(chunk.getSectionIndex(suspended.getY())).setBlockState(
            suspended.getX()&15,suspended.getY()&15,suspended.getZ()&15,FiniteWater.state(8));
        return a;
    }
    public static boolean vesselSettled(ServerWorld world,BlockPos a) {
        BlockPos cross=a.south(5);
        int total=FiniteWater.units(world.getBlockState(cross));
        for(Direction d:Direction.Type.HORIZONTAL){
            int arm=FiniteWater.units(world.getBlockState(cross.offset(d)));
            if(arm<1 || arm>2)return false;
            total+=arm;
        }
        return world.isAir(a.up(3)) && total==8 && FiniteWater.units(world.getBlockState(a))==4 && FiniteWater.units(world.getBlockState(a.east()))==4;
    }
    public static void run(ServerWorld world,ServerPlayerEntity player,WatershedLandscape land) {
        BlockPos spawn=player.getBlockPos();
        // Compare the river graph to actual source blocks on both sides of real chunk borders.
        int checked=0,predicted=0;
        boolean built=false;
        for(int x=(spawn.getX()>>4)*16-160;x<=spawn.getX()+160 && (checked<20 || !built);x+=16)
            for(int z=spawn.getZ()-144;z<=spawn.getZ()+144 && (checked<20 || !built);z+=2){
                var left=land.rivers().sample(x-1,z,land.ground(x-1,z).y());
                var right=land.rivers().sample(x,z,land.ground(x,z).y());
                if(!left.wet() || !right.wet() || left.reach()!=right.reach())continue;
                predicted++;
                var l=world.getBlockState(new BlockPos(x-1,left.level(),z));var r=world.getBlockState(new BlockPos(x,right.level(),z));
                if(!l.getFluidState().isEmpty() && !r.getFluidState().isEmpty()) checked++;
                else if(predicted<=3) LoggerFactory.getLogger("mcmax-check").info("River sample {},{},{} actual blocks {} / {}",x,right.level(),z,l,r);
                if(!built && right.distance()<1.6 && right.level()-right.bed()>=2 && right.kind()!=RiverNetwork.Kind.LAKE) {
                    gateTest(world,player,land,new BlockPos(x,right.level(),z),right);
                    built=true;
                }
            }
        if(checked==0) throw new AssertionError("No generated water crossing a chunk boundary in "+predicted+" predicted wet pairs");
        LoggerFactory.getLogger("mcmax-check").info("Finite-water volume conserved in game; verified {} wet cross-boundary columns",checked);
        if(!built)throw new AssertionError("Did not reach the engineering test cross-section");
        CanalGameChecks.verify(world,player,land);
    }
    private static void gateTest(ServerWorld world,ServerPlayerEntity player,WatershedLandscape land,BlockPos center,RiverNetwork.Water channel){
        int span=(int)Math.ceil(channel.width()*2+3);
        for(int i=-span;i<=span;i++) {
            int x=(int)Math.round(center.getX()-channel.dz()*i),z=(int)Math.round(center.getZ()+channel.dx()*i);
            world.getChunk(x>>4,z>>4);
            var w=land.rivers().sample(x,z,land.ground(x,z).y());
            if(!w.wet() || w.reach()!=channel.reach())continue;
            for(int y=w.bed();y<=w.level();y++)
                world.setBlockState(new BlockPos(x,y,z),Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        world.setBlockState(center,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        BlockPos here=center.add(0,1,3);player.teleport(world,here.getX()+.5,here.getY(),here.getZ()+.5,180,15);
        ItemStack original=player.getMainHandStack().copy(),stone=new ItemStack(Blocks.STONE);
        player.setStackInHand(Hand.MAIN_HAND,stone);
        var hit=new BlockHitResult(Vec3d.ofCenter(center.down()).add(0,.5,0),Direction.UP,center.down(),false);
        player.interactionManager.interactBlock(player,world,stone,Hand.MAIN_HAND,hit);
        var r=WatershedMod.runtime(world);r.tick();
        var state=world.getPersistentStateManager().getOrCreate(WaterworksState.TYPE,"mcmax_watersheds");
        if(state.dams.isEmpty())throw new AssertionError("A complete player-built dam was not detected at "+center+" last block "+world.getBlockState(center));
        var tag=state.writeNbt(new NbtCompound(),world.getRegistryManager());
        var recovered=WaterworksState.TYPE.deserializer().apply(tag,world.getRegistryManager());
        if(!recovered.dams.equals(state.dams))throw new AssertionError("Dam failed saved-state round trip");
        world.getServer().getSaveProperties().getMainWorldProperties().setTime((world.getTime()/40+3)*40);
        BlockPos downstream=awaitDrawdown(world,r,state,land,center,channel);
        player.interactionManager.tryBreakBlock(center.down());r.tick();
        if(!state.dams.isEmpty() || !world.getBlockState(center).isOf(Blocks.STONE))
            throw new AssertionError("An underwater opening must pass flow beneath a solid crossing");
        long deadline=System.nanoTime()+30_000_000_000L;
        while(FiniteWater.units(world.getBlockState(downstream))==0 && System.nanoTime()<deadline)r.tick();
        if(FiniteWater.units(world.getBlockState(downstream))<=0)
            throw new AssertionError("Water failed to return after the breach at "+downstream
                +" saved block="+state.managed.get(downstream.asLong())+" cuts="+state.cuts.size()+" "+r.report(downstream.getX(),downstream.getZ()));
        player.setStackInHand(Hand.MAIN_HAND,original);
        LoggerFactory.getLogger("mcmax-check").info("Player-built dam at {} dried and restored a water block on a downstream reach at {}",center,downstream);
    }
    private static BlockPos awaitDrawdown(ServerWorld world,WaterRuntime runtime,WaterworksState state,
                                         WatershedLandscape land,BlockPos dam,RiverNetwork.Water channel) {
        var network=land.rivers();
        Set<Long> receivers=new HashSet<>();
        long reach=channel.reach();
        for(int i=0;i<4;i++){
            var next=network.receiver(reach);
            if(next.key()==reach)break;
            receivers.add(next.key());reach=next.key();
            world.getChunk(next.x()>>4,next.z()>>4);
        }
        long deadline=System.nanoTime()+30_000_000_000L;
        while(System.nanoTime()<deadline){
            runtime.tick();
            for(var entry:state.managed.entrySet()){
                if((entry.getValue()&15)!=0 || (entry.getValue()>>4)==0)continue;
                BlockPos p=BlockPos.fromLong(entry.getKey());
                if(ChunkPos.toLong(p)==ChunkPos.toLong(dam) || FiniteWater.units(world.getBlockState(p))!=0)continue;
                var water=network.sample(p.getX(),p.getZ(),land.ground(p.getX(),p.getZ()).y());
                if(water.wet() && receivers.contains(water.reach()))return p;
            }
            if(state.managed.isEmpty())java.util.concurrent.locks.LockSupport.parkNanos(100_000);
        }
        throw new AssertionError("No downstream water block responded across a chunk boundary at "+dam+" receivers="+receivers.size());
    }
    private WaterGameChecks() {}
}
