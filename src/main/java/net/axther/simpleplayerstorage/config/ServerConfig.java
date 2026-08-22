package net.axther.simpleplayerstorage.config;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageTier;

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
        boolean logRejectedPackets) {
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
                true);
    }

    public StorageCapacity capacity(StorageTier tier) {
        return capacities.get(tier);
    }
}
