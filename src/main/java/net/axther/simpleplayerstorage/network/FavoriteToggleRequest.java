package net.axther.simpleplayerstorage.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.axther.simpleplayerstorage.Simpleplayerstorage;

public record FavoriteToggleRequest(int containerId, long sessionNonce, long expectedRevision, int pageIndex)
        implements CustomPacketPayload {
    public static final Type<FavoriteToggleRequest> TYPE = new Type<>(Simpleplayerstorage.id("favorite_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FavoriteToggleRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), FavoriteToggleRequest::read);

    private static void write(FavoriteToggleRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeVarInt(request.pageIndex());
    }

    private static FavoriteToggleRequest read(RegistryFriendlyByteBuf buffer) {
        return new FavoriteToggleRequest(
                buffer.readVarInt(), buffer.readLong(), buffer.readVarLong(), buffer.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
