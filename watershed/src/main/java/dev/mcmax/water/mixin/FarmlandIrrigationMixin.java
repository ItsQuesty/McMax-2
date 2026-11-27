package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import dev.mcmax.water.Irrigation;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FarmlandBlock.class)
abstract class FarmlandIrrigationMixin {
    @Inject(method = "isWaterNearby", at = @At("HEAD"), cancellable = true)
    private static void mcmax$detectSunkenAndFiniteWater(WorldView world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server)) {
            cir.setReturnValue(Irrigation.hasFiniteWaterNearby(server, pos));
        }
    }

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void mcmax$finiteIrrigationTick(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (!WatershedMod.hasWatershed(world)) return;
        ci.cancel();
        int moisture = state.get(FarmlandBlock.MOISTURE);
        var hydration = Irrigation.evaluate(world, pos);
        if (hydration.wet()) {
            int target = hydration.targetMoisture();
            if (moisture < target) {
                int next = hydration.sustained() ? target : Math.min(target, moisture + 2);
                world.setBlockState(pos, state.with(FarmlandBlock.MOISTURE, next), Block.NOTIFY_LISTENERS);
            } else if (moisture > target) {
                world.setBlockState(pos, state.with(FarmlandBlock.MOISTURE, moisture - 1), Block.NOTIFY_LISTENERS);
            }
            // Open-sky local rainstorms naturally refill nearby partially-depleted finite farm basins/cisterns!
            if (hydration.kind() == Irrigation.SourceKind.RAIN_FED && random.nextInt(3) == 0) {
                Irrigation.tryCatchRainwater(world, pos);
            }
            // Isolated non-watershed puddles slowly feed dry-weather crops (evaporating faster in scorching heatwaves).
            if (!hydration.sustained() && hydration.source() != null) {
                int drawOdds = hydration.celsius() >= 34.0 ? 14 : 24;
                if (random.nextInt(drawOdds) == 0) {
                    FiniteWater.consumeUnits(world, hydration.source(), 1);
                }
            }
        } else if (moisture > 0) {
            int dryStep = hydration.celsius() >= 34.0 && moisture > 1 ? 2 : 1;
            world.setBlockState(pos, state.with(FarmlandBlock.MOISTURE, Math.max(0, moisture - dryStep)), Block.NOTIFY_LISTENERS);
        } else if (!world.getBlockState(pos.up()).isIn(BlockTags.MAINTAINS_FARMLAND)) {
            FarmlandBlock.setToDirt(null, state, world, pos);
        }
    }
}
