package dev.mcmax.water;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class WatershedMod implements ModInitializer {
    public static Block SLUICE_GATE;

    public record Forcing(double runoff, double celsius, double windX, double windZ, double pressure, boolean tropical) {
        public static final Forcing CALM = new Forcing(0, 12, 0, 0, 1013, false);
        double surge() { return tropical ? Field.clamp((1010 - pressure) * .055 + Math.hypot(windX, windZ) * .045, 0, 4) : 0; }
    }
    public interface WeatherAt { Forcing at(ServerWorld world, int x, int z); }
    public static WeatherAt weather = (world, x, z) -> Forcing.CALM;
    @FunctionalInterface
    public interface WaterAudioSink {
        void play(ServerWorld world, double x, double y, double z, RiverNetwork.FlowRegime regime, float volume, float pitch);
    }
    public static WaterAudioSink waterAudio = (world, x, y, z, regime, volume, pitch) -> {};
    /** Optional supplier set by mcmax2 to return a Bottle of Seawater when filling glass bottles from saltwater. */
    public static java.util.function.Supplier<net.minecraft.item.ItemStack> saltwaterBottle = () -> net.minecraft.item.ItemStack.EMPTY;
    /** Optional predicate set by mcmax2 for custom sailing vessels that integrate their own river & wave physics. */
    public static java.util.function.Predicate<net.minecraft.entity.Entity> skipExternalCurrent = e -> false;
    /** Optional predicate set by mcmax2 for dry interior air pockets inside live sailing ship hulls. */
    public static java.util.function.BiPredicate<ServerWorld, BlockPos> isProtectedAirSpace = (w, p) -> false;
    private static final Map<ServerWorld, WaterRuntime> worlds = new IdentityHashMap<>();

    static WaterRuntime runtime(ServerWorld world) {
        if (!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof WatershedLandscape land)) return null;
        return worlds.computeIfAbsent(world, k -> new WaterRuntime(k, land));
    }

    public static boolean hasWatershed(ServerWorld world) {
        return runtime(world) != null;
    }

    public static void onBlockChanged(ServerWorld world, BlockPos pos, net.minecraft.block.BlockState oldState, net.minecraft.block.BlockState newState) {
        if (world.getServer() == null || !world.getServer().isOnThread()) return;
        var r = runtime(world);
        if (r != null) r.onWorldBlockChanged(pos, oldState, newState);
    }

    public static void wakeAround(ServerWorld world, BlockPos pos) {
        var r = runtime(world);
        if (r != null) r.wakeAdjacentWater(pos);
    }

    public static boolean supportsGlacierSnow(ServerWorld world, BlockPos pos) {
        var r = runtime(world);
        return r != null && r.glacierSurface(pos);
    }

    @Override public void onInitialize() {
        var gateId = Identifier.of("mcmax2", "sluice_gate");
        SLUICE_GATE = Registry.register(Registries.BLOCK, gateId,
            new SluiceGateBlock(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).nonOpaque()));
        var gateItem = Registry.register(Registries.ITEM, gateId, new BlockItem(SLUICE_GATE, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(group -> group.add(gateItem));

        ServerTickEvents.END_WORLD_TICK.register(w -> { var r = runtime(w); if (r != null) r.tick(); });
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> { var r = runtime(w); if (r != null) r.load(c.getPos().toLong()); });
        ServerChunkEvents.CHUNK_UNLOAD.register((w, c) -> { var r = worlds.get(w); if (r != null) r.unload(c.getPos().toLong()); });
        ServerWorldEvents.UNLOAD.register((s, w) -> { var r = worlds.remove(w); if (r != null) r.close(); });
        PlayerBlockBreakEvents.AFTER.register((w, player, p, state, be) -> {
            if (w instanceof ServerWorld sw) { var r = runtime(sw); if (r != null) r.queueEdit(p, true); }
        });
        UseBlockCallback.EVENT.register((player, w, hand, hit) -> {
            if (w instanceof ServerWorld sw && !player.isSpectator()) {
                var r = runtime(sw);
                if (r != null) {
                    ItemStack stack = player.getStackInHand(hand);
                    Item held = stack.getItem();
                    if (held instanceof BlockItem) {
                        r.queueEdit(hit.getBlockPos(), false);
                        r.queueEdit(hit.getBlockPos().offset(hit.getSide()), false);
                    } else if (held instanceof HoeItem) {
                        BlockPos pos = hit.getBlockPos();
                        var hitState = sw.getBlockState(pos);
                        if (hitState.isOf(Blocks.FARMLAND)) {
                            player.sendMessage(r.describeFarmland(pos), true);
                        } else if (sw.getBlockState(pos.down()).isOf(Blocks.FARMLAND)) {
                            player.sendMessage(r.describeFarmland(pos.down()), true);
                        } else if (hitState.isOf(Blocks.SUGAR_CANE)) {
                            BlockPos base = pos;
                            while (sw.getBlockState(base.down()).isOf(Blocks.SUGAR_CANE)) base = base.down();
                            var h = Irrigation.evaluate(sw, base.down());
                            player.sendMessage(Text.literal("Sugar Cane · " + h.kind().label()
                                + (h.alluvial() || h.kind() == Irrigation.SourceKind.BRACKISH_ESTUARY
                                    ? " (Alluvial Reed Boost)" : ""))
                                .formatted(h.wet() ? Formatting.AQUA : Formatting.YELLOW), true);
                        } else if (!Irrigation.hasFiniteWaterNearby(sw, pos) && r.hasSaltwaterNearFarmland(pos)) {
                            player.sendMessage(Text.literal(
                                "Tip: Ocean saltwater won't hydrate crops — bring freshwater from a river, canal, or rain cistern")
                                .formatted(Formatting.GOLD), true);
                        }
                    } else if (held == net.minecraft.item.Items.POTION) {
                        var potion = stack.get(net.minecraft.component.DataComponentTypes.POTION_CONTENTS);
                        if (potion != null && potion.matches(net.minecraft.potion.Potions.WATER)) {
                            BlockPos pos = hit.getBlockPos();
                            BlockPos farmPos = sw.getBlockState(pos).isOf(Blocks.FARMLAND) ? pos
                                : (sw.getBlockState(pos.down()).isOf(Blocks.FARMLAND) ? pos.down() : null);
                            if (farmPos != null) {
                                int hydrated = Irrigation.waterPatchWithFreshBottle(sw, farmPos);
                                if (hydrated > 0) {
                                    sw.playSound(null, farmPos, net.minecraft.sound.SoundEvents.ITEM_BOTTLE_EMPTY,
                                        net.minecraft.sound.SoundCategory.BLOCKS, 0.85f, 1.08f);
                                    sw.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH,
                                        farmPos.getX() + 0.5, farmPos.getY() + 1.05, farmPos.getZ() + 0.5,
                                        10, 0.75, 0.12, 0.75, 0.04);
                                    if (!player.getAbilities().creativeMode) {
                                        player.setStackInHand(hand, net.minecraft.item.ItemUsage.exchangeStack(
                                            stack, player, new net.minecraft.item.ItemStack(net.minecraft.item.Items.GLASS_BOTTLE)));
                                    }
                                    player.sendMessage(Text.literal("Watered " + hydrated + " farmland plot"
                                        + (hydrated == 1 ? "" : "s") + " with freshwater").formatted(Formatting.AQUA), true);
                                    return ActionResult.SUCCESS;
                                }
                            }
                        }
                    } else {
                        var saltSample = saltwaterBottle.get();
                        if (!saltSample.isEmpty() && stack.isOf(saltSample.getItem())) {
                            BlockPos pos = hit.getBlockPos();
                            if (sw.getBlockState(pos).isOf(Blocks.FARMLAND) || sw.getBlockState(pos.down()).isOf(Blocks.FARMLAND)) {
                                player.sendMessage(Text.literal(
                                    "Seawater ruins crops! Use freshwater from a river, canal, or rain cistern instead.")
                                    .formatted(Formatting.RED), true);
                                return ActionResult.FAIL;
                            }
                        }
                    }
                }
            }
            return ActionResult.PASS;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(
            CommandManager.literal("watershed")
                .executes(c -> {
                    var source = c.getSource();
                    var r = runtime(source.getWorld());
                    if (r == null) { source.sendFeedback(() -> Text.literal("This world uses a different biome source."), false); return 0; }
                    if (source.getPlayer() != null) {
                        Text summary = r.friendlySummary(source.getPlayer());
                        source.sendFeedback(() -> summary, false);
                    } else {
                        var p = source.getPosition();
                        String report = r.report((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z));
                        source.sendFeedback(() -> Text.literal(report), false);
                    }
                    return 1;
                })
                .then(CommandManager.literal("help").executes(c -> {
                    c.getSource().sendFeedback(() -> Text.literal(
                        "McMax Watershed · Quick Guide\n"
                        + "• Rivers, Lakes & Oceans: Scoop buckets freely from active watershed bodies without scarring the surface.\n"
                        + "• Finite Basins & Puddles: Inland tanks conserve exact 8/8 units per bucket. Empty Bucket gathers 8/8 from connected puddles; Sneak + Right-Click mops up shallow (< 8/8) spills.\n"
                        + "• Canals & Bridges: Dig from a river bank at or below the waterline. Footbridges and sluice lintels over canals won't block flow.\n"
                        + "• Aqueducts (1–4 wide): Build a floored trough with side walls (up to 4 blocks wide) connected to a river or dam reservoir.\n"
                        + "• Dams & Sluice Gates: Build across a river into both banks to raise upstream head. Sluice Gates auto-align to walls and open via hand or Redstone.\n"
                        + "• Farming & Hydrology: Live rivers, canals, and overhead aqueducts (up to 2 blocks above) give +35% alluvial crop growth & bonus berry yields. Rain refills open basins; Water Bottles hand-water 3×3 plots; ocean saltwater is blocked (right-click farmland or crops with a Hoe to inspect)."
                    ).formatted(Formatting.AQUA), false);
                    return 1;
                }))));
    }
}
