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
        int totalMatches,
        int offset,
        int pageSize,
        List<StoragePageEntry> entries) {
    public StoragePage {
        entries = List.copyOf(entries);
    }
}
