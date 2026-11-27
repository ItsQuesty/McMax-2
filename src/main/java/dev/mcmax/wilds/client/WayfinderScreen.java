package dev.mcmax.wilds.client;

import dev.mcmax.wilds.nautical.NauticalBlocks;
import dev.mcmax.wilds.nautical.OceanNavigator;
import dev.mcmax.wilds.nautical.WayfinderActionPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

/**
 * Interactive Nautical Chartbook GUI for the Wayfinder Compass.
 * Lets players chart & custom-name Home Ports, switch between any saved port or their
 * latest Sextant sighting in one click, delete old waypoints, or clear HUD tracking.
 */
public final class WayfinderScreen extends Screen {
    private static final int PANEL_W = 340;
    private static final int PANEL_H = 242;
    private static final int ROWS_PER_PAGE = 5;

    private final Hand hand;
    private TextFieldWidget nameField;
    private int page = 0;
    private String lastDataSnapshot = "";
    private List<Entry> entries = List.of();
    private int activeSlot = Integer.MIN_VALUE;

    private record Entry(int slot, String name, int x, int z, String climate, boolean isSextant) {}

    public WayfinderScreen(Hand hand) {
        super(Text.literal("Wayfinder Chartbook"));
        this.hand = hand;
    }

    @Override public boolean shouldPause() { return false; }

    private ItemStack currentCompass() {
        if (client == null || client.player == null) return ItemStack.EMPTY;
        return client.player.getStackInHand(hand);
    }

    private void loadEntriesFromCompass() {
        ItemStack stack = currentCompass();
        NbtCompound root = NauticalBlocks.getWayfinderRawData(stack);
        List<Entry> list = new ArrayList<>();
        activeSlot = Integer.MIN_VALUE;
        if (root != null) {
            if (root.contains("activeSlot") && root.contains("targetX")) {
                activeSlot = root.getInt("activeSlot");
            }
            if (root.contains("sextant", NbtElement.COMPOUND_TYPE)) {
                NbtCompound s = root.getCompound("sextant");
                list.add(new Entry(-1, "Sextant: " + s.getString("kind"), s.getInt("x"), s.getInt("z"), s.getString("climate"), true));
            }
            if (root.contains("ports", NbtElement.LIST_TYPE)) {
                var ports = root.getList("ports", NbtElement.COMPOUND_TYPE);
                for (int i = 0; i < ports.size(); i++) {
                    NbtCompound p = ports.getCompound(i);
                    list.add(new Entry(i, p.getString("name"), p.getInt("x"), p.getInt("z"), p.getString("climate"), false));
                }
            }
            lastDataSnapshot = root.toString();
        } else {
            lastDataSnapshot = "";
        }
        this.entries = list;
        int maxPage = Math.max(0, (entries.size() - 1) / ROWS_PER_PAGE);
        if (page > maxPage) page = maxPage;
    }

    @Override protected void init() {
        String existingDraft = nameField != null ? nameField.getText() : null;
        clearChildren();
        loadEntriesFromCompass();

        int left = (width - PANEL_W) / 2;
        int top = (height - PANEL_H) / 2;

        // Top bar: custom port name input + [+ Chart Here] button
        nameField = new TextFieldWidget(textRenderer, left + 12, top + 28, PANEL_W - 118, 20, Text.literal("Port Name"));
        nameField.setMaxLength(32);
        int portCount = (int) entries.stream().filter(e -> !e.isSextant).count();
        nameField.setPlaceholder(Text.literal("e.g. Home Harbor, Redwood Cove..."));
        if (existingDraft != null && !existingDraft.isBlank()) {
            nameField.setText(existingDraft);
        } else {
            nameField.setText("Port #" + (portCount + 1));
        }
        addDrawableChild(nameField);

        ButtonWidget addBtn = ButtonWidget.builder(Text.literal("+ Chart Here"), b -> {
            String chosen = nameField.getText().trim();
            ClientPlayNetworking.send(new WayfinderActionPayload(
                WayfinderActionPayload.ACTION_ADD, 0, chosen, hand == Hand.OFF_HAND));
            nameField.setText("");
        }).dimensions(left + PANEL_W - 98, top + 28, 86, 20).build();
        addBtn.active = portCount < NauticalBlocks.WayfinderCompassItem.MAX_PORTS;
        addDrawableChild(addBtn);

        // Destination rows (Sextant sighting + saved Home Ports)
        int start = page * ROWS_PER_PAGE;
        int rowTop = top + 58;
        int rowStep = 28;
        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= entries.size()) break;
            Entry e = entries.get(idx);
            int ry = rowTop + i * rowStep;
            boolean isActive = (e.slot == activeSlot);

            ButtonWidget trackBtn = ButtonWidget.builder(Text.literal(isActive ? "Tracking" : "Track"), b -> {
                ClientPlayNetworking.send(new WayfinderActionPayload(
                    WayfinderActionPayload.ACTION_SELECT, e.slot, "", hand == Hand.OFF_HAND));
            }).dimensions(left + PANEL_W - (e.isSextant ? 66 : 90), ry + 3, 54, 18).build();
            trackBtn.active = !isActive;
            addDrawableChild(trackBtn);

