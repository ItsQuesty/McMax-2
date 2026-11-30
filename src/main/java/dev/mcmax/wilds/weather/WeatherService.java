package dev.mcmax.wilds.weather;

import dev.mcmax.water.*;
import dev.mcmax.wilds.ContinentalSource;
import dev.mcmax.wilds.SkylineMap;
import dev.mcmax.wilds.WildSounds;
import java.util.*;
import java.util.concurrent.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

public final class WeatherService {
    private static final Map<ServerWorld, WeatherService> WORLDS = new IdentityHashMap<>();
    private final ServerWorld world;
    private final ContinentalSource land;
    private final WeatherState state;
    private final Map<Long, Boolean> ocean = new LinkedHashMap<>(64, .75f, true);
    private final Set<Long> probing = new HashSet<>();
    private final ExecutorService oceanWorker = Executors.newSingleThreadExecutor(r -> {
        var t = new Thread(r, "mcmax-ocean-weather");
        t.setDaemon(true);
        return t;
    });
    private final Map<Long, WeatherFrame> local = new HashMap<>();
    private final Map<Long, List<Atmosphere.Storm>> systemsCache = new HashMap<>();
    private final BlockPos.Mutable weatherProbePos = new BlockPos.Mutable();
    private long cacheTime = Long.MIN_VALUE;
    private long systemsCacheBucket = Long.MIN_VALUE;
    private final Map<ServerPlayerEntity, Long> skylineCells = new WeakHashMap<>();
    private final Map<UUID, Atmosphere.Weather> lastWeather = new HashMap<>();
    private final Map<UUID, WeatherFrame> cachedPlayerFrames = new HashMap<>();
    private boolean closed;

    private void sendSkyline(ServerPlayerEntity player, long tick) {
        if (!ServerPlayNetworking.canSend(player, SkylineMap.ID)) return;
        int x = player.getBlockX(), z = player.getBlockZ();
        long cell = Field.key(x >> 10, z >> 10);
        if (Objects.equals(skylineCells.get(player), cell) && tick % 1200 != 0) return;
        skylineCells.put(player, cell);
        double resolution = land.metersPerBlock();
        oceanWorker.execute(() -> {
            try {
                var map = SkylineMap.sample(x, z, resolution);
                world.getServer().execute(() -> {
                    if (!closed && player.getServerWorld() == world && !player.isDisconnected()
                        && Objects.equals(skylineCells.get(player), cell)) {
                        ServerPlayNetworking.send(player, map);
                    }
                });
            } catch (Exception error) {
                org.slf4j.LoggerFactory.getLogger("McMax").warn("Could not sample distant elevation", error);
            }
        });
    }

    private WeatherService(ServerWorld w, ContinentalSource terrain) {
        world = w;
        land = terrain;
        state = w.getPersistentStateManager().getOrCreate(WeatherState.TYPE, "mcmax_atmosphere");
    }

    static final class WeatherState extends PersistentState {
        static final Type<WeatherState> TYPE = new Type<>(WeatherState::new, WeatherState::read, null);
        long anchor, elapsed, previewUntil, previewDuration = 4800;
        boolean moving = true;
        double stormX, stormZ, travelX = 1, travelZ;
        String previewMode = "hurricane"; // hurricane, tornado, supercell, blizzard, sandstorm, heatwave, aurora

        long time(long game) { return elapsed + (moving ? game - anchor : 0); }

        void cycle(long game, boolean advance) {
            if (advance != moving) {
                elapsed = time(game);
                anchor = game;
                moving = advance;
                markDirty();
            }
        }

        @Override public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            n.putLong("anchor", anchor);
            n.putLong("elapsed", elapsed);
            n.putBoolean("moving", moving);
            n.putLong("preview", previewUntil);
            n.putLong("preview_dur", previewDuration);
            n.putString("preview_mode", previewMode);
            n.putDouble("x", stormX);
            n.putDouble("z", stormZ);
            n.putDouble("dx", travelX);
            n.putDouble("dz", travelZ);
            return n;
        }

