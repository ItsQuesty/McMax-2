package dev.mcmax.checks;

import dev.mcmax.water.*;
import dev.mcmax.wilds.weather.Atmosphere;
import java.util.*;
import org.junit.jupiter.api.Test;

public final class SimulationChecks {
    private static void check(boolean ok,String reason) {if(!ok)throw new AssertionError(reason);}
    private static RiverNetwork.Terrain terrain() {
        return (x,z)->new RiverNetwork.Ground(Math.max(59,132-Math.floorDiv(x,24)+Math.abs(Math.floorMod(z+110,220)-110)/18),8);
    }
    @Test public void drainageIsRepeatableAcrossBoundaries() {
        var terrain=terrain();
        var net=new RiverNetwork(147,terrain);var fresh=new RiverNetwork(147,terrain);
        int wet=0;
        for(int x=-160;x<160;x+=4) for(int z=-80;z<80;z+=4) {
            int y=terrain.at(x,z).y();
            var w=net.sample(x,z,y);
            check(w.equals(fresh.sample(x,z,y)),"Repeatable water across coordinates and negative tile boundaries");
            if(w.wet()){wet++;check(w.level()>w.bed(),"Positive water column");}
        }
        check(wet>12,"Rivers materialize on a sloping basin");
        for(int cx=-5;cx<5;cx++) for(int cz=-4;cz<4;cz++) {
            long key=Field.key(cx,cz);
            for(int step=0;;step++) {
                var a=net.node(key);var b=net.outlet(key);
                if(a.key()==b.key()) break;
                check(b.potential()<a.potential() && step<300,"Drainage reaches an outlet without cycling");key=b.key();
            }
        }
    }
    @Test public void reservoirsFillAndDivertWaterDownstream() {
        var net=new RiverNetwork(147,terrain());
        long origin=Field.key(1,1),down=net.outlet(origin).key(),divert=Field.key(4,4);
        var cleared=Hydraulics.route(net,List.of(),List.of(),100);
        check(cleared.flowChange().isEmpty() && cleared.pools().isEmpty(),"Unmodified river has no artificial change");
        var d=new Hydraulics.Dam(origin,net.node(origin).y()-1,net.node(origin).y()+3,100,0);
        var impounded=Hydraulics.route(net,List.of(d),List.of(),101);
        check(impounded.flowChange().get(down)<0,"An unfilled dam reduces downstream discharge");
        var spilled=Hydraulics.route(net,List.of(d),List.of(),99000);
        check(spilled.flowChange().isEmpty() && spilled.pools().get(origin)==d.crest(),"Full reservoir spills and restores outflow");
        var rerouted=Hydraulics.route(net,List.of(),List.of(new Hydraulics.Diversion(origin,divert)),102);
        check(rerouted.flowChange().get(divert)>0 && rerouted.flowChange().get(down)<0,"Diversion transfers discharge between reaches");
    }
    @Test public void aContinuousExcavationConnectsTwoWatercourses() {
        var net=new RiverNetwork(147,terrain());
        var a=net.node(Field.key(0,0));var b=net.node(Field.key(4,4));
        Map<Long,Integer> ditch=new HashMap<>();
        for(int x=a.x();x<=b.x();x++) ditch.put(Field.key(x,a.z()),60);
        for(int z=a.z();z<=b.z();z++) ditch.put(Field.key(b.x(),z),60);
        var canals=Hydraulics.canals(net,ditch);
        check(!canals.isEmpty(),"An open canal is discovered from player edits");
        ditch.replaceAll((pos, floor) -> ((Field.x(pos) + Field.z(pos)) & 1) == 0 ? floor - 9 : floor);
        ditch.put(Field.key(a.x(),a.z()-1),190);
        check(canals.equals(Hydraulics.canals(net,ditch)),"Deep bed drops and a high side branch preserve the operating canal");
        var flow=Hydraulics.route(net,List.of(),canals,200);
        check(flow.flowChange().values().stream().anyMatch(v->v>0),"New watershed receives water");
    }
    @Test public void incomingChannelsFadeIntoStandingLakeWater() {
        int fans=0, quiet=0, islands=0, bends=0;
        for(int seed=1;seed<=12;seed++) {
            var net=new RiverNetwork(seed,(x,z)->new RiverNetwork.Ground(90+
                Math.min(24,(int)Math.hypot(x-32,z-32)/10),8));
            var center=net.node(Field.key(0,0));
            for(int z=-64;z<=128;z+=3)for(int x=-64;x<=128;x+=3) {
                var water=net.sample(x,z,net.terrainAt(x,z).y());
                if(water.kind()==RiverNetwork.Kind.LAKE && water.reach()==center.key()) {
                    if(water.inletFan()){
                        check(water.wet() && water.current()>0 && water.current()<=.040001,"Inlet retains a gentle current");
                        fans++;
                    } else if(water.wet() && water.current()==0)quiet++;
                    if(!water.wet() && water.distance()<water.width() && water.bed()>water.level())islands++;
                } else if(water.wet() && water.kind()!=RiverNetwork.Kind.LAKE){
                    check(Math.abs(Math.hypot(water.dx(),water.dz())-1)<1e-6,"River direction must be normalized for dam surveys");
                    bends++;
                }
            }
        }
        check(fans>0 && quiet>0 && islands>0 && bends>0,
            "Expected inlet fans, open water, islets and moving reaches: "+fans+"/"+quiet+"/"+islands+"/"+bends);
    }
    @Test public void aLakeOverflowsThroughALowerSaddle() {
        var lake=new RiverNetwork(19,(x,z)->{
            int cx=Math.floorDiv(x,RiverNetwork.CELL),cz=Math.floorDiv(z,RiverNetwork.CELL);
            int y=cz==0 && cx>=2?78:cx==0 && cz==0?86:cx==1 && cz==0?90:103;
            return new RiverNetwork.Ground(y,8);
        });
        long center=Field.key(0,0);
        check(lake.outlet(center).key()==center && lake.receiver(center).key()!=center,"Lake has a downhill spillway");
        var a=lake.node(center);var wet=lake.sample(a.x(),a.z(),a.y());
        check(wet.kind()==RiverNetwork.Kind.LAKE && wet.level()==89,"Saddle controls lake waterline at "+a+": "+wet);
    }
    @Test public void closedLakesVaryInOutlineAndDepthButKeepOneWaterline() {
        Set<Integer> depths=new HashSet<>(), outlines=new HashSet<>();
        for(long seed=1;seed<=8;seed++) {
            var network=new RiverNetwork(seed,(x,z)->{
                int ring=Math.max(Math.abs(Math.floorDiv(x,64)),Math.abs(Math.floorDiv(z,64)));
                return new RiverNetwork.Ground(96+Math.min(3,ring),8);
            });
            var node=network.node(Field.key(0,0));
            var center=network.sample(node.x(),node.z(),node.y());
            check(center.kind()==RiverNetwork.Kind.LAKE && center.wet(),"Expected standing water in basin");
            depths.add(center.level()-center.bed());
            int east=0,north=0;
            for(int d=0;d<100;d++){
                var e=network.sample(node.x()+d,node.z(),network.terrainAt(node.x()+d,node.z()).y());
                var n=network.sample(node.x(),node.z()-d,network.terrainAt(node.x(),node.z()-d).y());
                if(e.kind()==RiverNetwork.Kind.LAKE && e.reach()==node.key() && e.wet()){
                    check(e.level()==center.level(),"Lake changes stage along shore");
                    east++;
                }
                if(n.kind()==RiverNetwork.Kind.LAKE && n.reach()==node.key() && n.wet())north++;
            }
            outlines.add(east*128+north);
        }
        check(depths.size()>=3 && outlines.size()>=6,"Basin dimensions repeat across seeds");
    }
    @Test public void hurricaneHasAnEyeAndClimateControlsStormFormation() {
        var s=new Atmosphere.Storm(0,0,640,1.25,0,true);
        var eye=Atmosphere.sample(42,9000,0,65,0,28,.9,true,0,List.of(s));
        var wall=Atmosphere.sample(42,9000,125,65,0,28,.9,true,0,List.of(s));
        check(eye.weather()==Atmosphere.Weather.HURRICANE_EYE && wall.weather()==Atmosphere.Weather.HURRICANE,"Eye and eyewall are spatially distinct");
        check(wall.wind()>eye.wind()*2 && wall.rain()>eye.rain(),"Sheltered eye and hazardous eyewall");
        check(wall.fog()>eye.fog()+.35,"Visibility opens up inside the eye");
        Set<Atmosphere.Weather> seen=EnumSet.noneOf(Atmosphere.Weather.class);
        for(int i=0;i<16000;i++) {
            int x=(i%160)*115-8000,z=(i/160)*187-9700;
            var storms=Atmosphere.systems(19,i*172L,x,z,(a,b)->true);
            var climate=Atmosphere.sample(19,i*172L,x,76,z,(i%49)-13,(i%10)/10.,i%3==0,.3,storms);
            seen.add(climate.weather());
            check(climate.humidity()>=0 && climate.humidity()<=1 && climate.rain()>=0 && climate.rain()<=1,"Weather bounds");
            check(Atmosphere.systems(19,i*172L,x,z,(a,b)->false).stream().noneMatch(Atmosphere.Storm::tropical),"Natural cyclones require a warm ocean origin");
        }
        check(seen.size()>=15,"Variety of naturally generated regional weather");
        System.out.println("Natural weather observed in the fixture: "+seen.size()+" of "+Atmosphere.Weather.values().length);
    }

