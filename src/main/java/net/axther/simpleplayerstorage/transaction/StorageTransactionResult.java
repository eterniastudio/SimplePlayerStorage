package net.axther.simpleplayerstorage.transaction;

import java.util.Objects;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;

/** Immutable audit result emitted by every storage item transaction. */
public record StorageTransactionResult(
        StorageTransactionKind kind,
        StorageEndpoint source,
        StorageEndpoint destination,
        StoredVariantKey variant,
        long requested,
        long simulatedAccepted,
        long committed,
        long remainder,
        long revisionBefore,
        long revisionAfter,
        StorageRejection failureReason) {
    public StorageTransactionResult {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(variant, "variant");
        failureReason = failureReason == null ? StorageRejection.NONE : failureReason;
        if (requested < 0 || simulatedAccepted < 0 || committed < 0 || remainder < 0
                || simulatedAccepted > requested || committed > simulatedAccepted
                || revisionBefore < 0 || revisionAfter < revisionBefore) {
            throw new IllegalArgumentException("Invalid transaction result");
        }
    }

    public boolean changed() {
        return committed > 0;
    }
}
