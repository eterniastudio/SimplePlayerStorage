package net.axther.simpleplayerstorage.storage;

import net.minecraft.world.item.ItemStack;

public record StorageInsertResult(
        long requested, long inserted, ItemStack remainder, StorageRejection rejection, long revision) {
    public StorageInsertResult {
        if (requested < 0 || inserted < 0 || inserted > requested) {
            throw new IllegalArgumentException("Invalid insertion amounts");
        }
        remainder = remainder == null ? ItemStack.EMPTY : remainder;
        rejection = rejection == null ? StorageRejection.NONE : rejection;
    }

    public boolean changed() {
        return inserted > 0;
    }
}
