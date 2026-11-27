package dev.mcmax.wilds.wildlife;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Macro-scale living world ecology director operating across entire regions:
 * - Timed prey scent trails so cougars, snow leopards, grizzlies, and wolves literally track herds across valleys.
 * - Kill-site carcass beacons drawing scavengers and sparking emergent predator standoffs.
 * - Continental herd migration currents and dawn/dusk riverbank waterhole rhythms shared by McMax and vanilla fauna.
 */
public final class LivingWorldEcology {
    public record ScentNode(double x, double y, double z, long createdTick, boolean largePrey) {}

    public static final class KillSite {
        public final double x, y, z;
        public final long createdTick;
        private int mealsRemaining;

        KillSite(double x, double y, double z, long createdTick, int meals) {
            this.x = x; this.y = y; this.z = z;
            this.createdTick = createdTick;
            this.mealsRemaining = meals;
        }

        public boolean consumeMeal() {
            if (mealsRemaining <= 0) return false;
            mealsRemaining--;
            return true;
        }

        public boolean isDepleted() { return mealsRemaining <= 0; }
    }

    private static final class WorldState {
        final ArrayDeque<ScentNode> scents = new ArrayDeque<>(256);
        final ArrayList<KillSite> kills = new ArrayList<>(32);
    }

    private static final Map<RegistryKey<World>, WorldState> WORLDS = new ConcurrentHashMap<>();
    private static final int MAX_SCENTS = 256;
    private static final long SCENT_TTL = 1200L; // 60 seconds of trackable trail
    private static final long KILL_TTL = 2000L;  // 100 seconds of scavenging window
    private static boolean registered = false;

    private LivingWorldEcology() {}

