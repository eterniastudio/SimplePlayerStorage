package net.axther.simpleplayerstorage.transaction;

import java.util.ArrayList;
import java.util.List;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.world.item.ItemStack;

/** Bounded exact extraction that simulates every vanilla-sized sub-transaction before committing any. */
public final class MultiStackExtractionService {
    private MultiStackExtractionService() {}

    public static MultiStackExtractionResult extract(
            PlayerStorageData storage,
            StoredVariantKey variant,
            long requested,
            long destinationAcceptance,
            long perActionLimit,
            StorageEndpoint destination) {
        long revisionBefore = storage.revision();
        long safeRequested = Math.max(0, requested);
        long effective = Math.min(Math.min(safeRequested, Math.max(0, destinationAcceptance)), Math.max(0, perActionLimit));
        if (effective == 0) {
            return new MultiStackExtractionResult(
                    StorageEndpoint.STORAGE,
                    destination,
                    variant,
                    safeRequested,
                    0,
                    0,
                    storage.quantityOf(variant),
                    revisionBefore,
                    revisionBefore,
                    StorageRejection.INVALID_AMOUNT,
                    List.of());
        }

        PlayerStorageData simulation = storage.copy();
        long planned = extractChunks(simulation, variant, effective, null);
        List<ItemStack> committedStacks = new ArrayList<>();
        long committed = extractChunks(storage, variant, planned, committedStacks);
        if (committed != planned) {
            for (ItemStack stack : committedStacks) {
                storage.insert(stack, new StorageCapacity(Integer.MAX_VALUE, Long.MAX_VALUE));
            }
            committedStacks.clear();
            committed = 0;
        }
        StorageRejection rejection = committed < safeRequested
                ? destinationAcceptance < safeRequested || perActionLimit < safeRequested
                        ? StorageRejection.DESTINATION_FULL
                        : StorageRejection.UNKNOWN_VARIANT
                : StorageRejection.NONE;
        return new MultiStackExtractionResult(
                StorageEndpoint.STORAGE,
                destination,
                variant,
                safeRequested,
                planned,
                committed,
                storage.quantityOf(variant),
                revisionBefore,
                storage.revision(),
                rejection,
                committedStacks);
    }

    private static long extractChunks(
            PlayerStorageData storage, StoredVariantKey variant, long amount, List<ItemStack> output) {
        long moved = 0;
        int stackLimit = variant.prototype().getMaxStackSize();
        while (moved < amount) {
            long chunk = Math.min(stackLimit, amount - moved);
            StorageTransactionResult transaction = StorageTransactionService.extract(
                    storage,
                    variant,
                    chunk,
                    chunk,
                    StorageEndpoint.STORAGE,
                    StorageEndpoint.PLAYER_INVENTORY);
            if (transaction.committed() == 0) {
                break;
            }
            if (output != null) {
                output.add(variant.variant().toStack(Math.toIntExact(transaction.committed())));
            }
            moved += transaction.committed();
            if (transaction.committed() < chunk) {
                break;
            }
        }
        return moved;
    }
}
