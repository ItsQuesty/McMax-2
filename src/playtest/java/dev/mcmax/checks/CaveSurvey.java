package dev.mcmax.checks;

import dev.mcmax.wilds.*;
import net.minecraft.block.Blocks;
import java.util.*;
import net.minecraft.entity.effect.*;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.slf4j.LoggerFactory;

final class CaveSurvey {
    // A shaded camera looks across air at two opaque red panels, with open sky in the slit.
    // At 12 chunks the panels sit in the shader's far-terrain handoff.
    static BlockPos depthScene(ServerPlayerEntity player, int distance) {
        var world = player.getServerWorld();
        var feet = world.getSpawnPos().withY(world.getTopY() - 34);
        var panel = feet.south(distance);
        for (int x = -17; x <= 17; x++) {
            for (int z = -17; z <= 17; z++) {
                world.setBlockState(feet.add(x, 5, z), Blocks.DEEPSLATE.getDefaultState());
            }
        }
        world.setBlockState(feet.down(), Blocks.DEEPSLATE.getDefaultState());
        for (int x = -14; x <= 14; x++) {
            if (Math.abs(x) < 2) continue;
            for (int y = -8; y <= 10; y++) {
                world.setBlockState(panel.add(x, y, 0), Blocks.RED_CONCRETE.getDefaultState());
            }
        }
        world.setTimeOfDay(6000);
        player.changeGameMode(GameMode.CREATIVE);
        player.teleport(world, feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0, 0);
        return panel.east(8);
    }
    private static boolean walkable(ServerWorld world,BlockPos feet){
        return world.getBlockState(feet.down()).isSolidBlock(world,feet.down())
            && world.getBlockState(feet).getCollisionShape(world,feet).isEmpty()
            && world.getFluidState(feet).isEmpty()
            && world.getBlockState(feet.up()).getCollisionShape(world,feet.up()).isEmpty();
    }
    private static List<BlockPos> approach(ServerWorld world,BlockPos start){
        var previous=new HashMap<BlockPos,BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        previous.put(start,start);queue.add(start);
        while(!queue.isEmpty() && previous.size()<3500){
            var p=queue.removeFirst();
            if(p.getSquaredDistance(start)>=24*24){
                var route=new ArrayList<BlockPos>();
                while(!p.equals(start)){route.add(p);p=previous.get(p);}
                route.add(start);return route;
            }
            for(var dir:net.minecraft.util.math.Direction.Type.HORIZONTAL){
                var q=p.offset(dir);
                for(int dy:new int[]{0,1,-1}){
                    var n=q.up(dy);
                    if(!previous.containsKey(n) && walkable(world,n)
                        && (dy==0 || world.isAir((dy>0?p:n).up(2)))){
                        previous.put(n,p);queue.add(n);break;
                    }
                }
            }
        }
        return List.of();
    }

