package net.axther.simpleplayerstorage.network;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.storage.StoragePageEntry;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.storage.StorageStatistics;

final class StoragePacketCodecs {
    static final int MAX_PAGE_ENTRIES = 96;
    static final int MAX_QUERY_BYTES = 256;

    private StoragePacketCodecs() {}

    static void writePage(RegistryFriendlyByteBuf buffer, StoragePage page) {
        buffer.writeVarLong(page.revision());
        buffer.writeByte(page.tier().ordinal());
        buffer.writeVarInt(page.variantCapacity());
        buffer.writeVarLong(page.itemCapacity());
        buffer.writeVarInt(page.nextVariantCapacity());
        buffer.writeVarLong(page.nextItemCapacity());
        buffer.writeVarInt(page.occupiedVariants());
        buffer.writeVarLong(page.totalItems());
        buffer.writeBoolean(page.overCapacity());
        buffer.writeUtf(page.queryError(), 256);
        buffer.writeByte(page.pickupModeOrdinal());
        buffer.writeVarInt(page.depositRuleCount());
        buffer.writeVarInt(page.refillRuleCount());
        writeStatistics(buffer, page.statistics());
        buffer.writeVarInt(page.totalMatches());
        buffer.writeVarInt(page.offset());
        buffer.writeVarInt(page.pageSize());
        buffer.writeVarInt(page.entries().size());
        for (StoragePageEntry entry : page.entries()) {
            ItemVariant.PACKET_CODEC.encode(buffer, entry.key().variant());
            buffer.writeVarLong(entry.quantity());
            buffer.writeVarLong(entry.lastDepositedSequence());
            buffer.writeVarLong(entry.lastDepositedAtEpochMillis());
            buffer.writeVarLong(entry.lastWithdrawnAtEpochMillis());
            buffer.writeVarLong(entry.lastInteractedAtEpochMillis());
            buffer.writeBoolean(entry.favorite());
        }
    }

    static StoragePage readPage(RegistryFriendlyByteBuf buffer) {
        long revision = buffer.readVarLong();
        StorageTier tier = StorageTier.values()[Math.clamp(buffer.readUnsignedByte(), 0, StorageTier.values().length - 1)];
        int variantCapacity = Math.max(0, buffer.readVarInt());
        long itemCapacity = Math.max(0, buffer.readVarLong());
        int nextVariantCapacity = Math.max(0, buffer.readVarInt());
        long nextItemCapacity = Math.max(0, buffer.readVarLong());
        int occupiedVariants = Math.max(0, buffer.readVarInt());
        long totalItems = Math.max(0, buffer.readVarLong());
        boolean overCapacity = buffer.readBoolean();
        String queryError = buffer.readUtf(256);
        int pickupModeOrdinal = buffer.readUnsignedByte();
        int depositRuleCount = Math.max(0, buffer.readVarInt());
        int refillRuleCount = Math.max(0, buffer.readVarInt());
        StorageStatistics statistics = readStatistics(buffer);
        int totalMatches = Math.max(0, buffer.readVarInt());
        int offset = Math.max(0, buffer.readVarInt());
        int pageSize = Math.clamp(buffer.readVarInt(), 1, MAX_PAGE_ENTRIES);
        int entryCount = Math.clamp(buffer.readVarInt(), 0, MAX_PAGE_ENTRIES);
        List<StoragePageEntry> entries = new ArrayList<>(entryCount);
        for (int index = 0; index < entryCount; index++) {
            StoredVariantKey key = StoredVariantKey.of(ItemVariant.PACKET_CODEC.decode(buffer));
            entries.add(new StoragePageEntry(
                    key,
                    Math.max(0, buffer.readVarLong()),
                    Math.max(0, buffer.readVarLong()),
                    Math.max(0, buffer.readVarLong()),
                    Math.max(0, buffer.readVarLong()),
                    Math.max(0, buffer.readVarLong()),
                    buffer.readBoolean()));
        }
        return new StoragePage(
                revision,
                tier,
                variantCapacity,
                itemCapacity,
                nextVariantCapacity,
                nextItemCapacity,
                occupiedVariants,
                totalItems,
                overCapacity,
                queryError,
                pickupModeOrdinal,
                depositRuleCount,
                refillRuleCount,
                statistics,
                totalMatches,
                offset,
                pageSize,
                entries);
    }

    private static void writeStatistics(RegistryFriendlyByteBuf buffer, StorageStatistics statistics) {
        buffer.writeVarLong(statistics.totalDeposited());
        buffer.writeVarLong(statistics.totalWithdrawn());
        buffer.writeVarLong(statistics.itemsMovedByAutoPickup());
        buffer.writeVarLong(statistics.itemsMovedByRefill());
        buffer.writeVarLong(statistics.craftingOperationsCompleted());
        buffer.writeVarLong(statistics.transactionCount());
        buffer.writeVarLong(statistics.firstStorageUseEpochMillis());
        buffer.writeVarLong(statistics.lastStorageActivityEpochMillis());
    }

    private static StorageStatistics readStatistics(RegistryFriendlyByteBuf buffer) {
        return new StorageStatistics(
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong(),
                buffer.readVarLong());
    }
}
