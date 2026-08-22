package net.axther.simpleplayerstorage.storage;

import java.util.List;

public record AdvancedStorageQuery(
        List<List<SearchTerm>> branches,
        StorageSortMode sortOverride,
        Boolean ascendingOverride,
        boolean valid,
        String error) {
    public AdvancedStorageQuery {
        branches = branches == null
                ? List.of()
                : branches.stream().map(List::copyOf).toList();
        error = error == null ? "" : error;
    }

    public static AdvancedStorageQuery invalid(String error) {
        return new AdvancedStorageQuery(List.of(), null, null, false, error);
    }
}
