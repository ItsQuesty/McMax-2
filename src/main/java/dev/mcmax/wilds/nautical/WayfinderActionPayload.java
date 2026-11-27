package dev.mcmax.wilds.nautical;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client-to-server actions from the interactive Wayfinder Chartbook screen. */
public record WayfinderActionPayload(byte action, int slot, String name, boolean offhand) implements CustomPayload {
    public static final byte ACTION_ADD = 1;
    public static final byte ACTION_SELECT = 2;
    public static final byte ACTION_DELETE = 3;
    public static final byte ACTION_CLEAR = 4;

    public static final Id<WayfinderActionPayload> ID = new Id<>(Identifier.of("mcmax2", "wayfinder_action"));
    public static final PacketCodec<RegistryByteBuf, WayfinderActionPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeByte(p.action);
            buf.writeVarInt(p.slot);
            buf.writeString(p.name == null ? "" : p.name, 48);
            buf.writeBoolean(p.offhand);
        },
        buf -> new WayfinderActionPayload(buf.readByte(), buf.readVarInt(), buf.readString(48), buf.readBoolean())
    );

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
