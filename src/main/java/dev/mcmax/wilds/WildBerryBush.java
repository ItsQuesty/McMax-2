package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import dev.mcmax.wilds.wildlife.FennecFoxEntity;
import dev.mcmax.wilds.wildlife.FieldMouseEntity;
import dev.mcmax.wilds.wildlife.GrizzlyBearEntity;
import dev.mcmax.wilds.wildlife.MallardDuckEntity;
import dev.mcmax.wilds.wildlife.PronghornEntity;
import dev.mcmax.wilds.wildlife.PtarmiganEntity;
import dev.mcmax.wilds.wildlife.RaccoonEntity;
import dev.mcmax.wilds.wildlife.RattlesnakeEntity;
import dev.mcmax.wilds.wildlife.WildBoarEntity;
import net.minecraft.entity.passive.ArmadilloEntity;
import net.minecraft.entity.passive.RabbitEntity;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.event.GameEvent;

/** Multi-stage harvestable wild berry and fruit shrubs tuned for McMax 2 biomes. */
public final class WildBerryBush extends PlantBlock implements Fertilizable {
    public static final int MAX_AGE = 3;
    public static final IntProperty AGE = Properties.AGE_3;
    private static final MapCodec<WildBerryBush> CODEC = createCodec(settings ->
        new WildBerryBush(settings, () -> Items.SWEET_BERRIES, false, floor -> false));
    private static final VoxelShape SMALL_SHAPE = Block.createCuboidShape(3, 0, 3, 13, 8, 13);
    private static final VoxelShape LARGE_SHAPE = Block.createCuboidShape(1, 0, 1, 15, 14, 15);

