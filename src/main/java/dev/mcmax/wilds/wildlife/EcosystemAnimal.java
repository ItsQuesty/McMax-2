package dev.mcmax.wilds.wildlife;

import dev.mcmax.water.WatershedMod;
import java.util.List;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Shared ecological foundation for McMax 2 wildlife:
 * hunger, thirst, storm shelter awareness, predator pacification via dropped food offerings,
 * herd alarm cascades, injury self-preservation, and smoothly blended client animation postures.
 */
public abstract class EcosystemAnimal extends AnimalEntity {
    private static final TrackedData<Byte> POSTURE = DataTracker.registerData(EcosystemAnimal.class, TrackedDataHandlerRegistry.BYTE);

    protected float hunger = 25f;
    protected float thirst = 20f;
    protected int pacifiedTicks;
    protected int alertTicks;
    protected int feedingTicks;
    private int wetTicks;
    private int shakeTicks;
    private long weatherCheckTick = Long.MIN_VALUE;
    private boolean cachedSevereWeather = false;
    protected net.minecraft.util.math.BlockPos homePos;

    // Client-side smooth animation blending timers
    public float postureProgress;
    public float prevPostureProgress;
    public float attackAnimProgress;
    public float prevAttackAnimProgress;
    private WildlifePosture lastClientPosture = WildlifePosture.IDLE;

    protected EcosystemAnimal(EntityType<? extends AnimalEntity> type, World world) {
        super(type, world);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(POSTURE, WildlifePosture.IDLE.id());
    }

    public WildlifePosture posture() {
        return WildlifePosture.byId(dataTracker.get(POSTURE));
    }

    public void setPosture(WildlifePosture posture) {
        if (posture() != posture) dataTracker.set(POSTURE, posture.id());
    }

    @Override public int getMinAmbientSoundDelay() {
        return isPredator() ? 300 : 240;
    }

    public boolean isPredator() { return false; }
    public boolean isDiurnal() { return true; }
    /** True for semi-aquatic mammals & reptiles that swim smoothly and swiftly through rivers and bays. */
    public boolean isAmphibious() { return false; }
    public boolean isHungry() { return hunger >= 45f; }
    public boolean isThirsty() { return thirst >= 48f; }
    public boolean isPacified() { return pacifiedTicks > 0; }
    public boolean isAlert() { return alertTicks > 0; }
    public boolean isBadlyInjured() { return getHealth() < getMaxHealth() * 0.30f; }

    /** Species hook invoked when a player hand-feeds this animal a favorite food item. */
    protected void onPlayerFed(PlayerEntity player, ItemStack stack) {}

