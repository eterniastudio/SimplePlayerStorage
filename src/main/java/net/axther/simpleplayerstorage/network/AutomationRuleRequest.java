package net.axther.simpleplayerstorage.network;

import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AutomationRuleRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        long operationId,
        int pageIndex,
        int actionOrdinal)
        implements CustomPacketPayload {
    public static final Type<AutomationRuleRequest> TYPE = new Type<>(Simpleplayerstorage.id("automation_rule"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AutomationRuleRequest> CODEC = StreamCodec.of(
            (buffer, request) -> {
                buffer.writeVarInt(request.containerId());
                buffer.writeLong(request.sessionNonce());
                buffer.writeVarLong(request.expectedRevision());
                buffer.writeVarLong(request.operationId());
                buffer.writeVarInt(request.pageIndex());
                buffer.writeVarInt(request.actionOrdinal());
            },
            buffer -> new AutomationRuleRequest(
                    buffer.readVarInt(), buffer.readLong(), buffer.readVarLong(), buffer.readVarLong(),
                    buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
