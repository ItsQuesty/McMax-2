package dev.mcmax.wilds;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.block.Block;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** Foraged wild berries, herbs, fungi, prey feed bundles, wild game meats, eggs, and hearty wilderness meals. */
public final class WildFood {
    // Foraged bush fruits (edible + plantable into their native shrub)
    public static final Item CLOUDBERRY = registerPlantable("cloudberry", WildBerryBush.CLOUDBERRY_BUSH,
        food(2, 0.3f, true));
    public static final Item BILBERRY = registerPlantable("bilberry", WildBerryBush.BILBERRY_BUSH,
        food(2, 0.3f, true));
    public static final Item PRICKLY_PEAR_FRUIT = registerPlantable("prickly_pear_fruit", WildBerryBush.PRICKLY_PEAR,
        food(3, 0.4f, false));
    public static final Item WILD_FIG = registerPlantable("wild_fig", WildBerryBush.WILD_FIG_BUSH,
        food(3, 0.5f, false));
    public static final Item BLACKBERRY = registerPlantable("blackberry", WildBerryBush.WILD_BLACKBERRY_BUSH,
        food(2, 0.35f, true));
    public static final Item CROWBERRY = registerPlantable("crowberry", WildBerryBush.CROWBERRY_BUSH,
        food(2, 0.35f, true));
    public static final Item ELDERBERRY = registerPlantable("elderberry", WildBerryBush.ELDERBERRY_BUSH,
        food(2, 0.35f, true));
    public static final Item CRANBERRY = registerPlantable("cranberry", WildBerryBush.CRANBERRY_BUSH,
        food(2, 0.35f, true));

    // Foraged botanicals & roots (edible + plantable into their wild flora block)
    public static final Item CHANTERELLE = registerPlantable("chanterelle", WildPlant.GOLDEN_CHANTERELLE,
        food(2, 0.3f, false));
    public static final Item MOREL = registerPlantable("morel", WildPlant.MOREL_MUSHROOM,
        food(2, 0.35f, false));
    public static final Item PORCINI = registerPlantable("porcini", WildPlant.PORCINI_MUSHROOM,
        food(3, 0.4f, false));
    public static final Item WILD_LEEK = registerPlantable("wild_leek", WildPlant.WILD_LEEK,
        food(2, 0.4f, false));
    public static final Item WILD_GARLIC = registerPlantable("wild_garlic", WildPlant.WILD_GARLIC,
        food(2, 0.4f, true));
    public static final Item WILD_ONION = registerPlantable("wild_onion", WildPlant.WILD_ONION,
        food(2, 0.4f, true));
    public static final Item WILD_MINT = registerPlantable("wild_mint", WildPlant.WILD_MINT,
        food(2, 0.35f, true));
    public static final Item FIDDLEHEAD = registerPlantable("fiddlehead", WildPlant.FIDDLEHEAD_FERN,
        food(2, 0.35f, false));
    public static final Item GINGER_ROOT = registerPlantable("ginger_root", WildPlant.WILD_GINGER,
        food(2, 0.4f, true));
    public static final Item TARO_ROOT = registerPlantable("taro_root", WildPlant.WILD_TARO,
        food(3, 0.4f, false));
    public static final Item SEA_LETTUCE = registerPlantable("sea_lettuce", WildPlant.SEA_LETTUCE,
        food(2, 0.3f, true));

