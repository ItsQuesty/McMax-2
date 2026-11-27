package dev.mcmax.wilds.nautical;

/**
 * Five distinct custom-built maritime vessel classes classified automatically from a player's
 * assembled ship hull tonnage, length, and sail area. Vanilla Minecraft boats remain available
 * as coastal dinghies and emergency ship lifeboats.
 */
public enum VesselClass {
    CUTTER(
        "Cutter",
        12, 44, 1,
        0.28, 2.8, 2.0, 1.0,
        14.0, 2, 1
    ),
    SLOOP(
        "Sloop",
        45, 119, 1,
        0.35, 2.3, 1.65, 1.5,
        22.0, 4, 2
    ),
    BRIGANTINE(
        "Brigantine",
        120, 259, 2,
        0.42, 1.8, 1.30, 2.2,
        32.0, 6, 3
    ),
    FRIGATE(
        "Frigate",
        260, 479, 3,
        0.50, 1.45, 1.05, 2.8,
        44.0, 8, 4
    ),
    GALLEON(
        "Galleon",
        480, 1400, 3,
        0.38, 1.05, 0.80, 3.6,
        62.0, 12, 5
    );

    public final String displayName;
    public final int minBlocks;
    public final int maxBlocks;
    public final int recommendedMasts;
    /** Base top speed in blocks/tick under optimal beam-reach trade winds (1.0 b/t = 20 b/s). */
    public final double maxSpeedBpt;
    /** Rudder turn rate in degrees per tick. */
    public final double turnRateDeg;
    /** Roll responsiveness (degrees of heel per m/s of crosswind). */
    public final double heelFactor;
    /** Hull draft in blocks (deeper draft resists waves better but needs deeper channels). */
    public final double draft;
    /** Maximum safe wind speed (m/s) before taking heavy storm wave wear. */
    public final double stormRatingMs;
    /** Number of crew/passenger seats supported aboard. */
    public final int maxPassengers;
    /** Tier (1..5) for HUD and seaworthiness display. */
    public final int tier;

    VesselClass(String displayName, int minBlocks, int maxBlocks, int recommendedMasts,
                double maxSpeedBpt, double turnRateDeg, double heelFactor, double draft,
                double stormRatingMs, int maxPassengers, int tier) {
        this.displayName = displayName;
        this.minBlocks = minBlocks;
        this.maxBlocks = maxBlocks;
        this.recommendedMasts = recommendedMasts;
        this.maxSpeedBpt = maxSpeedBpt;
        this.turnRateDeg = turnRateDeg;
        this.heelFactor = heelFactor;
        this.draft = draft;
        this.stormRatingMs = stormRatingMs;
        this.maxPassengers = maxPassengers;
        this.tier = tier;
    }

    /**
     * Classifies an assembled custom ship from its total block count, hull length, and effective sail power.
     */
    public static VesselClass classify(int blockCount, int length, double effectiveSailArea) {
        if (blockCount >= GALLEON.minBlocks || (length >= 28 && blockCount >= 400)) return GALLEON;
        if (blockCount >= FRIGATE.minBlocks || (length >= 21 && effectiveSailArea >= 44.0 && blockCount >= 210)) return FRIGATE;
        if (blockCount >= BRIGANTINE.minBlocks || (length >= 14 && effectiveSailArea >= 24.0 && blockCount >= 95)) return BRIGANTINE;
        if (blockCount >= SLOOP.minBlocks || (length >= 9 && effectiveSailArea >= 10.0 && blockCount >= 36)) return SLOOP;
        return CUTTER;
    }

    /** Minimum recommended effective sail area to hit 100% sail-to-displacement efficiency. */
    public double idealSailArea() {
        return switch (this) {
            case CUTTER -> 8.0;
            case SLOOP -> 18.0;
            case BRIGANTINE -> 36.0;
            case FRIGATE -> 64.0;
            case GALLEON -> 96.0;
        };
    }

    /** Seaworthiness label shown when surveying a ship or checking the helm. */
    public String seaworthinessNote() {
        return switch (this) {
            case CUTTER -> "Coastal & river runner — agile, shelter in heavy gales";
            case SLOOP -> "Island-hopper — brisk solo ocean scout";
            case BRIGANTINE -> "Ocean crosser — fast blue-water trade vessel";
            case FRIGATE -> "High-seas clipper — cuts through heavy swells & squalls";
            case GALLEON -> "Hurricane-class flagship — built for transoceanic expeditions";
        };
    }
}
