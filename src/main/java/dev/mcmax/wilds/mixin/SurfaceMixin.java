package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.*;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NoiseChunkGenerator.class)
abstract class SurfaceMixin {
    @Inject(method="buildSurface(Lnet/minecraft/world/ChunkRegion;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/world/chunk/Chunk;)V",at=@At("RETURN"))
    private void mcmax2$paint(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk, CallbackInfo ci) {
        if(((NoiseChunkGenerator)(Object)this).getBiomeSource() instanceof ContinentalSource source)
            SurfacePainter.apply(source,chunk,region.getSeed());
    }
}
