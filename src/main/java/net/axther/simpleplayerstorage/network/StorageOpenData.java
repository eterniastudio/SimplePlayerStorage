package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.axther.simpleplayerstorage.storage.StoragePage;

public record StorageOpenData(long sessionNonce, StoragePage page) {
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageOpenData> PACKET_CODEC =
            StreamCodec.of(StorageOpenData::write, StorageOpenData::read);

    private static void write(RegistryFriendlyByteBuf buffer, StorageOpenData data) {
        buffer.writeLong(data.sessionNonce());
        StoragePacketCodecs.writePage(buffer, data.page());
    }

    private static StorageOpenData read(RegistryFriendlyByteBuf buffer) {
        return new StorageOpenData(buffer.readLong(), StoragePacketCodecs.readPage(buffer));
    }
}
