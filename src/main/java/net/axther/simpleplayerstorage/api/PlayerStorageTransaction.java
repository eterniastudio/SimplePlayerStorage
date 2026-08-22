package net.axther.simpleplayerstorage.api;

import net.minecraft.world.item.ItemStack;

/**
 * Server-thread-only mutation facade. Each method independently simulates and commits atomically against the
 * current revision; callers must inspect partial acceptance and must never reuse an old result as authorization.
 */
public interface PlayerStorageTransaction {
    StorageTransferResult simulateInsertion(ItemStack source, long amount);

    StorageTransferResult insert(ItemStack source, long amount);

    StorageTransferResult simulateExtraction(ItemStack variant, long amount);

    StorageTransferResult extract(ItemStack variant, long amount);
}