    // Universal herbivore feed bundle for tempting, healing, and breeding prey animals!
    public static final Item FORAGE_FODDER = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "forage_fodder"), new Item(new Item.Settings().maxCount(64)));

    // Wild prey eggs, game meats & freshwater fish
    public static final Item WILD_EGG = register("wild_egg", food(2, 0.25f, true), 16);
    public static final Item FRIED_WILD_EGG = register("fried_wild_egg", food(5, 0.65f, true), 64);
    public static final Item RAW_VENISON = register("raw_venison", food(3, 0.3f, false), 64);
    public static final Item COOKED_VENISON = register("cooked_venison", food(8, 0.8f, false), 64);
    public static final Item RAW_CARIBOU = register("raw_caribou", food(3, 0.35f, false), 64);
    public static final Item COOKED_CARIBOU = register("cooked_caribou", food(9, 0.85f, false), 64);
    public static final Item RAW_BOAR_MEAT = register("raw_boar_meat", food(3, 0.35f, false), 64);
    public static final Item COOKED_BOAR_MEAT = register("cooked_boar_meat", food(9, 0.85f, false), 64);
    public static final Item RAW_PRONGHORN = register("raw_pronghorn", food(3, 0.3f, false), 64);
    public static final Item COOKED_PRONGHORN = register("cooked_pronghorn",
        new FoodComponent.Builder().nutrition(8).saturationModifier(0.8f)
            .statusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 0), 1.0f).build(), 64);
    public static final Item RAW_PRIME_CUT = register("raw_prime_cut", food(4, 0.35f, false), 64);
    public static final Item COOKED_PRIME_CUT = register("cooked_prime_cut", food(10, 0.9f, false), 64);
    public static final Item RAW_FOWL = register("raw_fowl", food(2, 0.3f, false), 64);
    public static final Item COOKED_FOWL = register("cooked_fowl", food(6, 0.6f, false), 64);
    public static final Item RAW_TROUT = register("raw_trout", food(2, 0.2f, false), 64);
    public static final Item COOKED_TROUT = register("cooked_trout", food(6, 0.8f, false), 64);
    public static final Item RAW_STURGEON = register("raw_sturgeon", food(3, 0.3f, false), 64);
    public static final Item COOKED_STURGEON = register("cooked_sturgeon", food(8, 0.9f, false), 64);
    public static final Item RAW_TUNA = register("raw_tuna", food(3, 0.3f, false), 64);
    public static final Item COOKED_TUNA = register("cooked_tuna", food(8, 0.9f, false), 64);
    public static final Item RAW_PIKE = register("raw_pike", food(2, 0.25f, false), 64);
    public static final Item COOKED_PIKE = register("cooked_pike", food(7, 0.8f, false), 64);
    public static final Item RAW_CALAMARI = register("raw_calamari", food(2, 0.25f, false), 64);
    public static final Item COOKED_CALAMARI = register("cooked_calamari", food(7, 0.85f, false), 64);
    public static final Item SALTED_FISH = register("salted_fish", food(7, 0.9f, true), 64);
    public static final Item SALTED_GAME = register("salted_game", food(9, 1.0f, true), 64);

    // Cooked & crafted wilderness meals
    public static final Item ROASTED_CHANTERELLE = register("roasted_chanterelle", food(5, 0.7f, false), 64);
    public static final Item ROASTED_MOREL = register("roasted_morel", food(6, 0.8f, false), 64);
    public static final Item ROASTED_PORCINI = register("roasted_porcini", food(6, 0.85f, false), 64);
    public static final Item SAUTEED_FIDDLEHEADS = register("sauteed_fiddleheads", food(5, 0.75f, false), 64);
    public static final Item ROASTED_TARO = register("roasted_taro", food(6, 0.75f, false), 64);
    public static final Item DRIED_SEA_LETTUCE = register("dried_sea_lettuce", food(4, 0.6f, true), 64);
    public static final Item HERB_FLATBREAD = register("herb_flatbread", food(7, 0.85f, false), 64);
    public static final Item SPICED_FIG_PASTRY = register("spiced_fig_pastry",
        new FoodComponent.Builder().nutrition(8).saturationModifier(0.9f)
            .statusEffect(new StatusEffectInstance(StatusEffects.SPEED, 240, 0), 1.0f).build(), 16);
    public static final Item SAILORS_FISH_PIE = register("sailors_fish_pie",
        new FoodComponent.Builder().nutrition(11).saturationModifier(1.05f)
            .statusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 600, 0), 1.0f).build(), 16);
    public static final Item CRANBERRY_GLAZE_FOWL = register("cranberry_glaze_fowl",
        new FoodComponent.Builder().nutrition(10).saturationModifier(0.95f)
            .statusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 0), 1.0f).build(), 16);
    public static final Item ELDERBERRY_CORDIAL = registerDrink("elderberry_cordial",
        new FoodComponent.Builder().nutrition(5).saturationModifier(0.6f).alwaysEdible().usingConvertsTo(Items.GLASS_BOTTLE)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 300, 0), 1.0f).build(), 16);
    public static final Item MINT_HERBAL_TEA = registerDrink("mint_herbal_tea",
        new FoodComponent.Builder().nutrition(4).saturationModifier(0.5f).alwaysEdible().usingConvertsTo(Items.GLASS_BOTTLE)
            .statusEffect(new StatusEffectInstance(StatusEffects.SPEED, 500, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.HASTE, 500, 0), 1.0f).build(), 16);
    public static final Item PORCINI_GARLIC_RISOTTO = register("porcini_garlic_risotto",
        new FoodComponent.Builder().nutrition(11).saturationModifier(1.0f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 160, 0), 1.0f).build(), 1);
    public static final Item WOODLAND_HARVEST_PLATTER = register("woodland_harvest_platter",
        new FoodComponent.Builder().nutrition(14).saturationModifier(1.15f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 240, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 900, 0), 1.0f).build(), 1);
    public static final Item HONEY_BERRY_TART = register("honey_berry_tart",
        new FoodComponent.Builder().nutrition(8).saturationModifier(0.85f)
            .statusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 0), 1.0f).build(), 16);
    public static final Item WILD_BERRY_MEDLEY = register("wild_berry_medley",
        new FoodComponent.Builder().nutrition(7).saturationModifier(0.7f).usingConvertsTo(Items.BOWL).build(), 1);
    public static final Item FORAGER_STEW = register("forager_stew",
        new FoodComponent.Builder().nutrition(10).saturationModifier(0.9f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 0), 1.0f).build(), 1);
    public static final Item SPICED_VENISON_STEW = register("spiced_venison_stew",
        new FoodComponent.Builder().nutrition(12).saturationModifier(1.0f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 160, 0), 1.0f).build(), 1);
    public static final Item TRUFFLE_BOAR_ROAST = register("truffle_boar_roast",
        new FoodComponent.Builder().nutrition(13).saturationModifier(1.05f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 180, 0), 1.0f).build(), 1);
    public static final Item HUNTER_FEAST = register("hunter_feast",
        new FoodComponent.Builder().nutrition(14).saturationModifier(1.1f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 300, 0), 1.0f).build(), 1);
    public static final Item ABYSSAL_CHOWDER = register("abyssal_chowder",
        new FoodComponent.Builder().nutrition(12).saturationModifier(1.0f).usingConvertsTo(Items.BOWL)
            .statusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 2400, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 2400, 0), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 140, 0), 1.0f).build(), 1);

    public static final List<Item> ALL = List.of(
        CLOUDBERRY, BILBERRY, PRICKLY_PEAR_FRUIT, WILD_FIG, BLACKBERRY, CROWBERRY, ELDERBERRY, CRANBERRY,
        CHANTERELLE, MOREL, PORCINI, WILD_LEEK, WILD_GARLIC, WILD_ONION, WILD_MINT, FIDDLEHEAD,
        GINGER_ROOT, TARO_ROOT, SEA_LETTUCE,
        FORAGE_FODDER, WILD_EGG, FRIED_WILD_EGG,
        RAW_VENISON, COOKED_VENISON, RAW_CARIBOU, COOKED_CARIBOU,
        RAW_BOAR_MEAT, COOKED_BOAR_MEAT, RAW_PRONGHORN, COOKED_PRONGHORN,
        RAW_PRIME_CUT, COOKED_PRIME_CUT, RAW_FOWL, COOKED_FOWL,
        RAW_TROUT, COOKED_TROUT, RAW_STURGEON, COOKED_STURGEON,
        RAW_TUNA, COOKED_TUNA, RAW_PIKE, COOKED_PIKE, RAW_CALAMARI, COOKED_CALAMARI,
        SALTED_FISH, SALTED_GAME,
        ROASTED_CHANTERELLE, ROASTED_MOREL, ROASTED_PORCINI, SAUTEED_FIDDLEHEADS, ROASTED_TARO, DRIED_SEA_LETTUCE,
        HERB_FLATBREAD, SPICED_FIG_PASTRY, SAILORS_FISH_PIE, CRANBERRY_GLAZE_FOWL,
        ELDERBERRY_CORDIAL, MINT_HERBAL_TEA, PORCINI_GARLIC_RISOTTO, WOODLAND_HARVEST_PLATTER,
        HONEY_BERRY_TART, WILD_BERRY_MEDLEY, FORAGER_STEW, SPICED_VENISON_STEW,
        TRUFFLE_BOAR_ROAST, HUNTER_FEAST, ABYSSAL_CHOWDER
    );

    private static FoodComponent food(int nutrition, float saturation, boolean snack) {
        var builder = new FoodComponent.Builder().nutrition(nutrition).saturationModifier(saturation);
        if (snack) builder.snack();
        return builder.build();
    }

    private static Item registerPlantable(String name, Block block, FoodComponent component) {
        return Registry.register(
            Registries.ITEM,
            Identifier.of("mcmax2", name),
            new AliasedBlockItem(block, new Item.Settings().food(component))
        );
    }

    private static Item register(String name, FoodComponent component, int maxCount) {
        return Registry.register(
            Registries.ITEM,
            Identifier.of("mcmax2", name),
            new Item(new Item.Settings().food(component).maxCount(maxCount))
        );
    }

    private static Item registerDrink(String name, FoodComponent component, int maxCount) {
        return Registry.register(
            Registries.ITEM,
            Identifier.of("mcmax2", name),
            new Item(new Item.Settings().food(component).maxCount(maxCount)) {
                @Override public net.minecraft.util.UseAction getUseAction(ItemStack stack) {
                    return net.minecraft.util.UseAction.DRINK;
                }
                @Override public net.minecraft.sound.SoundEvent getDrinkSound() {
                    return net.minecraft.sound.SoundEvents.ENTITY_GENERIC_DRINK;
                }
                @Override public net.minecraft.sound.SoundEvent getEatSound() {
                    return net.minecraft.sound.SoundEvents.ENTITY_GENERIC_DRINK;
                }
            }
        );
    }

    static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(group -> ALL.forEach(group::add));
        for (Item item : List.of(CLOUDBERRY, BILBERRY, PRICKLY_PEAR_FRUIT, WILD_FIG, BLACKBERRY, CROWBERRY,
            ELDERBERRY, CRANBERRY, SEA_LETTUCE)) {
            CompostingChanceRegistry.INSTANCE.add(item, 0.30f);
        }
        for (Item item : List.of(CHANTERELLE, MOREL, PORCINI, WILD_LEEK, WILD_GARLIC, WILD_ONION, WILD_MINT,
            FIDDLEHEAD, GINGER_ROOT, TARO_ROOT, DRIED_SEA_LETTUCE, FORAGE_FODDER)) {
            CompostingChanceRegistry.INSTANCE.add(item, 0.65f);
        }
    }

    private WildFood() {}
}
