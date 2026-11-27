package dev.mcmax.wilds;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.ArmadilloEntity;
import net.minecraft.entity.passive.RabbitEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import dev.mcmax.wilds.wildlife.FennecFoxEntity;
import dev.mcmax.wilds.wildlife.FieldMouseEntity;
import dev.mcmax.wilds.wildlife.PronghornEntity;
import dev.mcmax.wilds.wildlife.RattlesnakeEntity;

public final class WildPlant extends PlantBlock implements Fertilizable {
    private static final MapCodec<WildPlant> CODEC = createCodec(WildPlant::new);
    private static final VoxelShape SHAPE = createCuboidShape(3, 0, 3, 13, 12, 13);
    private static final VoxelShape TALL_SHAPE = createCuboidShape(2, 0, 2, 14, 16, 14);
    private static final VoxelShape LOW_SHAPE = createCuboidShape(3, 0, 3, 13, 8, 13);

    // Original native flora
    public static final WildPlant BLUESTEM = register("little_bluestem", true);
    public static final WildPlant COTTONGRASS = register("cottongrass", true);
    public static final WildPlant HEATHER = register("heather", true);
    public static final WildPlant OATS = register("wild_oats", true);
    public static final WildPlant BLUEBELL = register("woodland_bluebell", true);
    public static final WildPlant MARIGOLD = register("marsh_marigold", true);
    public static final WildPlant FIREWEED = register("fireweed", true);
    public static final WildPlant SAXIFRAGE = register("tufted_saxifrage", true);

    // Wave 1 regional wildflowers & ecological flora
    public static final WildPlant PRAIRIE_SAGE = register("prairie_sage", true);
    public static final WildPlant DESERT_MARIGOLD = register("desert_marigold", true);
    public static final WildPlant SEA_THRIFT = register("sea_thrift", true);
    public static final WildPlant CATTAIL = register("cattail", true);
    public static final WildPlant ALPINE_EDELWEISS = register("alpine_edelweiss", true);
    public static final WildPlant ARCTIC_POPPY = register("arctic_poppy", true);

    // Wave 2 regional botanicals
    public static final WildPlant SILVER_LUPINE = register("silver_lupine", true);
    public static final WildPlant MEADOWSWEET = register("meadowsweet", true);
    public static final WildPlant BOG_MYRTLE = register("bog_myrtle", true);
    public static final WildPlant SWORD_FERN = register("sword_fern", true);
    public static final WildPlant DESERT_AGAVE = register("desert_agave", true);
    public static final WildPlant ROCK_LICHEN = register("rock_lichen", true);

    // Wave 3 tropical, coastal, desert, tundra & woodland botanicals
    public static final WildPlant RED_HELICONIA = register("red_heliconia", true);
    public static final WildPlant CLOUD_ORCHID = register("cloud_orchid", true);
    public static final WildPlant ARCTIC_WILLOW = register("arctic_willow", true);
    public static final WildPlant SEA_OATS = register("sea_oats", true);
    public static final WildPlant BLOOMING_YUCCA = register("blooming_yucca", true);
    public static final WildPlant FOXGLOVE = register("foxglove", true);

    // Wave 6 regional wildflowers & ecological botanicals
    public static final WildPlant WILD_LAVENDER = register("wild_lavender", true);
    public static final WildPlant ALPINE_GENTIAN = register("alpine_gentian", true);
    public static final WildPlant GOLDEN_GOLDENROD = register("golden_goldenrod", true);
    public static final WildPlant DESERT_OCOTILLO = register("desert_ocotillo", true);
    public static final WildPlant LADY_SLIPPER_ORCHID = register("lady_slipper_orchid", true);
    public static final WildPlant GLACIER_LILY = register("glacier_lily", true);

