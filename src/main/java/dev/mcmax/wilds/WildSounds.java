package dev.mcmax.wilds;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Custom registered OGG Vorbis SoundEvents for McMax 2 wildlife, abyssal bosses, vents, and weather. */
public final class WildSounds {
    public static final SoundEvent WOLF_HOWL = register("entity.wolf.howl");
    public static final SoundEvent DEER_CALL = register("entity.deer.call");
    public static final SoundEvent DUCK_QUACK = register("entity.duck.quack");
    public static final SoundEvent OWL_HOOT = register("entity.owl.hoot");
    public static final SoundEvent EAGLE_CRY = register("entity.eagle.cry");
    public static final SoundEvent SEAGULL_CALL = register("entity.seagull.call");
    public static final SoundEvent PTARMIGAN_CLUCK = register("entity.ptarmigan.cluck");
    public static final SoundEvent BIGCAT_GROWL = register("entity.bigcat.growl");
    public static final SoundEvent BEAR_ROAR = register("entity.bear.roar");
    public static final SoundEvent CROCODILE_BELLOW = register("entity.crocodile.bellow");
    public static final SoundEvent RATTLESNAKE_RATTLE = register("entity.rattlesnake.rattle");
    public static final SoundEvent BEAVER_SLAP = register("entity.beaver.slap");
    public static final SoundEvent OTTER_CHIRP = register("entity.otter.chirp");
    public static final SoundEvent SEAL_BARK = register("entity.seal.bark");
    public static final SoundEvent BOAR_GRUNT = register("entity.boar.grunt");
    public static final SoundEvent ORCA_CALL = register("entity.orca.call");
    public static final SoundEvent MOUSE_SQUEAK = register("entity.mouse.squeak");
    public static final SoundEvent RACCOON_CHITTER = register("entity.raccoon.chitter");

    public static final SoundEvent LEVIATHAN_ROAR = register("entity.leviathan.roar");
    public static final SoundEvent LEVIATHAN_SHOCKWAVE = register("entity.leviathan.shockwave");
    public static final SoundEvent KRAKEN_CALL = register("entity.kraken.call");
    public static final SoundEvent KRAKEN_MAELSTROM = register("entity.kraken.maelstrom");
    public static final SoundEvent ANGLER_SNAP = register("entity.angler.snap");
    public static final SoundEvent JELLYFISH_PULSE = register("entity.jellyfish.pulse");

    public static final SoundEvent HYDROTHERMAL_RUMBLE = register("block.hydrothermal.rumble");
    public static final SoundEvent WIND_GUST = register("weather.wind_gust");
    public static final SoundEvent HAIL_PATTER = register("weather.hail");
    public static final SoundEvent TORNADO_ROAR = register("weather.tornado_roar");
    public static final SoundEvent HURRICANE_GALE = register("weather.hurricane_gale");
    public static final SoundEvent THUNDER_CRACK = register("weather.thunder_crack");
    public static final SoundEvent THUNDER_DISTANT = register("weather.thunder_distant");
    public static final SoundEvent BLIZZARD_HOWL = register("weather.blizzard_howl");
    public static final SoundEvent SANDSTORM_WIND = register("weather.sandstorm_wind");
    public static final SoundEvent RAIN_HEAVY = register("weather.rain_heavy");
    public static final SoundEvent SLEET_PATTER = register("weather.sleet_patter");
    public static final SoundEvent BROOK_BABBLE = register("water.brook_babble");
    public static final SoundEvent RIVER_RUSH = register("water.river_rush");
    public static final SoundEvent RAPIDS_ROAR = register("water.rapids_roar");
    public static final SoundEvent WATERFALL_THUNDER = register("water.waterfall_thunder");
    public static final SoundEvent SAIL_BILLOW = register("nautical.sail_billow");
    public static final SoundEvent HULL_CREAK = register("nautical.hull_creak");
    public static final SoundEvent BOW_WAKE = register("nautical.bow_wake");

    private static SoundEvent register(String path) {
        Identifier id = Identifier.of("mcmax2", path);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void initialize() {
        // Static fields register on class load.
    }

    private WildSounds() {}
}
