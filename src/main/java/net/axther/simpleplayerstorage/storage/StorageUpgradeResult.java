package net.axther.simpleplayerstorage.storage;

public record StorageUpgradeResult(
        boolean upgraded,
        StorageTier previousTier,
        StorageTier currentTier,
        StorageTier requiredTarget,
        long revision) {}
