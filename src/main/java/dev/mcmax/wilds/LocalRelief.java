package dev.mcmax.wilds;

import dev.mcmax.water.Field;
import dev.mcmax.water.RiverNetwork;

/** Signed changes to exposed ground, in blocks. Both world presets use the same landforms. */
final class LocalRelief {
    /**
     * Preserves true 1:1 Terrain Diffusion proportions across coasts, plains, hills, cliffs, and valleys,
     * applying only a subtle summit polish on high alpine ranges well above Y=165.
     */
    static int mountainLift(int baseY) {
        return Math.clamp((baseY - 165) / 10, 0, 24);
    }

    /**
     * Keeps Terrain Diffusion's real-Earth heightmap true to 1:1 scale (World Scale 3 = 10 m/block),
     * avoiding artificial vertical stretching so hills, valleys, and horizons stay naturally proportioned.
     */
    static int sculptLandY(int scale, int baseY) {
        if (baseY <= RiverNetwork.SEA) return baseY;
        int lifted = baseY + mountainLift(baseY);
        int maxLandY = scale <= 2 ? 385 : Math.min(1020, 340 + scale * 180);
        return Math.min(lifted, maxLandY);
    }

    static double offset(String biome, int x, int z, double streak, double region) {
        return switch (biome) {
            case "red_dune_sea" -> {
                double crest=(x*.78+z*.42)/28.0+region*1.7+streak*.12;
                double phase=crest-Math.floor(crest);
                // The windward face climbs gradually and the lee face drops over a shorter run.
                double ridge=phase<.76 ? phase/.76 : (1-phase)/.24;
                double field=Field.noise(3691,x,z,132);
                yield Field.smooth(ridge)*(1.8+3.1*region+4.2*Field.smooth(Field.clamp((field-.42)/.36,0,1)));
            }
            case "fernwood_ravines","bamboo_gorges","rainshadow_steppe" -> {
                double channel=Math.abs(streak-.48-(region-.5)*.30);
                double bottom=Field.smooth(Field.clamp(1-channel/.21,0,1));
                yield -bottom*(biome.equals("rainshadow_steppe")?2.5:4.0)*(.4+.6*region);
            }
            case "black_spruce_bog","amber_tamarack_fens","cotton_grass_mires" ->
                2.7*Field.smooth(Field.clamp((streak-.42)/.42,0,1))*region;
            case "frost_heave_terraces","terminal_moraine" ->
                3.4*Field.smooth(Field.clamp((streak-.45)/.38,0,1))*(.45+.55*region);
            case "chalk_downs","heather_highlands","mediterranean_maquis" ->
                1.8*(region-.40)+1.5*Field.smooth(Field.clamp((streak-.46)/.42,0,1));
            case "geothermal_geyser_basin" -> {
                // Gently stepped travertine mineral terraces
                double terrace=Math.floor((region*3.5+streak*0.6))*0.75;
                yield terrace-1.2;
            }
            case "tidal_estuary_flats" -> {
                double channel=Math.abs(streak-.50-(region-.5)*.28);
                yield -2.2*Field.smooth(Field.clamp(1-channel/.18,0,1));
            }
            default -> 0;
        };
    }

    private LocalRelief() {}
}