    public static final WildBerryBush CLOUDBERRY_BUSH = register("cloudberry_bush", () -> WildFood.CLOUDBERRY, false,
        floor -> floor.isOf(Blocks.MUD) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.CLAY));
    public static final WildBerryBush BILBERRY_BUSH = register("bilberry_bush", () -> WildFood.BILBERRY, false,
        floor -> floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.GRAVEL));
    public static final WildBerryBush PRICKLY_PEAR = register("prickly_pear", () -> WildFood.PRICKLY_PEAR_FRUIT, true,
        floor -> floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA)
            || floor.isOf(Blocks.ORANGE_TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
            || floor.isOf(Blocks.WHITE_TERRACOTTA) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.COARSE_DIRT)
            || floor.isOf(Blocks.SANDSTONE) || floor.isOf(Blocks.RED_SANDSTONE));
    public static final WildBerryBush WILD_FIG_BUSH = register("wild_fig_bush", () -> WildFood.WILD_FIG, false,
        floor -> floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.ROOTED_DIRT) || floor.isOf(Blocks.SAND)
            || floor.isOf(Blocks.MUD) || floor.isOf(Blocks.PODZOL));
    public static final WildBerryBush WILD_BLACKBERRY_BUSH = register("wild_blackberry_bush", () -> WildFood.BLACKBERRY, true,
        floor -> floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.ROOTED_DIRT)
            || floor.isOf(Blocks.COARSE_DIRT));
    public static final WildBerryBush CROWBERRY_BUSH = register("crowberry_bush", () -> WildFood.CROWBERRY, false,
        floor -> floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SNOW_BLOCK)
            || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.PODZOL));
    public static final WildBerryBush ELDERBERRY_BUSH = register("elderberry_bush", () -> WildFood.ELDERBERRY, false,
        floor -> floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.ROOTED_DIRT)
            || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.MUD));
    public static final WildBerryBush CRANBERRY_BUSH = register("cranberry_bush", () -> WildFood.CRANBERRY, false,
        floor -> floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.MOSS_BLOCK)
            || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.GRAVEL));

    public static final List<WildBerryBush> ALL = List.of(
        CLOUDBERRY_BUSH, BILBERRY_BUSH, PRICKLY_PEAR, WILD_FIG_BUSH, WILD_BLACKBERRY_BUSH, CROWBERRY_BUSH,
        ELDERBERRY_BUSH, CRANBERRY_BUSH
    );

    private final Supplier<Item> fruit;
    private final boolean thorny;
    private final Predicate<BlockState> extraSoil;

    private WildBerryBush(AbstractBlock.Settings settings, Supplier<Item> fruit, boolean thorny, Predicate<BlockState> extraSoil) {
        super(settings);
        this.fruit = fruit;
        this.thorny = thorny;
        this.extraSoil = extraSoil;
        setDefaultState(stateManager.getDefaultState().with(AGE, 0));
    }

    private static WildBerryBush register(String name, Supplier<Item> fruit, boolean thorny, Predicate<BlockState> extraSoil) {
        return Registry.register(
            Registries.BLOCK,
            Identifier.of("mcmax2", name),
            new WildBerryBush(AbstractBlock.Settings.copy(Blocks.SWEET_BERRY_BUSH), fruit, thorny, extraSoil)
        );
    }

    static void initialize() {
        // Class initialization registers all five bush blocks.
    }

    public BlockState ripeState(Random random) {
        return getDefaultState().with(AGE, random.nextInt(3) == 0 ? 2 : 3);
    }

    @Override protected MapCodec<WildBerryBush> getCodec() { return CODEC; }

    @Override public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        return new ItemStack(fruit.get());
    }

    @Override protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        return super.canPlantOnTop(floor, world, pos) || floor.isOf(Blocks.FARMLAND) || extraSoil.test(floor);
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(AGE) == 0 ? SMALL_SHAPE : LARGE_SHAPE;
    }

    @Override protected boolean hasRandomTicks(BlockState state) {
        return state.get(AGE) < MAX_AGE;
    }

    @Override protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        int age = state.get(AGE);
        if (age >= MAX_AGE || world.getBaseLightLevel(pos.up(), 0) < 9) return;
        BlockPos soilPos = pos.down();
        BlockState below = world.getBlockState(soilPos);
        var hydration = dev.mcmax.water.Irrigation.evaluate(world, soilPos);
        int moisture = below.isOf(Blocks.FARMLAND) ? below.get(FarmlandBlock.MOISTURE)
            : (hydration.wet() ? hydration.targetMoisture() : 2);
        boolean frostHardy = this == CLOUDBERRY_BUSH || this == BILBERRY_BUSH || this == CROWBERRY_BUSH;
        boolean aridAdapted = this == PRICKLY_PEAR || this == WILD_FIG_BUSH;
        boolean brackishTolerant = this == CRANBERRY_BUSH;
        float mult = dev.mcmax.water.Irrigation.cropGrowthMultiplier(
            hydration.kind(), moisture, hydration.celsius(),
            world.isSkyVisible(pos), world.getLightLevel(net.minecraft.world.LightType.BLOCK, pos),
            frostHardy, aridAdapted, brackishTolerant);
        int baseOdds = (below.isOf(Blocks.FARMLAND) && moisture >= 4) ? 3 : 5;
        int chance = Math.max(2, Math.round(baseOdds / mult));
        if (random.nextInt(chance) == 0) {
            BlockState grown = state.with(AGE, age + 1);
            world.setBlockState(pos, grown, Block.NOTIFY_LISTENERS);
            world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(grown));
        }
    }

    @Override protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (!thorny || !(entity instanceof LivingEntity) || entity.getType() == EntityType.FOX
            || entity.getType() == EntityType.BEE || entity instanceof GrizzlyBearEntity
            || entity instanceof FennecFoxEntity || entity instanceof RattlesnakeEntity
            || entity instanceof WildBoarEntity || entity instanceof FieldMouseEntity
            || entity instanceof RaccoonEntity || entity instanceof PtarmiganEntity
            || entity instanceof MallardDuckEntity || entity instanceof PronghornEntity
            || entity instanceof RabbitEntity || entity instanceof ArmadilloEntity) return;
        entity.slowMovement(state, new Vec3d(0.85, 0.80, 0.85));
        if (!world.isClient && state.get(AGE) > 0 && (entity.lastRenderX != entity.getX() || entity.lastRenderZ != entity.getZ())) {
            double dx = Math.abs(entity.getX() - entity.lastRenderX);
            double dz = Math.abs(entity.getZ() - entity.lastRenderZ);
            if (dx >= 0.003 || dz >= 0.003) {
                entity.damage(world.getDamageSources().sweetBerryBush(), 1.0f);
            }
        }
    }

    @Override protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
                                                       PlayerEntity player, Hand hand, BlockHitResult hit) {
        int age = state.get(AGE);
        boolean mature = age == MAX_AGE;
        if (!mature && stack.isOf(Items.BONE_MEAL)) {
            return ItemActionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
    }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        int age = state.get(AGE);
        boolean mature = age == MAX_AGE;
        if (age > 1) {
            int bonus = (mature && world instanceof ServerWorld sw
                && dev.mcmax.water.Irrigation.evaluate(sw, pos.down()).alluvial()) ? 1 : 0;
            int count = 1 + world.random.nextInt(2) + (mature ? 1 : 0) + bonus;
            dropStack(world, pos, new ItemStack(fruit.get(), count));
            world.playSound(null, pos, SoundEvents.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, SoundCategory.BLOCKS,
                1.0f, 0.8f + world.random.nextFloat() * 0.4f);
            BlockState picked = state.with(AGE, 1);
            world.setBlockState(pos, picked, Block.NOTIFY_LISTENERS);
            world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(player, picked));
            return ActionResult.success(world.isClient);
        }
        return super.onUse(state, world, pos, player, hit);
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
        return state.get(AGE) < MAX_AGE;
    }

    @Override public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        int next = Math.min(MAX_AGE, state.get(AGE) + 1);
        world.setBlockState(pos, state.with(AGE, next), Block.NOTIFY_LISTENERS);
    }
}
