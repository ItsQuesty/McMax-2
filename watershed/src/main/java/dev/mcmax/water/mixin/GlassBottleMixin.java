package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import dev.mcmax.water.Salinity;
import dev.mcmax.water.WatershedMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.GlassBottleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GlassBottleItem.class)
abstract class GlassBottleMixin {
    @Unique private static final ThreadLocal<Boolean> MCMAX_LAST_SALTWATER = ThreadLocal.withInitial(() -> false);

    @ModifyArg(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/GlassBottleItem;raycast(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/world/RaycastContext$FluidHandling;)Lnet/minecraft/util/hit/BlockHitResult;"
        ),
        index = 2
    )
    private RaycastContext.FluidHandling mcmax$raycastShallowWater(RaycastContext.FluidHandling original) {
        return original == RaycastContext.FluidHandling.SOURCE_ONLY ? RaycastContext.FluidHandling.ANY : original;
    }

    @Redirect(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;emitGameEvent(Lnet/minecraft/entity/Entity;Lnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/util/math/BlockPos;)V"
        )
    )
    private void mcmax$consumeWaterForBottle(World world, Entity entity, RegistryEntry<GameEvent> event, BlockPos pos) {
        boolean salty = Salinity.isSaltwater(world, pos);
        MCMAX_LAST_SALTWATER.set(salty);
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server)) {
            FiniteWater.tryFillBottle(server, pos);
        }
        world.emitGameEvent(entity, event, pos);
    }

    @ModifyArg(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/GlassBottleItem;fill(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;"
        ),
        index = 2
    )
    private ItemStack mcmax$fillSaltwaterBottle(ItemStack original) {
        boolean salty = MCMAX_LAST_SALTWATER.get();
        MCMAX_LAST_SALTWATER.set(false);
        if (salty) {
            ItemStack saltStack = WatershedMod.saltwaterBottle.get();
            if (!saltStack.isEmpty()) return saltStack;
        }
        return original;
    }
}
