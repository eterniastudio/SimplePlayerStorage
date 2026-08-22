package net.axther.simpleplayerstorage.storage;

public record StoragePageEntry(
        StoredVariantKey key,
        long quantity,
        long lastDepositedSequence,
        boolean favorite) {}
