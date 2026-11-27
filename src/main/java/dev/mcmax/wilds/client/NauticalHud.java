package dev.mcmax.wilds.client;

import dev.mcmax.wilds.nautical.NauticalBlocks;
import dev.mcmax.wilds.nautical.OceanNavigator;
import dev.mcmax.wilds.nautical.VesselCollision;
import dev.mcmax.wilds.nautical.VesselEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * Polished maritime instrument HUD:
 * - Displays vessel class, heading, speed in knots, visual Sail Trim & Hull Integrity gauges,
 *   relative wind aspect (so you know immediately which way to steer for optimal Beam Reach),
 *   contextual deck/helm key prompts, and live Wayfinder bearing + landfall arrival alerts.
 */
public final class NauticalHud {
    private NauticalHud() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.options.hudHidden) return;

        VesselEntity helmShip = player.getVehicle() instanceof VesselEntity v ? v : null;
        VesselEntity deckShip = helmShip == null ? NauticalControls.cachedDeckShip : null;
        if (deckShip != null && deckShip.isRemoved()) deckShip = null;
        VesselEntity ship = helmShip != null ? helmShip : deckShip;
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        boolean holdingNav = main.isOf(NauticalBlocks.WAYFINDER_COMPASS) || off.isOf(NauticalBlocks.WAYFINDER_COMPASS)
            || main.isOf(NauticalBlocks.MARINERS_SEXTANT) || off.isOf(NauticalBlocks.MARINERS_SEXTANT);

        if (ship == null && !holdingNav) return;

        NbtCompound target = NauticalControls.cachedWayfinderTarget;
        int sw = ctx.getScaledWindowWidth();
        int cx = sw / 2;
        int y = 8;

        if (ship != null) {
            var cls = ship.vesselClass();
            int hpPct = Math.clamp((int) Math.round(100.0 * ship.hullHp() / VesselEntity.maxHullHp(cls)), 0, 100);
            int trimPct = Math.round(ship.sailTrim() * 100f);
            double headingDeg = OceanNavigator.yawToBearingDeg(ship.getYaw());
            double windSpeed = Math.max(3.8, Math.hypot(ship.windX(), ship.windZ()));
            double windFromDeg = OceanNavigator.bearingDeg(0, 0, -ship.windX(), -ship.windZ());
            String relWind = relativeWindCue(headingDeg, windFromDeg);

            String modeTag = ship.anchored() ? " [ANCHORED]" : (helmShip == null ? " [ON DECK]" : "");
            String line1 = String.format("%s%s · %s (%d°) · %.1f kt",
                cls.displayName, modeTag,
                OceanNavigator.compassPoint(headingDeg), Math.round(headingDeg), ship.knots());
            String line2 = String.format("%s · Wind %s %.0f m/s (%s)",
                ship.pointOfSail().label, OceanNavigator.compassPoint(windFromDeg), windSpeed, relWind);

            String keysLine;
            if (helmShip != null) {
                keysLine = String.format("[%s/%s] Sails · [%s/%s] Steer · [%s] Furl · [%s] Anchor/Dock · [%s] Lifeboat",
                    NauticalControls.keyLabel(client.options.forwardKey, "W"),
                    NauticalControls.keyLabel(client.options.backKey, "S"),
                    NauticalControls.keyLabel(client.options.leftKey, "A"),
                    NauticalControls.keyLabel(client.options.rightKey, "D"),
                    NauticalControls.keyLabel(NauticalControls.FURL, "X"),
                    NauticalControls.keyLabel(NauticalControls.DOCK, "G"),
                    NauticalControls.keyLabel(NauticalControls.LIFEBOAT, "B"));
            } else {
                var aimHit = NauticalControls.cachedAimHit;
                if (aimHit != null) {
                    String bName = aimHit.state().getBlock().getName().getString();
                    keysLine = "Right-Click: Use " + bName + " · [" + NauticalControls.keyLabel(NauticalControls.FURL, "X")
                        + "] Furl · [" + NauticalControls.keyLabel(NauticalControls.DOCK, "G") + "] Anchor/Dock";
                } else {
                    keysLine = String.format("On Deck · Right-Click Door/Bed/Chest/Helm · [%s] Furl · [%s] Anchor/Dock · [%s] Lifeboat",
                        NauticalControls.keyLabel(NauticalControls.FURL, "X"),
                        NauticalControls.keyLabel(NauticalControls.DOCK, "G"),
                        NauticalControls.keyLabel(NauticalControls.LIFEBOAT, "B"));
                }
            }
            String landfallLine = target != null ? formatLandfallLine(player, headingDeg, target) : null;
            boolean arrived = target != null && distanceToTarget(player, target) <= 140;

            int w1 = client.textRenderer.getWidth(line1);
            int w2 = client.textRenderer.getWidth(line2);
            int w3 = client.textRenderer.getWidth(keysLine);
            int w4 = landfallLine != null ? client.textRenderer.getWidth(landfallLine) : 0;
            int roseSpace = 44;
            int boxW = Math.max(276, Math.max(Math.max(w1, w2), Math.max(w3, w4)) + 26 + roseSpace);
            int boxH = landfallLine != null ? 58 : 47;
            int left = cx - boxW / 2;
            int contentCx = cx + roseSpace / 2 - 4;

            // Nautical double-bordered instrument panel
            ctx.fill(left, y, left + boxW, y + boxH, 0xBB0A151E);
            ctx.drawBorder(left, y, boxW, boxH, 0xCC4BA8B8);
            ctx.drawBorder(left + 1, y + 1, boxW - 2, boxH - 2, 0x44C8A458);

            // Live 2D Relative Wind-Vane & Compass Rose dial on left side of instrument bar
            int roseCx = left + 23;
            int roseCy = y + boxH / 2;
            int posColor = switch (ship.pointOfSail()) {
                case BEAM_REACH, BROAD_REACH -> 0xFF7BE89A;
                case IN_IRONS -> 0xFFFF8866;
                case ANCHORED -> 0xFFE8C868;
                default -> 0xFFAAD8E8;
            };
            Double wpBearing = target != null
                ? OceanNavigator.bearingDeg(player.getX(), player.getZ(), target.getInt("targetX"), target.getInt("targetZ"))
                : null;
            drawWindCompassRose(ctx, roseCx, roseCy, headingDeg, windFromDeg, posColor, wpBearing);

            ctx.drawCenteredTextWithShadow(client.textRenderer, line1, contentCx, y + 4, 0xFFF4E6C4);

            // Visual Sail Trim bar (left) + Hull Integrity bar (right)
            int barY = y + 15;
            int barW = 72;
            int sailBarX = contentCx - barW - 14;
            int hullBarX = contentCx + 14;
            drawMiniGauge(ctx, client, sailBarX, barY, barW, "Sails " + trimPct + "%", trimPct / 100f, 0xFF56C8E8);
            int hullColor = hpPct > 60 ? 0xFF66D884 : (hpPct > 30 ? 0xFFE8B84B : 0xFFE8564B);
            drawMiniGauge(ctx, client, hullBarX, barY, barW, "Hull " + hpPct + "%", hpPct / 100f, hullColor);

            ctx.drawCenteredTextWithShadow(client.textRenderer, line2, contentCx, y + 25, posColor);
            ctx.drawCenteredTextWithShadow(client.textRenderer, keysLine, contentCx, y + 36, 0xFFB0C4D0);
            if (landfallLine != null) {
                ctx.drawCenteredTextWithShadow(client.textRenderer, landfallLine, contentCx, y + 47,
                    arrived ? 0xFF8CFF9E : 0xFF7CE8E0);
            }
        } else {
            double headingDeg = OceanNavigator.yawToBearingDeg(player.getYaw());
            boolean holdingCompass = main.isOf(NauticalBlocks.WAYFINDER_COMPASS) || off.isOf(NauticalBlocks.WAYFINDER_COMPASS);
            String line = target != null
                ? formatLandfallLine(player, headingDeg, target)
                : (holdingCompass
                    ? "Wayfinder: Right-Click to open Chartbook (Home Ports & Sightings)"
                    : "Sextant: Look toward sea · Right-Click Continent · Sneak+Right-Click Island");
            int boxW = client.textRenderer.getWidth(line) + 18;
            ctx.fill(cx - boxW / 2, y, cx + boxW / 2, y + 17, 0xBB0A151E);
            ctx.drawBorder(cx - boxW / 2, y, boxW, 17, 0xCC4BA8B8);
            ctx.drawCenteredTextWithShadow(client.textRenderer, line, cx, y + 5, 0xFF8BE8E0);
        }
    }

    private static void drawMiniGauge(DrawContext ctx, MinecraftClient client, int x, int y, int w,
                                      String label, float fraction, int fillColor) {
        int h = 8;
        ctx.fill(x, y, x + w, y + h, 0xAA071016);
        int fillW = Math.round(Math.clamp(fraction, 0f, 1f) * (w - 2));
        if (fillW > 0) ctx.fill(x + 1, y + 1, x + 1 + fillW, y + h - 1, fillColor);
        ctx.drawBorder(x, y, w, h, 0x8848788A);
        int tw = client.textRenderer.getWidth(label);
        ctx.drawTextWithShadow(client.textRenderer, label, x + (w - tw) / 2, y, 0xFFFFFFFF);
    }

    /**
     * Crisp miniature ship-relative Compass & Wind-Vane Rose:
     * - Fixed upward bow marker (gold hull silhouette at center)
     * - Rotating brass North pip around the bezel
     * - Color-coded live Wind-From needle (green on Beam/Broad Reach, red In Irons)
     * - Cyan Wayfinder destination bearing pip when tracking a port or landfall
     */
    private static void drawWindCompassRose(DrawContext ctx, int cx, int cy, double headingDeg,
                                            double windFromDeg, int windColor, Double waypointBearing) {
        final int r = 15;
        // Dark maritime dial face + brass-teal bezel
        ctx.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, 0xCC061018);
        ctx.drawBorder(cx - r, cy - r, r * 2 + 1, r * 2 + 1, 0xCC4BA8B8);
        ctx.drawBorder(cx - r + 1, cy - r + 1, r * 2 - 1, r * 2 - 1, 0x55C8A458);

        // Subtle crosshairs + optimal beam-reach tick marks (port & starboard 90°)
        ctx.fill(cx - r + 3, cy, cx + r - 2, cy + 1, 0x334BA8B8);
        ctx.fill(cx, cy - r + 3, cx + 1, cy + r - 2, 0x334BA8B8);
        ctx.fill(cx - r + 2, cy - 1, cx - r + 4, cy + 2, 0x8866D884);
        ctx.fill(cx + r - 3, cy - 1, cx + r - 1, cy + 2, 0x8866D884);

        // Ship hull icon pointing UP (bow = -Y on screen)
        ctx.fill(cx - 1, cy - 5, cx + 2, cy + 4, 0xFFE8D8A8);
        ctx.fill(cx, cy - 7, cx + 1, cy - 5, 0xFFFFF2CC);

        // Rotating North indicator pip on outer ring (red-coral)
        double northRelRad = Math.toRadians(OceanNavigator.angleDiffDeg(headingDeg, 0.0));
        int nx = cx + (int) Math.round(Math.sin(northRelRad) * (r - 2));
        int ny = cy - (int) Math.round(Math.cos(northRelRad) * (r - 2));
        ctx.fill(nx - 1, ny - 1, nx + 2, ny + 2, 0xFFFF6858);

        // Relative Wind-From ray & rim arrowhead
        double windRelRad = Math.toRadians(OceanNavigator.angleDiffDeg(headingDeg, windFromDeg));
        double wx = Math.sin(windRelRad), wy = -Math.cos(windRelRad);
        for (int step = 4; step <= r - 3; step += 2) {
            int px = cx + (int) Math.round(wx * step);
            int py = cy + (int) Math.round(wy * step);
            ctx.fill(px, py, px + 1, py + 1, windColor);
        }
        int tipX = cx + (int) Math.round(wx * (r - 3));
        int tipY = cy + (int) Math.round(wy * (r - 3));
        ctx.fill(tipX - 1, tipY - 1, tipX + 2, tipY + 2, windColor);

        // Wayfinder bearing pip (bright aqua) if tracking a destination
        if (waypointBearing != null) {
            double wpRelRad = Math.toRadians(OceanNavigator.angleDiffDeg(headingDeg, waypointBearing));
            int bx = cx + (int) Math.round(Math.sin(wpRelRad) * (r - 2));
            int by = cy - (int) Math.round(Math.cos(wpRelRad) * (r - 2));
            ctx.fill(bx - 1, by - 1, bx + 2, by + 2, 0xFF7CF4EC);
        }
    }

    /** Plain-English cue for where the wind hits the bow so sailors can easily trim onto a Beam Reach. */
    private static String relativeWindCue(double headingDeg, double windFromDeg) {
        double delta = OceanNavigator.angleDiffDeg(headingDeg, windFromDeg);
        double abs = Math.abs(delta);
        if (abs < 26.0) return "▲ Dead Ahead — Tack!";
        if (abs > 154.0) return "▼ Astern";
        String side = delta > 0 ? "▶ Stbd" : "◀ Port";
        if (abs < 62.0) return side + " Bow";
        if (abs < 118.0) return side + " Beam ★";
        return side + " Quarter";
    }

    private static int distanceToTarget(PlayerEntity player, NbtCompound tag) {
        return (int) Math.round(Math.hypot(tag.getInt("targetX") - player.getX(), tag.getInt("targetZ") - player.getZ()));
    }

    private static String formatLandfallLine(PlayerEntity player, double headingDeg, NbtCompound tag) {
        int tx = tag.getInt("targetX"), tz = tag.getInt("targetZ");
        int dist = distanceToTarget(player, tag);
        double bearing = OceanNavigator.bearingDeg(player.getX(), player.getZ(), tx, tz);
        double delta = OceanNavigator.angleDiffDeg(headingDeg, bearing);
        String arrow = Math.abs(delta) < 12.0 ? "▲" : (delta > 0 ? "▶" : "◀");
        String label = tag.contains("targetName") ? tag.getString("targetName") : tag.getString("landKind");
        if (dist <= 140) {
            return String.format("★ LANDFALL: %s (%d blocks) · %s", label, dist, tag.getString("climateHint"));
        }
        return String.format("%s %s · %s (%d blocks) · %s",
            arrow, label, OceanNavigator.compassPoint(bearing), dist, tag.getString("climateHint"));
    }

    static NbtCompound scanWayfinderTarget(PlayerEntity player) {
        ItemStack main = player.getMainHandStack();
        if (main.isOf(NauticalBlocks.WAYFINDER_COMPASS)) {
            NbtCompound t = NauticalBlocks.getTargetNbt(main);
            if (t != null) return t;
        }
        ItemStack off = player.getOffHandStack();
        if (off.isOf(NauticalBlocks.WAYFINDER_COMPASS)) {
            NbtCompound t = NauticalBlocks.getTargetNbt(off);
            if (t != null) return t;
        }
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack s = player.getInventory().getStack(i);
            if (s.isOf(NauticalBlocks.WAYFINDER_COMPASS)) {
                NbtCompound t = NauticalBlocks.getTargetNbt(s);
                if (t != null) return t;
            }
        }
        if (main.isOf(NauticalBlocks.MARINERS_SEXTANT)) {
            NbtCompound t = NauticalBlocks.getTargetNbt(main);
            if (t != null) return t;
        }
        if (off.isOf(NauticalBlocks.MARINERS_SEXTANT)) {
            NbtCompound t = NauticalBlocks.getTargetNbt(off);
            if (t != null) return t;
        }
        return null;
    }
}
