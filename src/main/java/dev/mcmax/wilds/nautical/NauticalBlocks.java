package dev.mcmax.wilds.nautical;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.mcmax.wilds.ContinentalSource;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Registers all McMax 2 Nautical shipbuilding blocks, ocean-discovery navigation tools,
 * the live custom VesselEntity, C2S helm control networking, and `/mcmax ship` commands.
 */
public final class NauticalBlocks {
    public static ShipHelmBlock SHIP_HELM;
    public static Block CANVAS_SAIL;
    public static Block SHIP_ANCHOR;
    public static Item MARINERS_SEXTANT;
    public static Item WAYFINDER_COMPASS;
    public static EntityType<VesselEntity> VESSEL;
    /** Client-side hook set by WildernessClient to open the interactive Wayfinder Chartbook GUI. */
    public static java.util.function.Consumer<Hand> openWayfinderScreen = hand -> {};

    /**
     * Mariner's Sextant: sights strictly in the direction you are looking across open ocean water
     * (never locking back onto the continent you are leaving!) to discover distant continents
     * (Right-Click) or uncharted offshore islands (Sneak + Right-Click), locking any Wayfinder
     * Compass in your inventory while preserving all your saved Home Ports!
     */
    public static final class MarinersSextantItem extends Item {
        public MarinersSextantItem(Settings settings) { super(settings); }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
            tooltip.add(Text.literal("Look toward open ocean:").formatted(Formatting.GRAY));
            tooltip.add(Text.literal("• Right-Click: Sight distant continent ahead").formatted(Formatting.AQUA));
            tooltip.add(Text.literal("• Sneak + Right-Click: Sight uncharted island ahead").formatted(Formatting.AQUA));
        }

        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (world.isClient) return TypedActionResult.success(stack, true);
            if (!(world instanceof ServerWorld sw)) return TypedActionResult.pass(stack);
            if (!(sw.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource source)) {
                user.sendMessage(Text.literal("The Mariner's Sextant requires a Continents world.").formatted(Formatting.GOLD), true);
                return TypedActionResult.fail(stack);
            }
            boolean preferContinent = !user.isSneaking();
            NbtCompound prevTag = getTargetNbt(stack);
            Integer skipX = prevTag != null ? prevTag.getInt("targetX") : null;
            Integer skipZ = prevTag != null ? prevTag.getInt("targetZ") : null;

