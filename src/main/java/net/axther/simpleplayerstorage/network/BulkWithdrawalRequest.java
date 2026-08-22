package net.axther.simpleplayerstorage.network;

import java.util.ArrayList;
import java.util.List;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record BulkWithdrawalRequest(
        int containerId,
        long sessionNonce,
        long expectedRevision,
        long operationId,
        List<Integer> pageIndices)
        implements CustomPacketPayload {
    private static final int WIRE_SELECTION_LIMIT = 1024;
    public static final Type<BulkWithdrawalRequest> TYPE = new Type<>(Simpleplayerstorage.id("bulk_withdrawal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BulkWithdrawalRequest> CODEC =
            StreamCodec.of((buffer, request) -> write(request, buffer), BulkWithdrawalRequest::read);

    public BulkWithdrawalRequest {
        pageIndices = List.copyOf(pageIndices);
    }

    private static void write(BulkWithdrawalRequest request, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(request.containerId());
        buffer.writeLong(request.sessionNonce());
        buffer.writeVarLong(request.expectedRevision());
        buffer.writeVarLong(request.operationId());
        buffer.writeVarInt(request.pageIndices().size());
        request.pageIndices().forEach(buffer::writeVarInt);
    }

    private static BulkWithdrawalRequest read(RegistryFriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        long nonce = buffer.readLong();
        long revision = buffer.readVarLong();
        long operationId = buffer.readVarLong();
        int size = buffer.readVarInt();
        if (size < 0 || size > WIRE_SELECTION_LIMIT) {
            throw new IllegalArgumentException("bulk selection wire limit exceeded");
        }
        List<Integer> indices = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            indices.add(buffer.readVarInt());
        }
        return new BulkWithdrawalRequest(containerId, nonce, revision, operationId, indices);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
