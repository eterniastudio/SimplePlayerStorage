package net.axther.simpleplayerstorage.backup;

public final class PeriodicBackupSchedule {
    private static final long TICKS_PER_MINUTE = 1_200L;

    private PeriodicBackupSchedule() {}

    public static long intervalTicks(long minutes) {
        return minutes <= 0 ? 0 : Math.multiplyExact(minutes, TICKS_PER_MINUTE);
    }

    public static boolean due(long currentTick, long nextTick) {
        return nextTick > 0 && currentTick >= nextTick;
    }
}
