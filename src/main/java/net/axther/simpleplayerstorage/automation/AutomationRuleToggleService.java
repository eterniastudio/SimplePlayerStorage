package net.axther.simpleplayerstorage.automation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.axther.simpleplayerstorage.rules.DepositRule;
import net.axther.simpleplayerstorage.rules.RuleAction;
import net.axther.simpleplayerstorage.rules.RuleMatchType;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;

/** Server-derived convenience rule mutations shared by UI and integrations. */
public final class AutomationRuleToggleService {
    private AutomationRuleToggleService() {}

    public static boolean toggleDeposit(
            PlayerStorageData data,
            StoredVariantKey key,
            RuleAction action,
            int maximumRules,
            long operationId) {
        ArrayList<DepositRule> rules = new ArrayList<>(data.depositRules());
        int existing = -1;
        for (int index = 0; index < rules.size(); index++) {
            DepositRule rule = rules.get(index);
            if (rule.matchType() == RuleMatchType.EXACT_VARIANT
                    && rule.action() == action
                    && key.equals(rule.exactVariant())) {
                existing = index;
                break;
            }
        }
        if (existing >= 0) {
            rules.remove(existing);
        } else {
            if (rules.size() >= maximumRules) {
                return false;
            }
            String baseId = "ui-" + action.name().toLowerCase(Locale.ROOT) + "-"
                    + Long.toUnsignedString(operationId, 36);
            String id = baseId;
            int suffix = 1;
            while (containsRuleId(rules, id)) {
                id = baseId + "-" + suffix++;
            }
            String name = (action == RuleAction.ALLOW ? "Allow " : "Deny ")
                    + key.prototype().getHoverName().getString();
            if (name.length() > DepositRule.MAX_NAME_LENGTH) {
                name = name.substring(0, DepositRule.MAX_NAME_LENGTH);
            }
            rules.add(new DepositRule(id, name, RuleMatchType.EXACT_VARIANT, "", action, true, 0, true, key));
        }
        return data.setDepositRules(rules, maximumRules);
    }

    public static boolean toggleRefill(
            PlayerStorageData data, StoredVariantKey key, int inventorySlot, int maximumRules) {
        ArrayList<RefillRule> rules = new ArrayList<>(data.refillRules());
        int existing = -1;
        for (int index = 0; index < rules.size(); index++) {
            if (rules.get(index).inventorySlot() == inventorySlot) {
                existing = index;
                break;
            }
        }
        if (existing >= 0 && key.equals(rules.get(existing).exactVariant())) {
            rules.remove(existing);
        } else {
            if (existing < 0 && rules.size() >= maximumRules) {
                return false;
            }
            int target = key.prototype().getMaxStackSize();
            RefillRule replacement = RefillRule.exact(
                    inventorySlot, key, Math.min(8, target - 1), target, true);
            if (existing < 0) {
                rules.add(replacement);
            } else {
                rules.set(existing, replacement);
            }
        }
        return data.setRefillRules(rules, maximumRules);
    }

    private static boolean containsRuleId(List<DepositRule> rules, String id) {
        return rules.stream().anyMatch(rule -> rule.id().equals(id));
    }
}
