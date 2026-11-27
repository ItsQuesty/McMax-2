package dev.mcmax.water;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.event.GameEvent;

/**
 * Redstone- and hand-operated hydraulic sluice gate for dams, aqueducts, locks, and irrigation ditches.
 * Closed: solid waterproof barrier that seals dams and blocks canal/aqueduct intakes.
 * Open: passable open frame allowing finite water, canals, aqueducts, and dam spillways to flow straight through.
 */
public final class SluiceGateBlock extends Block implements Waterloggable {
    public static final MapCodec<SluiceGateBlock> CODEC = createCodec(SluiceGateBlock::new);
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = Properties.OPEN;
    public static final BooleanProperty POWERED = Properties.POWERED;
    public static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;

    // Open frame keeps flush 16-deep stone piers, header lintel, raised gate leaf, and sill with an open channel archway.
    private static final VoxelShape OPEN_NS = VoxelShapes.union(
        createCuboidShape(0, 0, 0, 2, 16, 16),
        createCuboidShape(14, 0, 0, 16, 16, 16),
        createCuboidShape(2, 13, 0, 14, 16, 16),
        createCuboidShape(2, 0, 0, 14, 1, 16)
    );
    private static final VoxelShape OPEN_EW = VoxelShapes.union(
        createCuboidShape(0, 0, 0, 16, 16, 2),
        createCuboidShape(0, 0, 14, 16, 16, 16),
        createCuboidShape(0, 13, 2, 16, 16, 14),
        createCuboidShape(0, 0, 2, 16, 1, 14)
    );

    public SluiceGateBlock(AbstractBlock.Settings settings) {
        super(settings);
        setDefaultState(stateManager.getDefaultState()
            .with(FACING, Direction.NORTH)
            .with(OPEN, false)
            .with(POWERED, false)
            .with(WATERLOGGED, false));
    }

    @Override protected MapCodec<SluiceGateBlock> getCodec() { return CODEC; }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, POWERED, WATERLOGGED);
    }

    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        World world = ctx.getWorld();
        BlockPos pos = ctx.getBlockPos();
        boolean powered = world.isReceivingRedstonePower(pos);
        boolean wet = world.getFluidState(pos).getFluid() == Fluids.WATER || hasAdjacentWater(world, pos);
        Direction facing = chooseChannelFacing(world, pos, ctx.getHorizontalPlayerFacing());
        return getDefaultState()
            .with(FACING, facing)
            .with(OPEN, powered)
            .with(POWERED, powered)
            .with(WATERLOGGED, powered && wet);
    }

    /** Automatically aligns stone piers into opposing channel banks or matches adjacent spillway gates. */
    private static Direction chooseChannelFacing(World world, BlockPos pos, Direction playerFacing) {
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockState neighbor = world.getBlockState(pos.offset(d));
            if (neighbor.getBlock() instanceof SluiceGateBlock) {
                return neighbor.get(FACING);
            }
        }
        BlockState below = world.getBlockState(pos.down());
        if (below.getBlock() instanceof SluiceGateBlock) {
            return below.get(FACING);
        }
        boolean westWall = isRetainingBank(world, pos.west());
        boolean eastWall = isRetainingBank(world, pos.east());
        boolean northWall = isRetainingBank(world, pos.north());
        boolean southWall = isRetainingBank(world, pos.south());
        if (westWall && eastWall && !(northWall && southWall)) {
            return playerFacing.getAxis() == Direction.Axis.Z ? playerFacing : Direction.NORTH;
        }
        if (northWall && southWall && !(westWall && eastWall)) {
            return playerFacing.getAxis() == Direction.Axis.X ? playerFacing : Direction.EAST;
        }
        return playerFacing;
    }

    private static boolean isRetainingBank(World world, BlockPos pos) {
        BlockState s = world.getBlockState(pos);
        return !s.isAir() && !s.isOf(Blocks.WATER) && !(s.getBlock() instanceof SluiceGateBlock) && s.isSolidBlock(world, pos);
    }

    private static boolean hasAdjacentWater(WorldAccess world, BlockPos pos) {
        if (world.getFluidState(pos).isIn(FluidTags.WATER) || world.getFluidState(pos.up()).isIn(FluidTags.WATER)) return true;
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockPos n = pos.offset(d);
            BlockState bs = world.getBlockState(n);
            if (bs.isOf(Blocks.WATER) && FiniteWater.units(bs) >= 2) return true;
            if (!bs.isOf(Blocks.WATER) && world.getFluidState(n).isIn(FluidTags.WATER)) return true;
        }
        return false;
    }

    @Override public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
        tooltip.add(Text.literal("Seals dams, canals, and aqueducts when closed").formatted(Formatting.GRAY));
        tooltip.add(Text.literal("Right-click or power with Redstone to open").formatted(Formatting.DARK_GRAY));
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        if (!state.get(OPEN)) return VoxelShapes.fullCube();
        return state.get(FACING).getAxis() == Direction.Axis.Z ? OPEN_NS : OPEN_EW;
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(OPEN) ? VoxelShapes.empty() : VoxelShapes.fullCube();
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

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        boolean nextOpen = !state.get(OPEN);
        boolean nextWaterlogged = nextOpen && (state.get(WATERLOGGED) || hasAdjacentWater(world, pos));
        BlockState updated = state.with(OPEN, nextOpen).with(WATERLOGGED, nextWaterlogged);
        world.setBlockState(pos, updated, Block.NOTIFY_ALL);
        world.playSound(player, pos, nextOpen ? SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN : SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,
            SoundCategory.BLOCKS, 0.9f, nextOpen ? 0.92f : 0.78f);
        world.emitGameEvent(player, nextOpen ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        if (world instanceof ServerWorld sw) {
            var rt = WatershedMod.runtime(sw);
            if (rt != null) {
                rt.wakeAdjacentWater(pos);
                rt.queueEdit(pos, nextOpen);
                if (nextOpen) Irrigation.pulseSluiceIrrigation(sw, pos);
                player.sendMessage(rt.describeSluiceToggle(pos, nextOpen, nextWaterlogged), true);
            } else {
                player.sendMessage(Text.literal(nextOpen ? "Sluice Gate: OPEN" : "Sluice Gate: CLOSED")
                    .formatted(nextOpen ? Formatting.AQUA : Formatting.GOLD), true);
            }
        }
        return ActionResult.success(world.isClient);
    }

    @Override protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean notify) {
        if (world.isClient) return;
        boolean powered = world.isReceivingRedstonePower(pos);
        if (powered != state.get(POWERED)) {
            boolean nextWaterlogged = powered && (state.get(WATERLOGGED) || hasAdjacentWater(world, pos));
            BlockState updated = state.with(POWERED, powered).with(OPEN, powered)
                .with(WATERLOGGED, nextWaterlogged);
            world.setBlockState(pos, updated, Block.NOTIFY_LISTENERS);
            world.playSound(null, pos, powered ? SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN : SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,
                SoundCategory.BLOCKS, 0.85f, powered ? 0.95f : 0.8f);
            world.emitGameEvent(null, powered ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
            if (world instanceof ServerWorld sw) {
                var rt = WatershedMod.runtime(sw);
                if (rt != null) {
                    rt.wakeAdjacentWater(pos);
                    rt.queueEdit(pos, powered);
                    if (powered) Irrigation.pulseSluiceIrrigation(sw, pos);
                }
            }
        }
    }
}
