package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.ContinentalSource;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
abstract class ServerWeatherMixin {
    @Inject(method="tickWeather",at=@At("HEAD"),cancellable=true)
    private void mcmax2$regionalWeather(CallbackInfo ci) {
        var w=(ServerWorld)(Object)this;
        if(w.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource) ci.cancel();
    }
}
