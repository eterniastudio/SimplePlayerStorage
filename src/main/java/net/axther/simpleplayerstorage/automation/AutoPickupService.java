package net.axther.simpleplayerstorage.automation;

import java.util.List;
import net.axther.simpleplayerstorage.rules.DepositRule;
import net.axther.simpleplayerstorage.rules.DepositRuleEngine;
import net.axther.simpleplayerstorage.rules.RuleEvaluationContext;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.transaction.StorageEndpoint;
import net.axther.simpleplayerstorage.transaction.StorageTransactionResult;
import net.axther.simpleplayerstorage.transaction.StorageTransactionService;
import net.minecraft.world.item.ItemStack;

public final class AutoPickupService {
    private AutoPickupService() {}

    public static AutoPickupResult route(
            PlayerStorageData storage,
            ItemStack entityStack,
            PickupMode mode,
            List<DepositRule> rules,
            RuleEvaluationContext context,
            StorageCapacity capacity) {
        long revisionBefore = storage.revision();
        long requested = entityStack == null ? 0 : entityStack.getCount();
        if (entityStack == null || entityStack.isEmpty() || mode == null || mode == PickupMode.DISABLED) {
            return new AutoPickupResult(
                    requested, 0, requested, StorageRejection.AUTOMATION_DISABLED, revisionBefore, revisionBefore);
        }
        StoredVariantKey key = StoredVariantKey.of(entityStack);
        RuleEvaluationContext actualContext = new RuleEvaluationContext(
                context.itemTags(), context.tooltipLines(), storage.isFavorite(key), storage.quantityOf(key) > 0);
        if (!DepositRuleEngine.allowsAutomatic(entityStack, storage, mode, rules, actualContext)) {
            return new AutoPickupResult(
                    requested, 0, requested, StorageRejection.RULE_DENIED, revisionBefore, revisionBefore);
        }

        StorageTransactionResult transaction = StorageTransactionService.insert(
                storage,
                entityStack,
                requested,
                capacity,
                StorageEndpoint.PICKUP,
                StorageEndpoint.STORAGE);
        if (transaction.committed() > 0) {
            entityStack.shrink(Math.toIntExact(transaction.committed()));
            storage.recordAutoPickup(transaction.committed());
        }
        return new AutoPickupResult(
                requested,
                transaction.committed(),
                entityStack.getCount(),
                transaction.failureReason(),
                revisionBefore,
                storage.revision());
    }
}
