package dev.mcmax.wilds;

import com.google.gson.Gson;
import com.mojang.serialization.JsonOps;
import dev.mcmax.wilds.client.WildernessClient;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.level.LevelInfo;
import org.slf4j.LoggerFactory;

/** Release-client field photography. Only the playtest jar contains this entry point. */
public final class BiomeFieldSurvey {
    private static final Gson JSON=new Gson();
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("mcmax-survey");
    private final long seed=Long.getLong("mcmax.surveySeed");
    private final String batch=System.getProperty("mcmax.surveyBatch","a");
    private final boolean releasePass=batch.equals("release-041");
    private final boolean ridgePass=batch.equals("lookout-041");
    private int passSite;
    private final boolean atlas=batch.startsWith("atlas");
    private final boolean revisit=Boolean.getBoolean("mcmax.surveyRevisit");
    private final boolean routeOnly=Boolean.getBoolean("mcmax.surveyRouteOnly");
    private final int probeLimit=Integer.getInteger("mcmax.surveyProbes",64);
    private final Map<String,List<Visit>> previous=new HashMap<>();
    private final Set<String> knownInA=new HashSet<>();
    private final Deque<Stop> pending=new ArrayDeque<>();
    private final List<Double> frames=new ArrayList<>();
    private Iterator<SurveyScout.Region> regions;
    private Path directory;
    private boolean created,initialized,working,shooting;
    private boolean scannedSaved;
    private int startTicks,probes,serial;
    private int polarWindow;
    private int caveStage;
    private final Map<String,BlockPos> caveOrigins=new HashMap<>();
    private long arrive,ready,begin,lastFrame;
    private long firstView,heartbeat;
    private Visit skySite;
    private int skyStage;
    private Visit mountainSite;
    private int horizonStage;
    private volatile SurveyTraverse traverse;
    private volatile Visit arrived;
    private volatile boolean exhausted;
    private volatile Throwable error;
    private record Stop(String id,List<BlockPos> points) {}
    private static final class Visit {
        String biome,seed,batch,world,view,file,weather,mesh,study;
        int x,y,z,localBiomeSamples,totalColumns,wetColumns,canopyColumns,groundRelief,waterDepth,frames;
        Integer blockLight,skyLight;
        float yaw,pitch;
        long dayTime;
        double readySeconds,frameP50,frameP95,frameP99;
        Double windMetersPerSecond,rainIntensity,visibilityBlocks;
        Map<String,Integer> ground=new TreeMap<>(),cover=new TreeMap<>(),animals=new TreeMap<>();
    }