            if (!e.isSextant) {
                addDrawableChild(ButtonWidget.builder(Text.literal("✕"), b -> {
                    ClientPlayNetworking.send(new WayfinderActionPayload(
                        WayfinderActionPayload.ACTION_DELETE, e.slot, "", hand == Hand.OFF_HAND));
                }).dimensions(left + PANEL_W - 32, ry + 3, 20, 18).build());
            }
        }

        // Footer: pagination + Stop Tracking + Done
        int footY = top + PANEL_H - 28;
        int totalPages = Math.max(1, (entries.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
        if (totalPages > 1) {
            ButtonWidget prevBtn = ButtonWidget.builder(Text.literal("◀"), b -> { page--; init(); })
                .dimensions(left + 12, footY, 22, 20).build();
            prevBtn.active = page > 0;
            addDrawableChild(prevBtn);

            ButtonWidget nextBtn = ButtonWidget.builder(Text.literal("▶"), b -> { page++; init(); })
                .dimensions(left + 38, footY, 22, 20).build();
            nextBtn.active = page < totalPages - 1;
            addDrawableChild(nextBtn);
        }

        ButtonWidget clearBtn = ButtonWidget.builder(Text.literal("Stop Tracking"), b -> {
            ClientPlayNetworking.send(new WayfinderActionPayload(
                WayfinderActionPayload.ACTION_CLEAR, 0, "", hand == Hand.OFF_HAND));
        }).dimensions(left + PANEL_W - 164, footY, 86, 20).build();
        clearBtn.active = activeSlot != Integer.MIN_VALUE;
        addDrawableChild(clearBtn);

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
            .dimensions(left + PANEL_W - 72, footY, 60, 20).build());
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Pressing Enter while typing a port name charts it immediately!
        if ((keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)
            && nameField != null && nameField.isFocused()) {
            int portCount = (int) entries.stream().filter(e -> !e.isSextant).count();
            if (portCount < NauticalBlocks.WayfinderCompassItem.MAX_PORTS) {
                ClientPlayNetworking.send(new WayfinderActionPayload(
                    WayfinderActionPayload.ACTION_ADD, 0, nameField.getText().trim(), hand == Hand.OFF_HAND));
                nameField.setText("");
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public void tick() {
        super.tick();
        ItemStack stack = currentCompass();
        if (!stack.isOf(NauticalBlocks.WAYFINDER_COMPASS)) {
            close();
            return;
        }
        NbtCompound root = NauticalBlocks.getWayfinderRawData(stack);
        String snap = root == null ? "" : root.toString();
        if (!snap.equals(lastDataSnapshot)) {
            init();
        }
    }

    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);

        int left = (width - PANEL_W) / 2;
        int top = (height - PANEL_H) / 2;

        // Nautical dark-slate panel with brass/teal double border (drawn AFTER world blur so it stays razor sharp!)
        ctx.fill(left, top, left + PANEL_W, top + PANEL_H, 0xEE0B1620);
        ctx.drawBorder(left, top, PANEL_W, PANEL_H, 0xFF4BA8B8);
        ctx.drawBorder(left + 2, top + 2, PANEL_W - 4, PANEL_H - 4, 0x88C8A458);

        // Title + current coordinates
        String coords = (client != null && client.player != null)
            ? String.format("You: X %d, Z %d", client.player.getBlockX(), client.player.getBlockZ()) : "";
        ctx.drawTextWithShadow(textRenderer, "Wayfinder Chartbook", left + 12, top + 10, 0xFFF2E2B6);
        ctx.drawTextWithShadow(textRenderer, coords, left + PANEL_W - 12 - textRenderer.getWidth(coords), top + 10, 0xFF8CC4D4);

        // Destination cards
        int start = page * ROWS_PER_PAGE;
        int rowTop = top + 58;
        int rowStep = 28;
        if (entries.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No charted ports or sightings yet.",
                left + PANEL_W / 2, top + 114, 0xFF9EB4C2);
            ctx.drawCenteredTextWithShadow(textRenderer, "Type a name above & click '+ Chart Here' to save your Home Port!",
                left + PANEL_W / 2, top + 128, 0xFF7CE8E0);
        } else {
            double px = client != null && client.player != null ? client.player.getX() : 0;
            double pz = client != null && client.player != null ? client.player.getZ() : 0;
            for (int i = 0; i < ROWS_PER_PAGE; i++) {
                int idx = start + i;
                if (idx >= entries.size()) break;
                Entry e = entries.get(idx);
                int ry = rowTop + i * rowStep;
                boolean isActive = (e.slot == activeSlot);

                int bg = isActive ? 0xCC163848 : 0xAA10222E;
                int border = isActive ? 0xFF66E8E0 : (e.isSextant ? 0x99C8A458 : 0x663B6B80);
                ctx.fill(left + 12, ry, left + PANEL_W - 12, ry + 24, bg);
                ctx.drawBorder(left + 12, ry, PANEL_W - 24, 24, border);

                int dist = (int) Math.round(Math.hypot(e.x - px, e.z - pz));
                double bearing = OceanNavigator.bearingDeg(px, pz, e.x, e.z);
                String title = (isActive ? "★ " : "") + e.name + (dist <= 64 ? "  [HERE]" : "");
                int titleColor = isActive ? 0xFF7CF4EC : (e.isSextant ? 0xFFF0D07A : 0xFFE8EEF2);
                String sub = String.format("%s (%d°) · %d blocks · %s",
                    OceanNavigator.compassPoint(bearing), Math.round(bearing), dist, e.climate);

                ctx.drawTextWithShadow(textRenderer, title, left + 18, ry + 3, titleColor);
                ctx.drawTextWithShadow(textRenderer, sub, left + 18, ry + 13, 0xFF8CAAB8);
            }
        }

        // Page counter if paginated
        int totalPages = Math.max(1, (entries.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
        if (totalPages > 1) {
            String pg = (page + 1) + "/" + totalPages;
            ctx.drawTextWithShadow(textRenderer, pg, left + 66, top + PANEL_H - 22, 0xFF9EB4C2);
        }
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
    }
}
