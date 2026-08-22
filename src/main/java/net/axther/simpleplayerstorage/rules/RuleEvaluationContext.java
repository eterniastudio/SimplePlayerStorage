package net.axther.simpleplayerstorage.rules;

import java.util.List;
import java.util.Set;

public record RuleEvaluationContext(
        Set<String> itemTags, List<String> tooltipLines, boolean favorite, boolean alreadyExists) {
    public RuleEvaluationContext {
        itemTags = itemTags == null ? Set.of() : Set.copyOf(itemTags);
        tooltipLines = tooltipLines == null ? List.of() : List.copyOf(tooltipLines);
    }

    public static RuleEvaluationContext empty() {
        return new RuleEvaluationContext(Set.of(), List.of(), false, false);
    }
}
