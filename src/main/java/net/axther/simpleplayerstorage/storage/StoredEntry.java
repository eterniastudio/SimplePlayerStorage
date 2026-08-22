package net.axther.simpleplayerstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record StoredEntry(
        StoredVariantKey variant,
        long quantity,
        long lastDepositedSequence,
        long lastDepositedAtEpochMillis,
        long lastWithdrawnAtEpochMillis,
        long lastInteractedAtEpochMillis,
        long totalDeposited,
        long totalWithdrawn) {
    public static final Codec<StoredEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    StoredVariantKey.CODEC.fieldOf("variant").forGetter(StoredEntry::variant),
                    Codec.LONG.fieldOf("quantity").forGetter(StoredEntry::quantity),
                    Codec.LONG.optionalFieldOf("lastDepositedSequence", 0L).forGetter(StoredEntry::lastDepositedSequence),
                    Codec.LONG
                            .optionalFieldOf("lastDepositedAtEpochMillis", 0L)
                            .forGetter(StoredEntry::lastDepositedAtEpochMillis),
                    Codec.LONG
                            .optionalFieldOf("lastWithdrawnAtEpochMillis", 0L)
                            .forGetter(StoredEntry::lastWithdrawnAtEpochMillis),
                    Codec.LONG
                            .optionalFieldOf("lastInteractedAtEpochMillis", 0L)
                            .forGetter(StoredEntry::lastInteractedAtEpochMillis),
                    Codec.LONG.optionalFieldOf("totalDeposited", 0L).forGetter(StoredEntry::totalDeposited),
                    Codec.LONG.optionalFieldOf("totalWithdrawn", 0L).forGetter(StoredEntry::totalWithdrawn))
            .apply(instance, StoredEntry::new));

    public StoredEntry(StoredVariantKey variant, long quantity, long lastDepositedSequence) {
        this(variant, quantity, lastDepositedSequence, 0, 0, 0, quantity, 0);
    }

    public StoredEntry {
        if (variant == null) {
            throw new IllegalArgumentException("variant is required");
        }
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        if (lastDepositedSequence < 0) {
            throw new IllegalArgumentException("lastDepositedSequence must not be negative");
        }
        if (lastDepositedAtEpochMillis < 0 || lastWithdrawnAtEpochMillis < 0 || lastInteractedAtEpochMillis < 0
                || totalDeposited < 0 || totalWithdrawn < 0) {
            throw new IllegalArgumentException("entry statistics must not be negative");
        }
    }

    StoredEntry withQuantity(long newQuantity) {
        return new StoredEntry(
                variant,
                newQuantity,
                lastDepositedSequence,
                lastDepositedAtEpochMillis,
                lastWithdrawnAtEpochMillis,
                lastInteractedAtEpochMillis,
                totalDeposited,
                totalWithdrawn);
    }

    StoredEntry withDeposit(long newQuantity, long amount, long sequence, long now) {
        return new StoredEntry(
                variant,
                newQuantity,
                sequence,
                now,
                lastWithdrawnAtEpochMillis,
                now,
                saturatingAdd(totalDeposited, amount),
                totalWithdrawn);
    }

    StoredEntry withWithdrawal(long newQuantity, long amount, long now) {
        return new StoredEntry(
                variant,
                newQuantity,
                lastDepositedSequence,
                lastDepositedAtEpochMillis,
                now,
                now,
                totalDeposited,
                saturatingAdd(totalWithdrawn, amount));
    }

    private static long saturatingAdd(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
