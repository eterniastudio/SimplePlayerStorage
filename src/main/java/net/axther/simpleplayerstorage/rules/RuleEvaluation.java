package net.axther.simpleplayerstorage.rules;

import java.util.List;

public record RuleEvaluation(boolean allowed, String decisiveRuleId, List<String> matchingRuleIds, String reason) {
    public RuleEvaluation {
        decisiveRuleId = decisiveRuleId == null ? "" : decisiveRuleId;
        matchingRuleIds = matchingRuleIds == null ? List.of() : List.copyOf(matchingRuleIds);
        reason = reason == null ? "" : reason;
    }
}