    // Edible wild foraging flora (items are edible AliasedBlockItems in WildFood)
    public static final WildPlant GOLDEN_CHANTERELLE = register("golden_chanterelle", false);
    public static final WildPlant MOREL_MUSHROOM = register("morel_mushroom", false);
    public static final WildPlant WILD_GINGER = register("wild_ginger", false);
    public static final WildPlant WILD_LEEK = register("wild_leek", false);
    public static final WildPlant WILD_TARO = register("wild_taro", false);
    public static final WildPlant WILD_GARLIC = register("wild_garlic", false);
    public static final WildPlant PORCINI_MUSHROOM = register("porcini_mushroom", false);
    public static final WildPlant WILD_ONION = register("wild_onion", false);
    public static final WildPlant WILD_MINT = register("wild_mint", false);
    public static final WildPlant FIDDLEHEAD_FERN = register("fiddlehead_fern", false);

    // Aquatic foraging & floating flora
    public static final SeaLettuceBlock SEA_LETTUCE = Registry.register(
        Registries.BLOCK,
        Identifier.of("mcmax2", "sea_lettuce"),
        new SeaLettuceBlock(AbstractBlock.Settings.copy(Blocks.SEAGRASS))
    );
    public static final WaterLotusBlock WATER_LOTUS = Registry.register(
        Registries.BLOCK,
        Identifier.of("mcmax2", "water_lotus"),
        new WaterLotusBlock(AbstractBlock.Settings.copy(Blocks.LILY_PAD))
    );
    public static final Item WATER_LOTUS_ITEM = Registry.register(
        Registries.ITEM,
        Identifier.of("mcmax2", "water_lotus"),
        new PlaceableOnWaterItem(WATER_LOTUS, new Item.Settings())
    );

    public static final List<WildPlant> ORNAMENTAL = List.of(
        BLUESTEM, COTTONGRASS, HEATHER, OATS, BLUEBELL, MARIGOLD, FIREWEED, SAXIFRAGE,
        PRAIRIE_SAGE, DESERT_MARIGOLD, SEA_THRIFT, CATTAIL, ALPINE_EDELWEISS, ARCTIC_POPPY,
        SILVER_LUPINE, MEADOWSWEET, BOG_MYRTLE, SWORD_FERN, DESERT_AGAVE, ROCK_LICHEN,
        RED_HELICONIA, CLOUD_ORCHID, ARCTIC_WILLOW, SEA_OATS, BLOOMING_YUCCA, FOXGLOVE,
        WILD_LAVENDER, ALPINE_GENTIAN, GOLDEN_GOLDENROD, DESERT_OCOTILLO, LADY_SLIPPER_ORCHID, GLACIER_LILY
    );
    public static final List<WildPlant> ALL = List.of(
        BLUESTEM, COTTONGRASS, HEATHER, OATS, BLUEBELL, MARIGOLD, FIREWEED, SAXIFRAGE,
        PRAIRIE_SAGE, DESERT_MARIGOLD, SEA_THRIFT, CATTAIL, ALPINE_EDELWEISS, ARCTIC_POPPY,
        SILVER_LUPINE, MEADOWSWEET, BOG_MYRTLE, SWORD_FERN, DESERT_AGAVE, ROCK_LICHEN,
        RED_HELICONIA, CLOUD_ORCHID, ARCTIC_WILLOW, SEA_OATS, BLOOMING_YUCCA, FOXGLOVE,
        WILD_LAVENDER, ALPINE_GENTIAN, GOLDEN_GOLDENROD, DESERT_OCOTILLO, LADY_SLIPPER_ORCHID, GLACIER_LILY,
        GOLDEN_CHANTERELLE, MOREL_MUSHROOM, WILD_GINGER, WILD_LEEK, WILD_TARO, WILD_GARLIC,
        PORCINI_MUSHROOM, WILD_ONION, WILD_MINT, FIDDLEHEAD_FERN
    );

    public static List<Block> cutoutBlocks() {
        List<Block> blocks = new ArrayList<>(ALL.size() + WildBerryBush.ALL.size() + WildlifeHomeBlock.ALL.size() + MarineBlocks.CUTOUT.size() + 2);
        blocks.addAll(ALL);
        blocks.addAll(WildBerryBush.ALL);
        blocks.addAll(WildlifeHomeBlock.ALL);
        blocks.addAll(MarineBlocks.CUTOUT);
        blocks.add(SEA_LETTUCE);
        blocks.add(WATER_LOTUS);
        return List.copyOf(blocks);
    }

