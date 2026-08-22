package net.axther.simpleplayerstorage.transaction;

import java.util.Objects;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageExtractResult;
import net.axther.simpleplayerstorage.storage.StorageInsertResult;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.world.item.ItemStack;

/** Central simulation-before-commit boundary for transfers into and out of player storage. */
public final class StorageTransactionService {
    private StorageTransactionService() {}

    public static StorageTransactionResult insert(
            PlayerStorageData storage,
            ItemStack sourceStack,
            long requested,
            StorageCapacity capacity,
            StorageEndpoint source,
            StorageEndpoint destination) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(capacity, "capacity");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
        if (sourceStack == null || sourceStack.isEmpty()) {
            throw new IllegalArgumentException("Insertion requires a non-empty source stack");
        }

        StoredVariantKey variant = StoredVariantKey.of(sourceStack);
        long revisionBefore = storage.revision();
        long boundedRequested = Math.min(Math.max(0, requested), sourceStack.getCount());
        if (boundedRequested == 0) {
            return new StorageTransactionResult(
                    StorageTransactionKind.INSERT,
                    source,
                    destination,
                    variant,
                    Math.max(0, requested),
                    0,
                    0,
                    Math.max(0, requested),
                    revisionBefore,
                    revisionBefore,
                    StorageRejection.INVALID_AMOUNT);
        }

        ItemStack requestStack = sourceStack.copyWithCount(Math.toIntExact(boundedRequested));
        StorageInsertResult simulation = storage.simulateInsert(requestStack, capacity);
        StorageInsertResult commit = simulation.inserted() == 0
                ? simulation
                : storage.insert(requestStack.copyWithCount(Math.toIntExact(simulation.inserted())), capacity);
        return new StorageTransactionResult(
                StorageTransactionKind.INSERT,
                source,
                destination,
                variant,
                boundedRequested,
                simulation.inserted(),
                commit.inserted(),
                boundedRequested - commit.inserted(),
                revisionBefore,
                storage.revision(),
                simulation.rejection());
    }

    public static StorageTransactionResult extract(
            PlayerStorageData storage,
            StoredVariantKey variant,
            long requested,
            long destinationAcceptance,
            StorageEndpoint source,
            StorageEndpoint destination) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(variant, "variant");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
        long revisionBefore = storage.revision();
        long boundedRequested = Math.max(0, requested);
        long acceptedByDestination = Math.min(boundedRequested, Math.max(0, destinationAcceptance));
        if (acceptedByDestination == 0) {
            return new StorageTransactionResult(
                    StorageTransactionKind.EXTRACT,
                    source,
                    destination,
                    variant,
                    boundedRequested,
                    0,
                    0,
                    storage.quantityOf(variant),
                    revisionBefore,
                    revisionBefore,
                    StorageRejection.INVALID_AMOUNT);
        }

        StorageExtractResult simulation = storage.simulateExtract(variant, acceptedByDestination);
        StorageExtractResult commit = simulation.extracted() == 0
                ? simulation
                : storage.extract(variant, simulation.extracted());
        return new StorageTransactionResult(
                StorageTransactionKind.EXTRACT,
                source,
                destination,
                variant,
                boundedRequested,
                simulation.extracted(),
                commit.extracted(),
                commit.remaining(),
                revisionBefore,
                storage.revision(),
                simulation.rejection());
    }
}