    public static void register() {
        if (registered) return;
        registered = true;

        ServerTickEvents.END_WORLD_TICK.register(world -> {
            long now = world.getTime();
            if ((now & 31L) != 0L) return;
            WorldState state = WORLDS.get(world.getRegistryKey());
            if (state == null) return;
            synchronized (state) {
                while (!state.scents.isEmpty() && now - state.scents.peekFirst().createdTick() > SCENT_TTL) {
                    state.scents.pollFirst();
                }
                state.kills.removeIf(k -> k.isDepleted() || now - k.createdTick > KILL_TTL);
            }
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!(entity.getWorld() instanceof ServerWorld sw)) return;
            if (entity instanceof AnimalEntity) {
                int meals = (entity instanceof RedDeerEntity || entity instanceof BighornSheepEntity
                    || entity instanceof CaribouEntity || entity instanceof PronghornEntity
                    || entity instanceof WildBoarEntity || entity instanceof CapybaraEntity
                    || entity instanceof PlainsBisonEntity || entity instanceof MooseEntity
                    || entity instanceof JungleTapirEntity
                    || entity instanceof CowEntity || entity instanceof HorseEntity
                    || entity instanceof GrizzlyBearEntity) ? 4 : 2;
                recordKillSite(sw, entity.getX(), entity.getY(), entity.getZ(), meals);
            }
        });
    }

    private static WorldState state(World world) {
        return WORLDS.computeIfAbsent(world.getRegistryKey(), k -> new WorldState());
    }

    /** Leaves a trackable prey scent breadcrumb along the animal's path. */
    public static void recordScent(World world, double x, double y, double z, boolean largePrey) {
        if (world.isClient) return;
        WorldState s = state(world);
        long now = world.getTime();
        synchronized (s) {
            if (s.scents.size() >= MAX_SCENTS) s.scents.pollFirst();
            s.scents.addLast(new ScentNode(x, y, z, now, largePrey));
        }
    }

    /** Finds the freshest prey scent node within search radius (preferring fresher trails leading toward live prey). */
    public static ScentNode findFreshestScent(World world, Vec3d from, double radius, double minDistSq) {
        WorldState s = WORLDS.get(world.getRegistryKey());
        if (s == null) return null;
        long now = world.getTime();
        double maxSq = radius * radius;
        ScentNode best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        synchronized (s) {
            for (ScentNode node : s.scents) {
                long age = now - node.createdTick();
                if (age > SCENT_TTL) continue;
                double dx = node.x() - from.x, dy = node.y() - from.y, dz = node.z() - from.z;
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 < minDistSq || d2 > maxSq) continue;
                // Prefer fresh trails (newer ticks) and larger prey
                double score = -age * 0.08 - Math.sqrt(d2) * 0.35 + (node.largePrey() ? 8.0 : 0.0);
                if (score > bestScore) {
                    bestScore = score;
                    best = node;
                }
            }
        }
        return best;
    }

    public static void recordKillSite(World world, double x, double y, double z, int meals) {
        if (world.isClient) return;
        WorldState s = state(world);
        long now = world.getTime();
        synchronized (s) {
            if (s.kills.size() >= 32) s.kills.removeFirst();
            s.kills.add(new KillSite(x, y, z, now, meals));
        }
    }

    public static KillSite findNearestKillSite(World world, Vec3d from, double radius) {
        WorldState s = WORLDS.get(world.getRegistryKey());
        if (s == null) return null;
        long now = world.getTime();
        double bestSq = radius * radius;
        KillSite best = null;
        synchronized (s) {
            for (KillSite site : s.kills) {
                if (site.isDepleted() || now - site.createdTick > KILL_TTL) continue;
                double dx = site.x - from.x, dy = site.y - from.y, dz = site.z - from.z;
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 < bestSq) {
                    bestSq = d2;
                    best = site;
                }
            }
        }
        return best;
    }

    /**
     * Smooth continental migration heading (unit XZ vector) shared across 512-block regions so whole herds
     * drift coherently across valleys and slowly rotate direction over multi-day seasons.
     */
    public static Vec3d migrationHeading(World world, double x, double z) {
        long dayPhase = world.getTime() / 2400L; // shifts smoothly ~every 2 minutes
        double angle = Math.sin(x * 0.0022 + dayPhase * 0.19) * 1.4
            + Math.cos(z * 0.0022 - dayPhase * 0.13) * 1.4
            + dayPhase * 0.25;
        return new Vec3d(Math.cos(angle), 0.0, Math.sin(angle));
    }

    /** True during golden-hour dawn/dusk when herds naturally gravitate toward river valleys and waterholes. */
    public static boolean isWaterholeHour(World world) {
        long tod = world.getTimeOfDay() % 24000L;
        return tod < 2200L || (tod >= 11500L && tod <= 14200L) || tod >= 22500L;
    }

    /** True if the entity is an active wild predator (McMax apex predator or wild untamed wolf / polar bear). */
    public static boolean isWildPredator(Entity e) {
        if (e instanceof EcosystemAnimal eco) return eco.isPredator() && !eco.isPacified();
        if (e instanceof WolfEntity wolf) return !wolf.isTamed();
        if (e instanceof PolarBearEntity) return true;
        return false;
    }

    /** True for prey mammals/birds that leave scent trails and form fleeing herds. */
    public static boolean isHerdPrey(Entity e) {
        return e instanceof RedDeerEntity || e instanceof BighornSheepEntity
            || e instanceof CaribouEntity || e instanceof PronghornEntity
            || e instanceof CapybaraEntity || e instanceof WildBoarEntity
            || e instanceof PlainsBisonEntity || e instanceof MooseEntity || e instanceof JungleTapirEntity
            || e instanceof CowEntity || e instanceof SheepEntity
            || e instanceof HorseEntity || e instanceof DonkeyEntity
            || e instanceof PigEntity || e instanceof GoatEntity || e instanceof LlamaEntity;
    }

    /** Deterministic individual size scale factor (0.91x..1.09x) seeded from an entity UUID so herds look naturally varied. */
    public static float naturalIndividualScale(long leastSigBits, long mostSigBits) {
        long h = leastSigBits ^ (mostSigBits * 31L);
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        h ^= (h >>> 33);
        float t = ((h & 0xFFFFL) / 65535.0f);
        return 0.91f + t * 0.18f;
    }

    /** Clears caches (for clean test isolation). */
    public static void clearForTests() {
        WORLDS.clear();
    }
}
