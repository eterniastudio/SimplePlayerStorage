package net.axther.simpleplayerstorage.backup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PeriodicBackupScheduleTest {
    @Test
    void convertsMinutesToTicksWithoutOverflow() {
        assertEquals(1_200L, PeriodicBackupSchedule.intervalTicks(1));
        assertEquals(0L, PeriodicBackupSchedule.intervalTicks(0));
        assertTrue(PeriodicBackupSchedule.due(6_000, 6_000));
        assertFalse(PeriodicBackupSchedule.due(5_999, 6_000));
    }
}
