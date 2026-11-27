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
 * THE ABYSSAL LEVIATHAN — Colossal bioluminescent sea-serpent boss of the Abyssal Trenches & Hydrothermal Vents.
 * Multi-phase underwater boss fight:
 * - Phase 1: Stalks the dark trenches; alternates Serpentine Jaw Lunges, Abyssal Pressure Shockwaves, and Tail Sweeps.
 * - Phase 2 (< 50% HP): Enraged crimson/cyan bioluminescence, accelerated lunges, dual sonic waves, and summons Anglerfish.
 */
public final class AbyssalLeviathanEntity extends WaterCreatureEntity {
    public static final int STATE_PATROL = 0;
    public static final int STATE_COIL_TELEGRAPH = 1;
    public static final int STATE_JAW_LUNGE = 2;
    public static final int STATE_SONIC_SHOCKWAVE = 3;
    public static final int STATE_TAIL_SWEEP = 4;

    private static final TrackedData<Integer> ATTACK_STATE =
        DataTracker.registerData(AbyssalLeviathanEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> ENRAGED =
        DataTracker.registerData(AbyssalLeviathanEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final ServerBossBar bossBar = new ServerBossBar(
        Text.translatable("entity.mcmax2.abyssal_leviathan"),
        BossBar.Color.BLUE,
        BossBar.Style.NOTCHED_10
    );

    private int stateTicks;
    private int specialCooldown = 70;
    private boolean spawnedReinforcements;
    private boolean engaged;

    public AbyssalLeviathanEntity(EntityType<? extends AbyssalLeviathanEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 250;
        this.moveControl = new AquaticMoveControl(this, 75, 14, 0.04f, 0.14f, true);
        this.lookControl = new YawAdjustingLookControl(this, 14);
        this.bossBar.setDarkenSky(false);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 320.0)
            .add(EntityAttributes.GENERIC_ARMOR, 10.0)
            .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 6.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.85)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.55)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 14.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0);
    }

    public static boolean canSpawnInAbyss(EntityType<AbyssalLeviathanEntity> type, WorldAccess world,
                                          SpawnReason reason, BlockPos pos, Random random) {
        if (reason == SpawnReason.CHUNK_GENERATION) return false;
        if (pos.getY() > 8 || random.nextInt(50) != 0) return false;
        if (!world.getFluidState(pos).isIn(FluidTags.WATER) || !world.getBlockState(pos).isOf(Blocks.WATER)) {
            return false;
        }
        if (!Salinity.isSaltwater(world, pos)) return false;
        if (!world.getFluidState(pos.up(2)).isIn(FluidTags.WATER)) return false;
        Box territory = new Box(pos).expand(320.0);
        return world.getEntitiesByClass(AbyssalLeviathanEntity.class, territory, Entity::isAlive).isEmpty()
            && world.getEntitiesByClass(AbyssalKrakenEntity.class, territory, Entity::isAlive).isEmpty();
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ATTACK_STATE, STATE_PATROL);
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
        goalSelector.add(1, new MeleeAttackGoal(this, 1.45, true) {
            @Override protected void attack(LivingEntity target) {
                super.attack(target);
                setAttackState(STATE_JAW_LUNGE, 16);
                playSound(dev.mcmax.wilds.WildSounds.LEVIATHAN_ROAR, 0.95f, 0.92f);
            }
        });
        goalSelector.add(2, new SwimAroundGoal(this, 1.0, 20));
        goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 32.0f));

        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 12, true, false,
            p -> p.isTouchingWater() && (!(p instanceof PlayerEntity pl) || (!pl.isCreative() && !pl.isSpectator()))));
        targetSelector.add(3, new ActiveTargetGoal<>(this, ReefSharkEntity.class, 40, true, false, Entity::isTouchingWater));
        targetSelector.add(4, new ActiveTargetGoal<>(this, MantaRayEntity.class, 45, true, false, Entity::isTouchingWater));
    }

    @Override public void mobTick() {
        super.mobTick();
        float pct = getHealth() / getMaxHealth();
        bossBar.setPercent(pct);

        if (!isEnraged() && pct <= 0.50f) {
            dataTracker.set(ENRAGED, true);
            bossBar.setColor(BossBar.Color.RED);
            bossBar.setName(Text.literal("Enraged Abyssal Leviathan"));
            bossBar.setDarkenSky(true);
            playSound(dev.mcmax.wilds.WildSounds.LEVIATHAN_ROAR, 1.15f, 0.80f);
            if (getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.SONIC_BOOM, getX(), getBodyY(0.5), getZ(), 2, 0.8, 0.5, 0.8, 0);
                sw.spawnParticles(ParticleTypes.GLOW, getX(), getBodyY(0.5), getZ(), 45, 2.2, 1.4, 2.2, 0.08);
                if (!spawnedReinforcements) {
                    spawnedReinforcements = true;
                    for (int i = 0; i < 2; i++) {
                        var angler = WildFauna.ABYSSAL_ANGLERFISH.create(sw);
                        if (angler != null) {
                            angler.refreshPositionAndAngles(getX() + (i == 0 ? 5 : -5), getY(), getZ() + 4, random.nextFloat() * 360f, 0);
                            sw.spawnEntity(angler);
                        }
                    }
                }
            }
        }

        if (stateTicks > 0) {
            stateTicks--;
            if (stateTicks == 0) {
                int finished = getAttackState();
                if (finished == STATE_COIL_TELEGRAPH) {
                    executeJawLunge();
                } else {
                    dataTracker.set(ATTACK_STATE, STATE_PATROL);
                }
            }
        }

        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && isTouchingWater()) {
            engaged = true;
            if (specialCooldown > 0) {
                specialCooldown--;
            } else if (getAttackState() == STATE_PATROL) {
                double distSq = squaredDistanceTo(target);
                if (distSq < 42.0) {
                    executeTailSweep();
                } else if (distSq < 196.0 && random.nextBoolean()) {
                    executeSonicShockwave();
                } else if (distSq < 625.0) {
                    // Telegraph coiled jaw lunge!
                    setAttackState(STATE_COIL_TELEGRAPH, isEnraged() ? 16 : 22);
                    playSound(dev.mcmax.wilds.WildSounds.LEVIATHAN_ROAR, 0.95f, 1.05f);
                    if (getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.GLOW, getX(), getBodyY(0.5), getZ(), 26, 1.6, 1.0, 1.6, 0.06);
                    }
                }
                specialCooldown = isEnraged() ? 65 : 100;
            }
        }
    }

    private void executeJawLunge() {
        setAttackState(STATE_JAW_LUNGE, 22);
        LivingEntity target = getTarget();
        if (target == null) return;
        Vec3d dir = target.getPos().add(0, target.getHeight() * 0.5, 0).subtract(getPos()).normalize();
        double speed = isEnraged() ? 1.65 : 1.32;
        setVelocity(dir.multiply(speed));
        velocityModified = true;
        playSound(SoundEvents.ENTITY_DOLPHIN_SPLASH, 0.95f, 0.55f);
        if (getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getBodyY(0.5), getZ(), 32, 1.5, 1.0, 1.5, 0.12);
            for (LivingEntity victim : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(2.8),
                e -> e != this && !(e instanceof AbyssalAnglerfishEntity) && e.isAlive())) {
                victim.damage(getDamageSources().mobAttack(this), isEnraged() ? 17.0f : 13.0f);
                victim.addVelocity(dir.x * 1.1, 0.35, dir.z * 1.1);
                victim.velocityModified = true;
            }
        }
    }

    private void executeSonicShockwave() {
        setAttackState(STATE_SONIC_SHOCKWAVE, 26);
        if (!(getWorld() instanceof ServerWorld sw)) return;
        sw.playSound(null, getBlockPos(), dev.mcmax.wilds.WildSounds.LEVIATHAN_SHOCKWAVE, SoundCategory.HOSTILE, 1.1f, 0.95f);
        double radius = isEnraged() ? 14.0 : 11.5;
        for (int i = 0; i < 16; i++) {
            double ang = (Math.PI * 2.0 * i) / 16.0;
            sw.spawnParticles(ParticleTypes.GLOW, getX() + Math.cos(ang) * 4.5, getBodyY(0.5), getZ() + Math.sin(ang) * 4.5,
                4, 0.4, 0.4, 0.4, 0.05);
            sw.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX() + Math.cos(ang) * 6.5, getBodyY(0.5), getZ() + Math.sin(ang) * 6.5,
                3, 0.3, 0.3, 0.3, 0.15);
        }
        sw.spawnParticles(ParticleTypes.SONIC_BOOM, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
        for (LivingEntity victim : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(radius),
            e -> e != this && !(e instanceof AbyssalAnglerfishEntity) && e.isAlive())) {
            Vec3d push = victim.getPos().subtract(getPos()).normalize();
            victim.damage(getDamageSources().sonicBoom(this), isEnraged() ? 11.0f : 8.5f);
            victim.addVelocity(push.x * 1.35, 0.3, push.z * 1.35);
            victim.velocityModified = true;
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1));
        }
    }

    private void executeTailSweep() {
        setAttackState(STATE_TAIL_SWEEP, 20);
        if (!(getWorld() instanceof ServerWorld sw)) return;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_DOLPHIN_SPLASH, SoundCategory.HOSTILE, 1.5f, 0.45f);
        sw.spawnParticles(ParticleTypes.SPLASH, getX(), getBodyY(0.5), getZ(), 45, 3.0, 1.2, 3.0, 0.2);
        for (LivingEntity victim : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(6.5),
            e -> e != this && !(e instanceof AbyssalAnglerfishEntity) && e.isAlive())) {
            Vec3d push = victim.getPos().subtract(getPos()).normalize();
            victim.damage(getDamageSources().mobAttack(this), isEnraged() ? 14.0f : 10.5f);
            victim.addVelocity(push.x * 1.6, 0.45, push.z * 1.6);
            victim.velocityModified = true;
        }
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (getWorld().isClient && isTouchingWater() && age % 6 == 0) {
            getWorld().addParticle(isEnraged() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.GLOW,
                getX() + (random.nextDouble() - 0.5) * 2.6,
                getBodyY(0.5) + (random.nextDouble() - 0.5) * 1.2,
                getZ() + (random.nextDouble() - 0.5) * 2.6,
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
        nbt.putBoolean("SpawnedReinforcements", spawnedReinforcements);
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        engaged = nbt.getBoolean("Engaged");
        spawnedReinforcements = nbt.getBoolean("SpawnedReinforcements");
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }

    @Override public void setCustomName(Text name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override public int getMinAmbientSoundDelay() { return 280; }
    @Override protected SoundEvent getAmbientSound() { return dev.mcmax.wilds.WildSounds.LEVIATHAN_ROAR; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_ELDER_GUARDIAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return dev.mcmax.wilds.WildSounds.LEVIATHAN_ROAR; }
    @Override public float getSoundPitch() { return 0.95f; }
    @Override public float getSoundVolume() { return 0.95f; }
}
