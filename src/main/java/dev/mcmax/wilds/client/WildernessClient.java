package dev.mcmax.wilds.client;

import dev.mcmax.wilds.weather.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

public final class WildernessClient implements ClientModInitializer {
    static final boolean DH = FabricLoader.getInstance().isModLoaded("distanthorizons");
    private static WeatherFrame current;
    private static ClientWorld dimension;
    private static float rain, thunder, lightningFlash;
    private static final BlockPos.Mutable PARTICLE_POS = new BlockPos.Mutable();
    private static ParticleEffect redSandDust, sandDust, leafDust, dirtDebris, darkLeafDebris;

    public static WeatherFrame frame() {
        return MinecraftClient.getInstance().world == dimension ? current : null;
    }

    public static float lightningFlash() { return lightningFlash; }

    static void triggerLightningFlash(float intensity) {
        lightningFlash = Math.max(lightningFlash, Math.min(1.0f, intensity));
    }

    @Override public void onInitializeClient() {
        for (var plant : dev.mcmax.wilds.WildPlant.cutoutBlocks()) {
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(plant, net.minecraft.client.render.RenderLayer.getCutout());
        }
        if (dev.mcmax.water.WatershedMod.SLUICE_GATE != null) {
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(dev.mcmax.water.WatershedMod.SLUICE_GATE, net.minecraft.client.render.RenderLayer.getCutout());
        }
        if (dev.mcmax.wilds.nautical.NauticalBlocks.SHIP_HELM != null) {
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(dev.mcmax.wilds.nautical.NauticalBlocks.SHIP_HELM, net.minecraft.client.render.RenderLayer.getCutout());
            net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(dev.mcmax.wilds.nautical.NauticalBlocks.SHIP_ANCHOR, net.minecraft.client.render.RenderLayer.getCutout());
            net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.mcmax.wilds.nautical.NauticalBlocks.VESSEL, VesselRenderer::new);
            net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(NauticalHud::render);
            NauticalControls.register();
            dev.mcmax.wilds.nautical.NauticalBlocks.openWayfinderScreen = hand ->
                MinecraftClient.getInstance().setScreen(new WayfinderScreen(hand));
        }
        WildlifeClient.register();
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(WeatherHudOverlay::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(TornadoRenderer::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WeatherEffectsRenderer::render);
        if (DH) HorizonDistance.registerWeather();
        ClientPlayNetworking.registerGlobalReceiver(dev.mcmax.wilds.SkylineMap.ID, (map, ctx) -> MountainSky.set(map, ctx.client().world));
        ClientPlayNetworking.registerGlobalReceiver(WeatherFrame.ID, (packet, context) -> {
            var w = context.client().world;
            if (w == null || !w.getRegistryKey().equals(net.minecraft.world.World.OVERWORLD)) return;
            if (dimension != w) {
                rain = w.getRainGradient(1);
                thunder = w.getThunderGradient(1);
            }
            dimension = w;
            current = packet;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            current = null;
            dimension = null;
            lightningFlash = 0f;
            NauticalControls.clearCache();
            WeatherAudio.reset();
            WeatherEffectsRenderer.reset();
            WeatherHudOverlay.reset();
            if (DH) HorizonDistance.syncAtmosphere(null);
        });
        ClientTickEvents.END_CLIENT_TICK.register(WildernessClient::tick);
        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(ClientCommandManager.literal("mcmax-horizon")
            .executes(c -> {
                c.getSource().sendFeedback(Text.literal(DH ? HorizonDistance.settings() : "Minecraft render distance is active"));
                return 1;
            })));
    }

    public static int sight(MinecraftClient client) {
        int base = client.options.getViewDistance().getValue() * 16;
        return DH ? HorizonDistance.blocks(base) : base;
    }

    private static void tick(MinecraftClient client) {
        var f = frame();
        var w = client.world;
        var p = client.player;
        if (DH) HorizonDistance.syncAtmosphere(f);
        if (lightningFlash > 0f) {
            lightningFlash = Math.max(0f, lightningFlash * 0.78f - 0.025f);
        }
        NauticalControls.tick(client);
        if (f == null || w == null || p == null || client.isPaused()) return;

        var a = f.air();
        rain += (a.rain() - rain) * .14f;
        thunder += (a.thunder() - thunder) * .14f;
        w.setRainGradient(rain);
        w.setThunderGradient(thunder);

        WeatherAudio.tick(client, f);
        WeatherEffectsRenderer.tickLightning(w, p.getPos(), a);
        spawnWeatherParticles(w, p, f, a);
        BiomeAtmosphereClient.tick(client, w, p, a);
    }

    private static void spawnWeatherParticles(ClientWorld w, net.minecraft.entity.player.PlayerEntity p,
                                              WeatherFrame f, Atmosphere.Air a) {
        var random = w.random;
        var weather = a.weather();

        // 1. Primary precipitation / atmospheric particles
        ParticleEffect primary = switch (weather) {
            case HAIL, SLEET -> ParticleTypes.ITEM_SNOWBALL;
            case FREEZING_RAIN -> ParticleTypes.RAIN;
            case BLOWING_SNOW, BLIZZARD, SNOW -> ParticleTypes.SNOWFLAKE;
            case HABOOB -> redSandDust != null ? redSandDust : (redSandDust = new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, Blocks.RED_SAND.getDefaultState()));
            case DUST -> sandDust != null ? sandDust : (sandDust = new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, Blocks.SAND.getDefaultState()));
            case ASHFALL -> ParticleTypes.ASH;
            case SEA_FOG, VALLEY_FOG -> ParticleTypes.CLOUD;
            case HEATWAVE -> ParticleTypes.WHITE_ASH;
            case AURORA -> ParticleTypes.END_ROD;
            default -> a.rain() > .20 ? (a.temperature() < 1 ? ParticleTypes.SNOWFLAKE : ParticleTypes.RAIN) : null;
        };

        BlockPos.Mutable pos = PARTICLE_POS;
        if (primary != null) {
            boolean fog = primary == ParticleTypes.CLOUD;
            boolean subtle = weather == Atmosphere.Weather.HEATWAVE || weather == Atmosphere.Weather.AURORA;
            int count = fog ? (w.getTime() % 5 == 0 ? 1 : 0)
                : subtle ? (w.getTime() % 4 == 0 ? 1 : 0)
                : weather == Atmosphere.Weather.HABOOB || weather == Atmosphere.Weather.BLIZZARD
                    ? Math.min(34, (int) (12 + a.wind() * 0.45))
                : weather == Atmosphere.Weather.HURRICANE || weather == Atmosphere.Weather.TORNADO
                    ? Math.min(36, (int) (14 + 16 * a.rain() + a.wind() * 0.25))
                : Math.min(24, (int) (2 + 14 * a.rain() + a.wind() * .08));

            for (int i = 0; i < count; i++) {
                double spread = weather == Atmosphere.Weather.AURORA ? 36.0 : 26.0;
                double x = p.getX() + (random.nextDouble() - 0.5) * spread;
                double z = p.getZ() + (random.nextDouble() - 0.5) * spread;
                if (fog && (x - p.getX()) * (x - p.getX()) + (z - p.getZ()) * (z - p.getZ()) < 64.0) continue;
                double y = weather == Atmosphere.Weather.AURORA ? p.getY() + 14 + random.nextDouble() * 14
                    : p.getY() + (fog ? random.nextDouble() * 2.5 : 2.5 + random.nextDouble() * 10);
                pos.set(x, y, z);
                if (w.isSkyVisible(pos) && w.isAir(pos)) {
                    double vx = a.windX() * (weather == Atmosphere.Weather.HABOOB || weather == Atmosphere.Weather.BLIZZARD ? .032 : .022);
                    double vy = fog ? .003 : subtle ? .012 : (weather == Atmosphere.Weather.HABOOB ? -.04 : -.16);
                    double vz = a.windZ() * (weather == Atmosphere.Weather.HABOOB || weather == Atmosphere.Weather.BLIZZARD ? .032 : .022);
                    w.addParticle(primary, x, y, z, vx, vy, vz);
                }
            }
        }

        // 2. Hurricane / Derecho wind-whipped leaf debris & ocean whitecap spray
        if (weather == Atmosphere.Weather.HURRICANE || weather == Atmosphere.Weather.DERECHO || weather == Atmosphere.Weather.TROPICAL_STORM) {
            int debris = weather == Atmosphere.Weather.HURRICANE ? 7 : 3;
            ParticleEffect leaf = leafDust != null ? leafDust : (leafDust = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.getDefaultState()));
            for (int i = 0; i < debris; i++) {
                double x = p.getX() + (random.nextDouble() - 0.5) * 28.0;
                double z = p.getZ() + (random.nextDouble() - 0.5) * 28.0;
                double y = p.getY() + 1.0 + random.nextDouble() * 9.0;
                pos.set(x, y, z);
                if (!w.isSkyVisible(pos) || !w.isAir(pos)) continue;
                w.addParticle(random.nextBoolean() ? leaf : ParticleTypes.CLOUD,
                    x, y, z, a.windX() * 0.036, 0.03 + random.nextDouble() * 0.05, a.windZ() * 0.036);
            }
            // Sea spray off open ocean water
            if (p.getY() < 78) {
                for (int i = 0; i < 4; i++) {
                    double x = p.getX() + (random.nextDouble() - 0.5) * 26.0;
                    double z = p.getZ() + (random.nextDouble() - 0.5) * 26.0;
                    pos.set(x, 62, z);
                    if (w.getBlockState(pos).isOf(Blocks.WATER)) {
                        pos.setY(63);
                        if (w.isAir(pos)) {
                            w.addParticle(ParticleTypes.SPLASH, x, 63.05, z, a.windX() * 0.03, 0.14, a.windZ() * 0.03);
                        }
                    }
                }
            }
        }

        // 3. Blizzard spindrift & Haboob airborne sand clouds
        if (weather == Atmosphere.Weather.BLIZZARD) {
            for (int i = 0; i < 5; i++) {
                double x = p.getX() + (random.nextDouble() - 0.5) * 24.0;
                double z = p.getZ() + (random.nextDouble() - 0.5) * 24.0;
                double y = p.getY() + random.nextDouble() * 6.0;
                pos.set(x, y, z);
                if (w.isSkyVisible(pos)) {
                    w.addParticle(ParticleTypes.WHITE_ASH, x, y, z, a.windX() * 0.035, -0.02, a.windZ() * 0.035);
                }
            }
        } else if (weather == Atmosphere.Weather.ASHFALL && w.getTime() % 3 == 0) {
            double x = p.getX() + (random.nextDouble() - 0.5) * 24.0;
            double z = p.getZ() + (random.nextDouble() - 0.5) * 24.0;
            double y = p.getY() + 3.0 + random.nextDouble() * 8.0;
            pos.set(x, y, z);
            if (w.isSkyVisible(pos)) {
                w.addParticle(ParticleTypes.FLAME, x, y, z, a.windX() * 0.015, -0.04, a.windZ() * 0.015);
            }
        }

        // 4. Ground-anchored swirling 3D debris & smoke particles right around any visible Tornado funnel!
        for (var s : f.storms()) {
            if (!s.isTornado()) continue;
            double dx = s.x() - p.getX(), dz = s.z() - p.getZ();
            if (dx * dx + dz * dz > 220.0 * 220.0) continue;
            double r = s.funnelRadius();
            double baseY = TornadoRenderer.computeGroundedTouchdownY(w, s.x(), s.z(), r, p.getY()) + 4.0;
            ParticleEffect dirt = dirtDebris != null ? dirtDebris : (dirtDebris = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.getDefaultState()));
            ParticleEffect darkLeaf = darkLeafDebris != null ? darkLeafDebris : (darkLeafDebris = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.DARK_OAK_LEAVES.getDefaultState()));
            for (int i = 0; i < 16; i++) {
                double ang = random.nextDouble() * Math.PI * 2.0;
                double hFrac = random.nextDouble();
                double rad = r * (0.65 + 1.95 * (1.0 - hFrac) + hFrac * 1.45);
                double px = s.x() + Math.cos(ang) * rad;
                double pz = s.z() + Math.sin(ang) * rad;
                double py = baseY + hFrac * 44.0;
                double swirlSpeed = 0.60 + random.nextDouble() * 0.45;
                double vx = -Math.sin(ang) * swirlSpeed - Math.cos(ang) * 0.14;
                double vz = Math.cos(ang) * swirlSpeed - Math.sin(ang) * 0.14;
                double vy = 0.24 + random.nextDouble() * 0.36;
                ParticleEffect pe = i % 3 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE
                    : i % 3 == 1 ? dirt : darkLeaf;
                w.addParticle(pe, px, py, pz, vx, vy, vz);
            }
        }
    }
}
