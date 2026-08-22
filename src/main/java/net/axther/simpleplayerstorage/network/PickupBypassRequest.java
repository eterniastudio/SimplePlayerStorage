package net.axther.simpleplayerstorage.network;

import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PickupBypassRequest(long sequence, boolean held) implements CustomPacketPayload {
    public static final Type<PickupBypassRequest> TYPE = new Type<>(Simpleplayerstorage.id("pickup_bypass"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickupBypassRequest> CODEC = StreamCodec.of(
            (buffer, request) -> {
                buffer.writeVarLong(request.sequence());
                buffer.writeBoolean(request.held());
            },
            buffer -> new PickupBypassRequest(buffer.readVarLong(), buffer.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