    private static boolean traverse(ServerPlayerEntity player,ServerWorld world,List<BlockPos> path){
        var first=path.getFirst();
        player.teleport(world,first.getX()+.5,first.getY(),first.getZ()+.5,0,0);
        for(int i=1;i<path.size();i++){
            var next=path.get(i);
            double rise=next.getY()-player.getY();
            if(rise>0)player.move(net.minecraft.entity.MovementType.SELF,new net.minecraft.util.math.Vec3d(0,rise,0));
            for(int step=0;step<4;step++){
                double dx=(next.getX()+.5-player.getX())/(4-step);
                double dz=(next.getZ()+.5-player.getZ())/(4-step);
                player.move(net.minecraft.entity.MovementType.SELF,new net.minecraft.util.math.Vec3d(dx,0,dz));
            }
            player.move(net.minecraft.entity.MovementType.SELF,new net.minecraft.util.math.Vec3d(0,-1.05,0));
            if(player.squaredDistanceTo(next.getX()+.5,next.getY(),next.getZ()+.5)>.09)return false;
        }
        return true;
    }
    static BlockPos visit(ServerPlayerEntity player,ContinentalSource land,Caverns.Habitat habitat) {
        var world=player.getServerWorld();
        int ox=world.getSpawnPos().getX(),oz=world.getSpawnPos().getZ();
        boolean ice=habitat==Caverns.Habitat.ICE;
        if(ice){ox=-16736;oz=-3936;}
        for(int r=0;r<200;r++)for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
            if(Math.max(Math.abs(i),Math.abs(j))!=r)continue;
            int x=ox+5*i,z=oz+5*j;
            var s=ice?land.iceCavern(x,z):land.cavern(x,z,80);
            if(s==null || s.habitat()!=habitat || s.chamber()<.25)continue;
            if(habitat==Caverns.Habitat.FERN && s.liquidLevel()==Integer.MIN_VALUE
                || habitat==Caverns.Habitat.BASALT && s.bridge()==Integer.MIN_VALUE
                || habitat==Caverns.Habitat.CALCITE && s.liquidLevel()==Integer.MIN_VALUE)continue;
            if(!ice)s=land.cavern(x,z,land.ground(x,z).y());
            if(s==null)continue;
            var target=new BlockPos(x,s.floor()+1,z);
            switch(habitat){
                case ICE -> {target=new BlockPos(x,s.roof(),z);if(!world.getBlockState(target).isOf(Blocks.BLUE_ICE) && !world.getBlockState(target).isOf(Blocks.PACKED_ICE))continue;}
                case FERN -> {if(world.isSkyVisible(target.up(3)) || !world.getFluidState(target).isIn(FluidTags.WATER))continue;}
                case CALCITE -> {if(!world.getFluidState(target).isIn(FluidTags.WATER))continue;}
                case BASALT -> {
                    if(s.bridge()-s.floor()<10 || s.bridge()==Integer.MIN_VALUE || s.liquidLevel()<s.floor()+1)continue;
                    if(!world.getFluidState(target).isIn(FluidTags.LAVA))continue;
                    target=new BlockPos(x,s.bridge(),z);
                    if(!world.isAir(target.down(5)) || !world.getBlockState(target).isSolidBlock(world,target))continue;
                }
            }
            for(int distance:new int[]{19,13,9})for(int angle=0;angle<360;angle+=30){
                double a=Math.toRadians(angle);
                int px=x+(int)(distance*Math.cos(a)),pz=z+(int)(distance*Math.sin(a));
                var cam=ice?land.iceCavern(px,pz):land.cavern(px,pz,land.ground(px,pz).y());
                if(cam==null)continue;
                for(int y=cam.floor()+1;y<=Math.min(cam.roof()-2,cam.floor()+34);y++){
                    var feet=new BlockPos(px,y,pz);
                    if(!walkable(world,feet) || !world.getBiome(feet).getKey().orElseThrow().getValue().getPath().equals(habitat.id))continue;
                    if(habitat==Caverns.Habitat.CALCITE && (y-target.getY()>7 || y<target.getY()+1))continue;
                    if(habitat==Caverns.Habitat.BASALT && (y<target.getY()+2 || y>target.getY()+13))continue;
                    double aim=target.getY()+(habitat==Caverns.Habitat.FERN?9:ice?-1:1);
                    boolean visible=true;
                    for(int step=1;step<distance;step++){
                        double f=(double)step/distance;
                        var ray=BlockPos.ofFloored(px+.5+(x-px)*f,y+1.62+(aim-y-1.62)*f,pz+.5+(z-pz)*f);
                        if(world.getBlockState(ray).isOpaqueFullCube(world,ray)){visible=false;break;}
                    }
                    if(!visible)continue;
                    var path=approach(world,feet);
                    if(path.isEmpty())continue;
                    player.changeGameMode(GameMode.CREATIVE);
                    if(!traverse(player,world,path))continue;
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,12000,0,false,false));
                    float yaw=(float)-Math.toDegrees(Math.atan2(x-px,z-pz));
                    float pitch=(float)-Math.toDegrees(Math.atan2(aim-y-1.62,distance));
                    player.teleport(world,px+.5,y,pz+.5,yaw,pitch);
                    LoggerFactory.getLogger("mcmax-check").info("CAVE_SURVEY {} feet {},{},{} landmark {} route {} steps",habitat.id,px,y,pz,target,path.size()-1);
                    return feet;
                }
            }
        }
        throw new AssertionError("No accessible landmark for "+habitat.id);
    }
    private CaveSurvey(){}
}

