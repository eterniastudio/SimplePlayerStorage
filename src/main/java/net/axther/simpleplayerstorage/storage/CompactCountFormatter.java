package net.axther.simpleplayerstorage.storage;

import java.util.Locale;

public final class CompactCountFormatter {
    private CompactCountFormatter() {}

    public static String format(long value) {
        long safe = Math.max(0, value);
        if (safe < 1_000) {
            return Long.toString(safe);
        }
        if (safe < 1_000_000) {
            return decimal(safe, 1_000D) + "K";
        }
        if (safe < 1_000_000_000L) {
            return decimal(safe, 1_000_000D) + "M";
        }
        return decimal(safe, 1_000_000_000D) + "B";
    }

    private static String decimal(long value, double divisor) {
        double truncated = Math.floor(value / divisor * 10D) / 10D;
        if (truncated >= 100D || truncated == Math.rint(truncated)) {
            return String.format(Locale.ROOT, "%.0f", truncated);
        }
        return String.format(Locale.ROOT, "%.1f", truncated);
    }
}