            OceanNavigator.Landfall found = OceanNavigator.sightLandfall(
                source, user.getBlockX(), user.getBlockZ(),
                user.getYaw(), 14500, preferContinent, skipX, skipZ
            );
            if (found == null) {
                user.sendMessage(Text.literal("Sextant: Endless open ocean ahead within 14,500 blocks — turn to another heading and sight again!")
                    .formatted(Formatting.YELLOW), true);
                return TypedActionResult.success(stack, false);
            }
            // Store on the sextant & lock into every Wayfinder Compass's Sextant slot without overwriting saved Home Ports!
            lockSextantTarget(stack, found);
            for (int i = 0; i < user.getInventory().size(); i++) {
                ItemStack slot = user.getInventory().getStack(i);
                if (slot.isOf(WAYFINDER_COMPASS)) lockSextantTarget(slot, found);
            }
            sw.playSound(null, user.getBlockPos(), SoundEvents.ITEM_SPYGLASS_USE, SoundCategory.PLAYERS, 0.9f, 1.05f);
            String kindLabel = found.kind() == OceanNavigator.LandKind.CONTINENT ? "Distant Continent" : "Uncharted Island";
            user.sendMessage(Text.literal(String.format(
                "Sextant · %s ahead %s (%d°) · %d blocks · %s (Wayfinder locked!)",
                kindLabel, found.compassPoint(), Math.round(found.bearingDeg()), found.distanceBlocks(), found.climateHint()
            )).formatted(Formatting.AQUA), false);
            user.getItemCooldownManager().set(this, 25);
            return TypedActionResult.success(stack, false);
        }
    }

    /**
     * Wayfinder Compass: opens the interactive Wayfinder Chartbook GUI on Right-Click to chart,
     * custom-name, switch between, or remove up to 10 Home Ports alongside your latest Sextant sighting!
     */
    public static final class WayfinderCompassItem extends Item {
        public static final int MAX_PORTS = 10;

        public WayfinderCompassItem(Settings settings) { super(settings); }

        @Override public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
            NbtCompound tag = getRawData(stack);
            if (tag != null && tag.contains("targetX")) {
                String activeName = tag.contains("targetName") ? tag.getString("targetName") : tag.getString("landKind");
                tooltip.add(Text.literal("Tracking: " + activeName + " (" + tag.getInt("targetX") + ", " + tag.getInt("targetZ") + ")")
                    .formatted(Formatting.AQUA));
            }
            if (tag != null && tag.contains("ports", net.minecraft.nbt.NbtElement.LIST_TYPE)) {
                var ports = tag.getList("ports", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
                if (!ports.isEmpty()) {
                    tooltip.add(Text.literal("Charted Ports (" + ports.size() + "/" + MAX_PORTS + "):").formatted(Formatting.GOLD));
                    for (int i = 0; i < Math.min(4, ports.size()); i++) {
                        NbtCompound p = ports.getCompound(i);
                        tooltip.add(Text.literal("  • " + p.getString("name") + " (" + p.getInt("x") + ", " + p.getInt("z") + ")")
                            .formatted(Formatting.GRAY));
                    }
                    if (ports.size() > 4) {
                        tooltip.add(Text.literal("  … +" + (ports.size() - 4) + " more").formatted(Formatting.DARK_GRAY));
                    }
                }
            }
            tooltip.add(Text.literal("• Right-Click: Open Wayfinder Chartbook").formatted(Formatting.DARK_AQUA));
        }

        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (world.isClient) {
                openWayfinderScreen.accept(hand);
                return TypedActionResult.success(stack, true);
            }
            return TypedActionResult.success(stack, false);
        }
    }

    public static void handleWayfinderAction(ServerPlayerEntity player, WayfinderActionPayload payload) {
        Hand hand = payload.offhand() ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack stack = player.getStackInHand(hand);
        if (!stack.isOf(WAYFINDER_COMPASS)) return;
        ServerWorld sw = player.getServerWorld();

        NbtCompound root = getRawData(stack);
        if (root == null) root = new NbtCompound();
        net.minecraft.nbt.NbtList ports = root.contains("ports", net.minecraft.nbt.NbtElement.LIST_TYPE)
            ? root.getList("ports", net.minecraft.nbt.NbtElement.COMPOUND_TYPE) : new net.minecraft.nbt.NbtList();

        switch (payload.action()) {
            case WayfinderActionPayload.ACTION_ADD -> {
                if (ports.size() >= WayfinderCompassItem.MAX_PORTS) return;
                int px = player.getBlockX(), pz = player.getBlockZ();
                String climateHint = "Charted harbor";
                if (sw.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource source) {
                    try { climateHint = OceanNavigator.describeClimate(source.climate(px, pz)); } catch (Exception ignored) {}
                }
                String cleanName = payload.name() == null ? "" : payload.name().trim();
                if (cleanName.isEmpty()) cleanName = "Port #" + (ports.size() + 1);
                NbtCompound port = new NbtCompound();
                port.putString("name", cleanName);
                port.putInt("x", px);
                port.putInt("z", pz);
                port.putString("climate", climateHint);
                ports.add(port);
                root.put("ports", ports);
                applyActiveSlot(root, ports.size() - 1);
                stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));
                sw.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.85f, 1.15f);
            }
            case WayfinderActionPayload.ACTION_SELECT -> {
                applyActiveSlot(root, payload.slot());
                stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));
                sw.playSound(null, player.getBlockPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 0.55f, 1.2f);
            }
            case WayfinderActionPayload.ACTION_DELETE -> {
                int idx = payload.slot();
                if (idx >= 0 && idx < ports.size()) {
                    ports.remove(idx);
                    root.put("ports", ports);
                    int cur = root.contains("activeSlot") ? root.getInt("activeSlot") : Integer.MIN_VALUE;
                    if (cur == idx) {
                        boolean hasSextant = root.contains("sextant", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
                        applyActiveSlot(root, hasSextant ? -1 : (ports.isEmpty() ? Integer.MIN_VALUE : Math.min(idx, ports.size() - 1)));
                    } else if (cur > idx) {
                        applyActiveSlot(root, cur - 1);
                    }
                    stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));
                    sw.playSound(null, player.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.PLAYERS, 0.7f, 0.85f);
                }
            }
            case WayfinderActionPayload.ACTION_CLEAR -> {
                root.remove("activeSlot");
                root.remove("targetX");
                root.remove("targetZ");
                root.remove("landKind");
                root.remove("targetName");
                root.remove("climateHint");
                stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));
            }
            default -> {}
        }
        player.currentScreenHandler.sendContentUpdates();
    }

    public static NbtCompound getWayfinderRawData(ItemStack stack) {
        return getRawData(stack);
    }

    /** Locks a Sextant sighting onto an item while preserving any saved Home Ports in `ports`. */
    public static void lockSextantTarget(ItemStack stack, OceanNavigator.Landfall found) {
        NbtCompound root = getRawData(stack);
        if (root == null) root = new NbtCompound();
        NbtCompound sext = new NbtCompound();
        sext.putInt("x", found.targetX());
        sext.putInt("z", found.targetZ());
        String kindLabel = found.kind() == OceanNavigator.LandKind.CONTINENT ? "Continent" : "Island";
        sext.putString("kind", kindLabel);
        sext.putString("climate", found.climateHint());
        root.put("sextant", sext);
        applyActiveSlot(root, -1);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(root));
    }

    private static void applyActiveSlot(NbtCompound root, int slot) {
        root.putInt("activeSlot", slot);
        if (slot < 0 && root.contains("sextant", net.minecraft.nbt.NbtElement.COMPOUND_TYPE)) {
            NbtCompound s = root.getCompound("sextant");
            root.putInt("targetX", s.getInt("x"));
            root.putInt("targetZ", s.getInt("z"));
            root.putString("landKind", s.getString("kind"));
            root.putString("targetName", "Sextant: " + s.getString("kind"));
            root.putString("climateHint", s.getString("climate"));
            return;
        }
        if (root.contains("ports", net.minecraft.nbt.NbtElement.LIST_TYPE)) {
            var ports = root.getList("ports", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
            if (slot >= 0 && slot < ports.size()) {
                NbtCompound p = ports.getCompound(slot);
                root.putInt("targetX", p.getInt("x"));
                root.putInt("targetZ", p.getInt("z"));
                root.putString("landKind", p.getString("name"));
                root.putString("targetName", p.getString("name"));
                root.putString("climateHint", p.getString("climate"));
                return;
            }
        }
        root.remove("targetX");
        root.remove("targetZ");
        root.remove("landKind");
        root.remove("targetName");
        root.remove("climateHint");
    }

    private static NbtCompound getRawData(ItemStack stack) {
        NbtComponent comp = stack.get(DataComponentTypes.CUSTOM_DATA);
        return comp == null ? null : comp.copyNbt();
    }

    public static NbtCompound getTargetNbt(ItemStack stack) {
        NbtCompound tag = getRawData(stack);
        return tag != null && tag.contains("targetX") && tag.contains("targetZ") ? tag : null;
    }

    public static void initialize() {
        SHIP_HELM = registerBlock("ship_helm", new ShipHelmBlock(
            AbstractBlock.Settings.copy(Blocks.OAK_PLANKS).strength(2.0f).nonOpaque()));
        CANVAS_SAIL = registerBlock("canvas_sail", new Block(
            AbstractBlock.Settings.copy(Blocks.WHITE_WOOL).sounds(BlockSoundGroup.WOOL).strength(0.8f)));
        SHIP_ANCHOR = registerBlock("ship_anchor", new Block(
            AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).sounds(BlockSoundGroup.METAL).strength(3.5f).nonOpaque()));

        MARINERS_SEXTANT = Registry.register(Registries.ITEM, Identifier.of("mcmax2", "mariners_sextant"),
            new MarinersSextantItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
        WAYFINDER_COMPASS = Registry.register(Registries.ITEM, Identifier.of("mcmax2", "wayfinder_compass"),
            new WayfinderCompassItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

        VESSEL = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of("mcmax2", "vessel"),
            EntityType.Builder.<VesselEntity>create(VesselEntity::new, SpawnGroup.MISC)
                .dimensions(2.6f, 1.8f)
                .maxTrackingRange(16)
                .trackingTickInterval(1)
                .build()
        );

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(group -> {
            group.add(SHIP_HELM);
            group.add(CANVAS_SAIL);
            group.add(SHIP_ANCHOR);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(group -> {
            group.add(MARINERS_SEXTANT);
            group.add(WAYFINDER_COMPASS);
        });

        PayloadTypeRegistry.playC2S().register(ShipControlPayload.ID, ShipControlPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ShipControlPayload.ID, (payload, ctx) -> {
            ServerPlayerEntity player = ctx.player();
            ctx.server().execute(() -> {
                if (player.getWorld().getEntityById(payload.entityId()) instanceof VesselEntity ship) {
                    ship.applyControl(player, payload.steer(), payload.throttle(), payload.action());
                }
            });
        });

        PayloadTypeRegistry.playC2S().register(ShipInteractPayload.ID, ShipInteractPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ShipInteractPayload.ID, (payload, ctx) -> {
            ServerPlayerEntity player = ctx.player();
            ctx.server().execute(() -> {
                if (player.getWorld().getEntityById(payload.entityId()) instanceof VesselEntity ship) {
                    ship.interactShipBlock(player, payload.dx(), payload.dy(), payload.dz());
                }
            });
        });

        PayloadTypeRegistry.playC2S().register(WayfinderActionPayload.ID, WayfinderActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WayfinderActionPayload.ID, (payload, ctx) -> {
            ServerPlayerEntity player = ctx.player();
            ctx.server().execute(() -> handleWayfinderAction(player, payload));
        });

        dev.mcmax.water.WatershedMod.skipExternalCurrent = e -> e instanceof VesselEntity;

        registerCommands();
    }

    private static <T extends Block> T registerBlock(String name, T block) {
        Identifier id = Identifier.of("mcmax2", name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            var shipCmd = CommandManager.literal("ship")
                .then(CommandManager.literal("anchor").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    if (p.getVehicle() instanceof VesselEntity v) {
                        v.toggleAnchor(p);
                        return 1;
                    }
                    ctx.getSource().sendError(Text.literal("Board a sailing vessel first."));
                    return 0;
                }))
                .then(CommandManager.literal("dock").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    if (p.getVehicle() instanceof VesselEntity v) {
                        return v.tryDock(p) ? 1 : 0;
                    }
                    ctx.getSource().sendError(Text.literal("Board a sailing vessel first."));
                    return 0;
                }))
                .then(CommandManager.literal("lifeboat").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    if (p.getVehicle() instanceof VesselEntity v) {
                        v.deployLifeboat(p);
                        return 1;
                    }
                    ctx.getSource().sendError(Text.literal("Board a sailing vessel first."));
                    return 0;
                }))
                .then(CommandManager.literal("kit").requires(s -> s.hasPermissionLevel(2)).executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    p.getInventory().insertStack(new ItemStack(SHIP_HELM, 1));
                    p.getInventory().insertStack(new ItemStack(CANVAS_SAIL, 32));
                    p.getInventory().insertStack(new ItemStack(SHIP_ANCHOR, 1));
                    p.getInventory().insertStack(new ItemStack(MARINERS_SEXTANT, 1));
                    p.getInventory().insertStack(new ItemStack(WAYFINDER_COMPASS, 1));
                    p.sendMessage(Text.literal("Shipwright kit granted (Helm, Canvas Sails, Iron Anchor, Sextant, Wayfinder Compass).")
                        .formatted(Formatting.AQUA), false);
                    return 1;
                }))
                .then(CommandManager.literal("blueprint").requires(s -> s.hasPermissionLevel(2))
                    .then(CommandManager.argument("class", StringArgumentType.word()).executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        ServerWorld sw = ctx.getSource().getWorld();
                        String arg = StringArgumentType.getString(ctx, "class").toUpperCase(java.util.Locale.ROOT);
                        VesselClass cls;
                        try { cls = VesselClass.valueOf(arg); }
                        catch (IllegalArgumentException ex) {
                            ctx.getSource().sendError(Text.literal("Classes: cutter, sloop, brigantine, frigate, galleon"));
                            return 0;
                        }
                        Direction facing = p.getHorizontalFacing();
                        var parts = ShipBlueprint.starterBlueprint(cls);
                        BlockPos base = p.getBlockPos().offset(facing, Math.max(7, cls.tier * 3 + 4));
                        int waterY = dev.mcmax.water.RiverNetwork.SEA;
                        for (int y = p.getBlockY() + 2; y >= p.getBlockY() - 12; y--) {
                            if (sw.getFluidState(new BlockPos(base.getX(), y, base.getZ())).isIn(net.minecraft.registry.tag.FluidTags.WATER)) {
                                waterY = y;
                                break;
                            }
                        }
                        int minY = parts.stream().mapToInt(ShipBlueprint.Part::dy).min().orElse(-2);
                        int helmOffY = Math.max(1, Math.round(VesselEntity.computeHelmAboveWater(minY)));
                        BlockPos helmOrigin = new BlockPos(base.getX(), waterY + helmOffY, base.getZ());
                        ShipBlueprint.dockIntoWorld(sw, helmOrigin, facing, parts);
                        p.sendMessage(Text.literal(String.format(
                            "Built custom %s hull (%d blocks) ahead of you — customize it freely, then right-click the Ship's Helm to set sail!",
                            cls.displayName, parts.size()
                        )).formatted(Formatting.GREEN), false);
                        return 1;
                    })));
            dispatcher.register(CommandManager.literal("mcmax").then(shipCmd));
        });
    }

    private NauticalBlocks() {}
}
