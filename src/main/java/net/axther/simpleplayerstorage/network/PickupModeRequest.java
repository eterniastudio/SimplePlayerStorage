package net.axther.simpleplayerstorage.network;

import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickupModeRequest(
        int containerId, long sessionNonce, long expectedRevision, long operationId, int modeOrdinal)
        implements CustomPacketPayload {
    public static final Type<PickupModeRequest> TYPE = new Type<>(Simpleplayerstorage.id("pickup_mode"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickupModeRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), PickupModeRequest::read);

    private static void write(PickupModeRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeVarLong(request.operationId());
        buffer.writeByte(request.modeOrdinal());
    }

    private static PickupModeRequest read(RegistryFriendlyByteBuf buffer) {
        return new PickupModeRequest(
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readUnsignedByte());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
