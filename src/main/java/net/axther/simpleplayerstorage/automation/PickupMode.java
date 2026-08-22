package net.axther.simpleplayerstorage.automation;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum PickupMode {
    DISABLED,
    EXISTING_VARIANTS_ONLY,
    RULE_MATCHED_ITEMS,
    ALL_ELIGIBLE_ITEMS;

    public static final Codec<PickupMode> CODEC = Codec.STRING.xmap(PickupMode::byName, PickupMode::serializedName);

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PickupMode byName(String name) {
        if (name == null) {
            return DISABLED;
        }
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return DISABLED;
        }
    }
}
