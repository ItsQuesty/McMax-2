package dev.mcmax.wilds;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.block.*;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * Freshwater, marine, abyssal bioluminescent, and volcanic geological blocks:
 * - Freshwater: river_pondweed, duckweed
 * - Marine & Abyssal: sea_anemone, luminous_sea_fan, abyssal_tube_worm, abyssal_kelp
 * - Geological: hydrothermal_vent (black smoker), volcanic_fumarole, salt_crust, volcanic_ash
 */
public final class MarineBlocks {
    /** Submerged aquatic flora that thrives underwater on stone, basalt, deepslate, sand, gravel, mud, or clay. */
    public static final class AquaticFloraBlock extends SeagrassBlock {
        public AquaticFloraBlock(AbstractBlock.Settings settings) {
            super(settings);
        }

        @Override protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
            return super.canPlantOnTop(floor, world, pos)
                || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CLAY)
                || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.SANDSTONE)
                || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.ANDESITE) || floor.isOf(Blocks.TUFF)
                || floor.isOf(Blocks.DEEPSLATE) || floor.isOf(Blocks.BASALT) || floor.isOf(Blocks.BLACKSTONE)
                || floor.isOf(Blocks.MAGMA_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.OBSIDIAN)
                || floor.isOf(Wilderness.FIELDSTONE) || floor.isOf(SALT_CRUST) || floor.isOf(VOLCANIC_ASH);
        }

        @Override public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
            for (int i = 0; i < 4; i++) {
                BlockPos next = pos.add(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
                if (world.getBlockState(next).isOf(Blocks.WATER) && getDefaultState().canPlaceAt(world, next)) {
                    world.setBlockState(next, getDefaultState(), Block.NOTIFY_LISTENERS);
                    return;
                }
            }
        }
    }

    /** Delicate floating freshwater duckweed carpet on calm lakes, oxbows, marshes, and slow river bends. */
    public static final class DuckweedBlock extends LilyPadBlock {
        private static final VoxelShape SHAPE = Block.createCuboidShape(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);

        public DuckweedBlock(AbstractBlock.Settings settings) {
            super(settings);
        }

        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
            return SHAPE;
        }
    }

    /** Deep-sea hydrothermal black smoker chimney emitting warm rising mineral plumes and bubble columns. */
    public static final class HydrothermalVentBlock extends Block implements Waterloggable {
        public static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;
        private static final VoxelShape SHAPE = Block.createCuboidShape(2.0, 0.0, 2.0, 14.0, 15.0, 14.0);
        private static long lastVentSoundTick = Long.MIN_VALUE;

        public HydrothermalVentBlock(AbstractBlock.Settings settings) {
            super(settings);
            setDefaultState(getStateManager().getDefaultState().with(WATERLOGGED, true));
        }

        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            builder.add(WATERLOGGED);
        }

        @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
            FluidState fluid = ctx.getWorld().getFluidState(ctx.getBlockPos());
            return getDefaultState().with(WATERLOGGED, fluid.getFluid() == Fluids.WATER);
        }

        @Override protected FluidState getFluidState(BlockState state) {
            return state.get(WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state);
        }

        @Override protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                                 WorldAccess world, BlockPos pos, BlockPos neighborPos) {
            if (state.get(WATERLOGGED)) {
                world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
            }
            return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
        }

        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
            return SHAPE;
        }

        @Override public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.22;
            double y = pos.getY() + 0.98;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.22;
            if (world.getFluidState(pos.up()).getFluid() == Fluids.WATER || state.get(WATERLOGGED)) {
                world.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 0.0, 0.065, 0.0);
                world.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, y + 0.1, z, 0.0, 0.16, 0.0);
                if (random.nextInt(3) == 0) {
                    world.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.15, z, 0.0, 0.09, 0.0);
                }
                if (random.nextInt(5) == 0) {
                    world.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.04, 0.0);
                }
            } else {
                world.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 0.0, 0.07, 0.0);
            }
            long now = world.getTime();
            if (random.nextInt(90) == 0 && Math.abs(now - lastVentSoundTick) >= 55) {
                lastVentSoundTick = now;
                world.playSound(x, y, z, WildSounds.HYDROTHERMAL_RUMBLE, SoundCategory.BLOCKS,
                    0.34f, 0.85f + random.nextFloat() * 0.25f, false);
            }
        }
    }

    /** Surface volcanic geothermal fumarole venting sulfurous steam, ash, and embers across calderas and lava fields. */
    public static final class VolcanicFumaroleBlock extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(1.5, 0.0, 1.5, 14.5, 11.0, 14.5);
        private static long lastFumaroleSoundTick = Long.MIN_VALUE;

        public VolcanicFumaroleBlock(AbstractBlock.Settings settings) {
            super(settings);
        }

        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
            return SHAPE;
        }

        @Override public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.24;
            double y = pos.getY() + 0.72;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.24;
            world.addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y, z, 0.0, 0.08, 0.0);
            if (random.nextInt(2) == 0) {
                world.addParticle(ParticleTypes.ASH, x + (random.nextDouble() - 0.5) * 0.5, y + 0.3,
                    z + (random.nextDouble() - 0.5) * 0.5, 0.0, 0.03, 0.0);
            }
            if (random.nextInt(6) == 0) {
                world.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.08, 0.0);
            }
            long now = world.getTime();
            if (random.nextInt(80) == 0 && Math.abs(now - lastFumaroleSoundTick) >= 65) {
                lastFumaroleSoundTick = now;
                world.playSound(x, y, z, SoundEvents.BLOCK_LAVA_POP, SoundCategory.BLOCKS,
                    0.26f, 0.72f + random.nextFloat() * 0.22f, false);
            }
        }
    }

    // Freshwater flora
    public static final AquaticFloraBlock RIVER_PONDWEED = registerAquatic("river_pondweed", 0);
    public static final AquaticFloraBlock RIVER_MOSS_MAT = registerAquatic("river_moss_mat", 0);
    public static final DuckweedBlock DUCKWEED = Registry.register(
        Registries.BLOCK, Identifier.of("mcmax2", "duckweed"),
        new DuckweedBlock(AbstractBlock.Settings.copy(Blocks.LILY_PAD).sounds(BlockSoundGroup.LILY_PAD))
    );
    public static final Item DUCKWEED_ITEM = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "duckweed"),
        new PlaceableOnWaterItem(DUCKWEED, new Item.Settings())
    );
    public static final WaterLotusBlock WATER_HYACINTH = Registry.register(
        Registries.BLOCK, Identifier.of("mcmax2", "water_hyacinth"),
        new WaterLotusBlock(AbstractBlock.Settings.copy(Blocks.LILY_PAD).sounds(BlockSoundGroup.LILY_PAD))
    );
    public static final Item WATER_HYACINTH_ITEM = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "water_hyacinth"),
        new PlaceableOnWaterItem(WATER_HYACINTH, new Item.Settings())
    );

    // Marine & Abyssal bioluminescent flora
    public static final AquaticFloraBlock SEA_ANEMONE = registerAquatic("sea_anemone", 4);
    public static final AquaticFloraBlock RED_KELP = registerAquatic("red_kelp", 0);
    public static final AquaticFloraBlock STARFISH_CLUSTER = registerAquatic("starfish_cluster", 2);
    public static final AquaticFloraBlock BRAIN_SPONGE = registerAquatic("brain_sponge", 3);
    public static final AquaticFloraBlock GLOWING_SEA_PEN = registerAquatic("glowing_sea_pen", 9);
    public static final AquaticFloraBlock LUMINOUS_SEA_FAN = registerAquatic("luminous_sea_fan", 10);
    public static final AquaticFloraBlock ABYSSAL_TUBE_WORM = registerAquatic("abyssal_tube_worm", 7);
    public static final AquaticFloraBlock ABYSSAL_KELP = registerAquatic("abyssal_kelp", 9);

    // Geological & volcanic blocks
    public static final HydrothermalVentBlock HYDROTHERMAL_VENT = registerBlock("hydrothermal_vent",
        new HydrothermalVentBlock(AbstractBlock.Settings.copy(Blocks.BASALT).nonOpaque().luminance(s -> 7).strength(2.4f, 6.0f)));
    public static final VolcanicFumaroleBlock VOLCANIC_FUMAROLE = registerBlock("volcanic_fumarole",
        new VolcanicFumaroleBlock(AbstractBlock.Settings.copy(Blocks.BASALT).nonOpaque().luminance(s -> 6).strength(2.2f, 6.0f)));
    public static final Block SALT_CRUST = registerBlock("salt_crust",
        new Block(AbstractBlock.Settings.copy(Blocks.CALCITE).sounds(BlockSoundGroup.CALCITE).strength(1.0f)));
    public static final Block VOLCANIC_ASH = registerBlock("volcanic_ash",
        new Block(AbstractBlock.Settings.copy(Blocks.SOUL_SOIL).sounds(BlockSoundGroup.SOUL_SAND).strength(0.65f)));

    public static final List<Block> AQUATIC_FLORA = List.of(
        RIVER_PONDWEED, RIVER_MOSS_MAT, SEA_ANEMONE, RED_KELP, STARFISH_CLUSTER,
        BRAIN_SPONGE, GLOWING_SEA_PEN, LUMINOUS_SEA_FAN, ABYSSAL_TUBE_WORM, ABYSSAL_KELP
    );
    public static final List<Block> CUTOUT = List.of(
        RIVER_PONDWEED, RIVER_MOSS_MAT, DUCKWEED, WATER_HYACINTH,
        SEA_ANEMONE, RED_KELP, STARFISH_CLUSTER, BRAIN_SPONGE, GLOWING_SEA_PEN,
        LUMINOUS_SEA_FAN, ABYSSAL_TUBE_WORM, ABYSSAL_KELP,
        HYDROTHERMAL_VENT, VOLCANIC_FUMAROLE
    );

    private static AquaticFloraBlock registerAquatic(String name, int light) {
        Identifier id = Identifier.of("mcmax2", name);
        var block = Registry.register(Registries.BLOCK, id,
            new AquaticFloraBlock(AbstractBlock.Settings.copy(Blocks.SEAGRASS).luminance(s -> light)));
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    private static <T extends Block> T registerBlock(String name, T block) {
        Identifier id = Identifier.of("mcmax2", name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(group -> {
            AQUATIC_FLORA.forEach(group::add);
            group.add(DUCKWEED_ITEM);
            group.add(WATER_HYACINTH_ITEM);
            group.add(HYDROTHERMAL_VENT);
            group.add(VOLCANIC_FUMAROLE);
            group.add(SALT_CRUST);
            group.add(VOLCANIC_ASH);
        });
        AQUATIC_FLORA.forEach(b -> CompostingChanceRegistry.INSTANCE.add(b, 0.50f));
        CompostingChanceRegistry.INSTANCE.add(DUCKWEED_ITEM, 0.50f);
        CompostingChanceRegistry.INSTANCE.add(WATER_HYACINTH_ITEM, 0.65f);
    }

    private MarineBlocks() {}
}