    public void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.END.register(context->{
            var walk=traverse;
            if(walk!=null)walk.frame();
            if(!shooting)return;
            long now=System.nanoTime();
            if(lastFrame!=0)frames.add((now-lastFrame)/1e6);
            lastFrame=now;
        });
    }
    private void tick(MinecraftClient client) {
        if(error!=null)throw new IllegalStateException("Field survey failed",error);
        if(!created) {
            if(client.currentScreen==null || client.getOverlay()!=null || ++startTicks<25)return;
            created=true;
            client.options.pauseOnLostFocus=false;client.options.hudHidden=true;
            client.options.getViewDistance().setValue(12);client.options.getSimulationDistance().setValue(6);
            String world="mcmax-survey-"+batch+"-"+Long.toString(System.currentTimeMillis(),36);
            directory=client.runDirectory.toPath().resolve(releasePass || ridgePass?"field-pass-041":"field-survey-040").resolve(batch);
            try {
                Files.createDirectories(directory);
                Path firstSeed=directory.resolveSibling("a").resolve("waypoints.tsv");
                if(batch.equals("b") && Files.isRegularFile(firstSeed))
                    for(String line:Files.readAllLines(firstSeed))knownInA.add(line.split("\\t",2)[0]);
                try(var paths=Files.walk(directory.getParent(),2)) {
                    for(Path p:paths.filter(path->path.getFileName().toString().equals("observations.jsonl")).toList())
                        for(String line:Files.readAllLines(p)) {
                            var old=JSON.fromJson(line,Visit.class);
                            if(releasePass || ridgePass)continue;
                            if(Files.isRegularFile(p.getParent().resolve(old.file)) && !rejected(p.getParent(),old.file))remember(old);
                        }
                }
            } catch(IOException e){throw new IllegalStateException(e);}
            if(releasePass || ridgePass) {
                Path record=directory.resolve("world.txt");
                try {
                    if(Files.exists(record)) {
                        String name=Files.readString(record).trim();
                        if(Files.isRegularFile(client.runDirectory.toPath().resolve("saves").resolve(name).resolve("level.dat"))) {
                            client.createIntegratedServerLoader().start(name,()->{throw new IllegalStateException("Pass save did not open");});
                            return;
                        }
                    }
                    Files.writeString(record,world);
                } catch(IOException e){throw new IllegalStateException(e);}
            }
            var saved=previous.values().stream().flatMap(List::stream).filter(v->v.batch.equals(batch) &&
                v.seed.equals(Long.toString(seed))).findFirst();
            if(saved.isPresent() && Files.isRegularFile(client.runDirectory.toPath().resolve("saves").resolve(saved.get().world).resolve("level.dat"))) {
                client.createIntegratedServerLoader().start(saved.get().world,()->{throw new IllegalStateException("Survey save did not open");});
                return;
            }
            GameRules rules=new GameRules();rules.get(GameRules.SPAWN_CHUNK_RADIUS).set(0,null);
            rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false,null);
            var info=new LevelInfo(world,GameMode.CREATIVE,false,Difficulty.NORMAL,true,rules,DataConfiguration.SAFE_MODE);
            client.createIntegratedServerLoader().createAndStart(world,info,new GeneratorOptions(seed,true,false),r->
                r.get(RegistryKeys.WORLD_PRESET).getOrThrow(RegistryKey.of(RegistryKeys.WORLD_PRESET,
                    Identifier.of("mcmax2",atlas?"field_atlas":"continents"))).createDimensionsRegistryHolder(),client.currentScreen);
            return;
        }
        if(client.player==null || client.world==null || client.getServer()==null || client.getOverlay()!=null)return;
        if(client.currentScreen!=null) {
            if(client.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen)client.setScreen(null);
            shooting=false;ready=0;begin=0;firstView=0;lastFrame=0;frames.clear();return;
        }
        if(traverse!=null) {
            if(traverse.tick(client)) {traverse=null;exhausted=true;}
            return;
        }
        if(exhausted){LOG.info("MCMAX_SURVEY_FINISHED {} probes={} photographs={}",batch,probes,serial);client.scheduleStop();return;}
        if(!initialized) {
            if(!net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse())throw new AssertionError("Inactive shaders");
            initialized=true;
        }
        if(!working) {
            working=true;arrive=System.nanoTime();ready=0;begin=0;lastFrame=0;firstView=0;heartbeat=0;frames.clear();
            client.getServer().execute(()->{
                try {next(client.getServer().getOverworld(),client.getServer().getPlayerManager().getPlayerList().getFirst());}
                catch(Throwable e){error=e;}
            });
            return;
        }
        var visit=arrived;if(visit==null)return;
        long now=System.nanoTime();
        if(firstView==0){firstView=now;heartbeat=now;}
        var point=new BlockPos(visit.x,visit.y,visit.z);
        client.player.setVelocity(0,0,0);
        double drift=client.player.squaredDistanceTo(visit.x+.5,visit.y+.1,visit.z+.5);
        if(now-heartbeat>12_000_000_000L) {
            LOG.info("MCMAX_SURVEY_WAIT {} camera={} target={} drift={} ready={} frames={}",visit.biome,
                    client.player.getBlockPos(),point,Math.sqrt(drift),ready!=0,frames.size());
            heartbeat=now;
            if(drift>.49)client.getServer().execute(()->{
                var p=client.getServer().getPlayerManager().getPlayerList().getFirst();
                p.setVelocity(0,0,0);p.teleport(p.getServerWorld(),visit.x+.5,visit.y+.1,visit.z+.5,visit.yaw,visit.pitch);
            });
        }
        if(visit.study==null && now-firstView>48_000_000_000L) {
            LOG.warn("MCMAX_SURVEY_SKIPPED {} {} {} due to camera/mesh timeout",visit.biome,visit.x,visit.z);
            shooting=false;arrived=null;working=false;return;
        }
        if(drift>3)return;
        if(visit.study!=null && (visit.study.equals("eyewall") || visit.study.equals("eye"))) {
            String expected=visit.study.equals("eyewall")?"HURRICANE":"HURRICANE_EYE";
            var sky=WildernessClient.frame();
            if((sky==null || !sky.air().weather().name().equals(expected)) && now-arrive<170_000_000_000L)return;
        }
        if("horizon_settled".equals(visit.study) && now-firstView<45_000_000_000L)return;
        double dx=-Math.sin(Math.toRadians(visit.yaw)),dz=Math.cos(Math.toRadians(visit.yaw));
        boolean cave=visit.study!=null && visit.study.startsWith("cave_");
        int meshes=0,loaded=0;
        for(int d:new int[]{8,24,40}) {
            var ground=point.add((int)(d*dx),0,(int)(d*dz));
            if(client.world.isChunkLoaded(ground)) {
                loaded++;
                int y=cave?visit.y:client.world.getTopY(Heightmap.Type.WORLD_SURFACE,ground.getX(),ground.getZ())-1;
                if(client.worldRenderer.isRenderingReady(ground.withY(y)))meshes++;
            }
        }
        boolean full=loaded==3 && meshes>=2 && client.worldRenderer.getCompletedChunkCount()>=20;
        if(ready==0 && (full || (now-firstView>24_000_000_000L && loaded==3))) {
            ready=now;visit.readySeconds=(ready-arrive)/1e9;visit.mesh=full?"ready":"partial";
        }
        if(ready==0 || now-ready<1_500_000_000L)return;
        if(!shooting){shooting=true;begin=now;return;}
        if(now-begin<3_100_000_000L || frames.size()<12)return;
        shooting=false;
        frames.sort(Double::compare);
        visit.frames=frames.size();visit.frameP50=percentile(.50);visit.frameP95=percentile(.95);visit.frameP99=percentile(.99);
        var weather=WildernessClient.frame();visit.weather=atlas?"atlas":weather==null?"unknown":weather.air().weather().name();
        if(weather!=null && !atlas) {
            visit.windMetersPerSecond=weather.air().wind();visit.rainIntensity=weather.air().rain();
            visit.visibilityBlocks=(double)weather.air().visibilityBlocks();
        }
        visit.file=visit.biome+"_"+visit.x+"_"+visit.z+(visit.study==null?"":"_"+visit.study)+".png";
        try(var capture=ScreenshotRecorder.takeScreenshot(client.getFramebuffer())) {
            capture.writeTo(directory.resolve(visit.file));
            String file=visit.study==null?"observations.jsonl":cave?"caves.jsonl":visit.study.startsWith("horizon_")?"horizon.jsonl":"atmosphere.jsonl";
            Files.writeString(directory.resolve(file),JSON.toJson(visit)+System.lineSeparator(),
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        } catch(IOException ex){throw new IllegalStateException(ex);}
        if(visit.study==null)remember(visit);
        serial++;
        LOG.info("MCMAX_SURVEY_PHOTO {} {} {} {} {} ({})",batch,serial,visit.biome,visit.x,visit.z,visit.mesh);
        arrived=null;working=false;
    }
    private double percentile(double rank){return frames.get(Math.min(frames.size()-1,(int)Math.ceil(rank*frames.size())-1));}
    private static boolean rejected(Path folder,String file) throws IOException {
        Path rejected=folder.resolve("rejected.txt");
        return Files.isRegularFile(rejected) && Files.readAllLines(rejected).contains(file);
    }
    private void remember(Visit visit){previous.computeIfAbsent(visit.biome,id->new ArrayList<>()).add(visit);}
    private boolean wanted(String id) {
        var visits=previous.getOrDefault(id,List.of());
        if(revisit && visits.stream().noneMatch(v->v.batch.equals(batch)))return true;
        if(batch.equals("b") && knownInA.contains(id) && visits.stream().anyMatch(v->v.batch.equals("b")))return false;
        return batch.equals("a") && !revisit?visits.isEmpty():visits.size()<2;
    }
    private boolean separate(String id,int x,int z) {
        for(var old:previous.getOrDefault(id,List.of()))
            if(old.seed.equals(Long.toString(seed)) && old.batch.startsWith("atlas")==atlas && Math.hypot(x-old.x,z-old.z)<48)return false;
        return true;
    }
    private void next(ServerWorld world,ServerPlayerEntity player) throws Exception {
        if(world.getSeed()!=seed)throw new AssertionError("Unexpected world seed");
        player.changeGameMode(GameMode.SPECTATOR);
        if(ridgePass) {
            if(passSite==0){
                Files.writeString(directory.resolve("natural-landmarks.csv"),"");
                world.getChunk(1016>>4,520>>4);
                int floor=world.getTopY(Heightmap.Type.WORLD_SURFACE,1016,520);
                String valley=biome(world,new BlockPos(1016,floor,520));
                if(valley.equals("knife_edge_aretes"))throw new AssertionError("Lowland ridge on seed A");
                Files.writeString(directory.resolve("valley.txt"),valley+" 1016 "+floor+" 520");
                verifyNaturalStart(world,"fell_bothy",Blocks.CRAFTING_TABLE,new int[][]{{157,-106},{-440,-103}});
                verifyNaturalStart(world,"reed_landing",Blocks.COMPOSTER,new int[][]{{962,457},{814,-454},{764,-443}});
                verifyNaturalStart(world,"sunworn_aqueduct",Blocks.CHISELED_SANDSTONE,new int[][]{{118,199},{191,-782},{-295,-983}});
            }
            if(passSite==2){exhausted=true;return;}
            Visit v=new Visit();v.world=world.getServer().getSaveProperties().getLevelName();
            v.seed=Long.toString(seed);v.batch=batch;v.x=17704;v.y=242;v.z=9384;v.yaw=0;v.pitch=1;
            v.study=passSite++==0?"horizon_early":"horizon_settled";v.view="raised overlook";v.dayTime=4500;
            world.getChunk(v.x>>4,v.z>>4);world.setTimeOfDay(v.dayTime);
            v.biome=biome(world,new BlockPos(v.x,v.y,v.z));
            world.getServer().getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax storm clear");
            player.teleport(world,v.x+.5,v.y+.1,v.z+.5,v.yaw,v.pitch);arrived=v;return;
        }
        if(releasePass) {verifyOverworld(world,player);return;}
        if(routeOnly) {
            Visit start=previous.getOrDefault("bluegrass_prairie",List.of()).stream()
                .filter(v->v.batch.equals(batch)).findFirst().orElseThrow();
            startTraverse(world,player,start);
            return;
        }
        var source=world.getChunkManager().getChunkGenerator().getBiomeSource();
        if(regions==null) {
            if(atlas) {
                var plots=(FieldAtlas)source;
                for(String id:ContinentalSource.ATLAS.entries.keySet()) {
                    var at=plots.center(id);
                    String family=ContinentalSource.ATLAS.entries.get(id).group();
                    for(int side:new int[]{-1,1}) {
                        List<BlockPos> options=new ArrayList<>();
                        for(int offset:new int[]{0,8,-8,16,-16}) {
                            int x=side*42+offset,z=side*30-offset;
                            if(family.equals("river") || family.equals("stream")) {
                                z=side*48+offset;x=(int)(18*Math.sin(z/32.0))+(side<0?4:-1);
                            } else if(family.equals("lake")) {
                                z=side*(side<0?32:20)+offset/2;x=-z/4+offset;
                            } else if(family.endsWith("coast")) {
                                x=side<0?3:-23;z=side*48+offset;
                            }
                            options.add(at.add(x,0,z));
                        }
                        pending.add(new Stop(id,options));
                    }
                }
                regions=Collections.emptyIterator();
            } else regions=revisit?Collections.emptyIterator():SurveyScout.itinerary(seed,world.getSpawnPos()).iterator();
        }
        while(true) {
            while(!pending.isEmpty()) {
                var stop=pending.removeFirst();
                if(!wanted(stop.id))continue;
                var visit=position(world,player,stop);
                if(visit!=null){
                    LOG.info("MCMAX_SURVEY_ARRIVED {} {} {},{},{}",batch,visit.biome,visit.x,visit.y,visit.z);
                    arrived=visit;return;
                }
            }
            if(atlas || probes>=probeLimit || !regions.hasNext()){
                if(!atlas && !scannedSaved && (revisit || batch.equals("b"))) {
                    scannedSaved=true;
                    enqueueSaved();
                    if(!pending.isEmpty())continue;
                }
                if(revisit) {
                    if(wanted("polar_sound") && polarWindow<25) {
                        int i=polarWindow++,width=SurveyScout.windowWidth();
                        int dz=i%5-2,dx=i/5-2;
                        var center=world.getSpawnPos().add(dx*width,0,dz*width);
                        var places=SurveyScout.itinerary(seed,center,true);
                        LOG.info("MCMAX_SURVEY_POLAR window={} center={},{} candidates={}",i,center.getX(),center.getZ(),places.size());
                        for(var place:places) {
                            var points=SurveyScout.search((ContinentalSource)source,place).get("polar_sound");
                            if(points!=null)for(int n=0;n<2;n++)pending.add(new Stop("polar_sound",points));
                            if(points!=null)break;
                        }
                        continue;
                    }
                    if(batch.equals("a") && caves(world,player))return;
                    if(batch.equals("a") && skyStage<4 && atmosphere(world,player))return;
                    if(batch.equals("a") && horizonStage<2 && horizon(world,player))return;
                    exhausted=true;return;
                }
                if(batch.equals("b") && skyStage<4 && atmosphere(world,player))return;
                if(batch.equals("b") && horizonStage<2 && horizon(world,player))return;
                if(batch.equals("b") && skySite!=null && !Files.exists(directory.resolve("traverse-ground.csv"))) {
                    startTraverse(world,player,skySite);
                    return;
                }
                exhausted=true;return;
            }
            var region=regions.next();
            if(!region.target().equals("spawn") && !wanted(region.target()))continue;
            probes++;
            LOG.info("MCMAX_SURVEY_PROBE {} {} {} {},{}",batch,probes,region.target(),region.x(),region.z());
            var matches=SurveyScout.search((ContinentalSource)source,region);
            for(var entry:matches.entrySet()) {
                if(!wanted(entry.getKey()))continue;
                var points=entry.getValue();
                Collections.shuffle(points,new java.util.Random(seed^entry.getKey().hashCode()^region.x()));
                // Use the second world to seek interiors as a counterpoint to the first unfiltered walk.
                if(!batch.equals("a")) {
                    var membership=new HashSet<>(points.stream().map(p->ChunkPos.toLong(p.getX(),p.getZ())).toList());
                    points.sort(Comparator.comparingInt((BlockPos p)->{
                        int count=0;
                        for(int dx=-16;dx<=16;dx+=16)for(int dz=-16;dz<=16;dz+=16)
                            if(membership.contains(ChunkPos.toLong(p.getX()+dx,p.getZ()+dz)))count++;
                        return -count;
                    }));
                }
                pending.add(new Stop(entry.getKey(),points));
                if(!batch.equals("a"))pending.add(new Stop(entry.getKey(),points));
            }
        }
    }
    // Repeat photographed 0.4.0 locations on freshly generated terrain in release 0.4.1.
    private void verifyOverworld(ServerWorld world,ServerPlayerEntity player) throws IOException {
        int[][] sites={{10494,-23208},{21835,-5368},{1736,-2264},{-8453,6440},{-7880,5416},{-1016,952}};
        if(passSite==0) {
            Files.writeString(directory.resolve("natural-landmarks.csv"),"");
            compareLandmarks(world,new ChunkPos(756,-14));
            verifyNaturalStart(world,"fell_bothy",Blocks.CRAFTING_TABLE,new int[][]{{-514,354},{-266,114}});
            verifyNaturalStart(world,"headland_beacon",Blocks.WEATHERED_CUT_COPPER_SLAB,new int[][]{{-19,81},{747,26},{9,87},{-234,-233}});
            verifyNaturalStart(world,"reed_landing",Blocks.COMPOSTER,new int[][]{{776,-20},{760,3},{170,1065}});
            verifyNaturalStart(world,"sunworn_aqueduct",Blocks.CHISELED_SANDSTONE,new int[][]{{313,-365},{281,660},{-604,-147}});
            verifyNaturalStart(world,"woodcutters_kiln",Blocks.BLACKSTONE,new int[][]{{-264,122},{56,885},{-285,120}});

        }
        if(passSite<sites.length) {
            int[] site=sites[passSite++];
            int x=site[0],z=site[1];
            world.getChunk(x>>4,z>>4);
            var at=new BlockPos(x,world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z),z);
            String id=biome(world,at);
            if(passSite==1 && id.equals("knife_edge_aretes") ||
               passSite==2 && id.equals("silver_birch_lakeside") ||
               passSite==3 && id.equals("seagrass_lagoon"))
                throw new AssertionError("Unsuitable habitat still present at "+at+" "+id);
            List<BlockPos> viewpoints=new ArrayList<>();
            for(int dz:new int[]{0,3,-3,8,-8})for(int dx:new int[]{0,3,-3,8,-8})viewpoints.add(at.add(dx,0,dz));
            Visit v=position(world,player,new Stop(id,viewpoints));
            if(v==null)throw new AssertionError("Unable to photograph "+at);
            LOG.info("MCMAX_OVERWORLD_SITE {} {},{} depth={} relief={}",id,v.x,v.z,v.waterDepth,v.groundRelief);
            arrived=v;
            return;
        }
        if(passSite++==sites.length) {
            var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
            List<BlockPos> shelves=new ArrayList<>();
            for(int[] center:new int[][]{{1736,-2264},{-568,296},{-7304,-4024}}) {
                for(int radius=0;radius<=240 && shelves.size()<30;radius+=12)
                    for(int dx=-radius;dx<=radius;dx+=12)for(int dz=-radius;dz<=radius;dz+=12) {
                        if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
                        int x=center[0]+dx,z=center[1]+dz;
                        var column=land.column(x,z);
                        if(column.palette().id().equals("seagrass_lagoon") && column.ground().y()<60)
                            shelves.add(new BlockPos(x,0,z));
                    }
                if(!shelves.isEmpty())break;
            }
            if(!shelves.isEmpty()) {
                var v=position(world,player,new Stop("seagrass_lagoon",shelves));
                if(v!=null){
                    if(v.waterDepth>9)throw new AssertionError("Unexpected lagoon depth "+v.waterDepth);
                    arrived=v;return;
                }
            }
            LOG.warn("MCMAX_PASS no shallow lagoon in the three search areas");
        }
        Visit origin=previous.get("bluegrass_prairie").stream().filter(v->v.x==-1016).findFirst().orElseThrow();
        origin.yaw=150;
        startTraverse(world,player,origin);
    }
    private void verifyNaturalStart(ServerWorld world,String name,Block signature,int[][] candidates) throws IOException {
        var key=Identifier.of("mcmax2",name);
        var structure=world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(key);
        for(int[] candidate:candidates) {
            var chunk=world.getChunk(candidate[0],candidate[1],net.minecraft.world.chunk.ChunkStatus.STRUCTURE_STARTS);
            var start=chunk.getStructureStart(structure);
            if(start==null || !start.hasChildren())continue;
            var box=start.getChildren().getFirst().getBoundingBox();
            for(int cx=box.getMinX()>>4;cx<=box.getMaxX()>>4;cx++)
                for(int cz=box.getMinZ()>>4;cz<=box.getMaxZ()>>4;cz++)world.getChunk(cx,cz);
            int count=0;
            for(var pos:BlockPos.iterate(box.getMinX(),box.getMinY(),box.getMinZ(),box.getMaxX(),box.getMaxY(),box.getMaxZ()))
                if(world.getBlockState(pos).isOf(signature))count++;
            if(count==0)throw new AssertionError(name+" missing its template blocks at "+box);
            String row=name+","+box.getCenter().getX()+","+box.getMinY()+","+box.getCenter().getZ()+","+count;
            Files.writeString(directory.resolve("natural-landmarks.csv"),row+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            LOG.info("MCMAX_NATURAL_LANDMARK {}",row);
            return;
        }
        throw new AssertionError("No natural start for "+name);
    }
    private void startTraverse(ServerWorld world,ServerPlayerEntity player,Visit origin) {
        world.getServer().getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax storm clear");
        world.setTimeOfDay(3000);
        double angle=Math.toRadians(origin.yaw);
        Map<Long,Integer> surface=new HashMap<>();
        for(int d=0;d<=258;d++) {
            int cx=(int)Math.floor(origin.x+.5-Math.sin(angle)*d),cz=(int)Math.floor(origin.z+.5+Math.cos(angle)*d);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                int x=cx+dx,z=cz+dz;
                surface.computeIfAbsent(ChunkPos.toLong(x,z),key->{
                    world.getChunk(x>>4,z>>4);
                    int top=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z),foot=ground(world,x,z,top)+1;
                    while(foot<top && !world.getFluidState(new BlockPos(x,foot,z)).isEmpty())foot++;
                    if(foot<=world.getBottomY()+2)throw new IllegalStateException("Missing ground on survey route at "+x+","+z);
                    return foot;
                });
            }
        }
        player.teleport(world,origin.x+.5,origin.y+.1,origin.z+.5,origin.yaw,6);
        traverse=new SurveyTraverse(directory,origin.x,origin.y,origin.z,origin.yaw,Map.copyOf(surface));
    }
    private void enqueueSaved() throws IOException {
        Path known=directory.resolve("waypoints.tsv");
        if(!Files.isRegularFile(known))return;
        Map<String,List<BlockPos>> candidates=new LinkedHashMap<>();
        for(String line:Files.readAllLines(known)) {
            if(line.isBlank())continue;
            String[] fields=line.split("\\t");
            if(wanted(fields[0]))candidates.computeIfAbsent(fields[0],key->new ArrayList<>())
                .add(new BlockPos(Integer.parseInt(fields[1]),0,Integer.parseInt(fields[2])));
        }
        for(var entry:candidates.entrySet())for(int i=0;i<2;i++)pending.add(new Stop(entry.getKey(),entry.getValue()));
        LOG.info("MCMAX_SURVEY_SAVED_WAYPOINTS {} {}",batch,candidates.keySet());
    }
    private boolean caves(ServerWorld world,ServerPlayerEntity player) {
        var surface=previous.values().stream().flatMap(List::stream).filter(v->v.batch.equals(batch))
            .sorted(Comparator.comparing(v->v.biome)).toList();
        while(caveStage<6) {
            String id=List.of("lush_caves","dripstone_caves","deep_dark").get(caveStage/2);
            boolean lit=(caveStage++ & 1)==1;
            var origins=new ArrayList<>(surface);Collections.shuffle(origins,new java.util.Random(seed+101*caveStage));
            var previousCave=caveOrigins.get(id);
            for(Visit exterior:origins) {
                if(previousCave!=null && Math.hypot(exterior.x-previousCave.getX(),exterior.z-previousCave.getZ())<192)continue;
                var found=SurveyCaverns.find(world,exterior.x,exterior.z,id);
                if(found==null)continue;
                var p=found.floor();caveOrigins.put(id,p);
                if(lit)player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.NIGHT_VISION,20*90,0,false,false,false));
                else player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION);
                Visit v=new Visit();v.study=lit?"cave_night_vision":"cave_ambient";v.biome=id;v.seed=Long.toString(seed);
                v.batch=batch;v.world=exterior.world;v.view="cave floor";v.x=p.getX();v.y=p.getY();v.z=p.getZ();
                v.yaw=found.yaw();v.pitch=1;v.dayTime=world.getTimeOfDay();
                v.blockLight=world.getLightLevel(LightType.BLOCK,p.up());v.skyLight=world.getLightLevel(LightType.SKY,p.up());
                player.teleport(world,v.x+.5,v.y+.1,v.z+.5,v.yaw,v.pitch);
                LOG.info("MCMAX_SURVEY_CAVE {} {} {},{},{}",v.study,id,v.x,v.y,v.z);
                arrived=v;return true;
            }
            LOG.warn("MCMAX_SURVEY_CAVE not found {} {}",id,lit);
        }
        player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION);
        return false;
    }
    private boolean atmosphere(ServerWorld world,ServerPlayerEntity player) throws IOException {
        if(skySite==null) {
            if(batch.equals("a"))skySite=previous.getOrDefault("barrier_reef",List.of()).stream()
                .filter(v->v.batch.equals("a")).findFirst().orElse(null);
            else skySite=previous.values().stream().flatMap(List::stream)
                .filter(v->v.batch.equals("b") && v.view.equals("on foot") && v.canopyColumns<32)
                .min(Comparator.comparingInt(v->Math.abs(v.wetColumns-22)+Math.abs(v.groundRelief-5))).orElse(null);
            if(skySite==null)return false;
            if(batch.equals("b"))compareLandmarks(world,new ChunkPos(skySite.x>>4,skySite.z>>4));
        }
        Visit v=JSON.fromJson(JSON.toJson(skySite),Visit.class);
        v.study=List.of("morning","sunset","eyewall","eye").get(skyStage++);
        v.dayTime=v.study.equals("sunset")?11900:3000;
        world.setTimeOfDay(v.dayTime);
        world.getChunk(v.x>>4,v.z>>4);
        player.teleport(world,v.x+.5,v.y+.1,v.z+.5,v.yaw,v.pitch);
        if(v.study.equals("eyewall"))
            world.getServer().getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax storm hurricane");
        LOG.info("MCMAX_SURVEY_SKY {} {} {},{}",v.study,v.biome,v.x,v.z);
        arrived=v;return true;
    }
    private boolean horizon(ServerWorld world,ServerPlayerEntity player) {
        if(mountainSite==null) {
            var selected=previous.values().stream().flatMap(List::stream)
                .filter(v->v.batch.equals(batch) && v.view.equals("on foot") && v.y>145 && v.canopyColumns<12 &&
                    (batch.equals("b") || v.biome.equals("blue_scree_amphitheatre")))
                .max(Comparator.comparingInt(v->v.y+v.groundRelief)).orElse(null);
            if(selected==null)return false;
            world.getServer().getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax storm clear");
            mountainSite=JSON.fromJson(JSON.toJson(selected),Visit.class);
            if(batch.equals("a")){mountainSite.y+=14;mountainSite.view="raised overlook";}
            world.getChunk(selected.x>>4,selected.z>>4);
            int best=Integer.MAX_VALUE;
            for(int deg=0;deg<360;deg+=30) {
                double angle=Math.toRadians(deg);
                int sum=0;
                int[] distances=batch.equals("a")?new int[]{12,32,56,92,128,160}:new int[]{8,24,48,64};
                for(int d:distances){
                    int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                        selected.x-(int)Math.round(Math.sin(angle)*d),selected.z+(int)Math.round(Math.cos(angle)*d));
                    sum+=y;
                    if(d<48 && y>=mountainSite.y-2)sum+=150;
                }
                if(sum<best){best=sum;mountainSite.yaw=deg;}
            }
            mountainSite.pitch=1;mountainSite.dayTime=4500;
        }
        Visit v=JSON.fromJson(JSON.toJson(mountainSite),Visit.class);
        v.study=horizonStage++==0?"horizon_early":"horizon_settled";
        world.setTimeOfDay(v.dayTime);
        player.teleport(world,v.x+.5,v.y+.1,v.z+.5,v.yaw,v.pitch);
        LOG.info("MCMAX_SURVEY_HORIZON {} {} {},{}",v.study,v.biome,v.x,v.z);
        arrived=v;return true;
    }
    // Compare jigsaw planning in memory. The biome gate is held open for this isolated test
    // so both depths receive identical starting conditions. Neither plan places blocks.
    private void compareLandmarks(ServerWorld world,ChunkPos pos) throws IOException {
        var registry=world.getRegistryManager();
        var ops=registry.getOps(JsonOps.INSTANCE);
        var manager=world.getChunkManager();
        var generator=manager.getChunkGenerator();
        var rows=new ArrayList<String>();
        rows.add("template,shipped_depth,shipped_pieces,comparison_depth,comparison_pieces,chunk_x,chunk_z");
        for(String name:List.of("fell_bothy","reed_landing","sunworn_aqueduct","woodcutters_kiln","headland_beacon")) {
            var structure=registry.get(RegistryKeys.STRUCTURE).getOrThrow(RegistryKey.of(RegistryKeys.STRUCTURE,Identifier.of("mcmax2",name)));
            var data=Structure.STRUCTURE_CODEC.encodeStart(ops,structure).getOrThrow().getAsJsonObject();
            int oldDepth=data.get("size").getAsInt();
            var edited=data.deepCopy();edited.addProperty("size",0);
            var alternative=Structure.STRUCTURE_CODEC.parse(ops,edited).getOrThrow();
            var counts=new ArrayList<Integer>();
            for(var tested:List.of(structure,alternative)) {
                var context=new Structure.Context(registry,generator,generator.getBiomeSource(),manager.getNoiseConfig(),
                    world.getStructureTemplateManager(),world.getSeed(),pos,world,entry->true);
                counts.add(tested.getValidStructurePosition(context).map(start->start.generate().toList().pieces().size()).orElse(-1));
            }
            if(oldDepth!=1 || counts.getFirst()!=1 || counts.getLast()!=0)throw new AssertionError("Broken landmark "+name+" "+counts);
            rows.add(String.join(",",name,""+oldDepth,""+counts.getFirst(),"0",""+counts.getLast(),""+pos.x,""+pos.z));
        }
        Files.write(directory.resolve("landmark-comparison.csv"),rows);
        LOG.info("MCMAX_SURVEY_LANDMARKS {}",rows.subList(1,rows.size()));
    }
    private Visit position(ServerWorld world,ServerPlayerEntity player,Stop stop) {
        boolean second=!previous.getOrDefault(stop.id,List.of()).isEmpty();
        for(BlockPos sample:stop.points) {
            int x=sample.getX(),z=sample.getZ();
            if(!separate(stop.id,x,z))continue;
            world.getChunk(x>>4,z>>4);
            for(int shift:new int[]{0,3,-3,6,-6}) {
                int sx=x+shift;
                int top=world.getTopY(Heightmap.Type.WORLD_SURFACE,sx,z);
                int bare=ground(world,sx,z,top);
                if(!separate(stop.id,sx,z))continue;
                int depth=world.getFluidState(new BlockPos(sx,top-1,z)).isEmpty()?0:Math.max(0,top-bare-1);
                boolean submerged=depth>3 && (second || releasePass && stop.id.equals("seagrass_lagoon"));
                int y=depth>0?(submerged?Math.min(top-3,bare+2):top):bare+1;
                var point=new BlockPos(sx,y,z);
                String biome=biome(world,point);
                if(!biome.equals(stop.id) || !world.getBlockState(point.up()).getCollisionShape(world,point.up()).isEmpty()
                    || !world.getBlockState(point).getCollisionShape(world,point).isEmpty())continue;
                Visit v=new Visit();v.seed=Long.toString(seed);v.batch=batch;v.world=world.getServer().getSaveProperties().getLevelName();
                v.biome=biome;v.x=sx;v.y=y;v.z=z;v.waterDepth=depth;
                v.view=submerged?"submerged":depth>0?"waterline":"on foot";
                v.yaw=heading(world,point,second);v.pitch=submerged?9:depth>0?9:second?6:9;
                v.dayTime=second?9600:3000;
                world.setTimeOfDay(v.dayTime);
                measure(world,v);
                player.teleport(world,sx+.5,y+.1,z+.5,v.yaw,v.pitch);
                return v;
            }
        }
        return null;
    }
    private static float heading(ServerWorld w,BlockPos p,boolean late) {
        float bestYaw=0;double best=-1e9;
        for(int deg=0;deg<360;deg+=30) {
            double a=Math.toRadians(deg),dx=-Math.sin(a),dz=Math.cos(a),score=0;
            for(int d:new int[]{2,5,10,18,26}) {
                var at=p.add((int)Math.round(dx*d),1,(int)Math.round(dz*d));
                var state=w.getBlockState(at);
                if(!state.getCollisionShape(w,at).isEmpty())score-=25.0/d;
                if(state.getFluidState().isEmpty() && state.getBlock() instanceof PlantBlock)score+=.6;
            }
            score+=.7*Math.cos(a-(late?1.9:-1.2));
            if(score>best){best=score;bestYaw=deg;}
        }
        return bestYaw;
    }
    private static String biome(ServerWorld w,BlockPos p){return w.getBiome(p).getKey().orElseThrow().getValue().getPath();}
    private static int ground(ServerWorld w,int x,int z,int top) {
        for(int y=top-1;y>w.getBottomY();y--) {
            var p=new BlockPos(x,y,z);var b=w.getBlockState(p);
            if(b.isAir() || b.isIn(BlockTags.LEAVES) || b.isIn(BlockTags.LOGS) || b.getBlock() instanceof PlantBlock
                || b.getBlock() instanceof CarpetBlock || b.isOf(Blocks.SNOW) || b.isOf(Blocks.WATER)
                || !b.isSolidBlock(w,p) && !b.isOf(Blocks.MUD))continue;
            return y;
        }
        return w.getBottomY();
    }
    private static String block(BlockState state){return Registries.BLOCK.getId(state.getBlock()).toString();}
    private static void measure(ServerWorld world,Visit visit) {
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(int dz=-12;dz<=12;dz+=3)for(int dx=-12;dx<=12;dx+=3) {
            int x=visit.x+dx,z=visit.z+dz;
            int top=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);
            int y=ground(world,x,z,top);
            var at=new BlockPos(x,y,z);var topBlock=world.getBlockState(at.withY(top-1));
            visit.totalColumns++;
            if(biome(world,at.up()).equals(visit.biome))visit.localBiomeSamples++;
            if(topBlock.isIn(BlockTags.LEAVES))visit.canopyColumns++;
            if(!world.getFluidState(at.up()).isEmpty())visit.wetColumns++;
            visit.ground.merge(block(world.getBlockState(at)),1,Integer::sum);
            visit.cover.merge(block(world.getBlockState(at.up())),1,Integer::sum);
            low=Math.min(low,y);high=Math.max(high,y);
        }
        visit.groundRelief=high-low;
        for(var mob:world.getEntitiesByClass(MobEntity.class,new Box(new BlockPos(visit.x,visit.y,visit.z)).expand(24),m->true))
            visit.animals.merge(Registries.ENTITY_TYPE.getId(mob.getType()).getPath(),1,Integer::sum);
    }
}
