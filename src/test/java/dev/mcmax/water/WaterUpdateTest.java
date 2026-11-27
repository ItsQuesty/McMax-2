package dev.mcmax.water;

import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterUpdateTest {
    @Test void enclosedLakesCanExistBelowTheStreamThreshold() {
        for(int seed=0;seed<100;seed++){
            var net=new RiverNetwork(seed,(x,z)->{
                int ring=Math.max(Math.abs(Math.floorDiv(x,64)),Math.abs(Math.floorDiv(z,64)));
                return new RiverNetwork.Ground(ring==0?96:ring==1?110:80,5);
            });
            var n=net.node(Field.key(0,0));
            var water=net.sample(n.x(),n.z(),n.y());
            if(net.discharge(n.key())<1.25 && net.receiver(n.key()).key()==n.key()
                && water.wet() && water.kind()==RiverNetwork.Kind.LAKE && water.reach()==n.key())return;
        }
        fail("Expected a closed lake without enough runoff to carve a stream");
    }

    @Test void aBroadDepressionCanHoldHundredsOfBlocksOfOpenWater() {
        for(int seed=0;seed<150;seed++){
            if(Field.unit(seed+2089,0,0)>=.075)continue;
            var net=new RiverNetwork(seed,(x,z)->new RiverNetwork.Ground(
                96+Math.min(3,Math.max(Math.abs(Math.floorDiv(x,64)),Math.abs(Math.floorDiv(z,64)))),8));
            var n=net.node(0);
            for(int[] axis:new int[][]{{1,0},{0,1},{1,1},{1,-1}}){
                int span=1;
                for(int sign:new int[]{1,-1})for(int d=1;d<320;d++){
                    int x=n.x()+sign*d*axis[0],z=n.z()+sign*d*axis[1];
                    var water=net.sample(x,z,net.terrainAt(x,z).y());
                    if(water.reach()!=n.key() || water.kind()!=RiverNetwork.Kind.LAKE || !water.wet())break;
                    span++;
                }
                if(span*Math.hypot(axis[0],axis[1])>=300)return;
            }
        }
        fail("Expected a continuous 300-block open-water crossing");
    }

    @Test void aDeadEndCanalLosesHeadOverADropAndStopsAtASill() {
        RiverNetwork.Terrain basin=(x,z)->new RiverNetwork.Ground(
            96+Math.min(3,Math.max(Math.abs(Math.floorDiv(x,64)),Math.abs(Math.floorDiv(z,64)))),8);
        var center=new RiverNetwork(1,basin).node(Field.key(0,0));
        int x=center.x(), z=center.z();
        var net=new RiverNetwork(1,(px,pz)->pz==z && px==x+3?new RiverNetwork.Ground(86,8):basin.at(px,pz));
        var cuts=new HashMap<Long,Integer>();
        var mouths=new HashMap<Long,Integer>();
        for(int i=1;i<=7;i++){
            long key=Field.key(x+i,z);
            cuts.put(key,i==6?90:84);
            mouths.put(key,i==1?2:0); // Only the west face of the intake opens onto standing water.
        }
        var plan=Hydraulics.surveyCanals(net,cuts,mouths);
        assertEquals(96,plan.levels().get(Field.key(x+1,z)));
        assertEquals(86,plan.levels().get(Field.key(x+5,z)));
        assertFalse(plan.levels().containsKey(Field.key(x+6,z)));
        assertTrue(plan.diversions().isEmpty());
        cuts.remove(Field.key(x+2,z));
        assertFalse(Hydraulics.surveyCanals(net,cuts,mouths).levels().containsKey(Field.key(x+3,z)));
    }

    @Test void largeRiversCutAcrossRockSpursWhileHeadwatersStaySmall() {
        RiverNetwork.Terrain terrain=(x,z)->{
            int ridge=Math.abs(Math.floorMod(x+32,64)-32)<=4?35:0;
            return new RiverNetwork.Ground(120-Math.floorDiv(x,32)+Math.abs(z)/8+ridge,8);
        };
        var net=new RiverNetwork(147,terrain);
        boolean gorge=false,stream=false;
        for(int x=-192;x<=192;x+=4)for(int z=-240;z<=240;z+=2){
            int ground=terrain.at(x,z).y();
            var w=net.sample(x,z,ground);
            if(!w.wet())continue;
            if(w.kind()==RiverNetwork.Kind.STREAM && w.width()<2.5 && w.level()-w.bed()<=2)stream=true;
            if(x%64==0 && w.kind()==RiverNetwork.Kind.RIVER && w.width()>=13
                && ground-w.level()>=28 && w.level()-w.bed()>=4)gorge=true;
        }
        assertTrue(gorge,"A main river must maintain a deep channel through the ridge.");
        assertTrue(stream,"The same drainage must include visibly smaller headwaters.");
    }

    @Test void regionalHydrologyKeepsFertileValleysLushWhileSparsifyingDryCountry() {
        // Gentle sloping hillside tested across humid marsh/fertile temperate vs dry steppe & arid desert
        RiverNetwork.Terrain humid = (x, z) -> new RiverNetwork.Ground(
            130 - Math.floorDiv(x, 28) + Math.abs(Math.floorMod(z + 128, 256) - 128) / 22, 6);
        RiverNetwork.Terrain temperate = (x, z) -> new RiverNetwork.Ground(
            130 - Math.floorDiv(x, 28) + Math.abs(Math.floorMod(z + 128, 256) - 128) / 22, 8);
        RiverNetwork.Terrain steppe = (x, z) -> new RiverNetwork.Ground(
            130 - Math.floorDiv(x, 28) + Math.abs(Math.floorMod(z + 128, 256) - 128) / 22, 17);
        RiverNetwork.Terrain arid = (x, z) -> new RiverNetwork.Ground(
            130 - Math.floorDiv(x, 28) + Math.abs(Math.floorMod(z + 128, 256) - 128) / 22, 5);

        int humidWet = countWetSamples(new RiverNetwork(77, humid));
        int tempWet = countWetSamples(new RiverNetwork(77, temperate));
        int steppeWet = countWetSamples(new RiverNetwork(77, steppe));
        int aridWet = countWetSamples(new RiverNetwork(77, arid));

        assertTrue(humidWet > tempWet, "Humid basins (" + humidWet + ") should carry more water than average temperate (" + tempWet + ")");
        assertTrue(tempWet > steppeWet * 2, "Steppe (" + steppeWet + ") should be noticeably sparser than temperate (" + tempWet + ")");
        assertTrue(steppeWet >= aridWet && aridWet < humidWet / 8,
            "Arid desert (" + aridWet + ") must stay starkly sparse compared to humid (" + humidWet + ")");

        // Exotic main river fed by humid highlands still cuts right across an arid lowland desert!
        RiverNetwork.Terrain exotic = (x, z) -> new RiverNetwork.Ground(
            145 - Math.floorDiv(x, 24) + Math.abs(z) / 14, x < 0 ? 6 : 5);
        var exoticNet = new RiverNetwork(42, exotic);
        int desertRiverHits = 0;
        for (int x = 64; x <= 384; x += 8) {
            for (int z = -96; z <= 96; z += 4) {
                var w = exoticNet.sample(x, z, exotic.at(x, z).y());
                if (w.wet() && w.kind() == RiverNetwork.Kind.RIVER) desertRiverHits++;
            }
        }
        assertTrue(desertRiverHits > 10, "A major trunk river fed from wet highlands should still cross arid lowlands: " + desertRiverHits);
    }

    @Test void steepMountainValleysFormRagingRapidsWaterfallsAndDeepPlungePools() {
        // Steep converging mountain amphitheater / gorge descending 110 blocks into a valley floor
        RiverNetwork.Terrain mountainGorge = (x, z) -> {
            int slope = Math.max(70, 210 - Math.floorDiv(x + 256, 4));
            int valleyWall = Math.abs(z) / 3;
            return new RiverNetwork.Ground(slope + valleyWall, 19);
        };
        var net = new RiverNetwork(314, mountainGorge);
        int waterfalls = 0, plungePools = 0, rapids = 0;
        int maxPlungeDepth = 0;
        double maxCurrent = 0.0;
        for (int x = -256; x <= 320; x += 2) {
            for (int z = -72; z <= 72; z += 2) {
                var w = net.sample(x, z, mountainGorge.at(x, z).y());
                if (!w.wet()) continue;
                maxCurrent = Math.max(maxCurrent, w.current());
                switch (w.regime()) {
                    case WATERFALL -> waterfalls++;
                    case PLUNGE_POOL -> {
                        plungePools++;
                        maxPlungeDepth = Math.max(maxPlungeDepth, w.level() - w.bed());
                    }
                    case RAPIDS, CASCADE -> rapids++;
                    default -> {}
                }
            }
        }
        assertTrue(waterfalls > 0, "Steep mountain gorge should carve dramatic waterfalls");
        assertTrue(plungePools > 0 && maxPlungeDepth >= 5,
            "Waterfalls should carve deep plunge pools (pools=" + plungePools + ", maxDepth=" + maxPlungeDepth + ")");
        assertTrue(rapids > 20, "Steep mountain river should churn with whitewater rapids/cascades: " + rapids);
        assertTrue(maxCurrent >= 0.14, "Raging whitewater should carry forceful downstream current, got " + maxCurrent);
    }

    private static int countWetSamples(RiverNetwork net) {
        int wet = 0;
        for (int x = -512; x <= 512; x += 16) {
            for (int z = -512; z <= 512; z += 16) {
                if (net.sample(x, z, net.terrainAt(x, z).y()).wet()) wet++;
            }
        }
        return wet;
    }
}