        static WeatherState read(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            var s = new WeatherState();
            s.anchor = n.getLong("anchor");
            s.elapsed = n.getLong("elapsed");
            s.moving = n.getBoolean("moving");
            s.previewUntil = n.getLong("preview");
            if (n.contains("preview_dur")) s.previewDuration = Math.max(600, n.getLong("preview_dur"));
            if (n.contains("preview_mode")) s.previewMode = n.getString("preview_mode");
            s.stormX = n.getDouble("x");
            s.stormZ = n.getDouble("z");
            if (n.contains("dx")) {
                s.travelX = n.getDouble("dx");
                s.travelZ = n.getDouble("dz");
            }
            return s;
        }
    }

    public static WeatherService in(ServerWorld w) {
        if (!(w.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource land)) return null;
        return WORLDS.computeIfAbsent(w, key -> new WeatherService(key, land));
    }

    private static void triggerPreview(WeatherService s, Vec3d p, float yaw, String mode, double startDist, long duration) {
        double heading = Math.toRadians(yaw);
        s.state.travelX = -Math.sin(heading);
        s.state.travelZ = Math.cos(heading);
        s.state.stormX = p.x + startDist * s.state.travelX;
        s.state.stormZ = p.z + startDist * s.state.travelZ;
        s.state.previewMode = mode;
        s.state.previewDuration = duration;
        s.state.previewUntil = s.state.time(s.world.getTime()) + duration;
        s.state.markDirty();
        s.local.clear();
        s.cachedPlayerFrames.clear();
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(SkylineMap.ID, SkylineMap.CODEC);
        PayloadTypeRegistry.playS2C().register(WeatherFrame.ID, WeatherFrame.CODEC);
        WatershedMod.weather = (w, x, z) -> {
            var s = in(w);
            if (s == null) return WatershedMod.Forcing.CALM;
            var a = s.atGround(x, z).air();
            return new WatershedMod.Forcing(a.runoff(), a.temperature(), a.windX(), a.windZ(), a.pressure(),
                a.weather() == Atmosphere.Weather.TROPICAL_STORM
                    || a.weather() == Atmosphere.Weather.HURRICANE
                    || a.weather() == Atmosphere.Weather.HURRICANE_EYE);
        };
        ServerTickEvents.END_WORLD_TICK.register(w -> {
            var s = in(w);
            if (s != null) s.tick();
        });
        ServerWorldEvents.UNLOAD.register((server, w) -> {
            var s = WORLDS.remove(w);
            if (s != null) {
                s.closed = true;
                s.oceanWorker.shutdownNow();
            }
        });
        CommandRegistrationCallback.EVENT.register((d, r, e) -> d.register(CommandManager.literal("mcmax")
            .then(CommandManager.literal("weather").executes(ctx -> {
                var src = ctx.getSource();
                var s = in(src.getWorld());
                if (s == null) {
                    src.sendFeedback(() -> Text.literal("Select a McMax Continents world to consult the forecast."), false);
                    return 0;
                }
                var pos = src.getPosition();
                var f = s.frame((int) pos.x, (int) pos.y, (int) pos.z);
                var a = f.air();
                String extra = "";
                for (var st : f.storms()) {
                    double dist = Math.hypot(pos.x - st.x(), pos.z - st.z());
                    if (st.isTornado() && dist < 500) {
                        extra = String.format(Locale.ROOT, " • TORNADO VORTEX %.0f blocks away", dist);
                        break;
                    }
                    if (st.isHurricane() && dist < st.radius() * 1.1) {
                        extra = String.format(Locale.ROOT, " • Hurricane Eye %.0f blocks away", dist);
                        break;
                    }
                }
                final String msg = String.format(Locale.ROOT, "%s • %.0f °C • %.0f hPa • wind %.1f m/s • %d storm systems in range%s",
                    a.weather().toString().toLowerCase(Locale.ROOT).replace('_', ' '),
                    a.temperature(), a.pressure(), a.wind(), f.storms().size(), extra);
                src.sendFeedback(() -> Text.literal(msg).formatted(Formatting.AQUA), false);
                return 1;
            }))
            .then(CommandManager.literal("forecast").executes(ctx -> {
                var src = ctx.getSource();
                var s = in(src.getWorld());
                if (s == null) return 0;
                var p = src.getPosition();
                int x = (int) Math.floor(p.x), y = (int) Math.floor(p.y), z = (int) Math.floor(p.z);
                for (int minutes : new int[]{0, 3, 10, 20}) {
                    var a = s.frame(x, y, z, s.state.time(s.world.getTime()) + 1200L * minutes).air();
                    src.sendFeedback(() -> Text.literal(String.format(Locale.ROOT, "%s  %s  •  %.0f °C  •  %.0f m/s",
                        minutes == 0 ? "Now" : "+" + minutes + " min",
                        a.weather().name().toLowerCase(Locale.ROOT).replace('_', ' '), a.temperature(), a.wind())), false);
                }
                return 1;
            }))
            .then(CommandManager.literal("storm").requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.literal("hurricane").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "hurricane", 730, 4800);
                    src.sendFeedback(() -> Text.literal("A Category 4 hurricane is approaching from the direction you are facing. The eyewall hits shortly and the eye passes in two minutes.").formatted(Formatting.AQUA), false);
                    return 1;
                }))
                .then(CommandManager.literal("tornado").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "tornado", 160, 3600);
                    src.sendFeedback(() -> Text.literal("TORNADO WARNING: A violent supercell tornado has touched down ahead and is tracking toward your position!").formatted(Formatting.RED), false);
                    return 1;
                }))
                .then(CommandManager.literal("supercell").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "supercell", 180, 3600);
                    src.sendFeedback(() -> Text.literal("A towering rotating supercell thunderstorm is bearing down with hail and lightning.").formatted(Formatting.GREEN), false);
                    return 1;
                }))
                .then(CommandManager.literal("blizzard").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "blizzard", 120, 3600);
                    src.sendFeedback(() -> Text.literal("A severe arctic whiteout blizzard is sweeping across the region!").formatted(Formatting.AQUA), false);
                    return 1;
                }))
                .then(CommandManager.literal("sandstorm").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "sandstorm", 140, 3600);
                    src.sendFeedback(() -> Text.literal("A towering ochre haboob sandstorm wall is rolling in!").formatted(Formatting.GOLD), false);
                    return 1;
                }))
                .then(CommandManager.literal("heatwave").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "heatwave", 0, 3600);
                    src.sendFeedback(() -> Text.literal("A scorching high-pressure heatwave dome has settled overhead.").formatted(Formatting.GOLD), false);
                    return 1;
                }))
                .then(CommandManager.literal("aurora").executes(ctx -> {
                    var src = ctx.getSource();
                    var s = in(src.getWorld());
                    if (s == null) return 0;
                    triggerPreview(s, src.getPosition(), src.getRotation().y, "aurora", 0, 3600);
                    s.world.setTimeOfDay((s.world.getTimeOfDay() / 24000L) * 24000L + 16000L);
                    src.sendFeedback(() -> Text.literal("Clear polar night skies — Aurora Borealis curtains illuminate the heavens.").formatted(Formatting.GREEN), false);
                    return 1;
                }))
                .then(CommandManager.literal("clear").executes(ctx -> {
                    var s = in(ctx.getSource().getWorld());
                    if (s == null) return 0;
                    s.state.previewUntil = 0;
                    s.state.markDirty();
                    s.local.clear();
                    s.cachedPlayerFrames.clear();
                    ctx.getSource().sendFeedback(() -> Text.literal("Natural regional weather has resumed."), false);
                    return 1;
                })))));
    }

    private boolean warmOcean(int x, int z) {
        long key = Field.key(x, z);
        Boolean known = ocean.get(key);
        if (known != null) return known;
        if (probing.size() < 12 && probing.add(key)) {
            oceanWorker.execute(() -> {
                try {
                    var g = land.climate(x, z);
                    boolean warm = g.elevationMeters() < -5 && g.temperature() >= 25.5;
                    world.getServer().execute(() -> {
                        if (!closed) {
                            probing.remove(key);
                            ocean.put(key, warm);
                            if (ocean.size() > 512) ocean.remove(ocean.keySet().iterator().next());
                        }
                    });
                } catch (RuntimeException ex) {
                    if (!Thread.currentThread().isInterrupted()) world.getServer().execute(() -> probing.remove(key));
                }
            });
        }
        return false;
    }

    public WeatherFrame atGround(int x, int z) {
        long now = world.getTime() / 40;
        if (cacheTime != now) {
            local.clear();
            cacheTime = now;
        }
        long k = Field.key(x >> 5, z >> 5);
        return local.computeIfAbsent(k, key -> {
            int xx = (Field.x(key) << 5) + 16, zz = (Field.z(key) << 5) + 16;
            return frame(xx, land.ground(xx, zz).y(), zz);
        });
    }

    private List<Atmosphere.Storm> cachedSystems(long t, int x, int z) {
        long bucket = t / 40L;
        if (systemsCacheBucket != bucket) {
            systemsCache.clear();
            systemsCacheBucket = bucket;
        }
        long macroKey = Field.key(x >> 9, z >> 9);
        return systemsCache.computeIfAbsent(macroKey, k -> {
            int cx = (Field.x(k) << 9) + 256, cz = (Field.z(k) << 9) + 256;
            return Atmosphere.systems(world.getSeed(), t, cx, cz, this::warmOcean);
        });
    }

    private WeatherFrame frame(int x, int y, int z) {
        return frame(x, y, z, state.time(world.getTime()));
    }

    private WeatherFrame frame(int x, int y, int z, long t) {
        var g = land.ground(x, z);
        var climate = land.climate(x, z);
        double zMeters = Math.max(0, g.y() - 63) * land.metersPerBlock();
        double normal = climate.temperature() + .0062 * (Math.max(0, climate.elevationMeters()) - zMeters);
        double moisture = g.y() <= 62 ? .96 : Field.clamp(climate.annualRain() / 1500., .06, .99);
        double lift = Field.clamp((g.y() - land.ground(x - 12, z).y()) / 12., -.6, .8);
        boolean volcanic = world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)
            && world.getBiome(weatherProbePos.set(x, Math.max(world.getBottomY() + 1, y), z)).isIn(Salinity.VOLCANIC_BIOMES);
        List<Atmosphere.Storm> baseStorms = cachedSystems(t, x, z);
        List<Atmosphere.Storm> storms = state.previewUntil > t ? new ArrayList<>(baseStorms) : baseStorms;

        boolean forceHeatwave = false, forceAurora = false;
        if (state.previewUntil > t) {
            double age = state.previewDuration - (state.previewUntil - t);
            switch (state.previewMode) {
                case "tornado" -> {
                    double sx = state.stormX - age * (105.0 / 1200.0) * state.travelX + Math.sin(age * 0.012) * 14.0;
                    double sz = state.stormZ - age * (105.0 / 1200.0) * state.travelZ + Math.cos(age * 0.011) * 14.0;
                    storms.add(new Atmosphere.Storm(sx, sz, 420, 1.18, age * 0.09, false, Atmosphere.StormKind.TORNADO));
                }
                case "supercell" -> {
                    double sx = state.stormX - age * (180.0 / 1800.0) * state.travelX;
                    double sz = state.stormZ - age * (180.0 / 1800.0) * state.travelZ;
                    storms.add(new Atmosphere.Storm(sx, sz, 480, 1.15, age * 0.016, false, Atmosphere.StormKind.SUPERCELL));
                }
                case "blizzard" -> {
                    double sx = state.stormX - age * (120.0 / 1800.0) * state.travelX;
                    double sz = state.stormZ - age * (120.0 / 1800.0) * state.travelZ;
                    storms.add(new Atmosphere.Storm(sx, sz, 560, 1.15, Math.atan2(state.travelZ, state.travelX), false, Atmosphere.StormKind.BLIZZARD_FRONT));
                }
                case "sandstorm" -> {
                    double sx = state.stormX - age * (140.0 / 1800.0) * state.travelX;
                    double sz = state.stormZ - age * (140.0 / 1800.0) * state.travelZ;
                    storms.add(new Atmosphere.Storm(sx, sz, 560, 1.15, Math.atan2(state.travelZ, state.travelX), false, Atmosphere.StormKind.SANDSTORM));
                }
                case "heatwave" -> {
                    forceHeatwave = true;
                    storms.clear();
                }
                case "aurora" -> {
                    forceAurora = true;
                    storms.clear();
                }
                default -> {
                    // Category 4 Hurricane
                    storms.add(new Atmosphere.Storm(
                        state.stormX - age * (730. / 2400) * state.travelX,
                        state.stormZ - age * (730. / 2400) * state.travelZ,
                        660, 1.32, age * .0014, true, Atmosphere.StormKind.HURRICANE));
                }
            }
        }
        var a = Atmosphere.sample(world.getSeed(), t, x, 80 + Math.max(0, y - g.y()), z,
            forceHeatwave ? 38.0 : forceAurora ? -4.0 : normal,
            forceHeatwave ? 0.10 : forceAurora ? 0.18 : moisture,
            g.y() <= 62, volcanic, lift, storms);
        if (forceHeatwave) {
            a = new Atmosphere.Air(Atmosphere.Weather.HEATWAVE, Math.max(36.0, a.temperature()), 0.14, 1024.0,
                a.windX() * 0.4, a.windZ() * 0.4, 0.0, 0.0, 0.08, 0.22);
        } else if (forceAurora) {
            a = new Atmosphere.Air(Atmosphere.Weather.AURORA, Math.min(-3.0, a.temperature()), 0.25, 1020.0,
                a.windX() * 0.3, a.windZ() * 0.3, 0.0, 0.0, 0.10, 0.04);
        }
        return new WeatherFrame(a, storms, t);
    }

    private void tick() {
        long t = world.getTime();
        state.cycle(t, world.getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE));

        // High-frequency 4-tick physical wind, tornado vortex suction & hurricane gust loop!
        boolean fullSync = (t % 20 == 0);
        boolean physicsTick = (t % 4 == 0);
        if (!fullSync && !physicsTick) return;

        Set<Long> tickedTornadoes = null;
        for (var p : world.getPlayers()) {
            WeatherFrame f;
            if (fullSync || !cachedPlayerFrames.containsKey(p.getUuid())) {
                f = frame(p.getBlockX(), p.getBlockY(), p.getBlockZ());
                cachedPlayerFrames.put(p.getUuid(), f);
            } else {
                f = cachedPlayerFrames.get(p.getUuid());
            }
            var a = f.air();

            if (fullSync) {
                sendSkyline(p, t);
                if (ServerPlayNetworking.canSend(p, WeatherFrame.ID)) {
                    ServerPlayNetworking.send(p, f);
                }
                notifyMajorTransition(p, a);
                snowpack(p, a);
            }

            // Active tornado vortex world physics (suction, debris swirl, foliage strip)
            for (var s : f.storms()) {
                if (!s.isTornado()) continue;
                double dist = Math.hypot(p.getX() - s.x(), p.getZ() - s.z());
                if (dist > 220) continue;
                long key = Field.key((int) Math.floor(s.x()) >> 4, (int) Math.floor(s.z()) >> 4);
                if (tickedTornadoes == null) tickedTornadoes = new HashSet<>();
                if (tickedTornadoes.add(key)) {
                    tickTornadoVortex(s, t);
                }
            }

            // Hurricane eyewall canopy/debris whip, fire quenching, frost/ice & ambient entity wind deflection
            if (fullSync) {
                if (a.weather() == Atmosphere.Weather.HURRICANE || a.weather() == Atmosphere.Weather.DERECHO) {
                    hurricaneDebrisWhip(p, a);
                }
                if (a.rain() > 0.55) {
                    quenchExposedFires(p);
                }
                if ((a.weather() == Atmosphere.Weather.BLIZZARD || a.weather() == Atmosphere.Weather.FREEZING_RAIN)
                    && a.temperature() <= -3.0) {
                    freezeExposedPuddles(p);
                }
            }
            if (physicsTick && a.wind() > 14.5) {
                applyAmbientWindToEntities(p, a, t);
            }

            if (p.isSpectator()) continue;
            boolean exposed = world.isSkyVisible(p.getBlockPos().up());
            if (!exposed) continue;

            // Smooth gusting wind force (survival/adventure players + boats)
            if (physicsTick && !p.isCreative()) {
                double wind = a.wind();
                if (wind > 13.0) {
                    double gustPulse = 0.72 + 0.45 * Math.sin(t * 0.08 + p.getX() * 0.03);
                    double factor = Math.min(0.0068, (wind - 13.0) * 0.00017) * gustPulse * (p.isSneaking() ? 0.30 : 1.0);
                    Entity target = p.hasVehicle() ? p.getVehicle() : p;
                    if (target != null && !WatershedMod.skipExternalCurrent.test(target)) {
                        target.addVelocity(a.windX() * factor, 0, a.windZ() * factor);
                        target.velocityModified = true;
                    }
                }
            }

            if (fullSync && !p.isCreative()) {
                boolean wearingHelmet = !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
                if ((a.weather() == Atmosphere.Weather.HAIL || a.weather() == Atmosphere.Weather.SUPERCELL) && t % 120 == 0) {
                    if (wearingHelmet) {
                        // Helmets block hail impact with a tactile sound cue!
                        world.playSound(null, p.getBlockPos(), net.minecraft.sound.SoundEvents.BLOCK_GLASS_HIT,
                            SoundCategory.WEATHER, 0.55f, 1.45f);
                    } else {
                        p.damage(world.getDamageSources().generic(), 1.0f);
                    }
                }
                if (a.weather() == Atmosphere.Weather.BLIZZARD && t % 80 == 0 && !p.isOnFire()) {
                    // Standing near campfires/torches/lava warms you; armor insulates against freezing chill
                    int warmLight = world.getLightLevel(LightType.BLOCK, p.getBlockPos());
                    if (warmLight < 10) {
                        int armorPieces = 0;
                        for (var stack : p.getArmorItems()) if (!stack.isEmpty()) armorPieces++;
                        int freezeAdd = Math.max(18, 68 - armorPieces * 12);
                        p.setFrozenTicks(Math.min(p.getMinFreezeDamageTicks() + 50, p.getFrozenTicks() + freezeAdd));
                    }
                }
                if (a.weather() == Atmosphere.Weather.FREEZING_RAIN && t % 100 == 0 && !p.isOnFire()
                    && world.getLightLevel(LightType.BLOCK, p.getBlockPos()) < 10) {
                    p.setFrozenTicks(Math.min(p.getMinFreezeDamageTicks() + 20, p.getFrozenTicks() + 30));
                }
                if (a.weather() == Atmosphere.Weather.HEATWAVE && t % 180 == 0 && world.isDay() && !p.isTouchingWater()) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 140, 0, true, false, true));
                }
                if (a.weather() == Atmosphere.Weather.HABOOB && t % 100 == 0) {
                    if (!wearingHelmet) {
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 90, 0, true, false, false));
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 45, 0, true, false, false));
                    } else {
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0, true, false, false));
                    }
                }
                if (a.thunder() > .30 && world.random.nextDouble() < a.thunder() * (a.weather() == Atmosphere.Weather.HURRICANE || a.weather() == Atmosphere.Weather.SUPERCELL || a.weather() == Atmosphere.Weather.TORNADO ? .065 : .030)) {
                    lightning(p, a.weather() == Atmosphere.Weather.DRY_LIGHTNING);
                }
            }
        }
    }

    private void notifyMajorTransition(ServerPlayerEntity player, Atmosphere.Air air) {
        Atmosphere.Weather prev = lastWeather.put(player.getUuid(), air.weather());
        if (prev == null || prev == air.weather()) return;
        Text alert = switch (air.weather()) {
            case TORNADO -> Text.literal("TORNADO NEARBY — Seek underground or solid shelter!").formatted(Formatting.RED, Formatting.BOLD);
            case HURRICANE_EYE -> Text.literal("Entered the Eye of the Hurricane — eerie calm before the rear eyewall").formatted(Formatting.AQUA);
            case HURRICANE -> prev == Atmosphere.Weather.HURRICANE_EYE
                ? Text.literal("Rear Hurricane Eyewall striking!").formatted(Formatting.GOLD, Formatting.BOLD)
                : Text.literal("Hurricane eyewall arriving — Seek sturdy shelter!").formatted(Formatting.GOLD);
            case SUPERCELL -> Text.literal("Rotating Supercell overhead — Watch for hail and funnel clouds").formatted(Formatting.GREEN);
            case HABOOB -> Text.literal("Haboob Sandstorm — Near-zero visibility!").formatted(Formatting.GOLD);
            case BLIZZARD -> Text.literal("Blizzard whiteout — Seek warmth and roof cover").formatted(Formatting.AQUA);
            case AURORA -> Text.literal("Aurora Borealis shimmering across the night sky").formatted(Formatting.GREEN);
            default -> null;
        };
        if (alert != null) {
            player.sendMessage(alert, true);
        }
    }

    /**
     * Real physical 3D tornado vortex loop:
     * - Pulls exposed entities (mobs, items, boats, and survival players) in a realistic tangential swirl + updraft.
     * - Strips loose exposed foliage, wildflowers, tall grass, snow layers, and torches along the narrow inner core
     *   without destroying solid stone/wood bases or chests.
     */
    private void tickTornadoVortex(Atmosphere.Storm s, long tick) {
        int tx = (int) Math.floor(s.x()), tz = (int) Math.floor(s.z());
        if (!world.getChunkManager().isChunkLoaded(tx >> 4, tz >> 4)) return;
        int groundY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, tx, tz);
        double coreR = s.funnelRadius();
        double pullR = Math.max(42.0, coreR * 3.2);
        Box box = new Box(s.x() - pullR, groundY - 8, s.z() - pullR, s.x() + pullR, groundY + 75, s.z() + pullR);

        for (Entity entity : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof ServerPlayerEntity sp && sp.isCreative()))) {
            if (!world.isSkyVisible(entity.getBlockPos().up())) continue;
            double dx = entity.getX() - s.x();
            double dz = entity.getZ() - s.z();
            double dist = Math.hypot(dx, dz);
            if (dist > pullR) continue;
            double inv = 1.0 / Math.max(1.5, dist);
            double norm = 1.0 - dist / pullR;
            double weightScale = (entity instanceof BoatEntity || entity instanceof ItemEntity) ? 1.55
                : (entity instanceof ServerPlayerEntity sp && sp.isSneaking()) ? 0.35 : 1.0;

            double swirl = (0.14 + 0.24 * norm) * s.strength() * weightScale;
            double pull = (0.06 + 0.16 * norm) * s.strength() * weightScale;
            double lift = dist < coreR * 1.45 ? (0.11 + 0.18 * (1.0 - dist / (coreR * 1.45))) * s.strength() * weightScale : 0.0;

            // Cap vertical fling height safely so entities spiral wildly without infinite y-launch
            if (entity.getY() > groundY + 26) lift = 0.0;
            entity.addVelocity((-dz * swirl - dx * pull) * inv, lift, (dx * swirl - dz * pull) * inv);
            entity.velocityModified = true;
            if (dist < coreR * 1.2 && entity instanceof LivingEntity) {
                entity.fallDistance = Math.min(entity.fallDistance, 4.0f); // Cushion spin drop slightly
            }
        }

        // Narrow foliage/loose-debris swath along the funnel touchdown core
        if (tick % 8 == 0) {
            int stripR = Math.max(8, (int) Math.round(coreR * 0.95));
            for (int i = 0; i < 6; i++) {
                int rx = tx + world.random.nextInt(stripR * 2 + 1) - stripR;
                int rz = tz + world.random.nextInt(stripR * 2 + 1) - stripR;
                if ((rx - tx) * (rx - tx) + (rz - tz) * (rz - tz) > stripR * stripR) continue;
                if (!world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) continue;
                int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, rx, rz);
                BlockPos target = new BlockPos(rx, topY - 1, rz);
                BlockState st = world.getBlockState(target);
                if (isTornadoLooseDebris(st)) {
                    world.setBlockState(target, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, st),
                        rx + 0.5, topY + 0.4, rz + 0.5, 4, 0.4, 0.6, 0.4, 0.25);
                    // Occasionally fling a real tumbling FallingBlockEntity into the vortex! (dropItem=false -> zero litter)
                    if (world.random.nextInt(5) == 0 && (st.isIn(BlockTags.LEAVES) || st.isOf(Blocks.SNOW))) {
                        var flung = FallingBlockEntity.spawnFromBlock(world, target.up(), st);
                        if (flung != null) {
                            flung.dropItem = false;
                            double fx = rx + 0.5 - s.x(), fz = rz + 0.5 - s.z();
                            double inv = 1.0 / Math.max(1.0, Math.hypot(fx, fz));
                            flung.setVelocity((-fz * 0.62 - fx * 0.14) * inv, 0.62 + world.random.nextDouble() * 0.35, (fx * 0.62 - fz * 0.14) * inv);
                            flung.velocityModified = true;
                        }
                    }
                }
            }
        }
    }

    /** Applies physical gale wind drift to exposed mobs, dropped items, arrows/projectiles, and vanilla boats. */
    private void applyAmbientWindToEntities(ServerPlayerEntity player, Atmosphere.Air air, long tick) {
        double wind = air.wind();
        double gustPulse = 0.72 + 0.42 * Math.sin(tick * 0.08 + player.getX() * 0.03);
        double baseFactor = Math.min(0.0055, (wind - 14.5) * 0.00014) * gustPulse;
        Box box = player.getBoundingBox().expand(34.0, 14.0, 34.0);
        for (Entity e : world.getOtherEntities(player, box, ent -> !ent.isSpectator()
            && !(ent instanceof ServerPlayerEntity)
            && !WatershedMod.skipExternalCurrent.test(ent))) {
            if (!world.isSkyVisible(e.getBlockPos().up())) continue;
            double scale = (e instanceof ItemEntity) ? 1.85
                : (e instanceof net.minecraft.entity.projectile.ProjectileEntity) ? 1.45
                : (e instanceof BoatEntity) ? 1.25 : 0.72;
            e.addVelocity(air.windX() * baseFactor * scale, 0.0, air.windZ() * baseFactor * scale);
            e.velocityModified = true;
        }
    }

    /** Torrential downpours hiss out exposed open-sky fires and campfires (sheltered hearths stay lit!). */
    private void quenchExposedFires(ServerPlayerEntity player) {
        for (int i = 0; i < 6; i++) {
            int rx = player.getBlockX() + world.random.nextInt(33) - 16;
            int rz = player.getBlockZ() + world.random.nextInt(33) - 16;
            if (!world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) continue;
            int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, rx, rz);
            BlockPos p = new BlockPos(rx, topY - 1, rz);
            BlockState st = world.getBlockState(p);
            if (st.isOf(Blocks.FIRE)) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, rx + 0.5, topY + 0.1, rz + 0.5, 4, 0.2, 0.2, 0.2, 0.02);
            } else if (st.isOf(Blocks.CAMPFIRE) && st.get(CampfireBlock.LIT) && world.random.nextInt(4) == 0) {
                world.setBlockState(p, st.with(CampfireBlock.LIT, false), Block.NOTIFY_ALL);
                world.playSound(null, p, net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.BLOCKS, 0.55f, 1.15f);
                world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, rx + 0.5, topY + 0.2, rz + 0.5, 6, 0.2, 0.25, 0.2, 0.03);
            }
        }
    }

    /** Severe sub-zero blizzards & freezing rain glaze exposed shallow non-ocean water into ice. */
    private void freezeExposedPuddles(ServerPlayerEntity player) {
        for (int i = 0; i < 4; i++) {
            int rx = player.getBlockX() + world.random.nextInt(37) - 18;
            int rz = player.getBlockZ() + world.random.nextInt(37) - 18;
            if (!world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) continue;
            int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, rx, rz);
            BlockPos p = new BlockPos(rx, topY - 1, rz);
            BlockState st = world.getBlockState(p);
            if (st.isOf(Blocks.WATER) && FiniteWater.units(st) == 8 && !Salinity.isSaltwater(world, p)
                && world.isSkyVisible(p.up()) && world.getLightLevel(LightType.BLOCK, p.up()) < 10) {
                world.setBlockState(p, Blocks.ICE.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
    }

    private static boolean isTornadoLooseDebris(BlockState state) {
        return state.isIn(BlockTags.LEAVES) || state.isIn(BlockTags.FLOWERS) || state.isIn(BlockTags.REPLACEABLE_BY_TREES)
            || state.isOf(Blocks.SNOW) || state.isOf(Blocks.TORCH) || state.isOf(Blocks.WALL_TORCH)
            || state.isOf(Blocks.SHORT_GRASS) || state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.FERN);
    }

    private void hurricaneDebrisWhip(ServerPlayerEntity player, Atmosphere.Air air) {
        if (air.wind() < 26.0) return;
        for (int i = 0; i < 3; i++) {
            int rx = player.getBlockX() + world.random.nextInt(37) - 18;
            int rz = player.getBlockZ() + world.random.nextInt(37) - 18;
            if (!world.getChunkManager().isChunkLoaded(rx >> 4, rz >> 4)) continue;
            int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, rx, rz);
            BlockPos pos = new BlockPos(rx, topY - 1, rz);
            BlockState st = world.getBlockState(pos);
            if (st.isIn(BlockTags.LEAVES)) {
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, st),
                    rx + 0.5, topY + 0.2, rz + 0.5, 2, 0.6, 0.3, 0.6, 0.18);
                if (air.wind() > 38.0 && world.random.nextInt(14) == 0) {
                    world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                }
            }
        }
    }

    private void snowpack(ServerPlayerEntity player, Atmosphere.Air air) {
        boolean snowfall = air.temperature() < .8 && air.rain() > .22, melt = air.temperature() > 3;
        if (!snowfall && !melt) return;
        int samples = air.weather() == Atmosphere.Weather.BLIZZARD ? 12 : 6;
        for (int i = 0; i < samples; i++) {
            int x = player.getBlockX() + world.random.nextInt(49) - 24;
            int z = player.getBlockZ() + world.random.nextInt(49) - 24;
            if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;
            var ground = land.ground(x, z);
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - ground.y()) > 4) continue;
            BlockPos p = new BlockPos(x, y, z);
            if (world.getBlockState(p.down()).isOf(Blocks.SNOW)) p = p.down();
            BlockState here = world.getBlockState(p), below = world.getBlockState(p.down());
            if (!world.isSkyVisible(p.up()) || (!below.isIn(BlockTags.DIRT) && !below.isIn(BlockTags.BASE_STONE_OVERWORLD)
                && !below.isOf(Blocks.GRAVEL) && !below.isOf(Blocks.PACKED_ICE) && !below.isOf(Blocks.BLUE_ICE) && !below.isOf(Blocks.SNOW_BLOCK))) continue;
            if (snowfall && here.isAir() && Blocks.SNOW.getDefaultState().canPlaceAt(world, p)) {
                world.setBlockState(p, Blocks.SNOW.getDefaultState(), Block.NOTIFY_ALL);
            } else if (here.isOf(Blocks.SNOW)) {
                int layers = here.get(SnowBlock.LAYERS);
                if (snowfall && layers < (land.glacial(x, z) ? 8 : 5)) {
                    world.setBlockState(p, here.with(SnowBlock.LAYERS, layers + 1), Block.NOTIFY_ALL);
                } else if (melt) {
                    world.setBlockState(p, layers == 1 ? Blocks.AIR.getDefaultState() : here.with(SnowBlock.LAYERS, layers - 1), Block.NOTIFY_ALL);
                }
            }
        }
    }

    private void lightning(ServerPlayerEntity p, boolean dryLightning) {
        int x = p.getBlockX() + world.random.nextInt(89) - 44;
        int z = p.getBlockZ() + world.random.nextInt(89) - 44;
        if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return;
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        var bolt = EntityType.LIGHTNING_BOLT.create(world);
        if (bolt != null) {
            bolt.setCosmetic(!dryLightning);
            bolt.refreshPositionAfterTeleport(x + .5, y, z + .5);
            world.spawnEntity(bolt);
            double dist = Math.hypot(p.getX() - x, p.getZ() - z);
            world.playSound(null, x + 0.5, y + 6, z + 0.5,
                dist < 32 ? WildSounds.THUNDER_CRACK : WildSounds.THUNDER_DISTANT,
                SoundCategory.WEATHER, dist < 32 ? 1.4f : 1.1f, 0.88f + world.random.nextFloat() * 0.24f);
        }
    }
}
