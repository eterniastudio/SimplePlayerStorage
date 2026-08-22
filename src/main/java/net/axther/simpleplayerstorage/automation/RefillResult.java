package net.axther.simpleplayerstorage.automation;

import net.minecraft.world.item.ItemStack;

public record RefillResult(RefillStatus status, long moved, ItemStack destinationStack, long storageRemainder) {
    public RefillResult {
        destinationStack = destinationStack == null ? ItemStack.EMPTY : destinationStack;
    }
}
