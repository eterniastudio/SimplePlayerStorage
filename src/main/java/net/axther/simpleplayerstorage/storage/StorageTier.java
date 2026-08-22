package net.axther.simpleplayerstorage.storage;

import java.util.Locale;
import java.util.Optional;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

public enum StorageTier {
    BASIC(64, 512L),
    IRON(128, 2_048L),
    GOLD(256, 8_192L),
    DIAMOND(512, 32_768L),
    NETHERITE(1_024, 131_072L);

    public static final Codec<StorageTier> CODEC = Codec.STRING.comapFlatMap(
            name -> byName(name)
                    .map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown storage tier: " + name)),
            tier -> tier.name().toLowerCase(Locale.ROOT));

    private final int variantCapacity;
    private final long itemCapacity;

    StorageTier(int variantCapacity, long itemCapacity) {
        this.variantCapacity = variantCapacity;
        this.itemCapacity = itemCapacity;
    }

    public int variantCapacity() {
        return variantCapacity;
    }

    public long itemCapacity() {
        return itemCapacity;
    }

    public Optional<StorageTier> next() {
        int nextOrdinal = ordinal() + 1;
        return nextOrdinal < values().length ? Optional.of(values()[nextOrdinal]) : Optional.empty();
    }

    public static Optional<StorageTier> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(name.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
