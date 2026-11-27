package dev.mcmax.water;

public interface WatershedLandscape {
    RiverNetwork rivers();
    RiverNetwork.Ground ground(int x, int z);
    default boolean glacial(int x,int z) { return false; }
}