    /** Duration in ticks that hand-feeding calms/pacifies this animal. */
    protected int handFeedPacifyTicks() { return isPredator() ? 1800 : 1200; }

    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (isBreedingItem(stack)) {
            int breedingAge = getBreedingAge();
            boolean canBreedNow = !isBaby() && breedingAge == 0 && canEat();
            if (canBreedNow) {
                ActionResult res = super.interactMob(player, hand);
                if (res.isAccepted() && !getWorld().isClient) {
                    satisfyHunger(45f);
                    pacify(handFeedPacifyTicks());
                    onPlayerFed(player, stack);
                }
                return res;
            }
            // Even on breeding cooldown or as a baby/predator, hand-feeding heals, calms, and bonds!
            if (isBaby() || getHealth() < getMaxHealth() || isHungry() || !isPacified() || isPredator()) {
                if (!getWorld().isClient) {
                    if (isBaby()) {
                        growUp(toGrowUpAge(-breedingAge), true);
                    }
                    eat(player, hand, stack);
                    satisfyHunger(45f);
                    heal(4.0f);
                    pacify(handFeedPacifyTicks());
                    playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.85f, 0.95f + random.nextFloat() * 0.15f);
                    if (getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(isPredator() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.HEART,
                            getX(), getY() + getHeight() * 0.85, getZ(), 4, 0.35, 0.25, 0.35, 0.02);
                    }
                    onPlayerFed(player, stack);
                }
                return ActionResult.success(getWorld().isClient);
            }
        }
        return super.interactMob(player, hand);
    }

    @Override public void travel(Vec3d movementInput) {
        if (isAmphibious() && isTouchingWater() && isLogicalSideForUpdatingMovement()) {
            updateVelocity(0.055f, movementInput);
            move(MovementType.SELF, getVelocity());
            setVelocity(getVelocity().multiply(0.90, 0.86, 0.90));
            if (getTarget() == null && !isSubmergedInWater() && getVelocity().y < 0.0) {
                setVelocity(getVelocity().x, getVelocity().y * 0.65, getVelocity().z);
            }
            updateLimbs(false);
            return;
        }
        super.travel(movementInput);
    }

    public void satisfyHunger(float amount) {
        hunger = Math.max(0f, hunger - amount);
        heal(Math.min(4f, amount * 0.08f));
    }

    public void satisfyThirst() {
        thirst = 0f;
    }

    public net.minecraft.util.math.BlockPos homePos() { return homePos; }
    public void setHomePos(net.minecraft.util.math.BlockPos pos) { this.homePos = pos == null ? null : pos.toImmutable(); }

    public void pacify(int ticks) {
        pacifiedTicks = Math.max(pacifiedTicks, ticks);
        setTarget(null);
        setAttacker(null);
    }

    public void triggerAlert(int ticks) {
        alertTicks = Math.max(alertTicks, ticks);
        if (posture() == WildlifePosture.RESTING || posture() == WildlifePosture.GRAZING || posture() == WildlifePosture.DRINKING) {
            setPosture(WildlifePosture.ALERT);
        }
    }

    /** Alerts nearby herd/flock prey species when a predator is spotted or an animal is attacked. */
    public void broadcastAlarm(double radius) {
        if (getWorld().isClient) return;
        List<EcosystemAnimal> nearby = getWorld().getEntitiesByClass(
            EcosystemAnimal.class, getBoundingBox().expand(radius, 6.0, radius),
            other -> other != this && !other.isPredator() && other.isAlive()
        );
        for (EcosystemAnimal mate : nearby) {
            mate.triggerAlert(120);
        }
    }

    public boolean inSevereWeather() {
        long now = getWorld().getTime();
        if (now - weatherCheckTick < 40L) return cachedSevereWeather;
        weatherCheckTick = now;
        boolean severe = false;
        if (getWorld() instanceof ServerWorld sw) {
            var air = WatershedMod.weather.at(sw, getBlockX(), getBlockZ());
            if (air.runoff() > 0.34 || air.windX() * air.windX() + air.windZ() * air.windZ() > 256.0) {
                severe = true;
            }
        }
        if (!severe && getWorld().isRaining() && getWorld().isSkyVisible(getBlockPos())) {
            severe = true;
        }
        cachedSevereWeather = severe;
        return severe;
    }

    @Override public boolean damage(DamageSource source, float amount) {
        boolean hurt = super.damage(source, amount);
        if (hurt && !getWorld().isClient) {
            pacifiedTicks = 0;
            triggerAlert(160);
            if (!isPredator()) broadcastAlarm(18.0);
        }
        return hurt;
    }

    @Override public boolean onKilledOther(ServerWorld world, LivingEntity other) {
        boolean res = super.onKilledOther(world, other);
        if (isPredator()) {
            satisfyHunger(65f);
            feedingTicks = 80;
            setPosture(WildlifePosture.GRAZING);
            world.spawnParticles(ParticleTypes.CRIT, other.getX(), other.getY() + 0.4, other.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
        }
        return res;
    }

    @Override public void tickMovement() {
        super.tickMovement();
        if (getWorld().isClient) {
            WildlifePosture cur = posture();
            prevPostureProgress = postureProgress;
            if (cur != lastClientPosture) {
                postureProgress = 0f;
                prevPostureProgress = 0f;
                lastClientPosture = cur;
            }
            postureProgress = Math.min(1f, postureProgress + 0.14f);
            prevAttackAnimProgress = attackAnimProgress;
            attackAnimProgress = cur == WildlifePosture.ATTACKING || cur == WildlifePosture.POUNCING
                ? Math.min(1f, attackAnimProgress + 0.25f)
                : Math.max(0f, attackAnimProgress - 0.15f);
            return;
        }

        if (age % 20 == 0) {
            hunger = Math.min(100f, hunger + (isPredator() ? 0.55f : 0.40f));
            thirst = Math.min(100f, thirst + 0.35f);
            // Moving prey leave timed scent breadcrumbs for tracking predators!
            if (!isPredator() && getVelocity().horizontalLengthSquared() > 0.0012) {
                boolean large = this instanceof RedDeerEntity || this instanceof BighornSheepEntity
                    || this instanceof CaribouEntity || this instanceof PronghornEntity
                    || this instanceof CapybaraEntity || this instanceof WildBoarEntity
                    || this instanceof PlainsBisonEntity || this instanceof MooseEntity
                    || this instanceof JungleTapirEntity;
                LivingWorldEcology.recordScent(getWorld(), getX(), getY(), getZ(), large);
            }
        }
        // Wet-fur shake-off after exiting water or stepping out of rain!
        boolean wetNow = isTouchingWater() || (getWorld().isRaining() && (age & 3) == 0 && getWorld().isSkyVisible(getBlockPos()));
        if (wetNow) {
            wetTicks = Math.min(160, wetTicks + 1);
        } else if (wetTicks >= 55 && shakeTicks == 0 && getTarget() == null
            && !(this instanceof MarshCrocodileEntity) && !(this instanceof GoldenEagleEntity)
            && isOnGround() && random.nextInt(14) == 0) {
            wetTicks = 0;
            shakeTicks = 28;
            setPosture(WildlifePosture.SHAKING);
            playSound(net.minecraft.sound.SoundEvents.ENTITY_WOLF_SHAKE, 0.30f, getSoundPitch());
        } else if (wetTicks > 0 && age % 10 == 0) {
            wetTicks--;
        }
        if (shakeTicks > 0) {
            shakeTicks--;
            if (getWorld() instanceof ServerWorld sw && shakeTicks % 3 == 0) {
                sw.spawnParticles(ParticleTypes.SPLASH, getX(), getY() + getHeight() * 0.55, getZ(),
                    4, getWidth() * 0.45, 0.25, getWidth() * 0.45, 0.14);
            }
            if (shakeTicks == 0 && posture() == WildlifePosture.SHAKING) setPosture(WildlifePosture.IDLE);
        }
        if (pacifiedTicks > 0) pacifiedTicks--;
        if (alertTicks > 0) {
            alertTicks--;
            if (alertTicks == 0 && posture() == WildlifePosture.ALERT) setPosture(WildlifePosture.IDLE);
        }
        if (feedingTicks > 0) {
            feedingTicks--;
            if (feedingTicks == 0 && posture() == WildlifePosture.GRAZING) setPosture(WildlifePosture.IDLE);
        }
    }

    public float smoothPosture(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevPostureProgress, postureProgress);
    }

    public float smoothAttack(float tickDelta) {
        return MathHelper.lerp(tickDelta, prevAttackAnimProgress, attackAnimProgress);
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putFloat("McMaxHunger", hunger);
        nbt.putFloat("McMaxThirst", thirst);
        nbt.putInt("McMaxPacified", pacifiedTicks);
        if (homePos != null) nbt.putLong("McMaxHome", homePos.asLong());
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("McMaxHunger")) hunger = nbt.getFloat("McMaxHunger");
        if (nbt.contains("McMaxThirst")) thirst = nbt.getFloat("McMaxThirst");
        if (nbt.contains("McMaxPacified")) pacifiedTicks = nbt.getInt("McMaxPacified");
        if (nbt.contains("McMaxHome")) homePos = net.minecraft.util.math.BlockPos.fromLong(nbt.getLong("McMaxHome"));
    }
}
