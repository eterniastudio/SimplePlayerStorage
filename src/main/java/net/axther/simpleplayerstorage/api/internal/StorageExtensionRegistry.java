package net.axther.simpleplayerstorage.api.internal;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.axther.simpleplayerstorage.api.StorageCompatibilityProvider;
import net.axther.simpleplayerstorage.api.StorageRulePredicate;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class StorageExtensionRegistry {
    private static final Map<Identifier, StorageRulePredicate> RULE_PREDICATES = new ConcurrentHashMap<>();
    private static final Map<Identifier, StorageCompatibilityProvider> COMPATIBILITY = new ConcurrentHashMap<>();

    private StorageExtensionRegistry() {}

    public static void registerRulePredicate(Identifier id, StorageRulePredicate predicate) {
        if (RULE_PREDICATES.putIfAbsent(id, predicate) != null) {
            throw new IllegalStateException("Rule predicate already registered: " + id);
        }
    }

    public static boolean matches(String expression, ItemStack stack) {
        int separator = expression.indexOf(' ');
        String idText = separator < 0 ? expression : expression.substring(0, separator);
        String operand = separator < 0 ? "" : expression.substring(separator + 1).strip();
        Identifier id = Identifier.tryParse(idText);
        StorageRulePredicate predicate = id == null ? null : RULE_PREDICATES.get(id);
        return predicate != null && predicate.matches(stack.copy(), operand);
    }

    public static void registerCompatibilityProvider(StorageCompatibilityProvider provider) {
        if (COMPATIBILITY.putIfAbsent(provider.id(), provider) != null) {
            throw new IllegalStateException("Compatibility provider already registered: " + provider.id());
        }
    }

    public static List<StorageCompatibilityProvider> compatibilityProviders() {
        return List.copyOf(COMPATIBILITY.values());
    }
}
