package net.axther.simpleplayerstorage.storage;

import java.util.Objects;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.world.item.ItemStack;

/** Immutable item identity; quantity is intentionally not part of equality. */
public final class StoredVariantKey {
    public static final Codec<StoredVariantKey> CODEC = ItemVariant.CODEC.xmap(StoredVariantKey::of, StoredVariantKey::variant);

    private final ItemVariant variant;

    private StoredVariantKey(ItemVariant variant) {
        this.variant = Objects.requireNonNull(variant, "variant");
        if (variant.isBlank()) {
            throw new IllegalArgumentException("A stored variant may not be blank");
        }
    }

    public static StoredVariantKey of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            throw new IllegalArgumentException("A stored variant requires a non-empty stack");
        }
        return new StoredVariantKey(ItemVariant.of(stack));
    }

    public static StoredVariantKey of(ItemVariant variant) {
        return new StoredVariantKey(variant);
    }

    public ItemVariant variant() {
        return variant;
    }

    public ItemStack prototype() {
        return variant.toStack(1);
    }

    @Override
    public boolean equals(Object object) {
        return this == object || object instanceof StoredVariantKey other && variant.equals(other.variant);
    }

    @Override
    public int hashCode() {
        return variant.hashCode();
    }

    @Override
    public String toString() {
        return variant.toString();
    }
}
