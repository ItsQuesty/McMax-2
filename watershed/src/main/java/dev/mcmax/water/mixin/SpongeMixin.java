package dev.mcmax.water.mixin;

import dev.mcmax.water.FiniteWater;
import dev.mcmax.water.WatershedMod;
import net.minecraft.block.SpongeBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpongeBlock.class)
abstract class SpongeMixin {
    @Inject(method = "absorbWater", at = @At("HEAD"))
    private void mcmax$beginSpongeAbsorb(World world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof ServerWorld server && WatershedMod.hasWatershed(server)) {
            FiniteWater.setSpongeAbsorbing(true);
        }
    }

    @Inject(method = "absorbWater", at = @At("RETURN"))
    private void mcmax$wakeAfterSponge(World world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        FiniteWater.setSpongeAbsorbing(false);
        if (!cir.getReturnValue() || !(world instanceof ServerWorld server) || !WatershedMod.hasWatershed(server)) return;
        for (BlockPos p : BlockPos.iterate(pos.add(-7, -7, -7), pos.add(7, 7, 7))) {
            if (Math.abs(p.getX() - pos.getX()) + Math.abs(p.getY() - pos.getY()) + Math.abs(p.getZ() - pos.getZ()) == 7) {
                if (server.getChunkManager().isChunkLoaded(p.getX() >> 4, p.getZ() >> 4)) {
                    WatershedMod.wakeAround(server, p);
                }
            }
        }
    }
}
