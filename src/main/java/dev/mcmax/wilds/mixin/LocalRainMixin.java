package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.weather.WeatherService;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
abstract class LocalRainMixin {
    @Inject(method="hasRain",at=@At("HEAD"),cancellable=true)
    private void mcmax2$rain(BlockPos p,CallbackInfoReturnable<Boolean> result) {
        if((Object)this instanceof ServerWorld w && w.getServer().isOnThread()) {
            var weather=WeatherService.in(w);
            if(weather!=null && w.getChunkManager().isChunkLoaded(p.getX()>>4,p.getZ()>>4)) {
                var air=weather.atGround(p.getX(),p.getZ()).air();
                result.setReturnValue(air.rain()>.18 && air.temperature()>1 && w.isSkyVisible(p));
            }
        }
    }
}
