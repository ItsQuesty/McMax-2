package dev.mcmax.wilds;

import dev.mcmax.wilds.weather.WeatherService;
import dev.mcmax.wilds.wildlife.WildFauna;
import net.fabricmc.api.ModInitializer;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CarpetBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;

public final class Wilderness implements ModInitializer {
    public static Block DOLOMITE;
    public static Block FIELDSTONE;

    @Override public void onInitialize() {
        DOLOMITE = Registry.register(Registries.BLOCK, Identifier.of("mcmax2", "dolomite"),
            new Block(AbstractBlock.Settings.copy(Blocks.CALCITE)));
        Registry.register(Registries.ITEM, Identifier.of("mcmax2", "dolomite"),
            new BlockItem(DOLOMITE, new Item.Settings()));
        var fieldstoneId = Identifier.of("mcmax2", "fieldstone");
        FIELDSTONE = Registry.register(Registries.BLOCK, fieldstoneId,
            new Block(AbstractBlock.Settings.copy(Blocks.ANDESITE)));
        Registry.register(Registries.ITEM, fieldstoneId, new BlockItem(FIELDSTONE, new Item.Settings()));
        WildSounds.initialize();
        dev.mcmax.water.WatershedMod.waterAudio = (world, x, y, z, regime, volume, pitch) -> {
            net.minecraft.sound.SoundEvent sound = switch (regime) {
                case WATERFALL, PLUNGE_POOL -> WildSounds.WATERFALL_THUNDER;
                case RAPIDS, CASCADE -> WildSounds.RAPIDS_ROAR;
                case GLIDE -> WildSounds.RIVER_RUSH;
                default -> WildSounds.BROOK_BABBLE;
            };
            world.playSound(null, x, y, z, sound, net.minecraft.sound.SoundCategory.AMBIENT, volume, pitch);
        };
        WildPlant.initialize();
        Registry.register(Registries.BIOME_SOURCE, Identifier.of("mcmax2", "continental"), ContinentalSource.CODEC);
        Registry.register(Registries.BIOME_SOURCE, Identifier.of("mcmax2", "field_atlas"), FieldAtlas.CODEC);
        Registry.register(Registries.BIOME_SOURCE, Identifier.of("mcmax2", "water_demo"), WaterDemoSource.CODEC);
        Registry.register(Registries.CHUNK_GENERATOR, Identifier.of("mcmax2", "field_atlas"), FieldGenerator.CODEC);
        Registry.register(Registries.CHUNK_GENERATOR, Identifier.of("mcmax2", "water_demo"), WaterDemoGenerator.CODEC);
        Registry.register(Registries.FEATURE, Identifier.of("mcmax2", "landscape_detail"), new LandscapeDetail());
        Registry.register(Registries.FEATURE, Identifier.of("mcmax2", "habitat_patch"), new HabitatPatch());
        for (String name : java.util.List.of("river_pebbles", "scree_chips")) {
            var id = Identifier.of("mcmax2", name);
            var stone = Registry.register(Registries.BLOCK, id, new CarpetBlock(
                AbstractBlock.Settings.copy(Blocks.STONE).noCollision().nonOpaque().strength(.15f)));
            Registry.register(Registries.ITEM, id, new BlockItem(stone, new Item.Settings()));
        }
        WildFauna.initialize();
        dev.mcmax.wilds.nautical.NauticalBlocks.initialize();
        WeatherService.register();
        BiomeGuide.register();
        WaterDemoBuilder.register();
    }
}
