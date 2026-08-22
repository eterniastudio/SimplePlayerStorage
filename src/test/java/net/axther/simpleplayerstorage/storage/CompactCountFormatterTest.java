package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CompactCountFormatterTest {
    @Test
    void formatsCountsWithoutHidingUsefulPrecision() {
        assertEquals("999", CompactCountFormatter.format(999));
        assertEquals("1.2K", CompactCountFormatter.format(1_249));
        assertEquals("18.4K", CompactCountFormatter.format(18_449));
        assertEquals("2.1M", CompactCountFormatter.format(2_149_999));
    }
}
