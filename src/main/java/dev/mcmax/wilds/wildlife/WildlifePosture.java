package dev.mcmax.wilds.wildlife;

/** Synced behavioral postures driving rich procedural 3D animations across all 23 McMax 2 wildlife species. */
public enum WildlifePosture {
    IDLE(0),
    GRAZING(1),
    DRINKING(2),
    ALERT(3),
    RESTING(4),
    STALKING(5),
    POUNCING(6),
    REARING(7),
    ATTACKING(8),
    AMBUSH(9),
    SOARING(10),
    DIVING(11),
    SNIFFING(12),
    GROOMING(13),
    SHAKING(14),
    PLAYING(15),
    CALLING(16),
    FISHING(17),
    // Wave 4 shelter-building, venomous coil & beaver tail-slap actions
    BUILDING(18),
    COILING(19),
    SLAPPING(20);

    private static final WildlifePosture[] BY_ID = values();
    private final byte id;

    WildlifePosture(int id) {
        this.id = (byte) id;
    }

    public byte id() {
        return id;
    }

    public static WildlifePosture byId(byte id) {
        return id >= 0 && id < BY_ID.length ? BY_ID[id] : IDLE;
    }
}
