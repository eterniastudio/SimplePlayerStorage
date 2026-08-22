package net.axther.simpleplayerstorage.transaction;

import java.util.List;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.world.item.ItemStack;

public record MultiStackExtractionResult(
        StorageEndpoint source,
        StorageEndpoint destination,
        StoredVariantKey variant,
        long requested,
        long simulatedAccepted,
        long committed,
        long storageRemainder,
        long revisionBefore,
        long revisionAfter,
        StorageRejection failureReason,
        List<ItemStack> stacks) {
    public MultiStackExtractionResult {
        stacks = stacks == null ? List.of() : stacks.stream().map(ItemStack::copy).toList();
        failureReason = failureReason == null ? StorageRejection.NONE : failureReason;
    }
}
