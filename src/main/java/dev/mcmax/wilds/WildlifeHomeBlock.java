package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import dev.mcmax.wilds.wildlife.EcosystemAnimal;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.event.GameEvent;

/**
 * Physical animal-constructed homes in the living world:
 * - Bird Nest (woven twig cup holding 0-3 wild eggs; stealing eggs angers nearby parent raptors/birds!)
 * - Beaver Lodge (waterlogged-safe mud-and-branch riverbank shelter dome)
 * - Animal Burrow (dug earth den entrance used by foxes, otters, boars, and desert rattlesnakes)
 */
public final class WildlifeHomeBlock {
    public static final IntProperty EGGS = IntProperty.of("eggs", 0, 3);

    public static final BirdNestBlock BIRD_NEST = register("bird_nest",
        new BirdNestBlock(AbstractBlock.Settings.copy(Blocks.OAK_LEAVES).strength(0.35f).nonOpaque().noCollision()));
    public static final BeaverLodgeBlock BEAVER_LODGE = register("beaver_lodge",
        new BeaverLodgeBlock(AbstractBlock.Settings.copy(Blocks.OAK_WOOD).strength(1.1f).nonOpaque()));
    public static final AnimalBurrowBlock ANIMAL_BURROW = register("animal_burrow",
        new AnimalBurrowBlock(AbstractBlock.Settings.copy(Blocks.COARSE_DIRT).strength(0.6f).nonOpaque().noCollision()));

    public static final List<Block> ALL = List.of(BIRD_NEST, BEAVER_LODGE, ANIMAL_BURROW);

    private static <T extends Block> T register(String name, T block) {
        Identifier id = Identifier.of("mcmax2", name);
        T registered = Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(registered, new Item.Settings()));
        return registered;
    }

    static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(group -> ALL.forEach(group::add));
    }

    private WildlifeHomeBlock() {}

    public static final class BirdNestBlock extends Block {
        private static final MapCodec<BirdNestBlock> CODEC = createCodec(BirdNestBlock::new);
        private static final VoxelShape SHAPE = Block.createCuboidShape(2.0, 0.0, 2.0, 14.0, 5.0, 14.0);

        public BirdNestBlock(Settings settings) {
            super(settings);
            setDefaultState(stateManager.getDefaultState().with(EGGS, 0));
        }

        @Override protected MapCodec<BirdNestBlock> getCodec() { return CODEC; }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(EGGS); }
        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) { return SHAPE; }

        @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
            int count = state.get(EGGS);
            if (count > 0) {
                if (!world.isClient) {
                    dropStack(world, pos, new ItemStack(WildFood.WILD_EGG, 1));
                    world.setBlockState(pos, state.with(EGGS, count - 1), Block.NOTIFY_LISTENERS);
                    world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.7f, 1.2f);
                    world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(player, state));
                    // Nearby parent birds notice nest raiding!
                    for (EcosystemAnimal animal : world.getEntitiesByClass(EcosystemAnimal.class,
                        new Box(pos).expand(16.0), e -> e.isAlive())) {
                        animal.triggerAlert(120);
                        if (animal.isPredator() && !player.isCreative()) animal.setTarget(player);
                    }
                }
                return ActionResult.success(world.isClient);
            }
            return ActionResult.PASS;
        }
    }

    public static final class BeaverLodgeBlock extends Block implements Waterloggable {
        private static final MapCodec<BeaverLodgeBlock> CODEC = createCodec(BeaverLodgeBlock::new);
        private static final VoxelShape SHAPE = Block.createCuboidShape(1.0, 0.0, 1.0, 15.0, 12.0, 15.0);

        public BeaverLodgeBlock(Settings settings) {
            super(settings);
            setDefaultState(stateManager.getDefaultState().with(Properties.WATERLOGGED, false));
        }

        @Override protected MapCodec<BeaverLodgeBlock> getCodec() { return CODEC; }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(Properties.WATERLOGGED); }
        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) { return SHAPE; }

        @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
            return getDefaultState().with(Properties.WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == Fluids.WATER);
        }

        @Override protected FluidState getFluidState(BlockState state) {
            return state.get(Properties.WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state);
        }

        @Override protected BlockState getStateForNeighborUpdate(BlockState state, Direction dir, BlockState neighbor,
                                                                 WorldAccess world, BlockPos pos, BlockPos neighborPos) {
            if (state.get(Properties.WATERLOGGED)) {
                world.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
            }
            return super.getStateForNeighborUpdate(state, dir, neighbor, world, pos, neighborPos);
        }
    }

    public static final class AnimalBurrowBlock extends Block {
        private static final MapCodec<AnimalBurrowBlock> CODEC = createCodec(AnimalBurrowBlock::new);
        private static final VoxelShape SHAPE = Block.createCuboidShape(1.0, 0.0, 1.0, 15.0, 6.0, 15.0);

        public AnimalBurrowBlock(Settings settings) { super(settings); }

        @Override protected MapCodec<AnimalBurrowBlock> getCodec() { return CODEC; }
        @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) { return SHAPE; }
    }
}
