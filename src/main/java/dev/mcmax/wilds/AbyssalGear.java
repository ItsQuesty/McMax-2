package dev.mcmax.wilds;

import dev.mcmax.water.WatershedMod;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.*;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Saltwater collection, sea salt mineral, and legendary Abyssal Boss trophies & gear:
 * - saltwater_bottle (filled by GlassBottleMixin in marine saltwater; boil into sea_salt)
 * - sea_salt (mineral salt for preserving salted rations and abyssal chowder)
 * - leviathan_scale & kraken_eye (trophies from The Abyssal Leviathan and The Abyssal Kraken)
 * - leviathan_fang (aquatic abyssal blade dealing bonus hydro-damage + swim surge in water/rain)
 * - eye_of_the_abyss (abyssal sonar relic granting Water Breathing, Conduit Power, Night Vision & repelling foes)
 */
public final class AbyssalGear {
    /** Seawater scooped from marine saltwater biomes. Drinking it raw causes brine nausea; boil for Sea Salt! */
    public static final class SaltwaterBottleItem extends Item {
        public SaltwaterBottleItem(Settings settings) {
            super(settings);
        }

        @Override public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
            if (user instanceof ServerPlayerEntity sp) {
                Criteria.CONSUME_ITEM.trigger(sp, stack);
                sp.incrementStat(Stats.USED.getOrCreateStat(this));
            }
            if (!world.isClient) {
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 120, 0));
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 180, 0));
            }
            if (user instanceof PlayerEntity player && !player.getAbilities().creativeMode) {
                stack.decrement(1);
                if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
                player.getInventory().insertStack(new ItemStack(Items.GLASS_BOTTLE));
            }
            return stack;
        }

        @Override public int getMaxUseTime(ItemStack stack, LivingEntity user) { return 32; }
        @Override public UseAction getUseAction(ItemStack stack) { return UseAction.DRINK; }
        @Override public SoundEvent getDrinkSound() { return SoundEvents.ENTITY_GENERIC_DRINK; }
        @Override public SoundEvent getEatSound() { return SoundEvents.ENTITY_GENERIC_DRINK; }

        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            return ItemUsage.consumeHeldItem(world, user, hand);
        }
    }

    /** Forged from Leviathan Scales: lethal aquatic blade that surges with bioluminescent power in water and rain. */
    public static final class LeviathanFangItem extends SwordItem {
        public LeviathanFangItem(Settings settings) {
            super(ToolMaterials.NETHERITE, settings);
        }

        @Override public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            boolean result = super.postHit(stack, target, attacker);
            if (!attacker.getWorld().isClient && (attacker.isTouchingWaterOrRain() || target.isTouchingWaterOrRain())) {
                target.damage(attacker.getWorld().getDamageSources().magic(), 4.5f);
                attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE, 70, 0, false, false));
                if (attacker.getWorld() instanceof ServerWorld sw) {
                    sw.spawnParticles(ParticleTypes.GLOW, target.getX(), target.getBodyY(0.5), target.getZ(), 10, 0.35, 0.35, 0.35, 0.04);
                    sw.spawnParticles(ParticleTypes.BUBBLE, target.getX(), target.getBodyY(0.5), target.getZ(), 8, 0.35, 0.35, 0.35, 0.06);
                }
            }
            return result;
        }
    }

    /** Forged from the Kraken's Eye & Leviathan Scales: emits an abyssal sonar pulse for deep-sea mastery. */
    public static final class EyeOfTheAbyssItem extends Item {
        public EyeOfTheAbyssItem(Settings settings) {
            super(settings);
        }

        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (!world.isClient && world instanceof ServerWorld sw) {
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 1200, 0));
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.CONDUIT_POWER, 900, 0));
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1200, 0));
                for (PlayerEntity ally : sw.getEntitiesByClass(PlayerEntity.class, user.getBoundingBox().expand(8.0), p -> p != user)) {
                    ally.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 900, 0));
                    ally.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 900, 0));
                }
                Box pulse = user.getBoundingBox().expand(8.5);
                for (Entity foe : sw.getOtherEntities(user, pulse, e -> e instanceof HostileEntity && e.isAlive())) {
                    Vec3d away = foe.getPos().subtract(user.getPos()).normalize().multiply(1.35);
                    foe.addVelocity(away.x, 0.35, away.z);
                    foe.velocityModified = true;
                }
                sw.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 1.2f, 0.72f);
                sw.spawnParticles(ParticleTypes.SONIC_BOOM, user.getX(), user.getBodyY(0.5), user.getZ(), 1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.GLOW, user.getX(), user.getBodyY(0.5), user.getZ(), 28, 1.4, 0.9, 1.4, 0.06);
                user.getItemCooldownManager().set(this, 200);
                if (!user.getAbilities().creativeMode) {
                    stack.damage(1, user, LivingEntity.getSlotForHand(hand));
                }
            }
            return TypedActionResult.success(stack, world.isClient);
        }
    }

    public static final Item SALTWATER_BOTTLE = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "saltwater_bottle"),
        new SaltwaterBottleItem(new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE))
    );
    public static final Item SEA_SALT = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "sea_salt"),
        new Item(new Item.Settings().maxCount(64))
    );
    public static final Item LEVIATHAN_SCALE = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "leviathan_scale"),
        new Item(new Item.Settings().maxCount(64).rarity(Rarity.RARE))
    );
    public static final Item KRAKEN_EYE = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "kraken_eye"),
        new Item(new Item.Settings().maxCount(16).rarity(Rarity.RARE))
    );
    public static final Item LEVIATHAN_FANG = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "leviathan_fang"),
        new LeviathanFangItem(new Item.Settings()
            .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE, 4, -2.2f))
            .rarity(Rarity.EPIC).fireproof())
    );
    public static final Item EYE_OF_THE_ABYSS = Registry.register(
        Registries.ITEM, Identifier.of("mcmax2", "eye_of_the_abyss"),
        new EyeOfTheAbyssItem(new Item.Settings().maxDamage(64).rarity(Rarity.EPIC).fireproof())
    );

    public static final List<Item> ALL = List.of(
        SALTWATER_BOTTLE, SEA_SALT, LEVIATHAN_SCALE, KRAKEN_EYE, LEVIATHAN_FANG, EYE_OF_THE_ABYSS
    );

    static void initialize() {
        WatershedMod.saltwaterBottle = () -> new ItemStack(SALTWATER_BOTTLE);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(group -> {
            group.add(SEA_SALT);
            group.add(LEVIATHAN_SCALE);
            group.add(KRAKEN_EYE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(group -> group.add(SALTWATER_BOTTLE));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(group -> group.add(LEVIATHAN_FANG));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(group -> group.add(EYE_OF_THE_ABYSS));
    }

    private AbyssalGear() {}
}
