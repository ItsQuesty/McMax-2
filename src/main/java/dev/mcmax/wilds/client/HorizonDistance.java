package dev.mcmax.wilds.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeGenericObjectRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import dev.mcmax.wilds.weather.WeatherFrame;
import java.util.Objects;

/** Loaded only when the optional Distant Horizons mod is present. */
final class HorizonDistance {
    private static WeatherFrame appliedFrame;
    private static FogLimit fogStart, fogEnd;

    /** The DH shader measures distance as a fraction of the LOD radius. Match the near-terrain
     * visibility in blocks and restore the preceding API value on world or dimension changes. */
    static void syncAtmosphere(WeatherFrame frame) {
        if (frame == appliedFrame || DhApi.Delayed.configs == null) return;
        appliedFrame = frame;
        var graphics = DhApi.Delayed.configs.graphics();
        if (fogStart == null) {
            var far = graphics.fog().farFog();
            fogStart = new FogLimit(far.farFogStartDistance());
            fogEnd = new FogLimit(far.farFogEndDistance());
        }
        if (frame == null || frame.air().fog() < .15 || !graphics.renderingEnabled().getValue()) {
            fogStart.restore();
            fogEnd.restore();
            return;
        }
        float radius = Math.max(16,graphics.chunkRenderDistance().getValue()*16);
        fogStart.limit(frame.air().hazeStartBlocks()/radius);
        fogEnd.limit(frame.air().visibilityBlocks()/radius);
    }

    private static final class FogLimit {
        private final IDhApiConfigValue<Float> setting;
        private Float previous, applied;

        FogLimit(IDhApiConfigValue<Float> setting) { this.setting = setting; }
        void limit(float distance) {
            if (!setting.getCanBeOverrodeByApi()) return;
            Float current = setting.getApiValue();
            if (applied == null || !Objects.equals(current, applied)) previous = current;
            float base = previous == null ? setting.getTrueValue() : previous;
            if (distance >= base) { restore(); return; }
            if (setting.setValue(distance)) applied = distance;
        }
        void restore() {
            if (applied != null && Objects.equals(setting.getApiValue(),applied)) {
                if (previous == null) setting.clearValue();
                else setting.setValue(previous);
            }
            applied = null;
        }
    }
    static void registerWeather() {
        DhApi.events.bind(DhApiBeforeGenericObjectRenderEvent.class, new DhApiBeforeGenericObjectRenderEvent() {
            @Override public void beforeRender(DhApiCancelableEventParam<EventParam> event) {
                if (WildernessClient.frame() != null
                    && "distanthorizons".equalsIgnoreCase(event.value.resourceLocationNamespace)
                    && "clouds".equalsIgnoreCase(event.value.resourceLocationPath)) event.cancelEvent();
            }
        });
    }
    static int blocks(int vanilla) {
        var config=DhApi.Delayed.configs;
        if(config==null || !config.graphics().renderingEnabled().getValue()) return vanilla;
        return Math.max(vanilla,config.graphics().chunkRenderDistance().getValue()*16);
    }
    static String settings() {
        var c=DhApi.Delayed.configs;
        return c==null?"Distant Horizons is initializing":String.format("Distant Horizons • %d chunks • %s",
            c.graphics().chunkRenderDistance().getValue(),c.worldGenerator().distantGeneratorMode().getValue());
    }
    private HorizonDistance() {}
}
