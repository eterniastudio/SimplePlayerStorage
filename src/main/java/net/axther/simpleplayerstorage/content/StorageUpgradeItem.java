package net.axther.simpleplayerstorage.content;

import net.axther.simpleplayerstorage.storage.StorageTier;
import net.minecraft.world.item.Item;

public final class StorageUpgradeItem extends Item {
    private final StorageTier targetTier;

    public StorageUpgradeItem(StorageTier targetTier, Properties properties) {
        super(properties);
        this.targetTier = targetTier;
    }

    public StorageTier targetTier() {
        return targetTier;
    }
}
