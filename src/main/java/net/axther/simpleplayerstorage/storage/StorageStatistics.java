package net.axther.simpleplayerstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Compact, player-local counters. No external telemetry is collected. */
public record StorageStatistics(
        long totalDeposited,
        long totalWithdrawn,
        long itemsMovedByAutoPickup,
        long itemsMovedByRefill,
        long craftingOperationsCompleted,
        long transactionCount,
        long firstStorageUseEpochMillis,
        long lastStorageActivityEpochMillis) {
    public static final Codec<StorageStatistics> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.LONG.optionalFieldOf("totalDeposited", 0L).forGetter(StorageStatistics::totalDeposited),
                    Codec.LONG.optionalFieldOf("totalWithdrawn", 0L).forGetter(StorageStatistics::totalWithdrawn),
                    Codec.LONG
                            .optionalFieldOf("itemsMovedByAutoPickup", 0L)
                            .forGetter(StorageStatistics::itemsMovedByAutoPickup),
                    Codec.LONG
                            .optionalFieldOf("itemsMovedByRefill", 0L)
                            .forGetter(StorageStatistics::itemsMovedByRefill),
                    Codec.LONG
                            .optionalFieldOf("craftingOperationsCompleted", 0L)
                            .forGetter(StorageStatistics::craftingOperationsCompleted),
                    Codec.LONG.optionalFieldOf("transactionCount", 0L).forGetter(StorageStatistics::transactionCount),
                    Codec.LONG
                            .optionalFieldOf("firstStorageUseEpochMillis", 0L)
                            .forGetter(StorageStatistics::firstStorageUseEpochMillis),
                    Codec.LONG
                            .optionalFieldOf("lastStorageActivityEpochMillis", 0L)
                            .forGetter(StorageStatistics::lastStorageActivityEpochMillis))
            .apply(instance, StorageStatistics::new));

    public StorageStatistics {
        totalDeposited = Math.max(0, totalDeposited);
        totalWithdrawn = Math.max(0, totalWithdrawn);
        itemsMovedByAutoPickup = Math.max(0, itemsMovedByAutoPickup);
        itemsMovedByRefill = Math.max(0, itemsMovedByRefill);
        craftingOperationsCompleted = Math.max(0, craftingOperationsCompleted);
        transactionCount = Math.max(0, transactionCount);
        firstStorageUseEpochMillis = Math.max(0, firstStorageUseEpochMillis);
        lastStorageActivityEpochMillis = Math.max(firstStorageUseEpochMillis, lastStorageActivityEpochMillis);
    }

    public static StorageStatistics empty() {
        return new StorageStatistics(0, 0, 0, 0, 0, 0, 0, 0);
    }

    public StorageStatistics deposited(long amount, long now) {
        return activity(saturatingAdd(totalDeposited, amount), totalWithdrawn, itemsMovedByAutoPickup,
                itemsMovedByRefill, craftingOperationsCompleted, saturatingAdd(transactionCount, 1), now);
    }

    public StorageStatistics withdrawn(long amount, long now) {
        return activity(totalDeposited, saturatingAdd(totalWithdrawn, amount), itemsMovedByAutoPickup,
                itemsMovedByRefill, craftingOperationsCompleted, saturatingAdd(transactionCount, 1), now);
    }

    public StorageStatistics autoPickedUp(long amount, long now) {
        return activity(totalDeposited, totalWithdrawn, saturatingAdd(itemsMovedByAutoPickup, amount),
                itemsMovedByRefill, craftingOperationsCompleted, transactionCount, now);
    }

    public StorageStatistics refilled(long amount, long now) {
        return activity(totalDeposited, totalWithdrawn, itemsMovedByAutoPickup,
                saturatingAdd(itemsMovedByRefill, amount), craftingOperationsCompleted, transactionCount, now);
    }

    public StorageStatistics crafted(long now) {
        return activity(totalDeposited, totalWithdrawn, itemsMovedByAutoPickup, itemsMovedByRefill,
                saturatingAdd(craftingOperationsCompleted, 1), transactionCount, now);
    }

    private StorageStatistics activity(
            long deposits, long withdrawals, long pickups, long refills, long crafts, long transactions, long now) {
        long timestamp = Math.max(1, now);
        return new StorageStatistics(
                deposits,
                withdrawals,
                pickups,
                refills,
                crafts,
                transactions,
                firstStorageUseEpochMillis == 0 ? timestamp : firstStorageUseEpochMillis,
                Math.max(lastStorageActivityEpochMillis, timestamp));
    }

    private static long saturatingAdd(long left, long right) {
        if (right <= 0) {
            return left;
        }
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
