package net.axther.simpleplayerstorage.storage;

import net.minecraft.world.item.ItemStack;

public record StorageExtractResult(
        long requested,
        long extracted,
        ItemStack stack,
        long remaining,
        StorageRejection rejection,
        long revision) {
    public StorageExtractResult {
        if (requested < 0 || extracted < 0 || extracted > requested || remaining < 0) {
            throw new IllegalArgumentException("Invalid extraction amounts");
        }
        stack = stack == null ? ItemStack.EMPTY : stack;
        rejection = rejection == null ? StorageRejection.NONE : rejection;
    }

    public boolean changed() {
        return extracted > 0;
    }
}
