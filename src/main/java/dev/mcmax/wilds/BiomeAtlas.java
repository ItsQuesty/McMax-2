package dev.mcmax.wilds;

import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

final class BiomeAtlas {
    enum Pattern { SEAM, SWALE, GROVE, LEDGE, ISLAND }
    record Palette(String id, String group, String motif, BlockState top, BlockState soil, BlockState rock,
                   Pattern pattern, BlockState accent, double threshold) {
        BlockState torGround(double streak) {
            return (streak>.52?Blocks.MOSS_BLOCK:Blocks.COARSE_DIRT).getDefaultState();
        }
        BlockState lakeBed(int depth,double streak,double region) {
            if(id.equals("glacial_tarn")) {
                if(depth<=2 && streak>.38)return Blocks.GRAVEL.getDefaultState();
                return (region>.60?Blocks.ANDESITE:Blocks.STONE).getDefaultState();
            }
            if(depth>2)return Blocks.CLAY.getDefaultState();
            return (streak>.54?Blocks.SAND:Blocks.MUD).getDefaultState();
        }
        boolean accented(int y, double streak, double region) {
            double value=switch(pattern) {
                case GROVE -> region;
                case ISLAND -> .62*region+.38*streak;
                case SEAM -> 1-Math.min(1,3.4*Math.abs(streak-.46-.20*(region-.5)));
                case SWALE -> 1-Math.min(1,2.6*Math.abs(region-.43)-.18*(streak-.5));
                case LEDGE -> 1-Math.abs(Math.floorMod(y+(int)(region*8),12)-6)/6.0;
            };
            return value>threshold;
        }
    }
    final Map<String, Palette> entries = new LinkedHashMap<>();
    private final Map<String, List<Palette>> groups = new HashMap<>();
    BiomeAtlas() {
        try (var r = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                BiomeAtlas.class.getResourceAsStream("/mcmax-biomes.tsv")), StandardCharsets.UTF_8))) {
            for (String line : r.lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] v = line.split("\\|");
                Palette p = new Palette(v[0],v[1],v[3],block(v[4]),block(v[5]),block(v[6]),
                    Pattern.valueOf(v[11].toUpperCase(Locale.ROOT)),block(v[12]),Integer.parseInt(v[13])/100.0);
                entries.put(p.id,p);
                groups.computeIfAbsent(p.group,k -> new ArrayList<>()).add(p);
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static BlockState block(String name) {
        return Registries.BLOCK.getOrEmpty(Identifier.of(name)).orElseThrow().getDefaultState();
    }
    static boolean rollingClimate(int climate) {
        return switch (climate) {
            case 3,5,6,16,23,26,31,32,33,35,41,48,116 -> false;
            default -> true;
        };
    }
    static boolean riparianClimate(int c) {
        return switch(c) {case 3,8,108,15,115,16,31,116 -> true; default -> false;};
    }
    static String wetMargin(int climate,RiverNetwork.Kind kind) {
        if(kind==RiverNetwork.Kind.DRY)return null;
        return switch(climate) {
            case 8,108 -> kind==RiverNetwork.Kind.LAKE?"silver_birch_lakeside":null;
            case 15,115 -> "amber_tamarack_fens";
            case 16,31,116 -> "black_spruce_bog";
            case 3 -> "cotton_grass_mires";
            default -> null;
        };
    }
    static boolean bankHabitat(String id) {
        return switch(id) {
            case "silver_birch_lakeside","black_spruce_bog","amber_tamarack_fens","cotton_grass_mires" -> true;
            default -> false;
        };
    }

    /**
     * Reconciles raw discrete Terrain Diffusion Köppen climate IDs against the continuous physical
     * temperature field (`localTempC`, elevation-adjusted) so hot biomes (desert, jungle, warm sea/coast)
     * can never spawn directly adjacent to cold biomes (glacier, tundra, snowy taiga, polar sea).
     */
    static int reconcileThermalClimate(int rawClimate, int heightY, double localTempC) {
        // Marine climate IDs (41 = warm sea, 48 = polar sea)
        if (rawClimate == 41) {
            if (localTempC < 2.0) return 48;
            if (localTempC < 18.0) return 45;
            return 41;
        }
        if (rawClimate == 48) {
            if (localTempC > 20.5) return 41;
            if (localTempC > 2.5) return 45;
            return 48;
        }
        // Glaciers & icefields require freezing air; warm slopes step smoothly through alpine/tundra/boreal/wood.
        if (rawClimate == 32 || rawClimate == 33) {
            if (localTempC <= 1.0) return rawClimate;
            if (localTempC <= 4.5) return heightY >= 135 ? 35 : 3;
            if (localTempC <= 8.5) return 16;
            if (localTempC <= 13.5) return 15;
            return 8;
        }
        // Tundra requires subarctic cold.
        if (rawClimate == 3) {
            if (localTempC <= 5.0) return 3;
            if (localTempC <= 9.0) return 16;
            if (localTempC <= 13.5) return 15;
            return 8;
        }
        // Snowy coldwood requires cool-to-cold air.
        if (rawClimate == 16 || rawClimate == 31 || rawClimate == 116) {
            if (localTempC <= 9.5) return rawClimate;
            if (localTempC <= 14.0) return 15;
            return 8;
        }
        // Boreal conifers sit in cool-temperate air, stepping to temperate woods if hot or coldwood if freezing.
        if (rawClimate == 15 || rawClimate == 115) {
            if (localTempC < -2.5) return 3;
            if (localTempC < 1.5) return 16;
            if (localTempC > 16.5) return 8;
            return rawClimate;
        }
        // Hot arid deserts require genuinely warm air; cooler margins step cleanly through steppe -> temperate -> boreal -> cold.
        if (rawClimate == 5 || rawClimate == 26) {
            if (localTempC >= 15.5) return rawClimate;
            if (localTempC >= 11.0) return 17;
            if (localTempC >= 6.5) return 8;
            if (localTempC >= 2.5) return 15;
            if (localTempC >= -1.5) return 16;
            return 3;
        }
        // Tropical jungles require warm humid air; cooler zones step through temperate woods -> boreal -> coldwood -> tundra.
        if (rawClimate == 23) {
            if (localTempC >= 17.5) return 23;
            if (localTempC >= 11.0) return 8;
            if (localTempC >= 5.5) return 15;
            if (localTempC >= 1.0) return 16;
            return 3;
        }
        // Warm savanna steppe steps down smoothly into temperate grass/wood, boreal, and tundra in cold air.
        if (rawClimate == 17) {
            if (localTempC >= 10.5) return 17;
            if (localTempC >= 6.0) return 8;
            if (localTempC >= 2.0) return 15;
            if (localTempC >= -2.0) return 16;
            return 3;
        }
        // Temperate woodlands, marshes, and default plains step smoothly into boreal/coldwood/tundra when freezing.
        if (rawClimate == 6 || rawClimate == 8 || rawClimate == 108) {
            if (localTempC < -2.5) return 3;
            if (localTempC < 1.5) return 16;
            if (localTempC < 6.0) return 15;
            return rawClimate;
        }
        // Alpine peaks remain alpine at high altitude, or step into temperate upland if low and warm.
        if (rawClimate == 35) {
            if (localTempC > 11.0 && heightY < 135) return 19;
            return 35;
        }
        return rawClimate;
    }

    /** Coarse thermal band for adjacency verification: -2=polar/ice, -1=cold, 0=temperate, +1=warm, +2=hot. */
    static int thermalBand(String group) {
        return switch (group) {
            case "ice", "tundra", "polarsea" -> -2;
            case "coldwood", "coldcoast", "alpine" -> -1;
            case "boreal", "wood", "grass", "marsh", "upland", "coast", "sea", "river", "stream", "lake", "transition", "deepsea", "abyss", "volcano" -> 0;
            case "steppe" -> 1;
            case "arid", "jungle", "warmcoast", "warmsea" -> 2;
            default -> 0;
        };
    }
    Palette select(long seed, int x, int z, RiverNetwork.Ground g, RiverNetwork.Water w, boolean coast,
                   double relief) {
        int c = g.climate(), h = g.y();
        var volcano = VolcanoField.sampleVolcano(seed, x, z);
        if (volcano.active() && h > RiverNetwork.SEA - 2) {
            return switch (volcano.zone()) {
                case CALDERA -> entries.get("volcanic_caldera");
                case LAVA_FIELDS -> entries.get("basalt_lava_fields");
                default -> entries.get("volcanic_ash_slopes");
            };
        }
        String group;
        if (h <= RiverNetwork.SEA) {
            var bathy = VolcanoField.sampleBathymetry(seed, x, z, h);
            if (bathy.zone() != VolcanoField.SeaZone.SHELF) {
                return switch (bathy.zone()) {
                    case ABYSSAL_TRENCH -> entries.get("abyssal_trench");
                    case HYDROTHERMAL_VENTS -> entries.get("hydrothermal_vents");
                    case SUNKEN_SEAMOUNT -> entries.get("sunken_seamount");
                    default -> entries.get("twilight_pelagic");
                };
            }
            group = c == 41 ? "warmsea" : c == 48 ? "polarsea" : "sea";
        }
        else if (w.kind()==RiverNetwork.Kind.LAKE && w.distance()<w.width()+3 && Math.abs(h-w.level())<=3)
            group="lake";
        else if (w.wet()) group = switch(w.kind()) {
            case LAKE -> "lake"; case RIVER -> "river"; default -> "stream";
        };
        else if (coast) group = switch(c) {
            case 3,16,31,32,33,46,48,116 -> "coldcoast"; case 5,17,23,41 -> "warmcoast"; default -> "coast";
        };
        else if (h < 185 && relief < 20 && rollingClimate(c) &&
                Field.noise(seed+1337,x,z,410) + .22*Field.noise(seed+721,x,z,125)
                    > .26 + relief*.013 + Math.max(0,h-115)*.004 + (c==15 || c==115 ? .23 : 0)) group="grass";
        else group = switch(c) {
            case 3 -> "tundra";
            case 5,26 -> "arid";
            case 6 -> "marsh";
            case 8,108 -> "wood";
            case 15,115 -> "boreal";
            case 16,31,116 -> "coldwood";
            case 17 -> "steppe";
            case 23 -> "jungle";
            case 19,29 -> "upland";
            case 32,33 -> "ice";
            case 35 -> "alpine";
            default -> h > 175 || relief >= 20 ? "upland" : "grass";
        };
        if (group.equals("warmsea")) {
            int depth=RiverNetwork.SEA-h;
            if(depth>16)return entries.get("outer_reef_slope");
            if(depth<=6)return entries.get("seagrass_lagoon");
            return entries.get("barrier_reef");
        }
        // Wet margins share the level of their modeled reach. An upland plateau can be flat and dry.
        boolean bank=!w.wet() && w.kind()!=RiverNetwork.Kind.DRY && Math.abs(h-w.level())<=3 && relief<=7;
        if(bank && !coast && !group.equals("lake")) {
            String fringe=wetMargin(c,w.kind());
            if(fringe!=null)return entries.get(fringe);
        }
        if(group.equals("alpine") && (h<135 || relief<12))
            return entries.get(h<135 && relief<12?"oatgrass_lea":"heather_highlands");
        List<Palette> choices = groups.get(group);
        if (group.equals("lake")) return choices.get(switch(c) { case 3,16,31,32,33,35,116 -> 0; default -> 1; });
        // Warped, jittered province centers keep a valley coherent and its borders irregular on foot.
        double scale = w.wet() ? 285 : group.equals("ice") ? 860 : group.equals("grass") ? 420 : 755;
        double u = (x + 215*(Field.noise(seed+79,x,z,290)-.5))/scale;
        double v = (z + 215*(Field.noise(seed+83,x,z,290)-.5))/scale;
        int cx=(int)Math.floor(u), cz=(int)Math.floor(v), bestX=cx, bestZ=cz;
        double nearest = Double.MAX_VALUE;
        for(int i=cx-1;i<=cx+1;i++) for(int j=cz-1;j<=cz+1;j++) {
            double dx=i+.15+.7*Field.unit(seed+11,i,j)-u, dz=j+.15+.7*Field.unit(seed+17,i,j)-v;
            double d=dx*dx+dz*dz;
            if(d<nearest) { nearest=d; bestX=i; bestZ=j; }
        }
        Palette chosen=choices.get((int)(Field.unit(seed + group.hashCode(),bestX,bestZ)*choices.size()));
        return switch(chosen.id()) {
            case "silver_birch_lakeside" -> entries.get("aspen_parkland");
            case "black_spruce_bog" -> entries.get("frost_larch_valley");
            case "amber_tamarack_fens" -> entries.get("cathedral_spruce");
            case "cotton_grass_mires" -> entries.get("reindeer_lichen_tundra");
            default -> chosen;
        };
    }
}
