package net.axther.simpleplayerstorage.rules;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum RuleMatchType {
    EXACT_VARIANT,
    REGISTRY_ID,
    ITEM_TAG,
    MOD_NAMESPACE,
    DISPLAY_NAME_TEXT,
    TOOLTIP_TEXT,
    DAMAGEABLE,
    ENCHANTED,
    FOOD,
    BLOCK_ITEM,
    CUSTOM_DATA,
    CONTAINER_ITEM,
    FAVORITE,
    ALREADY_EXISTS,
    CUSTOM_PREDICATE;

    public static final Codec<RuleMatchType> CODEC =
            Codec.STRING.xmap(RuleMatchType::byName, value -> value.name().toLowerCase(Locale.ROOT));

    private static RuleMatchType byName(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            return REGISTRY_ID;
        }
    }
}
