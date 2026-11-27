package dev.mcmax.wilds.mixin;

import dev.mcmax.wilds.client.StormSky;
import dev.mcmax.wilds.client.WildernessClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.client.render.*;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
abstract class SkyMixin {
    @Inject(method="renderSky",at=@At("TAIL"))
    private void mcmax2$sky(Matrix4f view,Matrix4f projection,float delta,Camera camera,boolean thick,Runnable fog,CallbackInfo ci) {
        StormSky.render(view,camera,delta);
    }
    @Inject(method="renderClouds",at=@At("HEAD"),cancellable=true)
    private void mcmax2$replaceClouds(CallbackInfo ci){
        if(WildernessClient.frame()!=null)ci.cancel();
    }
    @Inject(method="renderWeather",at=@At("HEAD"),cancellable=true)
    private void mcmax2$replaceVerticalWeather(CallbackInfo ci){
        // Handled by WeatherEffectsRenderer with true 3D wind-slanted rain, snow, hail, and haboob curtains.
        if(WildernessClient.frame()!=null)ci.cancel();
    }
    @Redirect(method={"renderWeather","tickRainSplashing"},at=@At(value="INVOKE",target="Lnet/minecraft/world/biome/Biome;getPrecipitation(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome$Precipitation;"))
    private Biome.Precipitation mcmax2$precipitation(Biome biome,BlockPos pos){
        var f=WildernessClient.frame();
        if(f==null)return biome.getPrecipitation(pos);
        if(f.air().rain()<.08)return Biome.Precipitation.NONE;
        return f.air().temperature()<1?Biome.Precipitation.SNOW:Biome.Precipitation.RAIN;
    }
}
