package dev.mcmax.checks;

import dev.mcmax.wilds.ContinentalSource;
import dev.mcmax.wilds.client.WildernessClient;
import dev.mcmax.wilds.weather.Atmosphere;
import dev.mcmax.water.WaterGameChecks;
import dev.mcmax.water.GlacierGameChecks;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import java.nio.file.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.*;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.*;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.level.LevelInfo;
import org.slf4j.LoggerFactory;

/** Isolated dev client. Its entry point and automation never ship in either player jar. */
public final class SmokeClient implements ClientModInitializer {
    private int stage,wait,eyeTicks,vesselTicks;
    private boolean teleported;
    private final java.util.ArrayList<Integer> fpsSamples=new java.util.ArrayList<>();
    private final String[] materialSites=Boolean.getBoolean("mcmax.ecologyCheck")
        ? new String[]{"field-atlas-poppies","wood_pasture","fireweed_glades","alpine_treeline"}
        : Boolean.getBoolean("mcmax.reliefCheck")
        ? new String[]{"field-atlas-poppies","red_dune_sea","fernwood_ravines","granite_tors","reed_fringe_lake","glacial_tarn"}
        : new String[]{"field-atlas-poppies","sandstone_mesas","dolomite_spires","seagrass_lagoon","striated_glacier"};
    private int caveSite;
    private int materialSite;
    private boolean riverStop;
    private int measuredStage=-1;
    private volatile boolean arrived;
    private BlockPos vessel,glacier;
    private double strongestWind,heaviestRain;
    private BlockPos[] visibleGround=new BlockPos[0];
    private final String worldName="mcmax-check-"+Long.toString(System.currentTimeMillis(),36);
    @Override public void onInitializeClient() {
        if(!Boolean.getBoolean("mcmax.smoke"))return;
        if(Boolean.getBoolean("mcmax.redditShowcase")) {
            new RedditShowcase().register();
            return;
        }
        if(System.getProperty("mcmax.surveySeed")!=null) {
            new dev.mcmax.wilds.BiomeFieldSurvey().initialize();
            return;
        }
        var gc=java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
            .map(java.lang.management.MemoryManagerMXBean::getName).toList();
        LoggerFactory.getLogger("mcmax-check").info("Release JVM heap {} MiB, collectors {}, C2ME {}",
            Runtime.getRuntime().maxMemory()>>20,gc,FabricLoader.getInstance().isModLoaded("c2me"));
        if(Boolean.getBoolean("mcmax.hydrologyCheck")) {
            long[] tickNanos=new long[400],start={0};
            int[] count={-100};
            ServerTickEvents.START_SERVER_TICK.register(server->start[0]=System.nanoTime());
            ServerTickEvents.END_SERVER_TICK.register(server->{
                if(!arrived || count[0]>=tickNanos.length)return;
                int slot=count[0]++;
                if(slot<0)return;
                tickNanos[slot]=System.nanoTime()-start[0];
                if(count[0]==tickNanos.length){
                    java.util.Arrays.sort(tickNanos);
                    LoggerFactory.getLogger("mcmax-check").info("River mouth server ticks in ms: median {}, p95 {} over {} ticks",
                        tickNanos[200]/1e6,tickNanos[379]/1e6,tickNanos.length);
                }
            });
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(vessel==null)return;
            var world=server.getOverworld();
            if(!WaterGameChecks.vesselSettled(world,vessel)){
                if(++vesselTicks>400)throw new AssertionError("Scheduled fluid failed to settle in the test vessel at "+vessel);
                return;
            }
            LoggerFactory.getLogger("mcmax-check").info("Dormant water fell three blocks and equalized in {} server ticks without a block update",vesselTicks+1);
            vessel=null;
            var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
            var p=server.getPlayerManager().getPlayerList().getFirst();
            WaterGameChecks.run(world,p,land);
            if(Boolean.getBoolean("mcmax.hydrologyCheck")) {
                var route=dev.mcmax.water.HydrologyPass.check(world,land);
                p.changeGameMode(GameMode.SPECTATOR);
                world.setTimeOfDay(3800);
                move(p,land,route.x(),route.y(),route.z(),route.yaw(),14);
                return;
            }
            if(Boolean.getBoolean("mcmax.lakeCheck")) {
                p.changeGameMode(GameMode.SPECTATOR);
                var lake=WaterGameChecks.checkLake(world,land);
                int x=lake.getX()+32,z=lake.getZ()+32;
                world.getChunk(x>>4,z>>4);
                int y=Math.max(world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)+4,lake.getY()+14);
                world.setTimeOfDay(3200);
                move(p,land,x,y,z,135,(float)Math.toDegrees(Math.atan2(y-lake.getY(),45)));
                return;
            }
            glacier=GlacierGameChecks.verify(world,land);
            p.changeGameMode(GameMode.SPECTATOR);
            int[] viewpoint=scout(land,true);
            int x=viewpoint[0],z=viewpoint[1],y=land.ground(x,z).y();
            world.setTimeOfDay(3200);
            move(p,land,x,y+21,z,viewHeading(land,x,z),9);
        });
    }
    private void tick(MinecraftClient c) {
        if(stage==0 && c.currentScreen!=null && c.getOverlay()==null && ++wait>=25) {
            stage=1;wait=0;c.options.pauseOnLostFocus=false;
            c.options.getViewDistance().setValue(12);c.options.getSimulationDistance().setValue(6);
            var rules=new GameRules();rules.get(GameRules.SPAWN_CHUNK_RADIUS).set(0,null);
            rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false,null);
            boolean demoMode=Boolean.getBoolean("mcmax.buildWaterDemo");
            String saveName=demoMode?"Water Mechanics Demo":worldName;
            String preset=demoMode?"water_demo":Boolean.getBoolean("mcmax.atlasCheck")?"field_atlas":"continents";
            var info=new LevelInfo(saveName,GameMode.CREATIVE,false,Difficulty.NORMAL,true,rules,DataConfiguration.SAFE_MODE);
            c.createIntegratedServerLoader().createAndStart(saveName,info,new GeneratorOptions(731947L,true,false),r->
                r.get(RegistryKeys.WORLD_PRESET).getOrThrow(RegistryKey.of(RegistryKeys.WORLD_PRESET,
                    Identifier.of("mcmax2",preset))).createDimensionsRegistryHolder(),c.currentScreen);
            return;
        }
        if(c.player==null || c.world==null || c.getServer()==null) return;
        if(Boolean.getBoolean("mcmax.buildWaterDemo")) {
            if(++wait==140) {
                LoggerFactory.getLogger("mcmax-check").info("Water Mechanics Demo world built and settled cleanly; saving and exiting.");
                c.getServer().execute(()->{
                    c.getServer().saveAll(false,true,true);
                    c.execute(c::scheduleStop);
                });
            }
            return;
        }
        if (!teleported && Boolean.getBoolean("mcmax.shaderCheck")
                && !net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse()) {
            throw new AssertionError("Iris has no active shader pipeline in this world");
        }
        if(Boolean.getBoolean("mcmax.atlasCheck")) {checkAtlas(c);return;}
        if(WildernessClient.frame()==null)return;
        if(Boolean.getBoolean("mcmax.caveDepthCheck") &&
            (!Boolean.getBoolean("mcmax.caveCheck") || caveSite == dev.mcmax.wilds.Caverns.Habitat.values().length)) {
            if (!teleported) {
                teleported = true;
                c.options.hudHidden = true;
                int distance = Math.round(c.options.getViewDistance().getValue() * 16 * .97f);
                c.getServer().execute(() -> {
                    var player = c.getServer().getPlayerManager().getPlayerList().getFirst();
                    visibleGround = new BlockPos[]{CaveSurvey.depthScene(player, distance)};
                    arrived = true;
                });
            }
            if (arrived && ++wait > 2400)
                throw new AssertionError("Distant cave depth fixture never finished meshing");
            if (arrived && wait >= 360 && c.worldRenderer.isRenderingReady(visibleGround[0])) {
                save(c, "cave-depth-handoff");
                try (var shot = ScreenshotRecorder.takeScreenshot(c.getFramebuffer())) {
                    int w = shot.getWidth(), h = shot.getHeight(), red = 0, sky = 0, panels = 0, slit = 0;
                    for (int y = -h / 100; y <= h / 100; y++) {
                        for (int x = -h / 32; x <= h / 32; x++) {
                            int pixel = shot.getColor(w / 2 + x, h / 2 + y);
                            int r = pixel & 255, g = (pixel >> 8) & 255, b = (pixel >> 16) & 255;
                            if (Math.abs(x) >= h / 60) {
                                panels++;
                                if (r > 1.3 * Math.max(g, b)) red++;
                            } else if (Math.abs(x) <= h / 450) {
                                slit++;
                                if (b > r && b >= g) sky++;
                            }
                        }
                    }
                    LoggerFactory.getLogger("mcmax-check").info("CAVE_DEPTH red panel pixels {}/{}, sky slit pixels {}/{}", red, panels, sky, slit);
                    if (red < .90 * panels || sky < .80 * slit)
                        throw new AssertionError("Distant opaque panels or the real sky slit failed the cave depth check");
                }
                c.scheduleStop();
            }
            return;
        }
        if(Boolean.getBoolean("mcmax.caveCheck")){
            if(!teleported){
                teleported=true;
                var habitat=dev.mcmax.wilds.Caverns.Habitat.values()[caveSite];
                c.getServer().execute(()->{
                    var world=c.getServer().getOverworld();
                    var player=c.getServer().getPlayerManager().getPlayerList().getFirst();
                    var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                    var floor=CaveSurvey.visit(player,land,habitat);
                    visibleGround=new BlockPos[]{floor.up(4)};
                    arrived=true;
                });
                c.options.hudHidden=true;
            }
            if(arrived && wait>=100 && wait%20==0 && c.getCurrentFps()>0)fpsSamples.add(c.getCurrentFps());
            if(arrived && ++wait>=400 && c.worldRenderer.isRenderingReady(visibleGround[0])){
                fpsSamples.sort(Integer::compare);
                if(!fpsSamples.isEmpty())LoggerFactory.getLogger("mcmax-check").info("CAVE_FPS {} median {} minimum {}",caveSite,fpsSamples.get(fpsSamples.size()/2),fpsSamples.getFirst());
                fpsSamples.clear();
                save(c,"cave-"+dev.mcmax.wilds.Caverns.Habitat.values()[caveSite].id);
                arrived=false;teleported=false;wait=0;
                if(++caveSite==dev.mcmax.wilds.Caverns.Habitat.values().length && !Boolean.getBoolean("mcmax.caveDepthCheck"))c.scheduleStop();
            }
            return;
        }
        if(stage==1 && !teleported) {
            teleported=true;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();
                if(!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource))
                    throw new IllegalStateException("Wrong Overworld biome source");
                ServerPlayerEntity p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                if(Boolean.getBoolean("mcmax.ecologyCheck")) {
                    var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                    var pos=naturalCarr(world,land);
                    p.changeGameMode(GameMode.SPECTATOR);
                    world.setTimeOfDay(2400);
                    move(p,land,pos.getX(),pos.getY(),pos.getZ(),bankHeading(world,pos),5);
                    ShorelineChecks.fieldNote(p);
                } else if(Boolean.getBoolean("mcmax.plainsCheck")) {
                    var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                    var plain=findPlains(world,land);
                    p.changeGameMode(GameMode.SPECTATOR);
                    world.setTimeOfDay(3100);
                    move(p,land,plain.getX(),plain.getY()+5,plain.getZ(),viewHeading(land,plain.getX(),plain.getZ()),3);
                } else if(Boolean.getBoolean("mcmax.vista")) {
                    var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                    p.changeGameMode(GameMode.SPECTATOR);
                    world.setTimeOfDay(3600);
                    var view=VistaSurvey.find(land);
                    move(p,land,view.x(),view.y(),view.z(),view.yaw(),-3);
                } else vessel=WaterGameChecks.prepareVessel(world,p);
            });c.options.hudHidden=true;
        }
        if(measuredStage!=stage) {fpsSamples.clear();measuredStage=stage;}
        if(arrived && wait>=200 && wait%20==0 && c.getCurrentFps()>0)fpsSamples.add(c.getCurrentFps());
        int settle=stage<=3 || stage>=7?960:160;
        if(!arrived || c.currentScreen!=null || c.getOverlay()!=null || ++wait<settle) return;
        boolean dh=FabricLoader.getInstance().isModLoaded("distanthorizons");
        if(stage<=3 || stage>=7) {
            if(wait%20!=0)return;
            boolean ready=c.worldRenderer.getCompletedChunkCount()>=32;
            int meshes=0;
            for(BlockPos p:visibleGround){
                ready &= c.world.isChunkLoaded(p);
                if(c.worldRenderer.isRenderingReady(p))meshes++;
            }
            ready &= meshes>=5;
            boolean shaderVista = stage == 1 && Boolean.getBoolean("mcmax.vista") && Boolean.getBoolean("mcmax.shaderCheck");
            if((stage==3 || shaderVista) && ready && dh)ready=DhChecks.hasDistantTerrain(c);
            if(!ready) {
                if(wait>6000)throw new AssertionError("Terrain did not settle at scenic stop "+stage);
                if(wait%400==0)LoggerFactory.getLogger("mcmax-check").info("Waiting for scenery at stop {} with {} meshes: {}",stage,meshes,c.worldRenderer.getChunksDebugString());
                return;
            }
        }
        if((stage<=3 || stage>=7) && !fpsSamples.isEmpty()){
            fpsSamples.sort(Integer::compare);
            LoggerFactory.getLogger("mcmax-check").info("Scene {} FPS min {} median {} samples {}",stage,fpsSamples.getFirst(),fpsSamples.get(fpsSamples.size()/2),fpsSamples.size());
        }
        if(stage==1 && Boolean.getBoolean("mcmax.hydrologyCheck")){
            save(c,"water-update-river-mouth");LoggerFactory.getLogger("mcmax-check").info("MCMAX_HYDROLOGY_PASSED");
            c.scheduleStop();return;
        }
        if(stage==1 && Boolean.getBoolean("mcmax.ecologyCheck")){
            save(c,"sedge-carr-continents");
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_ECOLOGY_PASSED");
            c.scheduleStop();return;
        }
        if(stage==1 && Boolean.getBoolean("mcmax.lakeCheck")){
            if(riverStop) {
                save(c,"continental-river-1080p");
                LoggerFactory.getLogger("mcmax-check").info("MCMAX_RIVER_PASSED");
                startHurricane(c);return;
            }
            save(c,"continental-lake-1080p");
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_LAKE_PASSED");
            riverStop=true;arrived=false;wait=0;fpsSamples.clear();
            c.getServer().execute(()->{
                var player=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)player.getServerWorld().getChunkManager().getChunkGenerator().getBiomeSource();
                riverView(player,land);
            });
            return;
        }
        if(stage==1 && Boolean.getBoolean("mcmax.plainsCheck")){
            save(c,"open-plains");stage=11;
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_PLAINS_PASSED");
            c.scheduleStop();return;
        }
        if(stage==1 && Boolean.getBoolean("mcmax.vista")){
            save(c,"mountain-vista");stage=9;
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_VISTA_PASSED");
            if (Boolean.getBoolean("mcmax.shaderCheck")) {
                startHurricane(c);
                return;
            }
            c.scheduleStop();return;
        }
        if(stage==1) {
            save(c,dh?"lowlands-dh":"lowlands");
            stage=2;wait=0;arrived=false;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                int[] at=scout(land,false);int x=at[0],z=at[1];
                world.setTimeOfDay(2500);move(p,land,x,land.ground(x,z).y()+17,z,-88,5);
            });
        } else if(stage==2) {
            save(c,dh?"mountain-stream-dh":"mountain-stream");stage=3;wait=0;arrived=false;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                int ridgeX=p.getBlockX()+96,ridgeZ=p.getBlockZ(),ridgeY=land.ground(ridgeX,ridgeZ).y();
                int x=p.getBlockX()-112,z=p.getBlockZ()+48;
                int h=land.ground(x,z).y(),y=Math.clamp(ridgeY-26,h+18,h+45);
                double dx=ridgeX-x,dz=ridgeZ-z;
                float yaw=(float)-Math.toDegrees(Math.atan2(dx,dz));
                float pitch=(float)(8-Math.toDegrees(Math.atan2(ridgeY-y,Math.hypot(dx,dz))));
                world.setTimeOfDay(10400);move(p,land,x,y,z,yaw,pitch);
            });
        } else if(stage==3) {
            LoggerFactory.getLogger("mcmax-check").info("Terrain ready: {}, client FPS {}",c.worldRenderer.getChunksDebugString(),c.getCurrentFps());
            save(c,dh?"continental-dh":"continental");
            startHurricane(c);
        } else if(stage==4) {
            save(c,dh?"storm-front-dh":"storm-front");stage=5;wait=0;
        } else if(stage==5 && WildernessClient.frame().air().weather()==Atmosphere.Weather.HURRICANE) {
            var wall=WildernessClient.frame().air();
            strongestWind=wall.wind();heaviestRain=wall.rain();
            save(c,dh?"hurricane-dh":"hurricane");stage=6;wait=0;
        } else if(stage==6 && WildernessClient.frame().air().weather()==Atmosphere.Weather.HURRICANE_EYE) {
            if(++eyeTicks<60)return;
            var eye=WildernessClient.frame().air();
            if(eye.wind()>=strongestWind*.5 || eye.rain()>=heaviestRain*.5)
                throw new AssertionError("The hurricane eye failed to relieve the wind and rain at the same lookout");
            if(!fpsSamples.isEmpty()){
                fpsSamples.sort(Integer::compare);
                LoggerFactory.getLogger("mcmax-check").info("Hurricane FPS min {} median {} samples {}",fpsSamples.getFirst(),fpsSamples.get(fpsSamples.size()/2),fpsSamples.size());
            }
            save(c,dh?"eye-dh":"eye");stage=7;wait=0;arrived=false;
            LoggerFactory.getLogger("mcmax-check").info("At the stationary lookout hurricane wind dropped from {} to {} m/s in the eye",
                Math.round(strongestWind),Math.round(eye.wind()));
            if (Boolean.getBoolean("mcmax.lakeCheck") || (Boolean.getBoolean("mcmax.vista") && Boolean.getBoolean("mcmax.shaderCheck"))) {
                LoggerFactory.getLogger("mcmax-check").info("MCMAX_SHADER_STORM_PASSED");
                c.scheduleStop();return;
            }
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                int x=glacier.getX()-58,z=glacier.getZ()+34,y=land.ground(x,z).y()+22;
                float pitch=(float)(9-Math.toDegrees(Math.atan2(glacier.getY()-y,Math.hypot(58,34))));
                world.setTimeOfDay(3800);move(p,land,x,y,z,-120,pitch);
            });
        } else if(stage==7) {
            save(c,dh?"glacier-dh":"glacier");stage=8;wait=0;arrived=false;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();
                var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                int x=glacier.getX()-28,z=glacier.getZ()+18,best=Integer.MAX_VALUE;
                for(int dx=-60;dx<=60;dx+=5)for(int dz=-60;dz<=60;dz+=5){
                    int xx=glacier.getX()+dx,zz=glacier.getZ()+dz,lo=9999,hi=-9999;
                    for(int i:new int[]{0,5,10})for(int j:new int[]{0,4,8}){
                        int h=world.getTopY(Heightmap.Type.WORLD_SURFACE,xx+i,zz+j);
                        if(!world.getFluidState(new BlockPos(xx+i,h-1,zz+j)).isEmpty())hi=9999;
                        lo=Math.min(lo,h);hi=Math.max(hi,h);
                    }
                    int score=(hi-lo)*10+Math.max(0,land.ground(xx-8,zz-12).y()-lo)*6;
                    if(score<best){best=score;x=xx;z=zz;}
                }
                int y=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)-1;
                for(String name:new String[]{"fell_bothy","reed_landing","sunworn_aqueduct","woodcutters_kiln","headland_beacon"}){
                    var id=Identifier.of("mcmax2",name);
                    if(world.getStructureTemplateManager().getTemplate(id).isEmpty()
                        || !world.getRegistryManager().get(RegistryKeys.STRUCTURE).containsId(id))
                        throw new AssertionError("Missing landmark "+name);
                }
                var template=world.getStructureTemplateManager().getTemplate(Identifier.of("mcmax2","fell_bothy")).orElseThrow();
                var origin=new BlockPos(x,y,z);
                if(!template.place(world,origin,origin,new net.minecraft.structure.StructurePlacementData(),world.random,2))
                    throw new AssertionError("The bothy template failed to place");
                move(p,land,x-8,y+7,z-12,-40,13);
            });
        } else if(stage==8) {
            save(c,dh?"bothy-dh":"bothy");stage=9;wait=0;arrived=false;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();
                var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                var view=VistaSurvey.find(land);
                world.setTimeOfDay(3600);
                move(p,land,view.x(),view.y(),view.z(),view.yaw(),-3);
            });
        } else if(stage==9) {
            save(c,"mountain-vista");stage=10;wait=0;arrived=false;
            c.getServer().execute(()->{
                var world=c.getServer().getOverworld();
                var p=c.getServer().getPlayerManager().getPlayerList().getFirst();
                var land=(ContinentalSource)world.getChunkManager().getChunkGenerator().getBiomeSource();
                var plain=findPlains(world,land);
                world.setTimeOfDay(3100);
                move(p,land,plain.getX(),plain.getY()+5,plain.getZ(),viewHeading(land,plain.getX(),plain.getZ()),3);
                c.getServer().getCommandManager().executeWithPrefix(p.getCommandSource(),"mcmax biomes plains");
            });
        } else if(stage==10) {
            save(c,"open-plains");stage=11;
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_PLAYTEST_PASSED world={} distantHorizons={}",worldName,dh);
            c.scheduleStop();
        } else if(stage==5 || stage==6) {
            if(wait>6000) throw new AssertionError("Cyclone never completed its passage at the lookout");
            if(stage==6){
                eyeTicks=0;
                var active=WildernessClient.frame().air();
                strongestWind=Math.max(strongestWind,active.wind());
                heaviestRain=Math.max(heaviestRain,active.rain());
            }
        }
    }
    private void startHurricane(MinecraftClient client) {
        stage = 4;
        wait = 0;
        client.getServer().execute(() -> {
            var server = client.getServer();
            var player = server.getPlayerManager().getPlayerList().getFirst();
            server.getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4), "mcmax storm hurricane");
        });
    }
    private void checkAtlas(MinecraftClient client) {
        if(!teleported) {
            teleported=true;
            client.options.hudHidden=true;
            client.getServer().execute(()->{
                var server=client.getServer();
                var world=server.getOverworld();
                var player=server.getPlayerManager().getPlayerList().getFirst();
                player.changeGameMode(GameMode.SPECTATOR);
                var registry=world.getRegistryManager().get(RegistryKeys.BIOME);
                var allBiomes=registry.getIds().stream().filter(id->id.getNamespace().equals("mcmax2")).sorted().toList();
                if(allBiomes.size()!=86)throw new AssertionError("Expected 86 mcmax2 biomes, got "+allBiomes.size());
                var caveBiomes=java.util.Set.of("calcite_galleries","fern_grottoes","basalt_organ_halls","glacier_blueways");
                var ids=allBiomes.stream().filter(id->!caveBiomes.contains(id.getPath())).toList();
                if(ids.size()!=82)throw new AssertionError("Expected 82 field plots, got "+ids.size());
                var tested=new java.util.HashSet<Long>();
                for(var id:ids) {
                    server.getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax visit "+id.getPath());
                    var pos=player.getBlockPos();
                    var actual=world.getBiome(pos).getKey().orElseThrow().getValue();
                    if(!actual.equals(id) || !tested.add(pos.asLong()) || pos.getY()<48)
                        throw new AssertionError("Field visit "+id+" reached "+actual+" at "+pos);
                    String plant=switch(id.getPath()) {
                        case "bluegrass_prairie" -> "little_bluestem";
                        case "cotton_grass_mires" -> "cottongrass";
                        case "heather_highlands" -> "heather";
                        case "oatgrass_lea" -> "wild_oats";
                        case "wood_pasture" -> "woodland_bluebell";
                        case "fireweed_glades" -> "fireweed";
                        case "alpine_treeline" -> "tufted_saxifrage";
                        case "sedge_carr" -> "marsh_marigold";
                        default -> null;
                    };
                    if(plant!=null)verifyPlant(world,pos,plant);
                    // Keep the artificial shoreline fixtures in a distant repeat of the same atlas plot.
                    if(id.getPath().equals("polar_sound"))ShorelineChecks.iceberg(world,pos.add(6144,0,0));
                    if(id.getPath().equals("cypress_blackwater"))ShorelineChecks.cypress(world,pos.add(6144,0,0));
                    if(id.getPath().equals("poppy_fields"))ShorelineChecks.walkingDirections(player,pos);
                }
                server.getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax visit poppy_fields");
                var pos=player.getBlockPos();
                int blossoms=0,grass=0,best=-1,focusX=pos.getX(),focusZ=pos.getZ();
                for(int dz=-60;dz<=60;dz+=12)for(int dx=-60;dx<=60;dx+=12){
                    int x=pos.getX()+dx,z=pos.getZ()+dz,local=0;
                    for(int j=-4;j<=4;j+=2)for(int i=-4;i<=4;i+=2){
                        world.getChunk((x+i)>>4,(z+j)>>4);
                        int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x+i,z+j);
                        var plant=world.getBlockState(new BlockPos(x+i,y,z+j));
                        if(plant.isOf(net.minecraft.block.Blocks.POPPY)){local++;blossoms++;}
                        if(plant.isOf(net.minecraft.block.Blocks.TALL_GRASS) ||
                            plant.isOf(net.minecraft.block.Blocks.SHORT_GRASS))grass++;
                    }
                    if(local>best){best=local;focusX=x;focusZ=z;}
                }
                if(blossoms<5 || grass<10)throw new AssertionError("Field lacks poppy drifts or grass cover: "+blossoms+"/"+grass);
                int x=focusX+14,z=focusZ+16,y=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);
                player.teleport(world,x+.5,y+3,z+.5,139,8);
                world.setTimeOfDay(2200);
                LoggerFactory.getLogger("mcmax-check").info("Verified {} field plots. Sampled {} poppies and {} grass clumps",tested.size(),blossoms,grass);
                arrived=true;
            });
        }
        if(!arrived || client.currentScreen!=null || client.getOverlay()!=null)return;
        if(++wait>200 && wait%20==0 && client.getCurrentFps()>0)fpsSamples.add(client.getCurrentFps());
        int observationTicks = Boolean.getBoolean("mcmax.shaderCheck") ? 640 : 960;
        if(wait>=observationTicks && client.worldRenderer.getCompletedChunkCount()>=32) {
            fpsSamples.sort(Integer::compare);
            save(client,materialSites[materialSite]);
            if(Boolean.getBoolean("mcmax.materialsCheck")) {
                LoggerFactory.getLogger("mcmax-check").info("Material scene {} min {} median {}",
                    materialSites[materialSite],fpsSamples.getFirst(),fpsSamples.get(fpsSamples.size()/2));
                if(materialSite+1<materialSites.length) {
                    String next=materialSites[++materialSite];
                    arrived=false;
                    wait=0;
                    fpsSamples.clear();
                    client.getServer().execute(()->{
                        var server=client.getServer();
                        var player=server.getPlayerManager().getPlayerList().getFirst();
                        var world=server.getOverworld();
                        server.getCommandManager().executeWithPrefix(player.getCommandSource().withLevel(4),"mcmax visit "+next);
                        var center=player.getBlockPos();
                        if(Boolean.getBoolean("mcmax.ecologyCheck")) {
                            String plant=switch(next) {
                                case "wood_pasture" -> "woodland_bluebell";
                                case "fireweed_glades" -> "fireweed";
                                default -> "tufted_saxifrage";
                            };
                            var flower=verifyPlant(world,center,plant);
                            // Find a clear eye-level view from beside the colony.
                            for(var direction:net.minecraft.util.math.Direction.Type.HORIZONTAL) {
                                var eye=flower.offset(direction,4);
                                int floor=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,eye.getX(),eye.getZ());
                                if(Math.abs(floor-flower.getY())>2 || !world.isAir(eye.withY(floor+1)))continue;
                                float yaw=(float)Math.toDegrees(Math.atan2(direction.getOffsetX(),-direction.getOffsetZ()));
                                player.teleport(world,eye.getX()+.5,floor+.15,eye.getZ()+.5,yaw,14);
                                world.setTimeOfDay(2800);arrived=true;return;
                            }
                        }
                        int x=center.getX()+42,z=center.getZ()+21;
                        world.getChunk(x>>4,z>>4);
                        int y=world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);
                        if (Boolean.getBoolean("mcmax.shaderCheck")) {
                            boolean rain = next.equals("dolomite_spires");
                            world.setWeather(rain ? 0 : 12000, rain ? 12000 : 0, rain, false);
                            world.setTimeOfDay(next.equals("seagrass_lagoon") ? 11550 : 2200);
                        }
                        player.teleport(world,x+.5,y+5,z+.5,117,14);
                        arrived=true;
                    });
                    return;
                }
            }
            LoggerFactory.getLogger("mcmax-check").info("MCMAX_ATLAS_PASSED min {} median {}",
                fpsSamples.getFirst(),fpsSamples.get(fpsSamples.size()/2));
            client.scheduleStop();
        }
        if(wait>6000)throw new AssertionError("Field Atlas did not finish rendering");
    }
    private static BlockPos verifyPlant(net.minecraft.server.world.ServerWorld world,BlockPos center,String name) {
        var plant=Registries.BLOCK.getOrEmpty(Identifier.of("mcmax2",name)).orElseThrow();
        for(int j=-64;j<=64;j+=2)for(int i=-64;i<=64;i+=2) {
            int x=center.getX()+i,z=center.getZ()+j;
            world.getChunk(x>>4,z>>4);
            int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(world.getBlockState(new BlockPos(x,y,z)).isOf(plant)) {
                LoggerFactory.getLogger("mcmax-check").info("Verified growing {} at {},{},{}",name,x,y,z);
                return new BlockPos(x,y,z);
            }
        }
        throw new AssertionError("No growing "+name+" in its field plot");
    }
    private static BlockPos naturalCarr(net.minecraft.server.world.ServerWorld world,ContinentalSource land) {
        for(int z=6340;z<6480;z+=4)for(int x=5824;x<5984;x+=4) {
            int y=land.ground(x,z).y();
            var id=Identifier.of("mcmax2","sedge_carr");
            if(!land.getBiome(x>>2,y>>2,z>>2,null).getKey().orElseThrow().getValue().equals(id))continue;
            world.getChunk(x>>4,z>>4);
            var floor=new BlockPos(x,world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z),z);
            if(world.getBiome(floor).getKey().orElseThrow().getValue().equals(id) && world.getFluidState(floor.down()).isEmpty()
                && Math.abs(floor.getY()-y)<=3 && world.isAir(floor.up())) {
                LoggerFactory.getLogger("mcmax-check").info("Natural sedge carr at {}",floor);
                return floor;
            }
        }
        throw new AssertionError("Missing natural riparian transition along the surveyed lake");
    }
    private static float bankHeading(net.minecraft.server.world.ServerWorld world,BlockPos floor) {
        float chosen=0;double best=-Double.MAX_VALUE;
        for(int deg=0;deg<360;deg+=15) {
            double angle=Math.toRadians(deg),score=0;
            for(int d=2;d<=18;d+=2)for(int side=-1;side<=1;side++) {
                double offset=side*d*.32;
                int x=floor.getX()+(int)Math.round(-d*Math.sin(angle)+offset*Math.cos(angle));
                int z=floor.getZ()+(int)Math.round(d*Math.cos(angle)+offset*Math.sin(angle));
                if(!world.getBlockState(new BlockPos(x,floor.getY()+1,z)).getCollisionShape(world,new BlockPos(x,floor.getY()+1,z)).isEmpty())
                    score-=40.0/d;
                int surface=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
                boolean wet=!world.getFluidState(new BlockPos(x,surface-1,z)).isEmpty();
                score+=wet?(side==1?3:side==0?.8:-1):side<0?1:0;
            }
            if(score>best){best=score;chosen=deg;}
        }
        return chosen;
    }
    private static BlockPos findPlains(net.minecraft.server.world.ServerWorld world,ContinentalSource land) {
        var tag=net.minecraft.registry.tag.TagKey.of(RegistryKeys.BIOME,Identifier.of("mcmax2","open_plains"));
        for(int radius=0;radius<=12;radius++) for(int i=-radius;i<=radius;i++) for(int j=-radius;j<=radius;j++) {
            if(Math.max(Math.abs(i),Math.abs(j))!=radius)continue;
            for(int[] base:new int[][]{{-1024,-1024},{5888,6400}}) {
                int x=base[0]+i*96,z=base[1]+j*96;
                boolean plain=true;
                for(int[] offset:new int[][]{{0,0},{24,0},{-24,0},{0,24},{0,-24}}) {
                    int bx=x+offset[0],bz=z+offset[1],by=land.ground(bx,bz).y();
                    if(!land.getBiome(bx>>2,by>>2,bz>>2,null).isIn(tag)){plain=false;break;}
                }
                if(!plain)continue;
                world.getChunk(x>>4,z>>4);
                int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
                BlockPos pos=new BlockPos(x,y,z);
                if(y>62 && world.getBiome(pos).isIn(tag) && world.getFluidState(pos.down()).isEmpty()) {
                    LoggerFactory.getLogger("mcmax-check").info("Open plain verified at {} biome {}",pos,world.getBiome(pos).getKey());
                    return pos;
                }
            }
        }
        throw new AssertionError("No continuous, dry open plain near either test region");
    }
    private void move(ServerPlayerEntity p,ContinentalSource land,int x,int y,int z,float yaw,float pitch) {
        var world=p.getServerWorld();
        p.teleport(world,x+.5,y,z+.5,yaw,pitch);
        double dx=-Math.sin(Math.toRadians(yaw)),dz=Math.cos(Math.toRadians(yaw));
        BlockPos[] samples=new BlockPos[9];int i=0;
        for(int distance:new int[]{32,68,104})for(int side:new int[]{-26,0,26}){
            int xx=x+(int)(dx*distance-dz*side),zz=z+(int)(dz*distance+dx*side);
            samples[i++]=new BlockPos(xx,land.ground(xx,zz).y(),zz);
        }
        visibleGround=samples;
        LoggerFactory.getLogger("mcmax-check").info("Scenic stop at {},{},{} with biome {}",x,y,z,
            world.getBiome(new BlockPos(x,land.ground(x,z).y(),z)).getKey());
        arrived=true;
    }
    private void riverView(ServerPlayerEntity player,ContinentalSource land) {
        var world=player.getServerWorld();
        var best=dev.mcmax.water.RiverNetwork.DRY;
        int bx=0,bz=0;double high=-1;
        for(int x=player.getBlockX()-128;x<=player.getBlockX()+128;x+=4)
            for(int z=player.getBlockZ()-128;z<=player.getBlockZ()+128;z+=4) {
                var water=land.rivers().sample(x,z,land.ground(x,z).y());
                if(water.kind()!=dev.mcmax.water.RiverNetwork.Kind.RIVER || !water.wet())continue;
                double score=water.width()*(1-water.distance()/water.width());
                if(score>high){high=score;best=water;bx=x;bz=z;}
            }
        if(high<0)throw new AssertionError("No navigable river near the lake");
        world.getChunk(bx>>4,bz>>4);
        if(world.getFluidState(new BlockPos(bx,best.level(),bz)).isEmpty())
            throw new AssertionError("Missing water at surveyed river");
        int x=bx+(int)Math.round(-best.dx()*19-best.dz()*(best.width()+5));
        int z=bz+(int)Math.round(-best.dz()*19+best.dx()*(best.width()+5));
        world.getChunk(x>>4,z>>4);
        int y=Math.max(best.level()+7,world.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)+3);
        double dx=bx+best.dx()*10-x,dz=bz+best.dz()*10-z;
        world.setTimeOfDay(9600);
        move(player,land,x,y,z,(float)-Math.toDegrees(Math.atan2(dx,dz)),
            (float)Math.toDegrees(Math.atan2(y-best.level(),Math.hypot(dx,dz))));
    }
    private static float viewHeading(ContinentalSource land,int x,int z) {
        int h=land.ground(x,z).y();double best=-Double.MAX_VALUE;
        float yaw=90;
        for(int degrees=0;degrees<360;degrees+=15) {
            double a=Math.toRadians(degrees),dx=-Math.sin(a),dz=Math.cos(a);
            int near=land.ground(x+(int)(dx*36),z+(int)(dz*36)).y();
            int mid=land.ground(x+(int)(dx*82),z+(int)(dz*82)).y();
            int far=land.ground(x+(int)(dx*148),z+(int)(dz*148)).y();
            double score=-.5*Math.abs(near-h)+.9*(far-mid)-.3*Math.abs(mid-h);
            if(score>best){yaw=degrees;best=score;}
        }
        return yaw;
    }
    private static int[] scout(ContinentalSource land,boolean lowland) {
        int n=36,origin=-(n/2),spacing=32*WorldPipelineModelConfig.latentCompression()*WorldScaleManager.getCurrentScale();
        try {
            var grid=LocalTerrainProvider.getPipelineCoarse(origin,origin,origin+n,origin+n);
            int best=0;double score=-Double.MAX_VALUE;
            for(int j=1;j<n-1;j++) for(int i=1;i<n-2;i++){
                int k=j*n+i;double a=grid.data[k]/Math.max(.000001,grid.data[6*n*n+k]);
                double b=grid.data[k+1]/Math.max(.000001,grid.data[6*n*n+k+1]);
                if(a<=5) continue;
                double w=Math.max(.000001,grid.data[6*n*n+k]);
                double temp=grid.data[2*n*n+k]/w,rain=grid.data[4*n*n+k]/w;
                double relief=lowland?-Math.abs(a-11)*9-Math.abs(temp-16)*6-Math.abs(rain-950)*.05
                    +Math.min(35,Math.abs(a-b)*3):b*b-a*a-Math.abs(a-27)*8;
                if(relief>score){score=relief;best=k;}
            }
            int bx=(origin+best%n)*spacing+spacing/2,bz=(origin+best/n)*spacing+spacing/2;
            int[] at={bx,bz};score=-Double.MAX_VALUE;
            if(lowland) return at;
            for(int i=-96;i<=96;i+=24) for(int j=-72;j<=72;j+=24) {
                int x=bx+i,z=bz+j,h=land.ground(x,z).y(),focus=land.ground(x+112,z).y();
                double rise=focus-h-.3*Math.abs(land.ground(x+40,z).y()-h);
                if(rise>score) {score=rise;at=new int[]{x,z};}
            }
            return at;
        } catch(Exception ex){throw new IllegalStateException("Unable to scout test seed",ex);}
    }
    private static void save(MinecraftClient c,String name) {
        Path dir=c.runDirectory.toPath().resolve("screenshots");
        try(var capture=ScreenshotRecorder.takeScreenshot(c.getFramebuffer())) {
            Files.createDirectories(dir);capture.writeTo(dir.resolve(name+".png"));
        } catch(Exception ex) {throw new IllegalStateException("Unable to save playtest frame",ex);}
    }
}

