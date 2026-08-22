package net.axther.simpleplayerstorage.storage;

public record StorageCapacity(int variants, long items) {
    public StorageCapacity {
        variants = Math.max(0, variants);
        items = Math.max(0, items);
    }

    public static StorageCapacity defaultsFor(StorageTier tier) {
        return new StorageCapacity(tier.variantCapacity(), tier.itemCapacity());
    }
}
