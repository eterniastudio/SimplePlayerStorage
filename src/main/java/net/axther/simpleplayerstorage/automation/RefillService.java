package net.axther.simpleplayerstorage.automation;

import java.util.function.Predicate;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoredEntry;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.transaction.StorageEndpoint;
import net.axther.simpleplayerstorage.transaction.StorageTransactionResult;
import net.axther.simpleplayerstorage.transaction.StorageTransactionService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public final class RefillService {
    private RefillService() {}

    public static RefillResult refill(
            PlayerStorageData storage,
            ItemStack currentDestination,
            RefillRule rule,
            long nowMillis,
            RefillState state,
            Predicate<StoredVariantKey> tagMatcher) {
        if (rule == null || !rule.enabled() || !rule.valid()) {
            return unchanged(RefillStatus.INVALID_RULE, currentDestination, 0);
        }
        RefillStatus blocked = state.begin(rule.inventorySlot(), nowMillis);
        if (blocked != null) {
            return unchanged(blocked, currentDestination, 0);
        }
        try {
            ItemStack destination = currentDestination == null ? ItemStack.EMPTY : currentDestination;
            if (!destination.isEmpty() && destination.getCount() > rule.minimumThreshold()) {
                return unchanged(RefillStatus.NOT_NEEDED, destination, 0);
            }
            if (destination.isEmpty() && !rule.remainActiveWhenEmpty()) {
                return unchanged(RefillStatus.DESTINATION_MISMATCH, destination, 0);
            }
            StoredVariantKey candidate = findCandidate(storage, destination, rule, tagMatcher);
            if (candidate == null) {
                return unchanged(RefillStatus.MISSING_ITEM, destination, 0);
            }
            if (!destination.isEmpty() && !destinationCompatible(destination, candidate, rule)) {
                return unchanged(RefillStatus.DESTINATION_MISMATCH, destination, storage.quantityOf(candidate));
            }
            int currentCount = destination.isEmpty() ? 0 : destination.getCount();
            int maximum = candidate.prototype().getMaxStackSize();
            long requested = Math.max(0, Math.min(rule.targetAmount(), maximum) - currentCount);
            if (requested == 0) {
                return unchanged(RefillStatus.DESTINATION_FULL, destination, storage.quantityOf(candidate));
            }
            StorageTransactionResult transaction = StorageTransactionService.extract(
                    storage,
                    candidate,
                    requested,
                    requested,
                    StorageEndpoint.STORAGE,
                    StorageEndpoint.REFILL);
            if (transaction.committed() == 0) {
                return unchanged(RefillStatus.MISSING_ITEM, destination, storage.quantityOf(candidate));
            }
            ItemStack filled = destination.isEmpty() ? candidate.prototype() : destination.copy();
            if (destination.isEmpty()) {
                filled.setCount(Math.toIntExact(transaction.committed()));
            } else {
                filled.grow(Math.toIntExact(transaction.committed()));
            }
            storage.recordRefill(transaction.committed());
            return new RefillResult(RefillStatus.REFILLED, transaction.committed(), filled, transaction.remainder());
        } finally {
            state.end(rule.inventorySlot());
        }
    }

    private static StoredVariantKey findCandidate(
            PlayerStorageData storage,
            ItemStack destination,
            RefillRule rule,
            Predicate<StoredVariantKey> tagMatcher) {
        if (rule.matchMode() == RefillMatchMode.EXACT_VARIANT) {
            return storage.quantityOf(rule.exactVariant()) > 0 ? rule.exactVariant() : null;
        }
        for (StoredEntry entry : storage.entries()) {
            StoredVariantKey key = entry.variant();
            boolean matches = switch (rule.matchMode()) {
                case EXACT_VARIANT -> false;
                case REGISTRY_ITEM -> BuiltInRegistries.ITEM
                        .getKey(key.prototype().getItem())
                        .toString()
                        .equals(rule.selector());
                case ITEM_TAG -> tagMatcher.test(key);
            };
            if (matches && (destination.isEmpty() || destinationCompatible(destination, key, rule))) {
                return key;
            }
        }
        return null;
    }

    private static boolean destinationCompatible(ItemStack destination, StoredVariantKey candidate, RefillRule rule) {
        if (rule.exactComponents()) {
            return StoredVariantKey.of(destination).equals(candidate);
        }
        return destination.getItem() == candidate.prototype().getItem();
    }

    private static RefillResult unchanged(RefillStatus status, ItemStack destination, long storageRemainder) {
        return new RefillResult(
                status,
                0,
                destination == null ? ItemStack.EMPTY : destination.copy(),
                storageRemainder);
    }
}
