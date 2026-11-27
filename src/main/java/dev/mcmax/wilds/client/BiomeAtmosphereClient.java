package dev.mcmax.wilds.client;

import dev.mcmax.wilds.weather.Atmosphere;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

/**
 * Lightweight, zero-allocation living-world ambient atmosphere particles tailored to McMax 2's biomes,
 * altitude, time of day, and wind:
 * - Warm dusk/night fireflies drifting over meadows, marshes, rivers, and temperate woodlands
 * - Sunlit pollen & wildflower motes in breezy meadows and prairies
 * - Wind-swept autumn/forest canopy leaves in breezy woods and taigas
 * - High-alpine spindrift snow crystals blowing off tall snowy ridges
 * - Low desert sand wisps skimming across arid dunes in dry winds
 * - Coastal surf spray mist near ocean shorelines in strong onshore breezes
 */
final class BiomeAtmosphereClient {
    private static final BlockPos.Mutable PROBE = new BlockPos.Mutable();
    private static ParticleEffect oakLeaf, spruceLeaf, sandWisp;

    private BiomeAtmosphereClient() {}

    static void tick(MinecraftClient client, ClientWorld world, PlayerEntity player, Atmosphere.Air air) {
        ParticlesMode mode = client.options.getParticles().getValue();
        if (mode == ParticlesMode.MINIMAL) return;

        long time = world.getTime();
        if (mode == ParticlesMode.DECREASED && (time & 1L) != 0L) return;

        var random = world.random;
        PROBE.set(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        if (!world.isSkyVisible(PROBE) && player.getY() < 60) return;

        RegistryEntry<Biome> biome = world.getBiome(PROBE);
        float skyBright = world.getSkyBrightness(1.0f);
        double wind = air.wind();
        double windVx = air.windX() * 0.012;
        double windVz = air.windZ() * 0.012;
        boolean dry = air.rain() < 0.12;

        // 1. Twilight & Night Fireflies in warm, calm meadows, swamps, rivers, and forests
        if (dry && skyBright < 0.48f && air.temperature() >= 7.5 && wind < 14.0 && (time % 3 == 0)) {
            boolean fireflyHabitat = biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_RIVER)
                || biome.isIn(BiomeTags.IS_JUNGLE)
                || biome.matchesKey(BiomeKeys.PLAINS) || biome.matchesKey(BiomeKeys.MEADOW)
                || biome.matchesKey(BiomeKeys.SUNFLOWER_PLAINS) || biome.matchesKey(BiomeKeys.SWAMP)
                || biome.matchesKey(BiomeKeys.MANGROVE_SWAMP) || biome.matchesKey(BiomeKeys.FLOWER_FOREST);
            if (fireflyHabitat) {
                double x = player.getX() + (random.nextDouble() - 0.5) * 24.0;
                double z = player.getZ() + (random.nextDouble() - 0.5) * 24.0;
                double y = player.getY() + 0.4 + random.nextDouble() * 3.8;
                PROBE.set(x, y, z);
                if (world.isAir(PROBE) && world.isSkyVisible(PROBE)) {
                    world.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                        x, y, z,
                        (random.nextDouble() - 0.5) * 0.025 + windVx * 0.3,
                        0.008 + (random.nextDouble() - 0.4) * 0.015,
                        (random.nextDouble() - 0.5) * 0.025 + windVz * 0.3);
                }
            }
        }

