package net.axther.simpleplayerstorage.rules;

import com.mojang.serialization.Codec;
import java.util.Locale;

public enum RuleAction {
    ALLOW,
    DENY;

    public static final Codec<RuleAction> CODEC = Codec.STRING.xmap(RuleAction::byName, value -> value.name().toLowerCase(Locale.ROOT));

    private static RuleAction byName(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            return DENY;
        }
    }
}
