package net.axther.simpleplayerstorage.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;

public record DepositRule(
        String id,
        String name,
        RuleMatchType matchType,
        String operand,
        RuleAction action,
        boolean enabled,
        int priority,
        boolean stopProcessing,
        StoredVariantKey exactVariant) {
    public static final int MAX_ID_LENGTH = 64;
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_OPERAND_LENGTH = 256;
    public static final Codec<DepositRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.STRING.fieldOf("id").forGetter(DepositRule::id),
                    Codec.STRING.fieldOf("name").forGetter(DepositRule::name),
                    RuleMatchType.CODEC.fieldOf("matchType").forGetter(DepositRule::matchType),
                    Codec.STRING.optionalFieldOf("operand", "").forGetter(DepositRule::operand),
                    RuleAction.CODEC.fieldOf("action").forGetter(DepositRule::action),
                    Codec.BOOL.optionalFieldOf("enabled", true).forGetter(DepositRule::enabled),
                    Codec.INT.optionalFieldOf("priority", 0).forGetter(DepositRule::priority),
                    Codec.BOOL.optionalFieldOf("stopProcessing", false).forGetter(DepositRule::stopProcessing),
                    StoredVariantKey.CODEC
                            .optionalFieldOf("exactVariant")
                            .forGetter(rule -> java.util.Optional.ofNullable(rule.exactVariant())))
            .apply(
                    instance,
                    (id, name, matchType, operand, action, enabled, priority, stopProcessing, exactVariant) ->
                            new DepositRule(
                                    id,
                                    name,
                                    matchType,
                                    operand,
                                    action,
                                    enabled,
                                    priority,
                                    stopProcessing,
                                    exactVariant.orElse(null))));

    public DepositRule(
            String id,
            String name,
            RuleMatchType matchType,
            String operand,
            RuleAction action,
            boolean enabled,
            int priority,
            boolean stopProcessing) {
        this(id, name, matchType, operand, action, enabled, priority, stopProcessing, null);
    }

    public DepositRule {
        id = id == null ? "" : id.strip();
        name = name == null ? "" : name.strip();
        operand = operand == null ? "" : operand.strip();
        matchType = matchType == null ? RuleMatchType.REGISTRY_ID : matchType;
        action = action == null ? RuleAction.DENY : action;
        priority = Math.clamp(priority, -10_000, 10_000);
    }

    public boolean valid() {
        if (id.isEmpty() || id.length() > MAX_ID_LENGTH || name.isEmpty() || name.length() > MAX_NAME_LENGTH
                || operand.length() > MAX_OPERAND_LENGTH) {
            return false;
        }
        return matchType != RuleMatchType.EXACT_VARIANT || exactVariant != null;
    }
}
