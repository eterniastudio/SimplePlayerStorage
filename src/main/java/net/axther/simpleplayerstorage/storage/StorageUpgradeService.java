package net.axther.simpleplayerstorage.storage;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class StorageUpgradeService {
    private StorageUpgradeService() {}

    public static StorageUpgradeResult tryApply(
            PlayerStorageData storage, ItemStack input, Item requiredItem, StorageTier targetTier) {
        if (storage == null || input == null || input.isEmpty() || input.getItem() != requiredItem) {
            StorageTier current = storage == null ? StorageTier.BASIC : storage.tier();
            return new StorageUpgradeResult(
                    false, current, current, current.next().orElse(current), storage == null ? 0 : storage.revision());
        }

        StorageUpgradeResult result = storage.upgradeTo(targetTier);
        if (result.upgraded()) {
            input.shrink(1);
        }
        return result;
    }
}
