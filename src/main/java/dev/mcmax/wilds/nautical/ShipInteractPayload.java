package dev.mcmax.wilds.nautical;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Client-to-server interaction packet for using blocks directly aboard a live moving VesselEntity
 * (beds, chests, barrels, crafting tables, and the Ship's Helm).
 */
public record ShipInteractPayload(int entityId, int dx, int dy, int dz) implements CustomPayload {
    public static final Id<ShipInteractPayload> ID = new Id<>(Identifier.of("mcmax2", "ship_interact"));
    public static final PacketCodec<RegistryByteBuf, ShipInteractPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeVarInt(p.entityId);
            buf.writeVarInt(p.dx);
            buf.writeVarInt(p.dy);
            buf.writeVarInt(p.dz);
        },
        buf -> new ShipInteractPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())
    );

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