    private WildPlant(AbstractBlock.Settings settings) { super(settings); }

    private static WildPlant register(String name, boolean registerDefaultItem) {
        Identifier id = Identifier.of("mcmax2", name);
        AbstractBlock.Settings settings = AbstractBlock.Settings.copy(Blocks.POPPY);
        if (!registerDefaultItem) settings = settings.ticksRandomly();
        var plant = Registry.register(Registries.BLOCK, id, new WildPlant(settings));
        if (registerDefaultItem) {
            Registry.register(Registries.ITEM, id, new BlockItem(plant, new Item.Settings()));
        }
        return plant;
    }

    static void initialize() {
        WildBerryBush.initialize();
        WildlifeHomeBlock.initialize();
        MarineBlocks.initialize();
        AbyssalGear.initialize();
        WildFood.initialize();
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(group -> {
            ORNAMENTAL.forEach(group::add);
            group.add(WATER_LOTUS_ITEM);
            group.add(WildFood.CHANTERELLE);
            group.add(WildFood.MOREL);
            group.add(WildFood.PORCINI);
            group.add(WildFood.WILD_LEEK);
            group.add(WildFood.WILD_GARLIC);
            group.add(WildFood.WILD_ONION);
            group.add(WildFood.WILD_MINT);
            group.add(WildFood.FIDDLEHEAD);
            group.add(WildFood.GINGER_ROOT);
            group.add(WildFood.TARO_ROOT);
            group.add(WildFood.SEA_LETTUCE);
        });
        for (WildPlant plant : ORNAMENTAL) {
            CompostingChanceRegistry.INSTANCE.add(plant, 0.65f);
        }
        CompostingChanceRegistry.INSTANCE.add(WATER_LOTUS_ITEM, 0.65f);
    }

    @Override protected MapCodec<WildPlant> getCodec() { return CODEC; }

