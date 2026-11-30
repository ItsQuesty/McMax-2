package dev.mcmax.checks;

import dev.mcmax.wilds.client.WildernessClient;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.level.LevelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Targeted 3-minute capture of the unobstructed starry Aurora Borealis over the snow-capped alpine range
 * AND the sculpted S-curve Volumetric Tornado across the open river valley & rolling plains.
 */
final class RedditShowcase {
    private static final Logger LOG = LoggerFactory.getLogger("mcmax-reddit");
    private static final long SEED = 731947L;

    private static Path outDir(MinecraftClient c) {
        Path runDir = c.runDirectory.toPath().toAbsolutePath().normalize();
        Path parent = runDir.getParent();
        return (parent != null ? parent : runDir).resolve("reddit-demo");
    }

    private int stage = 0;
    private int wait = 0;
    private int postChunksWait = 0;
    private volatile boolean arrived = false;
    private final String worldName = "mcmax-reddit-demo-" + Long.toString(System.currentTimeMillis(), 36);

    void register() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient c) {
        if (stage == 0 && c.currentScreen != null && c.getOverlay() == null && ++wait >= 25) {
            stage = 1;
            wait = 0;
            postChunksWait = 0;
            c.options.pauseOnLostFocus = false;
            c.options.getViewDistance().setValue(16);
            c.options.getSimulationDistance().setValue(8);
            c.options.getFov().setValue(68);
            var rules = new GameRules();
            rules.get(GameRules.SPAWN_CHUNK_RADIUS).set(0, null);
            rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
            rules.get(GameRules.DO_MOB_SPAWNING).set(true, null);
            var info = new LevelInfo(worldName, GameMode.CREATIVE, false, Difficulty.PEACEFUL, true, rules, DataConfiguration.SAFE_MODE);
            c.createIntegratedServerLoader().createAndStart(worldName, info, new GeneratorOptions(SEED, true, false),
                r -> r.get(RegistryKeys.WORLD_PRESET).getOrThrow(RegistryKey.of(RegistryKeys.WORLD_PRESET,
                    Identifier.of("mcmax2", "continents"))).createDimensionsRegistryHolder(), c.currentScreen);
            return;
        }
        if (c.player == null || c.world == null || c.getServer() == null) return;
        if (WildernessClient.frame() == null) return;
        c.options.hudHidden = true;

        // Stage 1: Open rolling river valley & plains facing wide unobstructed horizon for sculpted Tornado!
        if (stage == 1 && !arrived && wait == 0) {
            wait = 1;
            c.getServer().execute(() -> {
                var server = c.getServer();
                var world = server.getOverworld();
                var p = server.getPlayerManager().getPlayerList().getFirst();
                p.changeGameMode(GameMode.SPECTATOR);
                world.setTimeOfDay(10600);
                p.teleport(world, 9778.5, 114.0, -7841.5, -28.0f, -10.5f);
                arrived = true;
            });
            return;
        }

        if (!arrived || c.currentScreen != null || c.getOverlay() != null) return;
        wait++;

        switch (stage) {
            case 1 -> {
                if (c.worldRenderer.getCompletedChunkCount() >= 100) postChunksWait++;
                if (wait % 400 == 0) LOG.info("Tornado valley DH settle: total={}t, postChunks={}/1400t, {}", wait, postChunksWait, c.worldRenderer.getChunksDebugString());
                if (postChunksWait < 1400 && wait < 2400) return;
                stage = 2;
                wait = 0;
                c.options.getFov().setValue(64);
                c.getServer().execute(() -> {
                    var server = c.getServer();
                    var p = server.getPlayerManager().getPlayerList().getFirst();
                    LOG.info("Triggering tornado from pos={} yaw={} pitch={}", p.getPos(), p.getYaw(), p.getPitch());
                    server.getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4), "mcmax storm tornado");
                });
            }
            case 2 -> {
                if (wait == 80) save(c, "05-volumetric-tornado-a");
                if (wait == 180) save(c, "05-volumetric-tornado-b");
                if (wait == 280) {
                    save(c, "05-volumetric-tornado-c");
                    LOG.info("MCMAX_TORNADO_SHOWCASE_COMPLETE");
                    c.scheduleStop();
                }
            }
        }
    }

    private static void save(MinecraftClient c, String name) {
        try (var capture = ScreenshotRecorder.takeScreenshot(c.getFramebuffer())) {
            Path dir = outDir(c);
            Files.createDirectories(dir);
            Path out = dir.resolve(name + ".png");
            capture.writeTo(out);
            LOG.info("Captured Targeted shot: {} ({}x{})", out.toAbsolutePath(), capture.getWidth(), capture.getHeight());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to save showcase frame " + name, ex);
        }
    }
}
