package dev.mcmax.checks;

import dev.mcmax.wilds.ContinentalSource;
import dev.mcmax.wilds.SkylineMap;

/** Survey the seed for a distant summit with an unobstructed foreground. */
final class VistaSurvey {
    record View(int x,int y,int z,float yaw) {}
    static View find(ContinentalSource land){
        try {
            var map=SkylineMap.sample(7400,-4400,land.metersPerBlock());
            double best=-Double.MAX_VALUE;
            int bx=0,bz=0,px=0,pz=0;float yaw=0;
            for(int x=4800;x<=9200;x+=128)for(int z=-6600;z<=-2400;z+=128){
                double ground=map.height(x,z);
                if(ground<80 || ground>260)continue;
                for(int a=0;a<360;a+=10){
                    double dx=-Math.sin(Math.toRadians(a)),dz=Math.cos(Math.toRadians(a));
                    double near=Math.max(0,(map.height(x+dx*256,z+dz*256)-ground)/256);
                    near=Math.max(near,(map.height(x+dx*640,z+dz*640)-ground)/640);
                    for(int d=1536;d<=3584;d+=256){
                        int xx=x+(int)(dx*d),zz=z+(int)(dz*d);
                        double summit=map.height(xx,zz);
                        double angle=(summit-ground)/d;
                        double score=angle-1.5*near;
                        if(score>best){best=score;bx=x;bz=z;px=xx;pz=zz;yaw=a;}
                    }
                }
            }
            int y=land.ground(bx,bz).y()+18;
            org.slf4j.LoggerFactory.getLogger("mcmax-check").info("Vista at {},{},{} yaw {} toward {},{} ({} blocks, summit Y {})",
                bx,y,bz,yaw,px,pz,Math.round(Math.hypot(px-bx,pz-bz)),land.ground(px,pz).y());
            return new View(bx,y,bz,yaw);
        } catch(Exception e){throw new IllegalStateException("Could not survey the mountain range",e);}
    }
}
