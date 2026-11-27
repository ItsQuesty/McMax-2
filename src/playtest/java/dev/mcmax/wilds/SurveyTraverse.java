package dev.mcmax.wilds;

import dev.mcmax.wilds.client.WildernessClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.slf4j.LoggerFactory;

/** Continuous player-height camera pass after the fixed-position field photographs. */
final class SurveyTraverse {
    private final Path directory;
    private final int originX,originY,originZ;
    private final double dx,dz;
    private final float yaw;
    private final Map<Long,Integer> surface;
    private final List<Double> timings=new ArrayList<>();
    private final List<String> rows=new ArrayList<>();
    private long settled,start,lastTick,lastFrame;
    private double distance,height;
    private int second;

    SurveyTraverse(Path directory,int x,int y,int z,float yaw,Map<Long,Integer> surface) {
        this.directory=directory;
        this.surface=surface;
        originX=x;originY=y;originZ=z;this.yaw=yaw;height=y+.1;
        dx=-Math.sin(Math.toRadians(yaw));dz=Math.cos(Math.toRadians(yaw));
        rows.add("second,x,y,z,surface_y,origin_x,origin_y,origin_z,biome,weather,frames,measured_seconds,frame_p50_ms,frame_p95_ms,frame_p99_ms,slowest_frame_ms");
    }
    void frame() {
        if(start==0)return;
        long now=System.nanoTime();
        if(lastFrame!=0)timings.add((now-lastFrame)/1e6);
        lastFrame=now;
    }
    boolean tick(MinecraftClient client) {
        long now=System.nanoTime();
        var p=client.player;
        if(start==0) {
            if(p.squaredDistanceTo(originX+.5,originY+.1,originZ+.5)>4)return false;
            if(settled==0)settled=now;
            if(now-settled<8_000_000_000L)return false;
            photograph(client,"start");
            start=System.nanoTime();lastTick=start;
            LoggerFactory.getLogger("mcmax-survey").info("MCMAX_SURVEY_TRAVERSE start {},{} yaw={}",originX,originZ,yaw);
            return false;
        }
        int elapsed=(int)((now-start)/1_000_000_000L);
        if(elapsed>second && !timings.isEmpty()) {
            double measured=timings.stream().mapToDouble(Double::doubleValue).sum()/1000;
            Collections.sort(timings);
            var sky=WildernessClient.frame();
            String biome=client.world.getBiome(p.getBlockPos()).getKey().orElseThrow().getValue().toString();
            int floor=surface.get(ChunkPos.toLong(p.getBlockX(),p.getBlockZ()));
            if(p.getY()<floor-.1)throw new AssertionError("Camera went beneath the ground at second "+elapsed);
            rows.add(String.format(Locale.ROOT,"%d,%.2f,%.2f,%.2f,%d,%d,%d,%d,%s,%s,%d,%.4f,%.3f,%.3f,%.3f,%.3f",
                    elapsed,p.getX(),p.getY(),p.getZ(),floor,originX,originY,originZ,biome,sky==null?"unknown":sky.air().weather().name(),
                    timings.size(),measured,percentile(.5),percentile(.95),percentile(.99),timings.getLast()));
            second=elapsed;timings.clear();
        }
        if(elapsed>=60) {
            try {Files.write(directory.resolve("traverse-ground.csv"),rows);}
            catch(IOException e){throw new IllegalStateException(e);}
            photograph(client,"finish");
            LoggerFactory.getLogger("mcmax-survey").info("MCMAX_SURVEY_TRAVERSE finish distance={} seconds={}",distance,elapsed);
            return true;
        }
        double step=Math.min(.75,(now-lastTick)*4.25e-9);lastTick=now;
        double next=distance+step,x=originX+.5+dx*next,z=originZ+.5+dz*next;
        var at=BlockPos.ofFloored(x,height,z);
        if(!client.world.isChunkLoaded(at))return false;
        int floor=surface.get(ChunkPos.toLong(at.getX(),at.getZ()));
        height=Math.max(floor+.12,height-.65);
        p.setVelocity(0,0,0);p.setPosition(x,height,z);p.setYaw(yaw);p.setPitch(6);
        distance=next;
        return false;
    }
    private double percentile(double fraction) {
        return timings.get((int)Math.ceil(timings.size()*fraction)-1);
    }
    private void photograph(MinecraftClient c,String point) {
        try(var image=ScreenshotRecorder.takeScreenshot(c.getFramebuffer())) {
            image.writeTo(directory.resolve("traverse-ground-"+point+".png"));
        } catch(IOException e){throw new IllegalStateException(e);}
    }
}
