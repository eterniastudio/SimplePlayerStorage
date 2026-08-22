package net.axther.simpleplayerstorage.crafting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CraftBatchLimiterTest {
    @Test
    void resolvesOneStackAndMaximumAgainstRecipeAndServerBounds() {
        assertEquals(1, CraftBatchLimiter.resolve(CraftBatchMode.ONE, 64, 20, 128));
        assertEquals(20, CraftBatchLimiter.resolve(CraftBatchMode.STACK, 64, 20, 128));
        assertEquals(64, CraftBatchLimiter.resolve(CraftBatchMode.STACK, 64, 100, 128));
        assertEquals(128, CraftBatchLimiter.resolve(CraftBatchMode.MAXIMUM, 64, 500, 128));
    }

    @Test
    void rejectsInvalidLimits() {
        assertThrows(IllegalArgumentException.class,
                () -> CraftBatchLimiter.resolve(CraftBatchMode.ONE, 64, 0, 64));
    }
}
