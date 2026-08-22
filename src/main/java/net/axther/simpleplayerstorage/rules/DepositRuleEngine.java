package net.axther.simpleplayerstorage.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.axther.simpleplayerstorage.automation.PickupMode;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.axther.simpleplayerstorage.api.internal.StorageExtensionRegistry;

public final class DepositRuleEngine {
    private DepositRuleEngine() {}

    public static RuleEvaluation evaluate(
            ItemStack stack,
            List<DepositRule> rules,
            RuleEvaluationContext context,
            DepositPolicy defaultPolicy) {
        if (stack == null || stack.isEmpty()) {
            return new RuleEvaluation(false, "", List.of(), "empty item");
        }
        List<DepositRule> matching = (rules == null ? List.<DepositRule>of() : rules).stream()
                .filter(rule -> rule != null && rule.enabled() && rule.valid())
                .sorted(Comparator.comparingInt(DepositRule::priority).reversed())
                .filter(rule -> matches(rule, stack, context))
                .toList();
        List<String> ids = matching.stream().map(DepositRule::id).toList();

        for (DepositRule rule : matching) {
            if (rule.action() == RuleAction.DENY) {
                return new RuleEvaluation(false, rule.id(), ids, "explicit deny");
            }
        }

        boolean allowed = defaultPolicy.defaultAllowed();
        String decisive = "";
        for (DepositRule rule : matching) {
            if (rule.action() == RuleAction.ALLOW) {
                allowed = true;
                decisive = rule.id();
                if (rule.stopProcessing()) {
                    break;
                }
            }
        }
        return new RuleEvaluation(allowed, decisive, ids, matching.isEmpty() ? "default policy" : "matched rule");
    }

    public static boolean allowsAutomatic(
            ItemStack stack,
            PlayerStorageData storage,
            PickupMode mode,
            List<DepositRule> rules,
            RuleEvaluationContext context) {
        if (mode == null || mode == PickupMode.DISABLED || stack == null || stack.isEmpty()) {
            return false;
        }
        boolean existing = storage.quantityOf(StoredVariantKey.of(stack)) > 0;
        RuleEvaluationContext actualContext = new RuleEvaluationContext(
                context.itemTags(), context.tooltipLines(), context.favorite(), existing);
        return switch (mode) {
            case DISABLED -> false;
            case EXISTING_VARIANTS_ONLY -> existing
                    && evaluate(stack, rules, actualContext, DepositPolicy.AUTOMATIC_ALLOW).allowed();
            case RULE_MATCHED_ITEMS -> !rules.isEmpty()
                    && evaluate(stack, rules, actualContext, DepositPolicy.AUTOMATIC_DENY).allowed();
            case ALL_ELIGIBLE_ITEMS -> evaluate(stack, rules, actualContext, DepositPolicy.AUTOMATIC_ALLOW).allowed();
        };
    }

    public static List<StoredVariantKey> preview(
            DepositRule rule, PlayerStorageData storage, java.util.function.Function<StoredVariantKey, RuleEvaluationContext> context) {
        List<StoredVariantKey> matches = new ArrayList<>();
        for (var entry : storage.entries()) {
            if (matches(rule, entry.variant().prototype(), context.apply(entry.variant()))) {
                matches.add(entry.variant());
            }
        }
        return List.copyOf(matches);
    }

    private static boolean matches(DepositRule rule, ItemStack stack, RuleEvaluationContext context) {
        String operand = rule.operand().toLowerCase(Locale.ROOT);
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return switch (rule.matchType()) {
            case EXACT_VARIANT -> rule.exactVariant() != null && rule.exactVariant().equals(StoredVariantKey.of(stack));
            case REGISTRY_ID -> itemId.toString().equals(operand);
            case ITEM_TAG -> context.itemTags().stream().anyMatch(tag -> tag.equalsIgnoreCase(operand));
            case MOD_NAMESPACE -> itemId.getNamespace().equals(operand);
            case DISPLAY_NAME_TEXT -> stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(operand);
            case TOOLTIP_TEXT -> context.tooltipLines().stream()
                    .anyMatch(line -> line.toLowerCase(Locale.ROOT).contains(operand));
            case DAMAGEABLE -> stack.isDamageableItem();
            case ENCHANTED -> stack.isEnchanted();
            case FOOD -> stack.has(DataComponents.CONSUMABLE);
            case BLOCK_ITEM -> stack.getItem() instanceof BlockItem;
            case CUSTOM_DATA -> stack.has(DataComponents.CUSTOM_DATA);
            case CONTAINER_ITEM -> stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS);
            case FAVORITE -> context.favorite();
            case ALREADY_EXISTS -> context.alreadyExists();
            case CUSTOM_PREDICATE -> StorageExtensionRegistry.matches(rule.operand(), stack);
        };
    }
}
