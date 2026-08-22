package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.storage.StorageQuery;
import net.axther.simpleplayerstorage.storage.StorageSortMode;

public record StorageQueryRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        String query,
        StorageSortMode sortMode,
        boolean ascending,
        boolean favoritesOnly,
        boolean prioritizeFavorites,
        int offset,
        int pageSize) implements CustomPacketPayload {
    public static final Type<StorageQueryRequest> TYPE = new Type<>(Simpleplayerstorage.id("storage_query"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageQueryRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), StorageQueryRequest::read);

    public StorageQuery toQuery() {
        return new StorageQuery(query, sortMode, ascending, favoritesOnly, prioritizeFavorites, offset, pageSize);
    }

    private static void write(StorageQueryRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeUtf(request.query(), StoragePacketCodecs.MAX_QUERY_BYTES);
        buffer.writeByte(request.sortMode().ordinal());
        buffer.writeBoolean(request.ascending());
        buffer.writeBoolean(request.favoritesOnly());
        buffer.writeBoolean(request.prioritizeFavorites());
        buffer.writeVarInt(request.offset());
        buffer.writeVarInt(request.pageSize());
    }

    private static StorageQueryRequest read(RegistryFriendlyByteBuf buffer) {
        return new StorageQueryRequest(
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readVarLong(),
                buffer.readUtf(StoragePacketCodecs.MAX_QUERY_BYTES),
                StorageSortMode.byOrdinal(buffer.readUnsignedByte()),
                buffer.readBoolean(),
                buffer.readBoolean(),
                buffer.readBoolean(),
                buffer.readVarInt(),
                buffer.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