        // 2. Sunlit Meadow Pollen & Floating Spores in daytime flower/grassland/lush biomes
        if (dry && skyBright > 0.62f && air.temperature() >= 8.0 && (time % 4 == 0)) {
            boolean lush = biome.matchesKey(BiomeKeys.MEADOW) || biome.matchesKey(BiomeKeys.FLOWER_FOREST)
                || biome.matchesKey(BiomeKeys.PLAINS) || biome.matchesKey(BiomeKeys.SUNFLOWER_PLAINS)
                || biome.isIn(BiomeTags.IS_JUNGLE) || biome.matchesKey(BiomeKeys.CHERRY_GROVE);
            if (lush) {
                double x = player.getX() + (random.nextDouble() - 0.5) * 22.0;
                double z = player.getZ() + (random.nextDouble() - 0.5) * 22.0;
                double y = player.getY() + 0.6 + random.nextDouble() * 5.0;
                PROBE.set(x, y, z);
                if (world.isAir(PROBE) && world.isSkyVisible(PROBE)) {
                    world.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,
                        x, y, z, windVx * 0.45, 0.004, windVz * 0.45);
                }
            }
        }

        // 3. Wind-blown forest canopy leaves in breezy woodlands and taigas
        if (wind >= 5.5 && (time % 5 == 0) && (biome.isIn(BiomeTags.IS_FOREST) || biome.isIn(BiomeTags.IS_TAIGA))) {
            boolean taiga = biome.isIn(BiomeTags.IS_TAIGA);
            ParticleEffect leaf = taiga
                ? (spruceLeaf != null ? spruceLeaf : (spruceLeaf = new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, Blocks.SPRUCE_LEAVES.getDefaultState())))
                : (oakLeaf != null ? oakLeaf : (oakLeaf = new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, Blocks.OAK_LEAVES.getDefaultState())));
            double x = player.getX() + (random.nextDouble() - 0.5) * 22.0;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 22.0;
            double y = player.getY() + 4.5 + random.nextDouble() * 7.5;
            PROBE.set(x, y, z);
            if (world.isAir(PROBE)) {
                world.addParticle(leaf, x, y, z, windVx * 1.15, -0.025, windVz * 1.15);
            }
        }

        // 4. High-alpine ridge spindrift snow crystals blowing off mountain peaks even in clear weather
        if (player.getY() >= 132.0 && air.temperature() <= 2.5 && wind >= 4.5 && (time % 2 == 0)) {
            int count = wind > 11.0 ? 2 : 1;
            for (int i = 0; i < count; i++) {
                double x = player.getX() + (random.nextDouble() - 0.5) * 24.0;
                double z = player.getZ() + (random.nextDouble() - 0.5) * 24.0;
                double y = player.getY() + 0.5 + random.nextDouble() * 5.0;
                PROBE.set(x, y, z);
                if (world.isAir(PROBE) && world.isSkyVisible(PROBE)) {
                    world.addParticle(ParticleTypes.WHITE_ASH, x, y, z,
                        windVx * 1.8, -0.01 + (random.nextDouble() - 0.5) * 0.02, windVz * 1.8);
                }
            }
        }

        // 5. Desert & Badlands low wind-skimming sand wisps
        if (dry && wind >= 6.5 && (time % 4 == 0)
            && (biome.matchesKey(BiomeKeys.DESERT) || biome.isIn(BiomeTags.IS_BADLANDS))) {
            ParticleEffect sand = sandWisp != null ? sandWisp
                : (sandWisp = new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, Blocks.SAND.getDefaultState()));
            double x = player.getX() + (random.nextDouble() - 0.5) * 22.0;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 22.0;
            double y = player.getY() + 0.3 + random.nextDouble() * 2.2;
            PROBE.set(x, y, z);
            if (world.isAir(PROBE) && world.isSkyVisible(PROBE)) {
                world.addParticle(sand, x, y, z, windVx * 2.0, 0.005, windVz * 2.0);
            }
        }

        // 6. Coastal surf mist & open-ocean wind spray in brisk maritime breezes
        if (wind >= 9.0 && player.getY() < 76.0 && (time % 4 == 0)
            && (biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_BEACH))) {
            double x = player.getX() + (random.nextDouble() - 0.5) * 24.0;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 24.0;
            PROBE.set(x, 62, z);
            if (world.getBlockState(PROBE).isOf(Blocks.WATER)) {
                PROBE.setY(63);
                if (world.isAir(PROBE)) {
                    world.addParticle(ParticleTypes.SPLASH, x, 63.06, z, windVx * 1.6, 0.09, windVz * 1.6);
                }
            }
        }
    }
}
