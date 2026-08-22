package net.axther.simpleplayerstorage.network;

import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ExactWithdrawalRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        long operationId,
        int pageIndex,
        long amount,
        boolean toInventory)
        implements CustomPacketPayload {
    public static final Type<ExactWithdrawalRequest> TYPE = new Type<>(Simpleplayerstorage.id("exact_withdrawal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExactWithdrawalRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), ExactWithdrawalRequest::read);

    private static void write(ExactWithdrawalRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeVarLong(request.operationId());
        buffer.writeVarInt(request.pageIndex());
        buffer.writeVarLong(request.amount());
        buffer.writeBoolean(request.toInventory());
    }

    private static ExactWithdrawalRequest read(RegistryFriendlyByteBuf buffer) {
        return new ExactWithdrawalRequest(
                buffer.readVarInt(),
                buffer.readLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarInt(),
                buffer.readVarLong(),
                buffer.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
