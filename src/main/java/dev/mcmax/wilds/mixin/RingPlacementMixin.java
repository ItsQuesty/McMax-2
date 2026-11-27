package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.ContinentalSource;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructurePlacementCalculator.class)
abstract class RingPlacementMixin {
    @Shadow @Final private BiomeSource biomeSource;
    // Vanilla launches 128 remote biome searches to nudge stronghold ring coordinates on first generation.
    // Keep the seeded ring positions. Individual structures still run their normal placement checks.
    @Inject(method="method_46698",at=@At("HEAD"),cancellable=true)
    private void mcmax2$ring(int x,int z,RegistryEntryList<Biome> preferred,Random random,CallbackInfoReturnable<ChunkPos> result) {
        if(biomeSource instanceof ContinentalSource) result.setReturnValue(new ChunkPos(x,z));
    }
}
