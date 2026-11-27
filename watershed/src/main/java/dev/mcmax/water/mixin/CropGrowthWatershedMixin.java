package dev.mcmax.water.mixin;

import dev.mcmax.water.Irrigation;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Unifies vanilla crops (Wheat, Carrots, Potatoes, Beetroots, Torchflower) with McMax 2's Watershed hydrology:
 * - Alluvial river/canal/aqueduct irrigation grants a genuine growth surge (+35% vigor).
 * - Local rain showers refresh & gently accelerate crops (+20%).
 * - Hard freezes slow open-sky tender crops unless sheltered (greenhouse roof) or warmed by torches/lanterns;
 *   cold-hardy root crops (Potatoes & Beetroots) naturally resist frost.
 */
@Mixin(CropBlock.class)
abstract class CropGrowthWatershedMixin {
    @Shadow public abstract int getAge(BlockState state);
    @Shadow public abstract int getMaxAge();
    @Shadow public abstract BlockState withAge(int age);

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void mcmax$hydroClimateThrottle(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (!WatershedMod.hasWatershed(world)) return;
        BlockPos soilPos = pos.down();
        BlockState soil = world.getBlockState(soilPos);
        if (!soil.isOf(Blocks.FARMLAND)) return;

        var h = Irrigation.evaluate(world, soilPos);
        int moisture = soil.get(FarmlandBlock.MOISTURE);
        boolean frostHardy = state.isOf(Blocks.POTATOES) || state.isOf(Blocks.BEETROOTS);
        boolean skyVisible = world.isSkyVisible(pos);
        int blockLight = world.getLightLevel(LightType.BLOCK, pos);
        float mult = Irrigation.cropGrowthMultiplier(
            h.kind(), moisture, h.celsius(), skyVisible, blockLight, frostHardy, false, false);
        if (mult < 0.95f && random.nextFloat() > mult) {
            ci.cancel();
        }
    }

    @Inject(method = "randomTick", at = @At("TAIL"))
    private void mcmax$alluvialGrowthBoost(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (!WatershedMod.hasWatershed(world)) return;
        if (world.getBaseLightLevel(pos, 0) < 9) return;
        BlockState nowState = world.getBlockState(pos);
        if (nowState.getBlock() != (Object) this) return;
        int curAge = getAge(nowState);
        if (curAge >= getMaxAge()) return;

        BlockPos soilPos = pos.down();
        BlockState soil = world.getBlockState(soilPos);
        if (!soil.isOf(Blocks.FARMLAND)) return;

        var h = Irrigation.evaluate(world, soilPos);
        int moisture = soil.get(FarmlandBlock.MOISTURE);
        boolean frostHardy = nowState.isOf(Blocks.POTATOES) || nowState.isOf(Blocks.BEETROOTS);
        float mult = Irrigation.cropGrowthMultiplier(
            h.kind(), moisture, h.celsius(), world.isSkyVisible(pos),
            world.getLightLevel(LightType.BLOCK, pos), frostHardy, false, false);
        if (mult > 1.05f && random.nextFloat() < (mult - 1.0f) * 0.45f) {
            world.setBlockState(pos, withAge(Math.min(getMaxAge(), curAge + 1)), Block.NOTIFY_LISTENERS);
            if (h.alluvial() && random.nextInt(4) == 0) {
                world.spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 2, 0.25, 0.15, 0.25, 0.01);
            }
        }
    }
}
