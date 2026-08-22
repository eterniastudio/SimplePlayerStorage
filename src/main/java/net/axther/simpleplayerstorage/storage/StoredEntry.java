package net.axther.simpleplayerstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record StoredEntry(StoredVariantKey variant, long quantity, long lastDepositedSequence) {
    public static final Codec<StoredEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    StoredVariantKey.CODEC.fieldOf("variant").forGetter(StoredEntry::variant),
                    Codec.LONG.fieldOf("quantity").forGetter(StoredEntry::quantity),
                    Codec.LONG.optionalFieldOf("lastDepositedSequence", 0L).forGetter(StoredEntry::lastDepositedSequence))
            .apply(instance, StoredEntry::new));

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
    }

    StoredEntry withQuantity(long newQuantity) {
        return new StoredEntry(variant, newQuantity, lastDepositedSequence);
    }
}
