package dev.mcmax.wilds;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;

/** Find a floor with a clear line of sight inside a naturally generated cave. */
final class SurveyCaverns {
    record Camera(BlockPos floor,float yaw) {}

    static Camera find(ServerWorld world,int originX,int originZ,String biome) {
        Camera best=null;int bestScore=9;
        for(int dx:new int[]{0,12,-20,32,-36}) for(int dz:new int[]{0,-16,24,40}) {
            int x=originX+dx,z=originZ+dz;
            world.getChunk(x>>4,z>>4);
            int top=Math.min(110,world.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z)-33);
            for(int y=top;y>world.getBottomY()+5;y--) {
                var p=new BlockPos(x,y,z);
                if(!world.isAir(p) || !world.isAir(p.up()) || !world.isAir(p.up(2)) ||
                        !world.getBlockState(p.down()).isSolidBlock(world,p.down()))continue;
                var key=world.getBiome(p).getKey().orElseThrow().getValue();
                if(!key.getPath().equals(biome) || !key.getNamespace().equals("minecraft"))continue;
                for(int yaw=0;yaw<360;yaw+=45) {
                    int score=0;
                    for(int offset:new int[]{-22,0,22}) {
                        double angle=Math.toRadians(yaw+offset);
                        for(int d:new int[]{2,5,8,12,18}) {
                            var look=p.add((int)Math.round(-Math.sin(angle)*d),1,(int)Math.round(Math.cos(angle)*d));
                            if(!world.getBlockState(look).getCollisionShape(world,look).isEmpty())break;
                            score+=2;
                        }
                    }
                    score+=Math.min(6,world.getLightLevel(LightType.BLOCK,p.up()));
                    if(score>bestScore){bestScore=score;best=new Camera(p,yaw);}
                }
                if(bestScore>=35)return best;
            }
        }
        return best;
    }
    private SurveyCaverns() {}
}
