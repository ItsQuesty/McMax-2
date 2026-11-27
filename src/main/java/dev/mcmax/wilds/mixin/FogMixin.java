package dev.mcmax.wilds.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.mcmax.wilds.client.WildernessClient;
import dev.mcmax.wilds.weather.Atmosphere;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
abstract class FogMixin {
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void mcmax2$mist(Camera camera, BackgroundRenderer.FogType type, float distance, boolean thick, float delta, CallbackInfo ci) {
        var f = WildernessClient.frame();
        if (f == null || thick || type != BackgroundRenderer.FogType.FOG_TERRAIN || camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        if (camera.getFocusedEntity() instanceof LivingEntity living &&
            (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS))) return;
        var client = MinecraftClient.getInstance();
        var air = f.air();
        boolean extended = WildernessClient.sight(client) > client.options.getViewDistance().getValue() * 16;
        if (extended || air.fog() >= .15) {
            float end = air.visibilityBlocks(), start = air.hazeStartBlocks();
            RenderSystem.setShaderFogEnd(extended ? end : Math.min(RenderSystem.getShaderFogEnd(), end));
            RenderSystem.setShaderFogStart(extended ? start : Math.min(RenderSystem.getShaderFogStart(), start));
        }
        // Subtle atmospheric color grading for dramatic weather events (ochre haboob, green-slate supercell/tornado, icy blizzard, ashfall)
        float[] cur = RenderSystem.getShaderFogColor();
        float[] target = switch (air.weather()) {
            case HABOOB -> new float[]{0.76f, 0.52f, 0.28f, 0.65f};
            case DUST -> new float[]{0.72f, 0.56f, 0.38f, 0.34f};
            case TORNADO, SUPERCELL -> new float[]{0.24f, 0.34f, 0.29f, 0.56f};
            case HURRICANE, DERECHO -> new float[]{0.28f, 0.34f, 0.42f, 0.48f};
            case BLIZZARD -> new float[]{0.86f, 0.91f, 0.96f, 0.58f};
            case ASHFALL -> new float[]{0.32f, 0.28f, 0.26f, 0.55f};
            case HEATWAVE -> new float[]{0.86f, 0.72f, 0.52f, 0.22f};
            default -> null;
        };
        float flash = WildernessClient.lightningFlash();
        if (target != null || flash > 0.02f) {
            float r = cur[0], g = cur[1], b = cur[2];
            if (target != null) {
                float blend = target[3] * (float) Math.clamp(0.45 + air.fog() * 0.65, 0.25, 1.0);
                float day = client.world != null ? (0.35f + 0.65f * client.world.getSkyBrightness(delta)) : 1.0f;
                r = r + (target[0] * day - r) * blend;
                g = g + (target[1] * day - g) * blend;
                b = b + (target[2] * day - b) * blend;
            }
            if (flash > 0.02f) {
                r = Math.min(1f, r + flash * 0.38f);
                g = Math.min(1f, g + flash * 0.42f);
                b = Math.min(1f, b + flash * 0.52f);
            }
            RenderSystem.setShaderFogColor(r, g, b, cur[3]);
        }
    }
}
