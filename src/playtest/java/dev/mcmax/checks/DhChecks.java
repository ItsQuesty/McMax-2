package dev.mcmax.checks;

import com.seibel.distanthorizons.api.DhApi;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;

final class DhChecks {
    static boolean hasDistantTerrain(MinecraftClient client) {
        var level=DhApi.Delayed.worldProxy.getSinglePlayerLevel();
        if(level==null) return false;
        int x=client.player.getBlockX(),z=client.player.getBlockZ();
        var repo=DhApi.Delayed.terrainRepo;var cache=repo.createSoftCache();
        int nearRadius=client.options.getViewDistance().getValue()*16;
        for(int offset:new int[]{576,384,256,144,112,80,48,16}) for(int dir=0;dir<16;dir++){
            int distance=nearRadius+offset;
            int xx=x+(int)Math.round(distance*Math.cos(dir*Math.PI/8)),zz=z+(int)Math.round(distance*Math.sin(dir*Math.PI/8));
            var result=repo.getColumnDataAtBlockPos(level,xx,zz,cache);
            if(result.success && result.payload!=null && result.payload.length>0) {
                LoggerFactory.getLogger("mcmax-check").info("DH stored a real column at {},{} ({} blocks from viewpoint, {} vertical runs)",xx,zz,distance,result.payload.length);
                return true;
            }
        }
        return false;
    }
}
