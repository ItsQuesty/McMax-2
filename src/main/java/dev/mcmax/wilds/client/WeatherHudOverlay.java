package dev.mcmax.wilds.client;

import dev.mcmax.wilds.weather.Atmosphere;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.BlockPos;

/**
 * Subtle, shelter-aware screen-space atmospheric weather polish & compact severe-weather indicator:
 * - Smoothly fades out whenever the player steps indoors under a roof or inside a ship cabin!
 * - Renders delicate frost rim in Blizzards, ochre grit haze in Haboobs, warm sun rim in Heatwaves,
 *   electric flash bloom on nearby lightning strikes, and a compact top-right severe weather alert badge.
 */
public final class WeatherHudOverlay {
    private static float smoothedExposure = 0.0f;

    private WeatherHudOverlay() {}

    static void reset() {
        smoothedExposure = 0.0f;
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        var frame = WildernessClient.frame();
        if (frame == null || client.world == null || client.player == null || client.options.hudHidden) return;

        BlockPos head = client.player.getBlockPos().up();
        float targetExposure = client.world.isSkyVisible(head) ? 1.0f : 0.0f;
        smoothedExposure += (targetExposure - smoothedExposure) * 0.08f;

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        var air = frame.air();
        var weather = air.weather();
        float flash = WildernessClient.lightningFlash();

        // 1. Subtle shelter-aware atmospheric screen rim vignette
        if (smoothedExposure > 0.03f) {
            int rimRgb = -1;
            float maxAlpha = 0.0f;
            switch (weather) {
                case BLIZZARD -> { rimRgb = 0xC8E4FF; maxAlpha = 0.28f; }
                case BLOWING_SNOW, FREEZING_RAIN -> { rimRgb = 0xB8DCFF; maxAlpha = 0.14f; }
                case HABOOB -> { rimRgb = 0xC48440; maxAlpha = 0.34f; }
                case DUST -> { rimRgb = 0xB88A56; maxAlpha = 0.15f; }
                case HEATWAVE -> {
                    if (client.world.isDay()) { rimRgb = 0xFFB85A; maxAlpha = 0.12f; }
                }
                case HURRICANE, TORNADO, DERECHO -> { rimRgb = 0x1A2E3A; maxAlpha = 0.24f; }
                case SUPERCELL -> { rimRgb = 0x1D332A; maxAlpha = 0.20f; }
                default -> {}
            }
            if (rimRgb >= 0 && maxAlpha > 0f) {
                int a = Math.clamp(Math.round(maxAlpha * smoothedExposure * 255f), 0, 120);
                if (a > 2) {
                    int edgeColor = (a << 24) | rimRgb;
                    int clearColor = rimRgb; // alpha = 0
                    int bandY = Math.max(24, sh / 6);
                    // Top & bottom atmospheric edge gradients (clean, zero clutter over center view)
                    ctx.fillGradient(0, 0, sw, bandY, edgeColor, clearColor);
                    ctx.fillGradient(0, sh - bandY, sw, sh, clearColor, edgeColor);
                }
            }
        }

        // 2. Electric lightning flash bloom (subtle, non-blinding)
        if (flash > 0.12f) {
            int fa = Math.clamp(Math.round((flash - 0.12f) * 0.26f * (0.35f + 0.65f * smoothedExposure) * 255f), 0, 64);
            if (fa > 2) {
                ctx.fill(0, 0, sw, sh, (fa << 24) | 0xDDEEFF);
            }
        }

        // 3. Compact top-right Severe Weather Indicator pill (ONLY during major weather events!)
        String badge = null;
        int accent = 0xFF7CE8E0;
        switch (weather) {
            case TORNADO -> { badge = String.format("⚠ TORNADO · %.0f m/s", air.wind()); accent = 0xFFFF6655; }
            case HURRICANE -> { badge = String.format("※ HURRICANE · %.0f m/s", air.wind()); accent = 0xFF66C8FF; }
            case HURRICANE_EYE -> { badge = "◎ HURRICANE EYE · Calm"; accent = 0xFF8CF0E8; }
            case SUPERCELL -> { badge = String.format("⚡ SUPERCELL · %.0f m/s", air.wind()); accent = 0xFF7BE89A; }
            case DERECHO -> { badge = String.format("⚡ DERECHO · %.0f m/s", air.wind()); accent = 0xFF88D4FF; }
            case BLIZZARD -> { badge = String.format("❄ BLIZZARD · %.0f°C", air.temperature()); accent = 0xFFC4E8FF; }
            case HABOOB -> { badge = String.format("▲ HABOOB · %.0f m/s", air.wind()); accent = 0xFFF2B660; }
            case HEATWAVE -> { badge = String.format("☀ HEATWAVE · %.0f°C", air.temperature()); accent = 0xFFFFC060; }
            case AURORA -> { badge = "✦ AURORA BOREALIS"; accent = 0xFF6CF4A8; }
            default -> {}
        }
        if (badge != null) {
            int bw = client.textRenderer.getWidth(badge) + 12;
            int bx = sw - bw - 8;
            int by = 8;
            ctx.fill(bx, by, bx + bw, by + 15, 0xAA0A141C);
            ctx.drawBorder(bx, by, bw, 15, (accent & 0x00FFFFFF) | 0xBB000000);
            ctx.drawTextWithShadow(client.textRenderer, badge, bx + 6, by + 4, accent);
        }
    }
}
