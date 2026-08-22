package net.axther.simpleplayerstorage.storage;

/** Immutable result of validating one player's storage record. */
public record StorageIntegrityReport(
        int dataVersion,
        int entryCount,
        long cachedTotal,
        long recalculatedTotal,
        int duplicateKeys,
        int invalidQuantities,
        int malformedEntries,
        boolean overCapacity,
        int quarantinedEntries,
        boolean repairRecommended) {}
