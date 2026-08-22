package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AdvancedStorageQueryParserTest {
    @Test
    void parsesFiltersSortAndOrderIndependentlyFromRendering() {
        AdvancedStorageQuery query = AdvancedStorageQueryParser.parse(
                "id:minecraft:apple count:>=64 is:favorite sort:recent order:desc", 16);

        assertTrue(query.valid());
        assertEquals(3, query.branches().getFirst().size());
        assertEquals(StorageSortMode.RECENT, query.sortOverride());
        assertEquals(Boolean.FALSE, query.ascendingOverride());
    }

    @Test
    void rejectsInvalidComparisonAndExcessiveComplexity() {
        AdvancedStorageQuery invalidCount = AdvancedStorageQueryParser.parse("count:>>64", 16);
        AdvancedStorageQuery tooComplex = AdvancedStorageQueryParser.parse("a b c", 2);

        assertFalse(invalidCount.valid());
        assertTrue(invalidCount.error().contains("count"));
        assertFalse(tooComplex.valid());
        assertTrue(tooComplex.error().contains("complex"));
    }

    @Test
    void legacyPrefixesAndOrBranchesRemainSupported() {
        AdvancedStorageQuery query = AdvancedStorageQueryParser.parse("@minecraft $logs | #durable", 16);

        assertTrue(query.valid());
        assertEquals(2, query.branches().size());
        assertEquals(SearchField.NAMESPACE, query.branches().getFirst().getFirst().field());
        assertEquals(SearchField.TOOLTIP, query.branches().get(1).getFirst().field());
    }
}
