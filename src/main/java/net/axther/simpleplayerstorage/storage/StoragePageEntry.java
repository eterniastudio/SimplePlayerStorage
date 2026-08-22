package net.axther.simpleplayerstorage.storage;

public record StoragePageEntry(
        StoredVariantKey key,
        long quantity,
        long lastDepositedSequence,
        long lastDepositedAtEpochMillis,
        long lastWithdrawnAtEpochMillis,
        long lastInteractedAtEpochMillis,
        boolean favorite) {}
