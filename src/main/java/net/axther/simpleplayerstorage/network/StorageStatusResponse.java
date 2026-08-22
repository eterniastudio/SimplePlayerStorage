package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;

public record StorageStatusResponse(int containerId, long sessionNonce, boolean success, Component message)
        implements CustomPacketPayload {
    public static final Type<StorageStatusResponse> TYPE = new Type<>(Simpleplayerstorage.id("storage_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageStatusResponse> CODEC =
            StreamCodec.of((buffer, response) -> write(response, buffer), StorageStatusResponse::read);

    private static void write(StorageStatusResponse response, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(response.containerId());
        buffer.writeLong(response.sessionNonce());
        buffer.writeBoolean(response.success());
        ComponentSerialization.STREAM_CODEC.encode(buffer, response.message());
    }

    private static StorageStatusResponse read(RegistryFriendlyByteBuf buffer) {
        return new StorageStatusResponse(
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readBoolean(),
                ComponentSerialization.STREAM_CODEC.decode(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
