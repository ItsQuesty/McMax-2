package dev.mcmax.wilds.weather;

import java.util.*;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record WeatherFrame(Atmosphere.Air air, List<Atmosphere.Storm> storms, long time) implements CustomPayload {
    public static final Id<WeatherFrame> ID = new Id<>(Identifier.of("mcmax2", "weather"));
    public static final PacketCodec<RegistryByteBuf, WeatherFrame> CODEC = PacketCodec.of(WeatherFrame::write, WeatherFrame::read);

    @Override public Id<WeatherFrame> getId() { return ID; }

    private void write(RegistryByteBuf b) {
        b.writeVarLong(time);
        b.writeEnumConstant(air.weather());
        for (double v : new double[]{
            air.temperature(), air.humidity(), air.pressure(), air.windX(), air.windZ(),
            air.rain(), air.thunder(), air.cloud(), air.fog()
        }) {
            b.writeFloat((float) v);
        }
        b.writeVarInt(storms.size());
        for (var s : storms) {
            b.writeDouble(s.x());
            b.writeDouble(s.z());
            b.writeFloat((float) s.radius());
            b.writeFloat((float) s.strength());
            b.writeFloat((float) s.spin());
            b.writeBoolean(s.tropical());
            b.writeEnumConstant(s.kind());
        }
    }

    private static WeatherFrame read(RegistryByteBuf b) {
        long t = b.readVarLong();
        var type = b.readEnumConstant(Atmosphere.Weather.class);
        var a = new Atmosphere.Air(type, b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
            b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat());
        int n = b.readVarInt();
        if (n < 0 || n > 12) throw new IllegalArgumentException("Invalid weather system count");
        List<Atmosphere.Storm> s = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            s.add(new Atmosphere.Storm(b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(),
                b.readFloat(), b.readBoolean(), b.readEnumConstant(Atmosphere.StormKind.class)));
        }
        return new WeatherFrame(a, List.copyOf(s), t);
    }
}
