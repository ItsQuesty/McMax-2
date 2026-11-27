package dev.mcmax.wilds;

import dev.mcmax.water.*;
import dev.mcmax.wilds.wildlife.WildFauna;
import java.util.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.*;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;

/**
 * Constructs and manages the six interactive waterworks stations inside a Waterworks Proving Ground world.
 * Every dam, elevated aqueduct, excavated canal, sluice gate, and irrigated farm runs on the live Watershed engine.
 */
public final class WaterDemoBuilder {
    private WaterDemoBuilder() {}

    static final class DemoState extends PersistentState {
        static final Type<DemoState> TYPE = new Type<>(DemoState::new, DemoState::read, null);
        boolean built;
        final Map<String, BlockPos> stations = new LinkedHashMap<>();

        @Override public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            nbt.putBoolean("built", built);
            NbtCompound s = new NbtCompound();
            stations.forEach((k, v) -> s.putLong(k, v.asLong()));
            nbt.put("stations", s);
            return nbt;
        }

        private static DemoState read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            DemoState st = new DemoState();
            st.built = nbt.getBoolean("built");
            NbtCompound s = nbt.getCompound("stations");
            for (String key : s.getKeys()) st.stations.put(key, BlockPos.fromLong(s.getLong(key)));
            return st;
        }
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            ServerWorld world = server.getOverworld();
            if (!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof WaterDemoSource source)) return;
            DemoState state = ensureBuilt(world, source);
            BlockPos lab = state.stations.get("lab");
            if (lab != null && player.age < 20 && player.getBlockPos().getSquaredDistance(lab) > 100) {
                player.teleport(world, lab.getX() + 0.5, lab.getY() + 0.1, lab.getZ() + 0.5, 180f, 12f);
            }
            sendMenu(player, state);
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            var demo = CommandManager.literal("demo")
                .executes(ctx -> {
                    var src = ctx.getSource();
                    var world = src.getWorld();
                    if (!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof WaterDemoSource ws)) {
                        src.sendError(Text.literal("Create a world with World Type 'McMax 2 • Waterworks Proving Ground' (or load 'Water Mechanics Demo') to tour the stations."));
                        return 0;
                    }
                    DemoState state = ensureBuilt(world, ws);
                    src.sendFeedback(() -> buildMenuText(state), false);
                    return state.stations.size();
                });
            for (String id : List.of("lab", "dam", "aqueduct", "farm", "canal", "coast")) {
                demo.then(CommandManager.literal(id).executes(ctx -> {
                    var src = ctx.getSource();
                    var player = src.getPlayerOrThrow();
                    var world = src.getWorld();
                    if (!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof WaterDemoSource ws)) {
                        src.sendError(Text.literal("Stations are available in the Waterworks Proving Ground world."));
                        return 0;
                    }
                    DemoState state = ensureBuilt(world, ws);
                    BlockPos pos = state.stations.get(id);
                    if (pos == null) return 0;
                    world.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
                    float yaw = switch (id) {
                        case "lab" -> 180f;
                        case "dam" -> -90f;
                        case "aqueduct" -> 0f;
                        case "farm" -> 180f;
                        case "canal" -> 180f;
                        default -> -90f;
                    };
                    player.teleport(world, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, yaw, 14f);
                    src.sendFeedback(() -> Text.literal("Station · " + stationLabel(id)).formatted(Formatting.AQUA), false);
                    return 1;
                }));
            }
            dispatcher.register(CommandManager.literal("watershed").then(demo));
        });
    }

    public static DemoState ensureBuilt(ServerWorld world, WaterDemoSource source) {
        DemoState state = world.getPersistentStateManager().getOrCreate(DemoState.TYPE, "mcmax_water_demo");
        if (state.built && !state.stations.isEmpty()) return state;
        buildAll(world, source, state);
        state.built = true;
        state.markDirty();
        return state;
    }

    private static void buildAll(ServerWorld world, WaterDemoSource source, DemoState state) {
        world.setTimeOfDay(3500);
        // Locate the exact live main river centerline near x = 0.
        BlockPos riverCenter = findMainRiver(source, 0);
        var riverSample = source.rivers().sample(riverCenter.getX(), riverCenter.getZ(), source.ground(riverCenter.getX(), riverCenter.getZ()).y());
        int rx = riverCenter.getX(), rz = riverCenter.getZ(), rLevel = riverSample.level();

        // Pre-load the demo valley chunks so all stations, dams, and aqueducts build cleanly.
        for (int cx = (rx - 48) >> 4; cx <= (rx + 96) >> 4; cx++) {
            for (int cz = (rz - 72) >> 4; cz <= (rz + 96) >> 4; cz++) {
                world.getChunk(cx, cz);
            }
        }

        // Station 1: Central Overlook & Finite Water Lab (perched on south-west bank overlooking dam & aqueduct)
        BlockPos labPos = buildFiniteWaterLab(world, source, rx - 18, rz + 18);
        state.stations.put("lab", labPos);

        // Station 2: Live River Dam & Redstone Sluice Spillway across the main river
        BlockPos damPos = buildRiverDam(world, source, rx + 8, rz);
        state.stations.put("dam", damPos);

        // Station 3 & 4: Elevated Roman Stone Aqueduct crossing southern gorge + Terraced Irrigated Farm
        BlockPos[] aqAndFarm = buildAqueductAndFarm(world, source, rx - 4, rz);
        state.stations.put("aqueduct", aqAndFarm[0]);
        state.stations.put("farm", aqAndFarm[1]);

        // Station 5: Excavated Surface Canal with Redstone Sluice Headgate flowing north to lower basin
        BlockPos canalPos = buildExcavatedCanal(world, source, rx + 34, rz);
        state.stations.put("canal", canalPos);

        // Station 6: Coastal Estuary & Infinite Ocean Reservoir pier on the eastern lagoon
        BlockPos coastPos = buildCoastalEstuary(world, source);
        state.stations.put("coast", coastPos);

        world.setSpawnPos(labPos, 180f);
    }

    private static BlockPos findMainRiver(WaterDemoSource source, int targetX) {
        int bestX = targetX, bestZ = 0, bestDepth = -1;
        double bestWidth = 0;
        for (int dx = -24; dx <= 24; dx += 2) {
            int x = targetX + dx;
            for (int z = -28; z <= 28; z++) {
                var g = source.ground(x, z);
                var w = source.rivers().sample(x, z, g.y());
                if (w.wet() && w.kind() != RiverNetwork.Kind.LAKE) {
                    int depth = w.level() - w.bed();
                    if (depth > bestDepth || (depth == bestDepth && w.width() > bestWidth)) {
                        bestDepth = depth;
                        bestWidth = w.width();
                        bestX = x;
                        bestZ = z;
                    }
                }
            }
        }
        var g = source.ground(bestX, bestZ);
        var w = source.rivers().sample(bestX, bestZ, g.y());
        return new BlockPos(bestX, w.wet() ? w.level() : g.y(), bestZ);
    }

    private static BlockPos buildFiniteWaterLab(ServerWorld world, WaterDemoSource source, int ox, int oz) {
        int baseY = Math.max(source.ground(ox, oz).y() + 1, 90);
        // Clean flat fieldstone & stone-brick plaza (17 x 15) with pillars supporting down to terrain.
        for (int dz = -6; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            int x = ox + dx, z = oz + dz;
            boolean border = Math.abs(dx) == 8 || dz == -6 || dz == 8;
            BlockState floor = border ? Blocks.STONE_BRICKS.getDefaultState()
                : ((dx + dz) & 1) == 0 ? Blocks.SMOOTH_STONE.getDefaultState() : Wilderness.FIELDSTONE.getDefaultState();
            world.setBlockState(new BlockPos(x, baseY - 1, z), floor, Block.NOTIFY_LISTENERS);
            for (int y = baseY; y <= baseY + 6; y++) {
                world.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            for (int y = baseY - 2; y >= baseY - 14; y--) {
                BlockPos below = new BlockPos(x, y, z);
                if (world.getBlockState(below).isSolidBlock(world, below)) break;
                world.setBlockState(below, (border ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE).getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        // Corner lanterns
        for (int[] corner : new int[][]{{-8, -6}, {8, -6}, {-8, 8}, {8, 8}}) {
            world.setBlockState(new BlockPos(ox + corner[0], baseY, oz + corner[1]), Blocks.STONE_BRICK_WALL.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(new BlockPos(ox + corner[0], baseY + 1, oz + corner[1]), Blocks.LANTERN.getDefaultState(), Block.NOTIFY_LISTENERS);
        }

        // Welcome Sign + Stocked Supply Chest right next to spawn
        placeSign(world, new BlockPos(ox, baseY, oz - 5), Direction.SOUTH,
            "WATERWORKS LAB", "Finite Water", "Run /watershed", "or /watershed demo");
        BlockPos chestPos = new BlockPos(ox + 2, baseY, oz - 5);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH), Block.NOTIFY_ALL);
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            ItemStack[] kit = {
                new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.WATER_BUCKET),
                new ItemStack(Items.BUCKET, 8), new ItemStack(Items.GLASS_BOTTLE, 16),
                new ItemStack(Items.SPONGE, 8), new ItemStack(WatershedMod.SLUICE_GATE, 16),
                new ItemStack(Items.LEVER, 16), new ItemStack(Items.STONE_BRICKS, 64),
                new ItemStack(Items.REDSTONE, 32), new ItemStack(Items.IRON_HOE),
                new ItemStack(Items.WHEAT_SEEDS, 32), new ItemStack(WildFood.WILD_LEEK, 16),
                new ItemStack(WildFood.CLOUDBERRY, 16), new ItemStack(WildFood.BILBERRY, 16),
                new ItemStack(WildFood.GINGER_ROOT, 16), new ItemStack(WildPlant.OATS, 16),
                new ItemStack(Items.BONE_MEAL, 32), new ItemStack(Items.OAK_BOAT),
                new ItemStack(WildFauna.RIVER_TROUT_BUCKET), new ItemStack(Items.ICE, 16)
            };
            for (int i = 0; i < kit.length; i++) chest.setStack(i, kit[i]);
        }

        // Tank A (West): 2x2 Finite Water Tank (demonstrates no 2x2 infinite-water exploit)
        buildBasin(world, ox - 6, baseY, oz - 2, 2, 2);
        world.setBlockState(new BlockPos(ox - 6, baseY, oz - 2), FiniteWater.state(8), Block.NOTIFY_ALL);
        world.setBlockState(new BlockPos(ox - 5, baseY, oz - 1), FiniteWater.state(8), Block.NOTIFY_ALL);
        placeSign(world, new BlockPos(ox - 6, baseY + 1, oz - 3), Direction.SOUTH,
            "1. NO INFINITE 2x2", "2 buckets equalize", "to 4/8 each - never", "creates free water!");

        // Tank B (Center-West): Shallow 4-block Trough (exact 4/8 x 4 = 2 buckets for scoop & bottle test)
        buildBasin(world, ox - 6, baseY, oz + 3, 4, 1);
        for (int i = 0; i < 4; i++) {
            world.setBlockState(new BlockPos(ox - 6 + i, baseY, oz + 3), FiniteWater.state(4), Block.NOTIFY_ALL);
        }
        placeSign(world, new BlockPos(ox - 5, baseY + 1, oz + 2), Direction.SOUTH,
            "2. BUCKET & BOTTLE", "Shallow 4/8 trough:", "Bucket gathers 8/8", "Bottle sips 2/8");

        // Tank C (Center-East): Ice Melt & Sponge Tank
        buildBasin(world, ox + 2, baseY, oz - 2, 3, 2);
        for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 2; dz++) {
            BlockPos p = new BlockPos(ox + 2 + dx, baseY, oz - 2 + dz);
            world.setBlockState(p, dx == 0 ? Blocks.ICE.getDefaultState() : FiniteWater.state(8), Block.NOTIFY_ALL);
        }
        placeSign(world, new BlockPos(ox + 3, baseY + 1, oz - 3), Direction.SOUTH,
            "3. ICE & SPONGE", "Break ice -> flows!", "Use sponge -> water", "rushes back in.");

        // Tank D (East): Elevated Lock Tank + Lever-Controlled Hydraulic Sluice Gate -> Lower Catch Basin
        // Upper chamber (ox+2..ox+4, baseY+1..baseY+2, oz+3..oz+4)
        for (int dx = -1; dx <= 3; dx++) for (int dz = -1; dz <= 2; dz++) {
            world.setBlockState(new BlockPos(ox + 2 + dx, baseY, oz + 3 + dz), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        for (int dx = -1; dx <= 3; dx++) for (int dz = -1; dz <= 2; dz++) {
            boolean wall = dx == -1 || dx == 3 || dz == -1 || dz == 2;
            BlockPos p = new BlockPos(ox + 2 + dx, baseY + 1, oz + 3 + dz);
            world.setBlockState(p, wall ? Blocks.STONE_BRICKS.getDefaultState() : FiniteWater.state(8), Block.NOTIFY_ALL);
        }
        // Lower catch basin immediately south (oz+6..oz+7)
        buildBasin(world, ox + 2, baseY, oz + 6, 3, 1);
        // Sluice Gate embedded in south wall of upper chamber at (ox+3, baseY+1, oz+5)
        BlockPos lockGate = new BlockPos(ox + 3, baseY + 1, oz + 5);
        world.setBlockState(lockGate, WatershedMod.SLUICE_GATE.getDefaultState()
            .with(SluiceGateBlock.FACING, Direction.NORTH).with(SluiceGateBlock.OPEN, false), Block.NOTIFY_ALL);
        // Lever mounted on top of the gate lintel
        world.setBlockState(lockGate.up(), Blocks.LEVER.getDefaultState()
            .with(LeverBlock.FACE, BlockFace.FLOOR).with(LeverBlock.FACING, Direction.SOUTH).with(LeverBlock.POWERED, false), Block.NOTIFY_ALL);
        placeSign(world, new BlockPos(ox + 2, baseY + 2, oz + 5), Direction.SOUTH,
            "4. SLUICE LOCK", "Flip lever to open", "Hydraulic Sluice", "Gate -> water surges!");

        return new BlockPos(ox, baseY, oz);
    }

    private static BlockPos buildRiverDam(ServerWorld world, WaterDemoSource source, int targetX, int approxZ) {
        BlockPos center = findMainRiver(source, targetX);
        int cx = center.getX(), cz = center.getZ();
        var w = source.rivers().sample(cx, cz, source.ground(cx, cz).y());
        int level = w.level();
        int crest = level + 2;

        // Sweep north-south across the entire river channel + 3 blocks into each dry bank.
        int minZ = cz, maxZ = cz;
        while (minZ > cz - 24 && source.rivers().sample(cx, minZ, source.ground(cx, minZ).y()).wet()) minZ--;
        while (maxZ < cz + 24 && source.rivers().sample(cx, maxZ, source.ground(cx, maxZ).y()).wet()) maxZ++;
        minZ -= 2;
        maxZ += 2;

        // Build solid masonry dam wall across the channel with a 1-block spillway notch near the north end
        // and a closed Redstone Hydraulic Sluice Gate at the underwater breach slot in the center!
        BlockPos gatePos = new BlockPos(cx, level - 1, cz);
        for (int z = minZ; z <= maxZ; z++) {
            var colW = source.rivers().sample(cx, z, source.ground(cx, z).y());
            int floorY = colW.wet() ? colW.bed() : source.ground(cx, z).y() - 2;
            int topY = (z == minZ + 3) ? crest - 1 : crest; // Spillway notch
            for (int y = floorY; y <= topY; y++) {
                BlockPos p = new BlockPos(cx, y, z);
                BlockState mat = (y == topY) ? Wilderness.DOLOMITE.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState();
                world.setBlockState(p, mat, Block.NOTIFY_ALL);
                WatershedMod.onBlockChanged(world, p, Blocks.WATER.getDefaultState(), mat);
            }
            // Clear above dam walkway
            for (int y = topY + 1; y <= topY + 4; y++) {
                world.setBlockState(new BlockPos(cx, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        // Embed closed Sluice Gate in the dam underwater slot with a redstone column up to a walkway lever!
        world.setBlockState(gatePos, WatershedMod.SLUICE_GATE.getDefaultState()
            .with(SluiceGateBlock.FACING, Direction.EAST).with(SluiceGateBlock.OPEN, false), Block.NOTIFY_ALL);
        // Place a redstone lever directly above on the dam wall (and redstone dust/torch link if needed: gate is at level-1, crest is level+2)
        // Put a second stacked sluice gate at level so flipping one lever directly on level+1 powers it cleanly,
        // or place the lever on the side pier directly adjacent to gatePos! Even cleaner: put the underwater sluice at level-1
        // and a redstone lever right on top of the stone block at (cx, level, cz) which strongly powers the block beneath -> powers gatePos!
        world.setBlockState(new BlockPos(cx, level + 1, cz), Blocks.REDSTONE_LAMP.getDefaultState(), Block.NOTIFY_ALL);
        BlockPos leverPos = new BlockPos(cx, crest + 1, cz);
        // Redstone dust/lamp stack? No — simpler & 100% reliable: place the sluice gate at `level` (surface waterline) AND `level - 1`,
        // with a lever on `(cx, level + 1, cz)` (a recessed control bay on the downstream face!) directly touching the gate!
        BlockPos upperGate = new BlockPos(cx, level, cz);
        world.setBlockState(upperGate, WatershedMod.SLUICE_GATE.getDefaultState()
            .with(SluiceGateBlock.FACING, Direction.EAST).with(SluiceGateBlock.OPEN, false), Block.NOTIFY_ALL);
        world.setBlockState(new BlockPos(cx + 1, level, cz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx + 1, level - 1, cz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, level + 1, cz), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_ALL);
        // Control walkway jutting 1 block downstream at level+1
        world.setBlockState(new BlockPos(cx + 1, level + 1, cz), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx + 1, level + 2, cz), Blocks.LEVER.getDefaultState()
            .with(LeverBlock.FACE, BlockFace.FLOOR).with(LeverBlock.FACING, Direction.WEST).with(LeverBlock.POWERED, false), Block.NOTIFY_ALL);
        // Also place a direct lever on top of crest at (cx, crest+1, cz)? Better: put the lever right on top of (cx, level+1, cz) -> wait, crest is level+2, so make the control bay at `level + 1` open-top!
        world.setBlockState(new BlockPos(cx, crest, cz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, level + 1, cz), Blocks.LEVER.getDefaultState()
            .with(LeverBlock.FACE, BlockFace.FLOOR).with(LeverBlock.FACING, Direction.EAST).with(LeverBlock.POWERED, false), Block.NOTIFY_ALL);
        WatershedMod.onBlockChanged(world, upperGate, Blocks.WATER.getDefaultState(), world.getBlockState(upperGate));

        BlockPos viewPos = new BlockPos(cx, crest + 1, maxZ - 1);
        placeSign(world, new BlockPos(cx, crest + 1, cz + 2), Direction.EAST,
            "LIVE RIVER DAM", "Impounds upstream", "Flip lever to open", "sluice & breach!");
        return viewPos;
    }

    private static BlockPos[] buildAqueductAndFarm(ServerWorld world, WaterDemoSource source, int intakeX, int approxZ) {
        BlockPos river = findMainRiver(source, intakeX);
        int rx = river.getX(), rz = river.getZ();
        var w = source.rivers().sample(rx, rz, source.ground(rx, rz).y());
        int waterY = w.level();
        int aqFloor = waterY - 1;
        int aqRim = waterY;

        // Walk south from the river centerline to the southern bank, then build a Roman arched stone aqueduct
        // across the deep southern gorge (z up to rz + 56)!
        int bankZ = rz;
        while (bankZ < rz + 20 && source.rivers().sample(rx, bankZ, source.ground(rx, bankZ).y()).wet()) bankZ++;
        int endZ = Math.max(bankZ + 38, 56);

        // Build arched aqueduct from bankZ to endZ
        for (int z = bankZ; z <= endZ; z++) {
            // Solid floor at aqFloor - 1
            BlockPos bedPos = new BlockPos(rx, aqFloor - 1, z);
            world.setBlockState(bedPos, Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            // Left and right retaining walls at rx - 1 and rx + 1 (height aqFloor .. aqRim)
            for (int side : new int[]{-1, 1}) {
                world.setBlockState(new BlockPos(rx + side, aqFloor - 1, z), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
                for (int y = aqFloor; y <= aqRim; y++) {
                    BlockPos wallPos = new BlockPos(rx + side, y, z);
                    world.setBlockState(wallPos, (y == aqRim ? Wilderness.DOLOMITE : Blocks.STONE_BRICKS).getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
            // Open channel space at rx, aqFloor..aqRim+3
            for (int y = aqFloor; y <= aqRim + 3; y++) {
                BlockPos chan = new BlockPos(rx, y, z);
                world.setBlockState(chan, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            // Roman stone arch piers every 6 blocks down to valley floor
            int phase = Math.floorMod(z - bankZ, 6);
            if (phase == 0) {
                for (int side : new int[]{-1, 0, 1}) {
                    for (int y = aqFloor - 2; y >= aqFloor - 24; y--) {
                        BlockPos pier = new BlockPos(rx + side, y, z);
                        if (world.getBlockState(pier).isSolidBlock(world, pier)) break;
                        world.setBlockState(pier, Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            } else if (phase == 1 || phase == 5) {
                // Arch corbels
                for (int side : new int[]{-1, 0, 1}) {
                    world.setBlockState(new BlockPos(rx + side, aqFloor - 2, z), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
            // Register conduit column with Watershed
            WatershedMod.onBlockChanged(world, new BlockPos(rx, aqFloor, z), Blocks.STONE.getDefaultState(), Blocks.AIR.getDefaultState());
        }

        // Open intake Sluice Gate at the river mouth of the aqueduct (bankZ) with a lever directly powering it!
        BlockPos intakeGate = new BlockPos(rx, aqFloor, bankZ);
        world.setBlockState(intakeGate, WatershedMod.SLUICE_GATE.getDefaultState()
            .with(SluiceGateBlock.FACING, Direction.NORTH)
            .with(SluiceGateBlock.OPEN, true)
            .with(SluiceGateBlock.POWERED, true)
            .with(SluiceGateBlock.WATERLOGGED, true), Block.NOTIFY_ALL);
        // Place lever directly on top of the eastern retaining wall block adjacent to intakeGate so it directly powers it.
        world.setBlockState(new BlockPos(rx + 1, aqFloor, bankZ), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(rx + 1, aqFloor + 1, bankZ), Blocks.LEVER.getDefaultState()
            .with(LeverBlock.FACE, BlockFace.FLOOR).with(LeverBlock.FACING, Direction.SOUTH).with(LeverBlock.POWERED, true), Block.NOTIFY_ALL);
        // Also ensure aqRim == aqFloor at intakeGate so the single gate seals 100% of the aqueduct channel when closed.
        world.setBlockState(new BlockPos(rx, aqFloor + 1, bankZ), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        // Sidewalk & sign at intake overlooking the arched valley crossing
        for (int z = bankZ - 1; z <= bankZ + 4; z++) {
            world.setBlockState(new BlockPos(rx + 2, aqRim, z), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(new BlockPos(rx + 3, aqRim, z), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            for (int y = aqRim + 1; y <= aqRim + 4; y++) {
                world.setBlockState(new BlockPos(rx + 2, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(new BlockPos(rx + 3, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        placeSign(world, new BlockPos(rx + 2, aqRim + 1, bankZ + 1), Direction.NORTH,
            "STONE AQUEDUCT", "Carries head over", "the deep valley!", "Flip lever to close.");

        // Station 4: Terraced Irrigated Farm right at the aqueduct spout (endZ + 1 .. endZ + 12)
        int farmY = aqFloor - 2; // Sunken catch ditch + terraced farmland directly beneath spout!
        int fz0 = endZ + 1;
        // Build flat terraced farm deck
        for (int dz = 0; dz <= 12; dz++) for (int dx = -8; dx <= 8; dx++) {
            int x = rx + dx, z = fz0 + dz;
            world.setBlockState(new BlockPos(x, farmY - 1, z), Blocks.DIRT.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(new BlockPos(x, farmY, z), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
            for (int y = farmY + 1; y <= farmY + 6; y++) {
                world.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            for (int y = farmY - 2; y >= farmY - 12; y--) {
                BlockPos below = new BlockPos(x, y, z);
                if (world.getBlockState(below).isSolidBlock(world, below)) break;
                world.setBlockState(below, Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        // Sunken stone irrigation ditch (dy = -1 below farmland!) receiving water straight from the aqueduct spout
        for (int dz = 0; dz <= 9; dz++) {
            BlockPos ditch = new BlockPos(rx, farmY - 1, fz0 + dz);
            world.setBlockState(ditch.down(), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(ditch, FiniteWater.state(8), Block.NOTIFY_ALL);
            world.setBlockState(ditch.up(), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            // Stone side curb on outer end
            if (dz == 9) world.setBlockState(ditch.south(), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        // Keep aqueduct end open as a pouring spout into the sunken farm ditch
        world.setBlockState(new BlockPos(rx, aqFloor, endZ), FiniteWater.state(8), Block.NOTIFY_ALL);

        // Plot A (West & East of sunken aqueduct ditch): Sustained 7/7 moist farmland with vanilla & wild crops!
        BlockState[] crops = {
            Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, 5),
            Blocks.CARROTS.getDefaultState().with(CropBlock.AGE, 5),
            WildPlant.WILD_LEEK.getDefaultState(),
            WildPlant.WILD_GINGER.getDefaultState(),
            WildPlant.OATS.getDefaultState(),
            WildBerryBush.CLOUDBERRY_BUSH.getDefaultState().with(WildBerryBush.AGE, 3),
            WildBerryBush.BILBERRY_BUSH.getDefaultState().with(WildBerryBush.AGE, 3)
        };
        for (int dz = 1; dz <= 8; dz++) {
            for (int dx : new int[]{-4, -3, -2, -1, 1, 2}) {
                BlockPos soil = new BlockPos(rx + dx, farmY, fz0 + dz);
                world.setBlockState(soil, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7), Block.NOTIFY_LISTENERS);
                world.setBlockState(soil.up(), crops[Math.floorMod(dx + dz, crops.length)], Block.NOTIFY_LISTENERS);
            }
        }

        // Plot B (Far East, rx+5..rx+7): Isolated shallow finite pond (3/8 units) + farmland + rainwater cauldrons
        BlockPos pond = new BlockPos(rx + 6, farmY, fz0 + 4);
        world.setBlockState(pond.down(), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(pond, FiniteWater.state(3), Block.NOTIFY_ALL);
        for (int dz = 2; dz <= 6; dz++) for (int dx = 5; dx <= 7; dx++) {
            if (dx == 6 && dz == 4) continue;
            BlockPos soil = new BlockPos(rx + dx, farmY, fz0 + dz);
            world.setBlockState(soil, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 5), Block.NOTIFY_LISTENERS);
            world.setBlockState(soil.up(), Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, 2), Block.NOTIFY_LISTENERS);
        }
        // Rainwater catchment cauldrons
        for (int i = 0; i < 3; i++) {
            world.setBlockState(new BlockPos(rx + 5 + i, farmY + 1, fz0 + 9),
                Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, i + 1), Block.NOTIFY_LISTENERS);
        }

        placeSign(world, new BlockPos(rx - 2, farmY + 1, fz0 + 10), Direction.NORTH,
            "AQUEDUCT FARM", "Sunken dy=-1 ditch", "Sustained 7/7 wet", "Try /watershed!");
        placeSign(world, new BlockPos(rx + 6, farmY + 1, fz0 + 10), Direction.NORTH,
            "ISOLATED POND", "3/8 shallow basin", "Drinks finite water", "Rain refills pots!");

        return new BlockPos[]{
            new BlockPos(rx + 2, aqRim + 1, bankZ + 2),
            new BlockPos(rx, farmY + 1, fz0 + 11)
        };
    }

    private static BlockPos buildExcavatedCanal(ServerWorld world, WaterDemoSource source, int canalX, int approxZ) {
        BlockPos river = findMainRiver(source, canalX);
        int rx = river.getX(), rz = river.getZ();
        var w = source.rivers().sample(rx, rz, source.ground(rx, rz).y());
        int waterY = w.level();
        int floorY = waterY - 1;

        int bankZ = rz;
        while (bankZ > rz - 20 && source.rivers().sample(rx, bankZ, source.ground(rx, bankZ).y()).wet()) bankZ--;

        // Cut a 28-block-long surface canal heading north from the river bank toward the lowered northern basin!
        int endZ = bankZ - 26;
        for (int z = bankZ; z >= endZ; z--) {
            int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, rx, z);
            int localFloor = Math.min(floorY, source.ground(rx, z).y() - 1);
            world.setBlockState(new BlockPos(rx, localFloor - 1, z), Blocks.COBBLESTONE.getDefaultState(), Block.NOTIFY_LISTENERS);
            for (int y = localFloor; y <= Math.max(top + 2, waterY + 2); y++) {
                BlockPos p = new BlockPos(rx, y, z);
                BlockState old = world.getBlockState(p);
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                if (y == localFloor) WatershedMod.onBlockChanged(world, p, old.isAir() ? Blocks.DIRT.getDefaultState() : old, Blocks.AIR.getDefaultState());
            }
        }
        // Place open headgate Sluice Gate with lever directly powering it at bankZ - 1
        BlockPos headGate = new BlockPos(rx, floorY, bankZ - 1);
        world.setBlockState(headGate, WatershedMod.SLUICE_GATE.getDefaultState()
            .with(SluiceGateBlock.FACING, Direction.SOUTH)
            .with(SluiceGateBlock.OPEN, true)
            .with(SluiceGateBlock.POWERED, true)
            .with(SluiceGateBlock.WATERLOGGED, true), Block.NOTIFY_ALL);
        world.setBlockState(new BlockPos(rx + 1, floorY, bankZ - 1), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(rx + 1, floorY + 1, bankZ - 1), Blocks.LEVER.getDefaultState()
            .with(LeverBlock.FACE, BlockFace.FLOOR).with(LeverBlock.FACING, Direction.WEST).with(LeverBlock.POWERED, true), Block.NOTIFY_ALL);
        placeSign(world, new BlockPos(rx + 2, world.getTopY(Heightmap.Type.WORLD_SURFACE, rx + 2, bankZ - 2), bankZ - 2), Direction.SOUTH,
            "EXCAVATED CANAL", "Cut from river bank", "Flip lever to close", "headgate & drain!");
        int standY = world.getTopY(Heightmap.Type.WORLD_SURFACE, rx + 2, bankZ - 4);
        return new BlockPos(rx + 2, standY, bankZ - 4);
    }

    private static BlockPos buildCoastalEstuary(ServerWorld world, WaterDemoSource source) {
        int coastX = 186;
        while (coastX < 240 && source.ground(coastX, 0).y() > RiverNetwork.SEA + 1) coastX++;
        int z = 0;
        world.getChunk(coastX >> 4, z >> 4);
        int pierY = RiverNetwork.SEA + 1;
        for (int dx = -4; dx <= 6; dx++) for (int dz = -2; dz <= 2; dz++) {
            BlockPos deck = new BlockPos(coastX + dx, pierY, z + dz);
            world.setBlockState(deck, Blocks.OAK_PLANKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            for (int y = pierY + 1; y <= pierY + 4; y++) {
                world.setBlockState(new BlockPos(coastX + dx, y, z + dz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            if ((dx == -4 || dx == 1 || dx == 6) && (dz == -2 || dz == 2)) {
                for (int y = pierY - 1; y >= RiverNetwork.SEA - 6; y--) {
                    BlockPos post = new BlockPos(coastX + dx, y, z + dz);
                    if (world.getBlockState(post).isSolidBlock(world, post)) break;
                    world.setBlockState(post, Blocks.OAK_LOG.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
        }
        placeSign(world, new BlockPos(coastX + 2, pierY + 1, z - 2), Direction.SOUTH,
            "COASTAL ESTUARY", "Ocean Y<=62 acts as", "infinite reservoir.", "Launch boat here!");
        BlockPos boatChest = new BlockPos(coastX, pierY + 1, z - 2);
        world.setBlockState(boatChest, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH), Block.NOTIFY_ALL);
        if (world.getBlockEntity(boatChest) instanceof ChestBlockEntity chest) {
            chest.setStack(0, new ItemStack(Items.OAK_BOAT));
            chest.setStack(1, new ItemStack(Items.BUCKET, 4));
            chest.setStack(2, new ItemStack(WildFauna.RIVER_TROUT_BUCKET));
        }
        return new BlockPos(coastX, pierY + 1, z);
    }

    private static void buildBasin(ServerWorld world, int x0, int y, int z0, int w, int d) {
        for (int dx = -1; dx <= w; dx++) for (int dz = -1; dz <= d; dz++) {
            boolean rim = dx == -1 || dx == w || dz == -1 || dz == d;
            BlockPos p = new BlockPos(x0 + dx, y, z0 + dz);
            world.setBlockState(p.down(), Blocks.STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            world.setBlockState(p, rim ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
    }

    private static void placeSign(ServerWorld world, BlockPos pos, Direction facing, String l0, String l1, String l2, String l3) {
        int rot = switch (facing) {
            case SOUTH -> 0;
            case WEST -> 4;
            case NORTH -> 8;
            default -> 12;
        };
        world.setBlockState(pos, Blocks.OAK_SIGN.getDefaultState().with(SignBlock.ROTATION, rot), Block.NOTIFY_ALL);
        if (world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText text = new SignText()
                .withMessage(0, Text.literal(l0))
                .withMessage(1, Text.literal(l1))
                .withMessage(2, Text.literal(l2))
                .withMessage(3, Text.literal(l3));
            sign.setText(text, true);
            sign.setWaxed(true);
            sign.markDirty();
        }
    }

    private static void sendMenu(ServerPlayerEntity player, DemoState state) {
        player.sendMessage(buildMenuText(state), false);
    }

    private static MutableText buildMenuText(DemoState state) {
        MutableText text = Text.literal("McMax 2 · Waterworks Proving Ground\n").formatted(Formatting.GOLD)
            .append(Text.literal("Click a station to teleport (or run /watershed anywhere):\n").formatted(Formatting.GRAY));
        for (String id : state.stations.keySet()) {
            text.append(Text.literal("[" + stationLabel(id) + "]").styled(style -> style
                .withColor(Formatting.GREEN).withUnderline(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/watershed demo " + id))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("/watershed demo " + id)))))
                .append(Text.literal("  "));
        }
        return text;
    }

    private static String stationLabel(String id) {
        return switch (id) {
            case "lab" -> "1. Finite Lab";
            case "dam" -> "2. River Dam";
            case "aqueduct" -> "3. Aqueduct";
            case "farm" -> "4. Irrigated Farm";
            case "canal" -> "5. Surface Canal";
            case "coast" -> "6. Coastal Estuary";
            default -> id;
        };
    }
}
