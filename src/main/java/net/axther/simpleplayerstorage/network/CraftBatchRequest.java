package net.axther.simpleplayerstorage.network;

import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CraftBatchRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        long operationId,
        int modeOrdinal,
        int destinationOrdinal)
        implements CustomPacketPayload {
    public static final Type<CraftBatchRequest> TYPE = new Type<>(Simpleplayerstorage.id("craft_batch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftBatchRequest> CODEC = StreamCodec.of(
            (buffer, request) -> {
                buffer.writeVarInt(request.containerId());
                buffer.writeLong(request.sessionNonce());
                buffer.writeVarLong(request.expectedRevision());
                buffer.writeVarLong(request.operationId());
                buffer.writeVarInt(request.modeOrdinal());
                buffer.writeVarInt(request.destinationOrdinal());
            },
            buffer -> new CraftBatchRequest(
                    buffer.readVarInt(),
                    buffer.readLong(),
                    buffer.readVarLong(),
                    buffer.readVarLong(),
                    buffer.readVarInt(),
                    buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
