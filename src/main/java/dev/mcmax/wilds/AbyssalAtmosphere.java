package dev.mcmax.wilds;

import dev.mcmax.water.Salinity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;

/**
 * Environmental atmosphere & survival mechanics for the Abyssal Depths and Volcanic Calderas:
 * - Hydrothermal Vents act as warm underwater breathing oases, replenishing diver air within 3 blocks.
 * - Deep Abyssal Trenches emit bioluminescent drifting motes and eerie abyssal bass echoes.
 * - Volcanic Calderas & Lava Fields drift warm glowing embers and volcanic ash across the air.
 */
public final class AbyssalAtmosphere {
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;

        ServerTickEvents.END_WORLD_TICK.register(AbyssalAtmosphere::tickWorld);
    }

    private static void tickWorld(ServerWorld world) {
        long time = world.getTime();
        if ((time & 7L) != 0L) return;

        for (ServerPlayerEntity player : world.getPlayers()) {
            BlockPos pos = player.getBlockPos();

            // 1. Hydrothermal Vent breathing refuge for deep-sea divers
            if (player.isSubmergedInWater()) {
                boolean nearVent = false;
                for (BlockPos probe : BlockPos.iterate(pos.add(-3, -3, -3), pos.add(3, 1, 3))) {
                    if (world.getBlockState(probe).isOf(MarineBlocks.HYDROTHERMAL_VENT)) {
                        nearVent = true;
                        break;
                    }
                }
                if (nearVent) {
                    int air = player.getAir();
                    if (air < player.getMaxAir()) {
                        player.setAir(Math.min(player.getMaxAir(), air + 28));
                    }
                    world.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                        player.getX(), player.getY() + 0.4, player.getZ(), 4, 0.35, 0.25, 0.35, 0.08);
                }

                // 2. Deep Abyssal Trench bioluminescent motes & resonant underwater creaks
                if (Salinity.isAbyssal(world, pos)) {
                    if (world.random.nextInt(3) == 0) {
                        world.spawnParticles(ParticleTypes.GLOW,
                            player.getX() + (world.random.nextDouble() - 0.5) * 14.0,
                            player.getY() + (world.random.nextDouble() - 0.5) * 8.0,
                            player.getZ() + (world.random.nextDouble() - 0.5) * 14.0,
                            3, 0.6, 0.4, 0.6, 0.01);
                    }
                    if ((time & 127L) == 0L && world.random.nextInt(3) == 0) {
                        world.playSound(null, pos, SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE,
                            SoundCategory.AMBIENT, 0.7f, 0.62f);
                    }
                }
            } else if (world.getBiome(pos).isIn(Salinity.VOLCANIC_BIOMES)) {
                // 3. Volcanic ash & rising cinder drift across active volcano slopes and calderas
                world.spawnParticles(ParticleTypes.ASH,
                    player.getX() + (world.random.nextDouble() - 0.5) * 18.0,
                    player.getY() + 2.0 + world.random.nextDouble() * 6.0,
                    player.getZ() + (world.random.nextDouble() - 0.5) * 18.0,
                    5, 1.5, 0.8, 1.5, 0.02);
                if (world.random.nextInt(4) == 0) {
                    world.spawnParticles(ParticleTypes.LAVA,
                        player.getX() + (world.random.nextDouble() - 0.5) * 12.0,
                        player.getY() + 1.0 + world.random.nextDouble() * 4.0,
                        player.getZ() + (world.random.nextDouble() - 0.5) * 12.0,
                        1, 0.4, 0.4, 0.4, 0.02);
                }
            }
        }
    }

    private AbyssalAtmosphere() {}
}
