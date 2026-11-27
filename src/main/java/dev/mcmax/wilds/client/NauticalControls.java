package dev.mcmax.wilds.client;

import dev.mcmax.wilds.nautical.ShipControlPayload;
import dev.mcmax.wilds.nautical.ShipInteractPayload;
import dev.mcmax.wilds.nautical.VesselCollision;
import dev.mcmax.wilds.nautical.VesselEntity;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Ergonomic nautical keybinds (zero Iris/vanilla conflicts — R stays free for shaders!)
 * + live onboard block interaction (doors, trapdoors, gates, beds, chests, barrels, workbenches, helm).
 */
public final class NauticalControls {
    private static final String CATEGORY = "category.mcmax2.nautical";

    public static KeyBinding DOCK;
    public static KeyBinding LIFEBOAT;
    public static KeyBinding FURL;

    private static boolean prevUsePressed = false;
    private static long lastInteractTick = -100L;

    // Tick-cached HUD state so NauticalHud.render() does ZERO ship raycasts or inventory scans per frame!
    static VesselEntity cachedDeckShip;
    static VesselCollision.BlockHit cachedAimHit;
    static net.minecraft.nbt.NbtCompound cachedWayfinderTarget;

    private NauticalControls() {}

    public static void clearCache() {
        cachedDeckShip = null;
        cachedAimHit = null;
        cachedWayfinderTarget = null;
    }

    public static void register() {
        DOCK = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.mcmax2.ship_dock", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
        LIFEBOAT = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.mcmax2.ship_lifeboat", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY));
        FURL = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.mcmax2.ship_furl", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY));
    }

    public static void tick(MinecraftClient client) {
        var w = client.world;
        var p = client.player;
        if (w == null || p == null || client.isPaused()) {
            if (w == null || p == null) clearCache();
            return;
        }

        // 1. Live right-click interaction with Doors, Trapdoors, Gates, Beds, Chests, Barrels, Workbenches & Helm aboard moving ships
        boolean useNow = client.options.useKey.isPressed() && client.currentScreen == null;
        if (useNow && !prevUsePressed && w.getTime() - lastInteractTick >= 5 && p.getVehicle() == null) {
            VesselCollision.BlockHit hit = VesselCollision.raycastInteractiveBlock(
                w, p.getEyePos(), p.getRotationVec(1.0f), 5.0
            );
            if (hit != null) {
                lastInteractTick = w.getTime();
                ClientPlayNetworking.send(new ShipInteractPayload(hit.ship().getId(), hit.dx(), hit.dy(), hit.dz()));
                p.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            }
        }
        prevUsePressed = useNow;

        // 2. Ship helm & deck keybinds (G Anchor/Dock, X Furl, B Lifeboat work BOTH at the wheel AND walking on deck!)
        VesselEntity helmShip = (p.getVehicle() instanceof VesselEntity v && v.getCaptain() == p) ? v : null;
        VesselEntity deckShip = helmShip == null ? VesselCollision.findDeckUnder(p) : null;
        cachedDeckShip = deckShip;
        VesselEntity activeShip = helmShip != null ? helmShip : deckShip;

        // Refresh HUD aim target & Wayfinder inventory target at 10 Hz instead of every 60-240 FPS frame!
        if ((w.getTime() & 1L) == 0L) {
            cachedAimHit = (deckShip != null && helmShip == null)
                ? VesselCollision.raycastInteractiveBlock(w, p.getEyePos(), p.getRotationVec(1.0f), 5.0)
                : null;
            cachedWayfinderTarget = NauticalHud.scanWayfinderTarget(p);
        }

        if (activeShip == null) {
            while (DOCK != null && DOCK.wasPressed()) {}
            while (LIFEBOAT != null && LIFEBOAT.wasPressed()) {}
            while (FURL != null && FURL.wasPressed()) {}
            return;
        }

        byte action = ShipControlPayload.ACTION_NONE;
        if (DOCK != null && DOCK.wasPressed()) action = ShipControlPayload.ACTION_DOCK;
        else if (LIFEBOAT != null && LIFEBOAT.wasPressed()) action = ShipControlPayload.ACTION_LIFEBOAT;
        else if (FURL != null && FURL.wasPressed()) action = ShipControlPayload.ACTION_FURL_SAILS;

        if (helmShip != null) {
            byte steer = (byte) ((client.options.rightKey.isPressed() ? 1 : 0) - (client.options.leftKey.isPressed() ? 1 : 0));
            byte throttle = (byte) ((client.options.forwardKey.isPressed() ? 1 : 0) - (client.options.backKey.isPressed() ? 1 : 0));
            if (action != ShipControlPayload.ACTION_NONE || steer != 0 || throttle != 0 || (w.getTime() & 3) == 0) {
                ClientPlayNetworking.send(new ShipControlPayload(helmShip.getId(), steer, throttle, action));
            }
        } else if (action != ShipControlPayload.ACTION_NONE) {
            ClientPlayNetworking.send(new ShipControlPayload(activeShip.getId(), (byte) 0, (byte) 0, action));
        }
    }

    public static String keyLabel(KeyBinding binding, String fallback) {
        if (binding == null) return fallback;
        String s = binding.getBoundKeyLocalizedText().getString();
        return s == null || s.isBlank() ? fallback : s.toUpperCase(java.util.Locale.ROOT);
    }
}
