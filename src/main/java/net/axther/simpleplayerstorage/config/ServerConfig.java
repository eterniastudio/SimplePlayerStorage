package net.axther.simpleplayerstorage.config;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.axther.simpleplayerstorage.automation.PickupMode;

public record ServerConfig(
        Map<StorageTier, StorageCapacity> capacities,
        boolean allowStorageKeybind,
        boolean allowVanillaInventoryReplacement,
        boolean allowNestedContainers,
        boolean depositAllIncludesHotbarByDefault,
        boolean enableCraftingRefill,
        boolean enableFavorites,
        int maximumSearchLength,
        int maximumSerializedVariantBytes,
        int operatorPermissionLevel,
        boolean logRejectedPackets,
        boolean enableAutomaticPickup,
        PickupMode defaultAutomaticPickupMode,
        int maximumDepositRulesPerPlayer,
        boolean enableHotbarRefill,
        int maximumRefillRulesPerPlayer,
        boolean enableCraftingFromStorage,
        int batchCraftLimit,
        boolean enableBackups,
        long backupIntervalMinutes,
        int backupRetentionCount,
        boolean backupCompression,
        int maximumOperationIdsRetained,
        long operationIdExpirationMillis,
        int maximumBulkSelectionSize,
        int maximumQueryComplexity,
        int maximumEntrySearchIndexBytes,
        boolean enableStatistics,
        boolean enableDiagnosticLogging,
        long capacityFeedbackRateLimitMillis) {
    public ServerConfig {
        EnumMap<StorageTier, StorageCapacity> repaired = new EnumMap<>(StorageTier.class);
        for (StorageTier tier : StorageTier.values()) {
            StorageCapacity proposed = capacities == null ? null : capacities.get(tier);
            StorageCapacity defaults = StorageCapacity.defaultsFor(tier);
            int variants = proposed == null ? defaults.variants() : Math.clamp(proposed.variants(), 1, 16_384);
            long items = proposed == null ? defaults.items() : Math.clamp(proposed.items(), 1L, 1_000_000_000_000L);
            repaired.put(tier, new StorageCapacity(variants, items));
        }
        capacities = Collections.unmodifiableMap(repaired);
        maximumSearchLength = Math.clamp(maximumSearchLength, 1, 256);
        maximumSerializedVariantBytes = Math.clamp(maximumSerializedVariantBytes, 1_024, 524_288);
        operatorPermissionLevel = Math.clamp(operatorPermissionLevel, 0, 4);
        defaultAutomaticPickupMode = defaultAutomaticPickupMode == null ? PickupMode.DISABLED : defaultAutomaticPickupMode;
        maximumDepositRulesPerPlayer = Math.clamp(maximumDepositRulesPerPlayer, 0, 256);
        maximumRefillRulesPerPlayer = Math.clamp(maximumRefillRulesPerPlayer, 0, 36);
        batchCraftLimit = Math.clamp(batchCraftLimit, 1, 4_096);
        backupIntervalMinutes = Math.clamp(backupIntervalMinutes, 0L, 43_200L);
        backupRetentionCount = Math.clamp(backupRetentionCount, 1, 1_000);
        maximumOperationIdsRetained = Math.clamp(maximumOperationIdsRetained, 16, 16_384);
        operationIdExpirationMillis = Math.clamp(operationIdExpirationMillis, 1_000L, 86_400_000L);
        maximumBulkSelectionSize = Math.clamp(maximumBulkSelectionSize, 1, 16_384);
        maximumQueryComplexity = Math.clamp(maximumQueryComplexity, 1, 128);
        maximumEntrySearchIndexBytes = Math.clamp(maximumEntrySearchIndexBytes, 4_096, 64 * 1024 * 1024);
        capacityFeedbackRateLimitMillis = Math.clamp(capacityFeedbackRateLimitMillis, 0L, 60_000L);
    }

    public static ServerConfig defaults() {
        EnumMap<StorageTier, StorageCapacity> capacities = new EnumMap<>(StorageTier.class);
        for (StorageTier tier : StorageTier.values()) {
            capacities.put(tier, StorageCapacity.defaultsFor(tier));
        }
        return new ServerConfig(
                capacities,
                true,
                true,
                true,
                false,
                true,
                true,
                100,
                65_536,
                2,
                true,
                false,
                PickupMode.DISABLED,
                64,
                false,
                9,
                true,
                64,
                true,
                0,
                5,
                true,
                256,
                300_000L,
                512,
                16,
                1_048_576,
                true,
                false,
                2_000L);
    }

    public StorageCapacity capacity(StorageTier tier) {
        return capacities.get(tier);
    }
}
