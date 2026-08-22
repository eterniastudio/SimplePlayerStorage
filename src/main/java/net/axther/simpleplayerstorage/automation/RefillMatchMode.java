package net.axther.simpleplayerstorage.automation;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum RefillMatchMode {
    EXACT_VARIANT,
    REGISTRY_ITEM,
    ITEM_TAG;

    public static final Codec<RefillMatchMode> CODEC =
            Codec.STRING.xmap(RefillMatchMode::byName, value -> value.name().toLowerCase(Locale.ROOT));

    private static RefillMatchMode byName(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            return EXACT_VARIANT;
        }
    }
}
