package net.axther.simpleplayerstorage.storage;

import java.util.List;

public record StoragePage(
        long revision,
        StorageTier tier,
        int variantCapacity,
        long itemCapacity,
        int nextVariantCapacity,
        long nextItemCapacity,
        int occupiedVariants,
        long totalItems,
        boolean overCapacity,
        String queryError,
        int pickupModeOrdinal,
        int depositRuleCount,
        int refillRuleCount,
        StorageStatistics statistics,
        int totalMatches,
        int offset,
        int pageSize,
        List<StoragePageEntry> entries) {
    public StoragePage {
        entries = List.copyOf(entries);
        queryError = queryError == null ? "" : queryError;
        statistics = statistics == null ? StorageStatistics.empty() : statistics;
    }
}
