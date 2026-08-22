package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;

public record OpenStorageRequest(boolean vanillaInventoryReplacement) implements CustomPacketPayload {
    public static final Type<OpenStorageRequest> TYPE = new Type<>(Simpleplayerstorage.id("open_storage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenStorageRequest> CODEC =
            StreamCodec.of(
                    (buffer, request) -> buffer.writeBoolean(request.vanillaInventoryReplacement()),
                    buffer -> new OpenStorageRequest(buffer.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