    @Test public void tornadoSupercellHaboobHeatwaveAshfallAndAuroraBehavePhysically() {
        var tornado = new Atmosphere.Storm(0, 0, 420, 1.2, 1.5, false, Atmosphere.StormKind.TORNADO);
        check(tornado.isTornado() && !tornado.tropical() && tornado.funnelRadius() >= 10, "Tornado storm metadata");
        var core = Atmosphere.sample(42, 6000, 28, 72, 0, 24, 0.65, false, 0, List.of(tornado));
        var outer = Atmosphere.sample(42, 6000, 180, 72, 0, 24, 0.65, false, 0, List.of(tornado));
        check(core.weather() == Atmosphere.Weather.TORNADO, "Tornado core must classify as TORNADO, got " + core.weather());
        check(core.wind() > 45 && core.pressure() < 970, "Tornado core must have violent wind & low pressure: " + core);
        check(outer.weather() == Atmosphere.Weather.SUPERCELL, "Outer mesocyclone must classify as SUPERCELL, got " + outer.weather());

        var sand = new Atmosphere.Storm(0, 0, 520, 1.1, 0.0, false, Atmosphere.StormKind.SANDSTORM);
        var haboob = Atmosphere.sample(42, 6000, 40, 72, 0, 32, 0.12, false, 0, List.of(sand));
        check(haboob.weather() == Atmosphere.Weather.HABOOB && haboob.fog() >= 0.58, "Sandstorm front must classify as HABOOB: " + haboob);

        var bliz = new Atmosphere.Storm(0, 0, 520, 1.1, 0.0, false, Atmosphere.StormKind.BLIZZARD_FRONT);
        var whiteout = Atmosphere.sample(42, 6000, 40, 72, 0, 4, 0.6, false, 0, List.of(bliz));
        check(whiteout.weather() == Atmosphere.Weather.BLIZZARD && whiteout.fog() >= 0.72 && whiteout.temperature() < 0,
            "Blizzard front must classify as freezing BLIZZARD: " + whiteout);

        var ash = Atmosphere.sample(42, 6000, 0, 120, 0, 14, 0.4, false, true, 0.2, List.of());
        check(ash.weather() == Atmosphere.Weather.ASHFALL, "Volcanic terrain in wind/low pressure should trigger ASHFALL, got " + ash.weather());

        boolean sawAurora = false, sawHeatwave = false;
        for (int x = -2000; x <= 2000; x += 250) {
            var nightAir = Atmosphere.sample(42, 16500, x, 72, 0, -8, 0.05, false, false, -0.2, List.of());
            if (nightAir.weather() == Atmosphere.Weather.AURORA) sawAurora = true;
            var hotAir = Atmosphere.sample(42, 6500, x, 72, 0, 36, 0.05, false, false, -0.2, List.of());
            if (hotAir.weather() == Atmosphere.Weather.HEATWAVE) sawHeatwave = true;
        }
        check(sawAurora, "Clear cold night sky should produce AURORA");
        check(sawHeatwave, "Scorching dry high-pressure dome should produce HEATWAVE");
    }
}
