package dev.mcmax.wilds.client;

import dev.mcmax.wilds.WildSounds;
import dev.mcmax.wilds.weather.Atmosphere;
import dev.mcmax.wilds.weather.WeatherFrame;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;

/**
 * Shelter-aware, spatialized procedural weather soundscape controller.
 * Smoothly muffles storm roars when stepping indoors under a roof and tracks 3D tornado funnel distance.
 */
final class WeatherAudio {
    private static int tornadoCooldown;
    private static int hurricaneCooldown;
    private static int blizzardCooldown;
    private static int sandstormCooldown;
    private static int rainCooldown;
    private static int sleetCooldown;
    private static int hailCooldown;
    private static int windCooldown;
    private static int thunderCooldown;

    static void reset() {
        tornadoCooldown = hurricaneCooldown = blizzardCooldown = sandstormCooldown = 0;
        rainCooldown = sleetCooldown = hailCooldown = windCooldown = thunderCooldown = 0;
    }

    static void tick(MinecraftClient client, WeatherFrame frame) {
        ClientWorld w = client.world;
        PlayerEntity p = client.player;
        if (w == null || p == null || frame == null || client.isPaused()) return;

        if (tornadoCooldown > 0) tornadoCooldown--;
        if (hurricaneCooldown > 0) hurricaneCooldown--;
        if (blizzardCooldown > 0) blizzardCooldown--;
        if (sandstormCooldown > 0) sandstormCooldown--;
        if (rainCooldown > 0) rainCooldown--;
        if (sleetCooldown > 0) sleetCooldown--;
        if (hailCooldown > 0) hailCooldown--;
        if (windCooldown > 0) windCooldown--;
        if (thunderCooldown > 0) thunderCooldown--;

        // Measure outdoor exposure (0.20 sheltered indoors -> 1.0 open sky)
        float exposure = measureExposure(w, p.getBlockPos());
        float pitchMuffle = 0.78f + 0.22f * exposure;
        var air = frame.air();
        var weather = air.weather();
        var rng = w.random;

        // 1. Spatial 3D Tornado Freight-Train Roar (distance-attenuated from the actual funnel!)
        Atmosphere.Storm nearestTornado = null;
        double nearestTornadoDist = Double.MAX_VALUE;
        for (var s : frame.storms()) {
            if (!s.isTornado()) continue;
            double d = Math.hypot(s.x() - p.getX(), s.z() - p.getZ());
            if (d < nearestTornadoDist) {
                nearestTornadoDist = d;
                nearestTornado = s;
            }
        }
        if (nearestTornado != null && nearestTornadoDist < 260.0 && tornadoCooldown <= 0) {
            float proximity = (float) Math.clamp(1.0 - nearestTornadoDist / 260.0, 0.08, 1.0);
            float vol = (0.15f + 0.95f * proximity * proximity) * (0.35f + 0.65f * exposure);
            // Position sound slightly toward funnel so stereo panning tracks the tornado!
            double clampD = Math.min(nearestTornadoDist, 14.0);
            double inv = 1.0 / Math.max(1.0, nearestTornadoDist);
            double sx = p.getX() + (nearestTornado.x() - p.getX()) * inv * clampD;
            double sz = p.getZ() + (nearestTornado.z() - p.getZ()) * inv * clampD;
            play(w, sx, p.getY() + 4.0, sz, WildSounds.TORNADO_ROAR, vol, (0.86f + rng.nextFloat() * 0.16f) * pitchMuffle);
            tornadoCooldown = 62;
        }

        // 2. Relentless Hurricane Eyewall / Tropical Storm / Derecho Howling Gale (eerily quiet inside HURRICANE_EYE!)
        if ((weather == Atmosphere.Weather.HURRICANE || weather == Atmosphere.Weather.TROPICAL_STORM || weather == Atmosphere.Weather.DERECHO)
            && hurricaneCooldown <= 0) {
            float windScale = (float) Math.clamp((air.wind() - 12.0) / 48.0, 0.25, 1.0);
            float vol = (0.28f + 0.68f * windScale) * (0.28f + 0.72f * exposure);
            play(w, p.getX(), p.getY() + 4.0, p.getZ(), WildSounds.HURRICANE_GALE, vol, (0.85f + rng.nextFloat() * 0.20f) * pitchMuffle);
            hurricaneCooldown = 66;
        }

        // 3. Arctic Blizzard / Blowing Snow Howl
        if ((weather == Atmosphere.Weather.BLIZZARD || weather == Atmosphere.Weather.BLOWING_SNOW) && blizzardCooldown <= 0) {
            float intensity = weather == Atmosphere.Weather.BLIZZARD ? 0.85f : 0.45f;
            float vol = intensity * (0.26f + 0.74f * exposure);
            play(w, p.getX(), p.getY() + 3.0, p.getZ(), WildSounds.BLIZZARD_HOWL, vol, (0.88f + rng.nextFloat() * 0.18f) * pitchMuffle);
            blizzardCooldown = 68;
        }

        // 4. Desert Haboob / Dust Storm Grit Wind
        if ((weather == Atmosphere.Weather.HABOOB || weather == Atmosphere.Weather.DUST) && sandstormCooldown <= 0) {
            float intensity = weather == Atmosphere.Weather.HABOOB ? 0.82f : 0.36f;
            float vol = intensity * (0.25f + 0.75f * exposure);
            play(w, p.getX(), p.getY() + 2.5, p.getZ(), WildSounds.SANDSTORM_WIND, vol, (0.90f + rng.nextFloat() * 0.18f) * pitchMuffle);
            sandstormCooldown = 64;
        }

        // 5. Heavy Torrential Downpour Wash (Monsoon, Hurricane, Supercell, Steady Rain)
        if ((weather == Atmosphere.Weather.MONSOON || weather == Atmosphere.Weather.HURRICANE
            || weather == Atmosphere.Weather.SUPERCELL || weather == Atmosphere.Weather.TORNADO
            || weather == Atmosphere.Weather.DERECHO || weather == Atmosphere.Weather.STEADY_RAIN)
            && air.rain() > 0.55 && rainCooldown <= 0) {
            float vol = (float) Math.clamp(air.rain() * 0.52, 0.18, 0.56) * (0.30f + 0.70f * exposure);
            play(w, p.getX(), p.getY() + 3.0, p.getZ(), WildSounds.RAIN_HEAVY, vol, (0.92f + rng.nextFloat() * 0.14f) * pitchMuffle);
            rainCooldown = 58;
        }

        // 6. Hail & Icy Sleet Patter
        if ((weather == Atmosphere.Weather.HAIL || weather == Atmosphere.Weather.SUPERCELL) && hailCooldown <= 0) {
            float vol = (weather == Atmosphere.Weather.HAIL ? 0.48f : 0.32f) * (0.32f + 0.68f * exposure);
            play(w, p.getX(), p.getY() + 2.0, p.getZ(), WildSounds.HAIL_PATTER, vol, (0.92f + rng.nextFloat() * 0.16f) * pitchMuffle);
            hailCooldown = 26;
        }
        if ((weather == Atmosphere.Weather.SLEET || weather == Atmosphere.Weather.FREEZING_RAIN) && sleetCooldown <= 0) {
            float vol = 0.42f * (0.32f + 0.68f * exposure);
            play(w, p.getX(), p.getY() + 2.0, p.getZ(), WildSounds.SLEET_PATTER, vol, (0.94f + rng.nextFloat() * 0.14f) * pitchMuffle);
            sleetCooldown = 36;
        }

        // 7. General Wind Gusts (Squalls, High Ridges, Thunderstorms)
        if (air.wind() > 14.0 && hurricaneCooldown <= 0 && blizzardCooldown <= 0 && sandstormCooldown <= 0 && windCooldown <= 0) {
            float vol = (float) Math.min(0.45, air.wind() / 72.0) * (0.24f + 0.76f * exposure);
            play(w, p.getX(), p.getY() + 4.0, p.getZ(), WildSounds.WIND_GUST, vol, (0.86f + rng.nextFloat() * 0.24f) * pitchMuffle);
            windCooldown = 95;
        }

        // 8. Distant Rolling Thunder & Visual Sheet-Lightning Flash during Severe Storms
        if (air.thunder() > 0.32 && thunderCooldown <= 0) {
            boolean violent = weather == Atmosphere.Weather.HURRICANE || weather == Atmosphere.Weather.SUPERCELL
                || weather == Atmosphere.Weather.TORNADO || weather == Atmosphere.Weather.DERECHO;
            if (rng.nextFloat() < (violent ? 0.12f : 0.045f)) {
                double ang = rng.nextDouble() * Math.PI * 2.0;
                double d = 12.0 + rng.nextDouble() * 14.0;
                boolean close = violent && rng.nextFloat() < 0.38f;
                play(w, p.getX() + Math.cos(ang) * d, p.getY() + 10.0, p.getZ() + Math.sin(ang) * d,
                    close ? WildSounds.THUNDER_CRACK : WildSounds.THUNDER_DISTANT,
                    (close ? 0.85f : 0.58f) * (0.42f + 0.58f * exposure),
                    0.84f + rng.nextFloat() * 0.26f);
                WildernessClient.triggerLightningFlash(close ? 0.95f : 0.45f);
                thunderCooldown = violent ? 75 + rng.nextInt(70) : 140 + rng.nextInt(120);
            }
        }
    }

    private static float measureExposure(ClientWorld w, BlockPos pos) {
        int open = 0;
        BlockPos up = pos.up(2);
        if (w.isSkyVisible(up)) open += 2;
        if (w.isSkyVisible(up.north(2))) open++;
        if (w.isSkyVisible(up.south(2))) open++;
        if (w.isSkyVisible(up.east(2))) open++;
        if (w.isSkyVisible(up.west(2))) open++;
        return 0.18f + 0.82f * (open / 6.0f);
    }

    private static void play(ClientWorld w, double x, double y, double z, SoundEvent sound, float vol, float pitch) {
        if (vol > 0.02f) {
            w.playSound(x, y, z, sound, SoundCategory.WEATHER, vol, pitch, false);
        }
    }

    private WeatherAudio() {}
}
