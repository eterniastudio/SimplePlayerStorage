package net.axther.simpleplayerstorage.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class BulkSelectionValidatorTest {
    @Test
    void preservesOrderWhileRemovingDuplicatePageIndices() {
        assertEquals(List.of(4, 1, 3), BulkSelectionValidator.validate(List.of(4, 1, 4, 3), 8, 12));
    }

    @Test
    void rejectsNegativeOutOfPageAndOversizedSelections() {
        assertThrows(IllegalArgumentException.class, () -> BulkSelectionValidator.validate(List.of(-1), 8, 12));
        assertThrows(IllegalArgumentException.class, () -> BulkSelectionValidator.validate(List.of(12), 8, 12));
        assertThrows(IllegalArgumentException.class, () -> BulkSelectionValidator.validate(List.of(0, 1, 2), 2, 12));
    }
}
