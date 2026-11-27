package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidFillable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.BucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
abstract class BucketItemMixin {
    @Shadow @Final private Fluid fluid;
    @Shadow protected abstract void playEmptyingSound(@Nullable PlayerEntity player, WorldAccess world, BlockPos pos);

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void mcmax$mopShallowPuddleOnSneak(World world, PlayerEntity user, Hand hand,
                                               CallbackInfoReturnable<TypedActionResult<ItemStack>> cir) {
        if (this.fluid != Fluids.EMPTY || !user.isSneaking() || !(world instanceof ServerWorld server)
            || !WatershedMod.hasWatershed(server)) return;
        ItemStack held = user.getStackInHand(hand);
        BlockHitResult hit = FiniteWater.raycastWater(world, user);
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        if (!world.canPlayerModifyAt(user, pos)) return;
        BlockState state = server.getBlockState(pos);
        if (state.isOf(Blocks.WATER) && FiniteWater.units(state) > 0 && FiniteWater.units(state) < 8) {
            var outcome = FiniteWater.tryDrainBucket(server, pos, user);
            if (outcome == FiniteWater.DrainResult.FILLED_BUCKET) {
                ItemStack filled = net.minecraft.item.ItemUsage.exchangeStack(held, user, new ItemStack(net.minecraft.item.Items.WATER_BUCKET));
                user.playSound(net.minecraft.sound.SoundEvents.ITEM_BUCKET_FILL, 1.0f, 1.0f);
                cir.setReturnValue(TypedActionResult.success(filled, true));
            } else if (outcome == FiniteWater.DrainResult.MOPPED_PUDDLE) {
                cir.setReturnValue(TypedActionResult.success(held, true));
            }
        }
    }

    @ModifyArg(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/BucketItem;raycast(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/world/RaycastContext$FluidHandling;)Lnet/minecraft/util/hit/BlockHitResult;"
        ),
        index = 2
    )
    private RaycastContext.FluidHandling mcmax$raycastFiniteWater(RaycastContext.FluidHandling original) {
        return this.fluid == Fluids.EMPTY && original == RaycastContext.FluidHandling.SOURCE_ONLY
            ? RaycastContext.FluidHandling.ANY : original;
    }

    @Inject(method = "placeFluid", at = @At("HEAD"), cancellable = true)
    private void mcmax$conservePlacedWater(@Nullable PlayerEntity player, World world, BlockPos pos,
                                           @Nullable BlockHitResult hitResult, CallbackInfoReturnable<Boolean> cir) {
        if (this.fluid != Fluids.WATER || !(world instanceof ServerWorld server) || !WatershedMod.hasWatershed(server)) return;
        if (world.getDimension().ultrawarm()) return;
        BlockState target = server.getBlockState(pos);
        // Let vanilla handle Waterloggable blocks (stairs, slabs, sluice gates, etc.) cleanly.
        if (target.getBlock() instanceof FluidFillable && !target.isOf(Blocks.WATER)) return;
        if (target.isAir() || target.isOf(Blocks.WATER) || target.isReplaceable()) {
            if (FiniteWater.tryPlaceBucket(server, pos)) {
                playEmptyingSound(player, server, pos);
                cir.setReturnValue(true);
            }
        }
    }
}
