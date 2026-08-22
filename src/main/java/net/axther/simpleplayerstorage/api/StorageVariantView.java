package net.axther.simpleplayerstorage.api;

import net.minecraft.world.item.ItemStack;

/** Immutable quantity metadata with a defensive item prototype. */
public final class StorageVariantView {
    private final ItemStack prototype;
    private final long quantity;
    private final boolean favorite;
    private final long lastInteractionEpochMillis;

    public StorageVariantView(ItemStack prototype, long quantity, boolean favorite, long lastInteractionEpochMillis) {
        this.prototype = prototype.copyWithCount(1);
        this.quantity = quantity;
        this.favorite = favorite;
        this.lastInteractionEpochMillis = lastInteractionEpochMillis;
    }

    public ItemStack prototype() {
        return prototype.copy();
    }

    public long quantity() {
        return quantity;
    }

    public boolean favorite() {
        return favorite;
    }

    public long lastInteractionEpochMillis() {
        return lastInteractionEpochMillis;
    }
}
