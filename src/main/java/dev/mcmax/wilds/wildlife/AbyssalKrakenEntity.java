package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.Salinity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.control.AquaticMoveControl;
import net.minecraft.entity.ai.control.YawAdjustingLookControl;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.ai.pathing.SwimNavigation;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/**
 * THE ABYSSAL KRAKEN — Colossal 8-tentacled cephalopod boss lurking in the Abyssal Trenches & Hydrothermal Vents.
 * Multi-phase deep-sea boss fight:
 * - Whirlpool Maelstrom Pull: Generates a swirling vortex pulling swimmers & boats inward toward its beak.
 * - Crushing Tentacle Slam: Rears all 8 tentacles then smashes down with devastating AoE shockwave.
 * - Abyssal Ink Barrage: Blinds targets in pitch-black ink while jet-propelling sideways to flank.
 * - Phase 2 (< 50% HP): Enraged bioluminescent pulse, faster jet dashes, and releases stinging Abyssal Jellyfish.
 */
public final class AbyssalKrakenEntity extends WaterCreatureEntity {
    public static final int STATE_DRIFT = 0;
    public static final int STATE_MAELSTROM = 1;
    public static final int STATE_SLAM_WINDUP = 2;
    public static final int STATE_SLAM_STRIKE = 3;
    public static final int STATE_INK_BARRAGE = 4;
    public static final int STATE_JET_DASH = 5;

