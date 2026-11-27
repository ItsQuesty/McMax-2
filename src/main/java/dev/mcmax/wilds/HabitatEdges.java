package dev.mcmax.wilds;

import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;

/** Each corner samples the underlying provinces. Shared corners keep a belt continuous across chunks. */
record HabitatEdges(String nw, String ne, String sw, String se) {
    static boolean accepts(String group) {
        return switch(group) {
            case "grass", "wood", "boreal", "coldwood", "alpine" -> true;
            default -> false;
        };
    }

    private static String family(String group) {
        return switch(group) {
            case "boreal","coldwood" -> "conifers";
            case "alpine","ice" -> "peaks";
            default -> group;
        };
    }

    double cover(String type,double x,double z) {
        return Field.lerp(Field.lerp(family(nw).equals(type)?1:0,family(ne).equals(type)?1:0,x),
                          Field.lerp(family(sw).equals(type)?1:0,family(se).equals(type)?1:0,x),z);
    }

    String transition(String group,RiverNetwork.Ground ground,RiverNetwork.Water water,double x,double z) {
        if(water.wet())return null;
        String local=family(group);
        // The dry fringe follows even a small stream that fits between the coarse survey points.
        if((group.equals("wood") || group.equals("grass")) && water.kind()!=RiverNetwork.Kind.DRY
            && water.distance()>=water.width() && water.distance()<water.width()+7
            && Math.abs(ground.y()-water.level())<=3)return "sedge_carr";
        if(nw.equals(ne) && nw.equals(sw) && nw.equals(se) && nw.equals(group))return null;
        return switch(local) {
            case "grass" -> cover("wood",x,z)>.14?"wood_pasture":cover("conifers",x,z)>.14?"fireweed_glades":null;
            case "wood" -> cover("grass",x,z)>.14?"wood_pasture":null;
            case "conifers" -> cover("peaks",x,z)>.14?"alpine_treeline":cover("grass",x,z)>.14?"fireweed_glades":null;
            case "peaks" -> cover("conifers",x,z)>.14?"alpine_treeline":null;
            default -> null;
        };
    }
}
