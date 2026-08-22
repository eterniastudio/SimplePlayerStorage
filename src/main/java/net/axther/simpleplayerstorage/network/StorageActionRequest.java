package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;

public record StorageActionRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        long operationId,
        int pageIndex,
        int actionOrdinal)
        implements CustomPacketPayload {
    public static final Type<StorageActionRequest> TYPE = new Type<>(Simpleplayerstorage.id("storage_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageActionRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), StorageActionRequest::read);

    public StorageAction action() {
        return StorageAction.byOrdinal(actionOrdinal);
    }

    private static void write(StorageActionRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeVarLong(request.operationId());
        buffer.writeVarInt(request.pageIndex());
        buffer.writeByte(request.actionOrdinal());
    }

    private static StorageActionRequest read(RegistryFriendlyByteBuf buffer) {
        return new StorageActionRequest(
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarInt(),
                buffer.readUnsignedByte());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
