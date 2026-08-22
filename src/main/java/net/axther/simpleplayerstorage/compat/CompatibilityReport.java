package net.axther.simpleplayerstorage.compat;

import java.util.Map;

public record CompatibilityReport(Map<String, Boolean> integrations) {
    public CompatibilityReport {
        integrations = Map.copyOf(integrations);
    }

    public boolean loaded(String modId) {
        return integrations.getOrDefault(modId, false);
    }
}
