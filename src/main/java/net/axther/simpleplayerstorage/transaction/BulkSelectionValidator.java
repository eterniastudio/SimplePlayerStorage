package net.axther.simpleplayerstorage.transaction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Validates untrusted client selection indices before any storage state is read or mutated. */
public final class BulkSelectionValidator {
    private BulkSelectionValidator() {}

    public static List<Integer> validate(List<Integer> pageIndices, int maximumSelection, int pageSize) {
        if (pageIndices == null || pageIndices.isEmpty() || maximumSelection <= 0 || pageSize < 0) {
            throw new IllegalArgumentException("bulk selection is empty or disabled");
        }
        LinkedHashSet<Integer> unique = new LinkedHashSet<>();
        for (Integer index : pageIndices) {
            if (index == null || index < 0 || index >= pageSize) {
                throw new IllegalArgumentException("bulk selection contains an invalid page index");
            }
            unique.add(index);
            if (unique.size() > maximumSelection) {
                throw new IllegalArgumentException("bulk selection exceeds the configured limit");
            }
        }
        return List.copyOf(new ArrayList<>(unique));
    }
}
