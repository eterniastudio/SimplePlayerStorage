package net.axther.simpleplayerstorage.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;

public record RefillRule(
        int inventorySlot,
        RefillMatchMode matchMode,
        StoredVariantKey exactVariant,
        String selector,
        int minimumThreshold,
        int targetAmount,
        boolean exactComponents,
        boolean matchDurability,
        boolean matchCustomName,
        boolean remainActiveWhenEmpty,
        boolean enabled) {
    public static final Codec<RefillRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.fieldOf("inventorySlot").forGetter(RefillRule::inventorySlot),
                    RefillMatchMode.CODEC.fieldOf("matchMode").forGetter(RefillRule::matchMode),
                    StoredVariantKey.CODEC
                            .optionalFieldOf("exactVariant")
                            .forGetter(rule -> Optional.ofNullable(rule.exactVariant())),
                    Codec.STRING.optionalFieldOf("selector", "").forGetter(RefillRule::selector),
                    Codec.INT.optionalFieldOf("minimumThreshold", 0).forGetter(RefillRule::minimumThreshold),
                    Codec.INT.optionalFieldOf("targetAmount", 1).forGetter(RefillRule::targetAmount),
                    Codec.BOOL.optionalFieldOf("exactComponents", true).forGetter(RefillRule::exactComponents),
                    Codec.BOOL.optionalFieldOf("matchDurability", true).forGetter(RefillRule::matchDurability),
                    Codec.BOOL.optionalFieldOf("matchCustomName", true).forGetter(RefillRule::matchCustomName),
                    Codec.BOOL
                            .optionalFieldOf("remainActiveWhenEmpty", false)
                            .forGetter(RefillRule::remainActiveWhenEmpty),
                    Codec.BOOL.optionalFieldOf("enabled", true).forGetter(RefillRule::enabled))
            .apply(
                    instance,
                    (slot, mode, variant, selector, minimum, target, exact, durability, customName, remain, enabled) ->
                            new RefillRule(
                                    slot,
                                    mode,
                                    variant.orElse(null),
                                    selector,
                                    minimum,
                                    target,
                                    exact,
                                    durability,
                                    customName,
                                    remain,
                                    enabled)));

    public RefillRule {
        matchMode = matchMode == null ? RefillMatchMode.EXACT_VARIANT : matchMode;
        selector = selector == null ? "" : selector.strip();
        minimumThreshold = Math.clamp(minimumThreshold, 0, 64);
        targetAmount = Math.clamp(targetAmount, 1, 64);
    }

    public static RefillRule exact(
            int inventorySlot,
            StoredVariantKey variant,
            int minimumThreshold,
            int targetAmount,
            boolean remainActiveWhenEmpty) {
        return new RefillRule(
                inventorySlot,
                RefillMatchMode.EXACT_VARIANT,
                variant,
                "",
                minimumThreshold,
                targetAmount,
                true,
                true,
                true,
                remainActiveWhenEmpty,
                true);
    }

    public boolean valid() {
        boolean supportedSlot = inventorySlot >= 0 && inventorySlot < 36 || inventorySlot == 40;
        boolean selectorValid = switch (matchMode) {
            case EXACT_VARIANT -> exactVariant != null;
            case REGISTRY_ITEM, ITEM_TAG -> !selector.isEmpty() && selector.length() <= 256;
        };
        return supportedSlot && selectorValid && minimumThreshold < targetAmount;
    }
}
