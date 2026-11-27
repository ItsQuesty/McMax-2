package dev.mcmax.wilds.nautical;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client-to-server helm input packet for responsive custom sailing vessel controls. */
public record ShipControlPayload(int entityId, byte steer, byte throttle, byte action) implements CustomPayload {
    public static final byte ACTION_NONE = 0;
    public static final byte ACTION_TOGGLE_ANCHOR = 1;
    public static final byte ACTION_DOCK = 2;
    public static final byte ACTION_LIFEBOAT = 3;
    public static final byte ACTION_FURL_SAILS = 4;

    public static final Id<ShipControlPayload> ID = new Id<>(Identifier.of("mcmax2", "ship_control"));
    public static final PacketCodec<RegistryByteBuf, ShipControlPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeVarInt(p.entityId);
            buf.writeByte(p.steer);
            buf.writeByte(p.throttle);
            buf.writeByte(p.action);
        },
        buf -> new ShipControlPayload(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readByte())
    );

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