    @Override protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if ((this == DESERT_AGAVE || this == BLOOMING_YUCCA || this == DESERT_OCOTILLO) && !world.isClient && entity instanceof LivingEntity) {
            // Native desert & steppe fauna weave safely around spiny desert rosettes & ocotillo wands.
            if (entity instanceof FennecFoxEntity || entity instanceof RattlesnakeEntity
                || entity instanceof dev.mcmax.wilds.wildlife.RoadrunnerEntity || entity instanceof dev.mcmax.wilds.wildlife.CoyoteEntity
                || entity instanceof PronghornEntity || entity instanceof RabbitEntity
                || entity instanceof ArmadilloEntity || entity instanceof FieldMouseEntity) {
                return;
            }
            double dx = Math.abs(entity.getX() - entity.lastRenderX);
            double dz = Math.abs(entity.getZ() - entity.lastRenderZ);
            if (dx >= 0.01 || dz >= 0.01) {
                entity.damage(world.getDamageSources().cactus(), 0.5f);
            }
        }
    }

    public boolean isEdibleForage() {
        return this == GOLDEN_CHANTERELLE || this == MOREL_MUSHROOM || this == PORCINI_MUSHROOM
            || this == WILD_GINGER || this == WILD_LEEK || this == WILD_TARO || this == WILD_GARLIC
            || this == WILD_ONION || this == WILD_MINT || this == FIDDLEHEAD_FERN;
    }

    @Override protected boolean hasRandomTicks(BlockState state) {
        return isEdibleForage();
    }

    @Override protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (!isEdibleForage()) return;
        BlockPos soilPos = pos.down();
        BlockState below = world.getBlockState(soilPos);
        boolean onFarmland = below.isOf(Blocks.FARMLAND);
        var hydration = dev.mcmax.water.Irrigation.evaluate(world, soilPos);
        int moisture = onFarmland ? below.get(FarmlandBlock.MOISTURE)
            : (hydration.wet() ? hydration.targetMoisture() : 2);
        boolean frostHardy = this == WILD_GARLIC || this == WILD_LEEK || this == WILD_ONION
            || this == PORCINI_MUSHROOM || this == MOREL_MUSHROOM;
        boolean brackishTolerant = this == WILD_TARO || this == WILD_MINT || this == WILD_LEEK;
        float mult = dev.mcmax.water.Irrigation.cropGrowthMultiplier(
            hydration.kind(), moisture, hydration.celsius(),
            world.isSkyVisible(pos), world.getLightLevel(net.minecraft.world.LightType.BLOCK, pos),
            frostHardy, false, brackishTolerant);

        boolean richDampSoil = below.isOf(Blocks.PODZOL) || below.isOf(Blocks.MOSS_BLOCK)
            || below.isOf(Blocks.MUD) || below.isOf(Blocks.ROOTED_DIRT);
        boolean wetWeather = hydration.kind() == dev.mcmax.water.Irrigation.SourceKind.RAIN_FED
            || hydration.alluvial() || world.isRaining();
        int baseOdds = (onFarmland && moisture >= 4) ? 13 : (richDampSoil && wetWeather ? 20 : 46);
        int odds = Math.max(8, Math.round(baseOdds / mult));
        if (random.nextInt(odds) != 0) return;

        // Allow denser cultivated beds on irrigated farmland (up to 5) while keeping wild colonies sparse (3).
        int cap = (onFarmland && moisture >= 4) ? 5 : 3;
        int nearby = 0;
        BlockPos.Mutable scan = new BlockPos.Mutable();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    scan.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (world.getBlockState(scan).isOf(this) && ++nearby >= cap) return;
                }
            }
        }
        tryPropagate(world, random, pos, state, 1);
    }

    @Override public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
        return true;
    }

    @Override public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        tryPropagate(world, random, pos, state, 2);
    }

    private void tryPropagate(ServerWorld world, Random random, BlockPos pos, BlockState state, int maxNew) {
        int placed = 0;
        BlockPos.Mutable target = new BlockPos.Mutable();
        for (int attempt = 0; attempt < 10 && placed < maxNew; attempt++) {
            int nx = pos.getX() + random.nextInt(5) - 2;
            int nz = pos.getZ() + random.nextInt(5) - 2;
            int ny = pos.getY() + random.nextInt(3) - 1;
            target.set(nx, ny, nz);
            if (target.equals(pos)) continue;
            if (world.isAir(target) && state.canPlaceAt(world, target)) {
                world.setBlockState(target.toImmutable(), state, Block.NOTIFY_LISTENERS);
                placed++;
            }
        }
    }

    @Override protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
        if (super.canPlantOnTop(floor, world, pos)) return true;
        if ((this == OATS || this == WILD_LEEK || this == WILD_GINGER || this == GOLDEN_CHANTERELLE
            || this == MOREL_MUSHROOM || this == PORCINI_MUSHROOM || this == WILD_TARO || this == WILD_GARLIC
            || this == WILD_ONION || this == WILD_MINT || this == FIDDLEHEAD_FERN)
            && floor.isOf(Blocks.FARMLAND)) return true;
        if (this == COTTONGRASS || this == MARIGOLD || this == WILD_LEEK || this == MEADOWSWEET
            || this == BOG_MYRTLE || this == WILD_TARO || this == WILD_MINT) {
            return floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.GRAVEL);
        }
        if (this == CATTAIL) {
            return floor.isOf(Blocks.MUD) || floor.isOf(Blocks.CLAY) || floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL);
        }
        if (this == SAXIFRAGE || this == ALPINE_EDELWEISS || this == ALPINE_GENTIAN || this == GLACIER_LILY
            || this == ROCK_LICHEN || this == FIREWEED) {
            return floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CALCITE) || floor.isOf(Blocks.ANDESITE)
                || floor.isOf(Blocks.TUFF) || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.GRANITE)
                || floor.isOf(Blocks.BASALT) || floor.isOf(Blocks.BLACKSTONE) || floor.isOf(Blocks.SNOW_BLOCK)
                || floor.isOf(MarineBlocks.VOLCANIC_ASH)
                || floor.isOf(Wilderness.DOLOMITE) || floor.isOf(Wilderness.FIELDSTONE);
        }
        if (this == DESERT_MARIGOLD || this == DESERT_AGAVE || this == BLOOMING_YUCCA || this == DESERT_OCOTILLO) {
            return floor.isOf(Blocks.SAND) || floor.isOf(Blocks.RED_SAND) || floor.isOf(Blocks.TERRACOTTA)
                || floor.isOf(Blocks.ORANGE_TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
                || floor.isOf(Blocks.WHITE_TERRACOTTA) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SANDSTONE)
                || floor.isOf(Blocks.RED_SANDSTONE) || floor.isOf(Blocks.COARSE_DIRT)
                || floor.isOf(MarineBlocks.VOLCANIC_ASH) || floor.isOf(Blocks.BASALT);
        }
        if (this == PRAIRIE_SAGE || this == SILVER_LUPINE || this == WILD_LAVENDER
            || this == GOLDEN_GOLDENROD || this == WILD_ONION) {
            return floor.isOf(Blocks.SAND) || floor.isOf(Blocks.TERRACOTTA) || floor.isOf(Blocks.YELLOW_TERRACOTTA)
                || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.CALCITE);
        }
        if (this == SEA_THRIFT || this == SEA_OATS) {
            return floor.isOf(Blocks.SAND) || floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.CALCITE)
                || floor.isOf(Blocks.STONE) || floor.isOf(Blocks.BASALT) || floor.isOf(Blocks.ANDESITE)
                || floor.isOf(Blocks.TUFF) || floor.isOf(Wilderness.FIELDSTONE);
        }
        if (this == ARCTIC_POPPY || this == ARCTIC_WILLOW) {
            return floor.isOf(Blocks.GRAVEL) || floor.isOf(Blocks.SNOW_BLOCK) || floor.isOf(Blocks.MOSS_BLOCK)
                || floor.isOf(Blocks.ANDESITE) || floor.isOf(Blocks.TUFF) || floor.isOf(Blocks.COARSE_DIRT);
        }
        if (this == GOLDEN_CHANTERELLE || this == WILD_GINGER || this == SWORD_FERN || this == MOREL_MUSHROOM
            || this == PORCINI_MUSHROOM || this == FIDDLEHEAD_FERN || this == LADY_SLIPPER_ORCHID
            || this == RED_HELICONIA || this == CLOUD_ORCHID || this == FOXGLOVE || this == WILD_GARLIC) {
            return floor.isOf(Blocks.MOSS_BLOCK) || floor.isOf(Blocks.PODZOL) || floor.isOf(Blocks.ROOTED_DIRT)
                || floor.isOf(Blocks.COARSE_DIRT) || floor.isOf(Blocks.MUD);
        }
        return false;
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        var shift = state.getModelOffset(world, pos);
        VoxelShape base = (this == CATTAIL || this == SILVER_LUPINE || this == MEADOWSWEET || this == SWORD_FERN
            || this == RED_HELICONIA || this == BLOOMING_YUCCA || this == FOXGLOVE || this == SEA_OATS
            || this == WILD_LAVENDER || this == GOLDEN_GOLDENROD || this == DESERT_OCOTILLO) ? TALL_SHAPE
            : (this == GOLDEN_CHANTERELLE || this == MOREL_MUSHROOM || this == PORCINI_MUSHROOM
            || this == SEA_THRIFT || this == ALPINE_EDELWEISS || this == ALPINE_GENTIAN
            || this == ROCK_LICHEN || this == ARCTIC_WILLOW || this == CLOUD_ORCHID) ? LOW_SHAPE
            : SHAPE;
        return base.offset(shift.x, shift.y, shift.z);
    }
}
