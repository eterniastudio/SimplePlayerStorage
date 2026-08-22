package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.storage.StoragePage;

public record StoragePageResponse(int containerId, long sessionNonce, StoragePage page)
        implements CustomPacketPayload {
    public static final Type<StoragePageResponse> TYPE = new Type<>(Simpleplayerstorage.id("storage_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StoragePageResponse> CODEC =
            StreamCodec.of((buffer, response) -> write(response, buffer), StoragePageResponse::read);

    private static void write(StoragePageResponse response, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(response.containerId());
        buffer.writeLong(response.sessionNonce());
        StoragePacketCodecs.writePage(buffer, response.page());
    }

    private static StoragePageResponse read(RegistryFriendlyByteBuf buffer) {
        return new StoragePageResponse(buffer.readVarInt(), buffer.readLong(), StoragePacketCodecs.readPage(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