    private static final TrackedData<Integer> ATTACK_STATE =
        DataTracker.registerData(AbyssalKrakenEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> ENRAGED =
        DataTracker.registerData(AbyssalKrakenEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final ServerBossBar bossBar = new ServerBossBar(
        Text.translatable("entity.mcmax2.abyssal_kraken"),
        BossBar.Color.PURPLE,
        BossBar.Style.NOTCHED_10
    );

    private int stateTicks;
    private int specialCooldown = 65;
    private boolean spawnedJellyfish;
    private boolean engaged;

    public AbyssalKrakenEntity(EntityType<? extends AbyssalKrakenEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 250;
        this.moveControl = new AquaticMoveControl(this, 75, 14, 0.035f, 0.12f, true);
        this.lookControl = new YawAdjustingLookControl(this, 12);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 300.0)
            .add(EntityAttributes.GENERIC_ARMOR, 8.0)
            .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 5.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.90)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.38)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 13.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0);
    }

    public static boolean canSpawnInAbyss(EntityType<AbyssalKrakenEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        if (reason == SpawnReason.CHUNK_GENERATION) return false;
        if (pos.getY() > 8 || random.nextInt(45) != 0) return false;
        if (!world.getFluidState(pos).isIn(FluidTags.WATER) || !world.getBlockState(pos).isOf(Blocks.WATER)) {
            return false;
        }
        if (!Salinity.isSaltwater(world, pos)) return false;
        if (!world.getFluidState(pos.up(3)).isIn(FluidTags.WATER)) return false;
        Box territory = new Box(pos).expand(320.0);
        return world.getEntitiesByClass(AbyssalKrakenEntity.class, territory, Entity::isAlive).isEmpty()
            && world.getEntitiesByClass(AbyssalLeviathanEntity.class, territory, Entity::isAlive).isEmpty();
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ATTACK_STATE, STATE_DRIFT);
        builder.add(ENRAGED, false);
    }

    public int getAttackState() { return dataTracker.get(ATTACK_STATE); }
    public boolean isEnraged() { return dataTracker.get(ENRAGED); }
    private void setAttackState(int state, int duration) {
        dataTracker.set(ATTACK_STATE, state);
        this.stateTicks = duration;
    }

    @Override protected EntityNavigation createNavigation(World world) {
        return new SwimNavigation(this, world);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new MoveIntoWaterGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.35, true) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setAttackState(STATE_SLAM_STRIKE, 14);
                playSound(SoundEvents.ENTITY_SQUID_SQUIRT, 1.2f, 0.45f);
            }
        });
        goalSelector.add(2, new SwimAroundGoal(this, 0.95, 22));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 32.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 12, true, false,
            p -> p.isTouchingWater() && (!(p instanceof PlayerEntity pl) || (!pl.isCreative() && !pl.isSpectator()))));
        targetSelector.add(3, new ActiveTargetGoal<>(this, GiantNautilusEntity.class, 40, true, false, Entity::isTouchingWater));
        targetSelector.add(4, new ActiveTargetGoal<>(this, ReefSharkEntity.class, 40, true, false, Entity::isTouchingWater));
    }

    @Override public void mobTick() {
        super.mobTick();
        float pct = getHealth() / getMaxHealth();
        bossBar.setPercent(pct);

        if (!isEnraged() && pct <= 0.50f) {
            dataTracker.set(ENRAGED, true);
            bossBar.setColor(BossBar.Color.RED);
            bossBar.setName(Text.literal("Enraged Abyssal Kraken"));
            bossBar.setDarkenSky(true);
            playSound(dev.mcmax.wilds.WildSounds.KRAKEN_CALL, 1.15f, 0.85f);
            if (getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.SQUID_INK, getX(), getBodyY(0.5), getZ(), 60, 2.5, 1.8, 2.5, 0.14);
                if (!spawnedJellyfish) {
                    spawnedJellyfish = true;
                    for (int i = 0; i < 3; i++) {
                        double ang = i * (Math.PI * 2.0 / 3.0);
                        var jelly = WildFauna.ABYSSAL_JELLYFISH.create(sw);
                        if (jelly != null) {
                            jelly.refreshPositionAndAngles(getX() + Math.cos(ang) * 4.5, getY() + 1.0, getZ() + Math.sin(ang) * 4.5, 0, 0);
                            sw.spawnEntity(jelly);
                        }
                    }
                }
            }
        }

        int current = getAttackState();
        if (current == STATE_MAELSTROM && stateTicks > 0) {
            tickMaelstromPull();
        }

        if (stateTicks > 0) {
            stateTicks--;
            if (stateTicks == 0) {
                if (current == STATE_SLAM_WINDUP) {
                    executeTentacleSlam();
                } else {
                    dataTracker.set(ATTACK_STATE, STATE_DRIFT);
                }
            }
        }

        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && isTouchingWater()) {
            engaged = true;
            if (specialCooldown > 0) {
                specialCooldown--;
            } else if (getAttackState() == STATE_DRIFT) {
                double distSq = squaredDistanceTo(target);
                int roll = random.nextInt(4);
                if (distSq < 90.0 && roll <= 1) {
                    // Tentacle Slam Windup
                    setAttackState(STATE_SLAM_WINDUP, isEnraged() ? 16 : 22);
                    playSound(dev.mcmax.wilds.WildSounds.KRAKEN_CALL, 1.0f, 1.05f);
                } else if (distSq < 324.0 && roll == 2) {
                    // Whirlpool Maelstrom Pull
                    setAttackState(STATE_MAELSTROM, isEnraged() ? 56 : 46);
                    playSound(dev.mcmax.wilds.WildSounds.KRAKEN_MAELSTROM, 1.05f, 0.95f);
                } else if (distSq < 225.0) {
                    executeInkBarrage(target);
                } else {
                    executeJetDash(target);
                }
                specialCooldown = isEnraged() ? 60 : 95;
            }
        }
    }

    private void tickMaelstromPull() {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        double radius = isEnraged() ? 19.0 : 16.0;
        double pullStrength = isEnraged() ? 0.145 : 0.11;
        if (stateTicks % 3 == 0) {
            for (int i = 0; i < 8; i++) {
                double ang = (stateTicks * 0.35) + i * (Math.PI * 0.25);
                double r = 3.5 + (stateTicks % 8) * 1.1;
                sw.spawnParticles(ParticleTypes.BUBBLE, getX() + Math.cos(ang) * r, getBodyY(0.4),
                    getZ() + Math.sin(ang) * r, 2, 0.2, 0.2, 0.2, 0.08);
            }
        }
        for (Entity e : sw.getOtherEntities(this, getBoundingBox().expand(radius),
            ent -> !(ent instanceof AbyssalJellyfishEntity) && ent.isAlive() && !ent.isSpectator())) {
            if (e instanceof PlayerEntity p && p.getAbilities().creativeMode) continue;
            Vec3d toKraken = getPos().add(0, 1.0, 0).subtract(e.getPos());
            double dist = toKraken.length();
            if (dist < 1.5 || dist > radius) continue;
            Vec3d inward = toKraken.normalize();
            // Tangential swirl + inward suction
            Vec3d swirl = new Vec3d(-inward.z * 0.35, 0, inward.x * 0.35);
            Vec3d force = inward.add(swirl).multiply(pullStrength * (1.2 - dist / (radius * 1.4)));
            e.addVelocity(force.x, force.y * 0.65, force.z);
            e.velocityModified = true;
        }
    }

    private void executeTentacleSlam() {
        setAttackState(STATE_SLAM_STRIKE, 18);
        if (!(getWorld() instanceof ServerWorld sw)) return;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1.25f, 0.55f);
        sw.spawnParticles(ParticleTypes.EXPLOSION, getX(), getBodyY(0.4), getZ(), 6, 3.0, 1.0, 3.0, 0.1);
        sw.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getBodyY(0.4), getZ(), 50, 3.8, 1.4, 3.8, 0.18);
        double radius = isEnraged() ? 10.5 : 8.8;
        for (LivingEntity victim : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(radius),
            e -> e != this && !(e instanceof AbyssalJellyfishEntity) && e.isAlive())) {
            victim.damage(getDamageSources().mobAttack(this), isEnraged() ? 16.0f : 12.5f);
            Vec3d away = victim.getPos().subtract(getPos()).normalize();
            victim.addVelocity(away.x * 1.15, -0.45, away.z * 1.15);
            victim.velocityModified = true;
        }
    }

    private void executeInkBarrage(LivingEntity target) {
        setAttackState(STATE_INK_BARRAGE, 24);
        if (!(getWorld() instanceof ServerWorld sw)) return;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_SQUID_SQUIRT, SoundCategory.HOSTILE, 1.6f, 0.45f);
        sw.spawnParticles(ParticleTypes.SQUID_INK, getX(), getBodyY(0.5), getZ(), 90, 3.2, 2.2, 3.2, 0.18);
        for (LivingEntity victim : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(13.0),
            e -> e != this && !(e instanceof AbyssalJellyfishEntity) && e.isAlive())) {
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 80, 0));
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 100, 0));
        }
        // Jet-propel laterally/backward through the ink cloud to flank!
        Vec3d away = getPos().subtract(target.getPos()).normalize();
        Vec3d flank = new Vec3d(-away.z, 0.1, away.x).multiply(random.nextBoolean() ? 1.0 : -1.0);
        setVelocity(away.multiply(0.6).add(flank.multiply(0.85)));
        velocityModified = true;
    }

    private void executeJetDash(LivingEntity target) {
        setAttackState(STATE_JET_DASH, 20);
        Vec3d toward = target.getPos().add(0, target.getHeight() * 0.5, 0).subtract(getPos()).normalize();
        setVelocity(toward.multiply(isEnraged() ? 1.48 : 1.18));
        velocityModified = true;
        playSound(SoundEvents.ENTITY_GLOW_SQUID_SQUIRT, 1.4f, 0.48f);
        if (getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getBodyY(0.5), getZ(), 28, 1.2, 1.2, 1.2, 0.15);
        }
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (getWorld().isClient && isTouchingWater() && age % 7 == 0) {
            getWorld().addParticle(isEnraged() ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.GLOW,
                getX() + (random.nextDouble() - 0.5) * 2.4,
                getBodyY(0.5) + (random.nextDouble() - 0.5) * 2.0,
                getZ() + (random.nextDouble() - 0.5) * 2.4,
                0, 0.02, 0);
        }
    }

    @Override public boolean damage(DamageSource source, float amount) {
        engaged = true;
        return super.damage(source, amount);
    }

    @Override public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        bossBar.addPlayer(player);
    }

    @Override public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        bossBar.removePlayer(player);
    }

    @Override public boolean cannotDespawn() { return engaged || super.cannotDespawn(); }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("Engaged", engaged);
        nbt.putBoolean("SpawnedJellyfish", spawnedJellyfish);
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        engaged = nbt.getBoolean("Engaged");
        spawnedJellyfish = nbt.getBoolean("SpawnedJellyfish");
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }

    @Override public void setCustomName(Text name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override public int getMinAmbientSoundDelay() { return 280; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.KRAKEN_CALL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_GLOW_SQUID_HURT; }
    @Override protected SoundEvent getDeathSound() { return dev.mcmax.wilds.WildSounds.KRAKEN_CALL; }
    @Override public float getSoundPitch() { return 0.92f; }
    @Override public float getSoundVolume() { return 0.95f; }
}
