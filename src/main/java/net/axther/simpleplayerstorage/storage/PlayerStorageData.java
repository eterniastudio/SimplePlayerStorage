package net.axther.simpleplayerstorage.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.ItemStack;

public final class PlayerStorageData {
    private static final Codec<SerializedEntry> SERIALIZED_ENTRY_CODEC =
            Codec.PASSTHROUGH.xmap(PlayerStorageData::decodeEntry, SerializedEntry::encode);
    public static final Codec<PlayerStorageData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    StorageTier.CODEC.optionalFieldOf("tier", StorageTier.BASIC).forGetter(PlayerStorageData::tier),
                    Codec.LONG.optionalFieldOf("revision", 0L).forGetter(PlayerStorageData::revision),
                    Codec.LONG.optionalFieldOf("depositSequence", 0L).forGetter(data -> data.depositSequence),
                    SERIALIZED_ENTRY_CODEC
                            .listOf()
                            .optionalFieldOf("entries", List.of())
                            .forGetter(PlayerStorageData::serializedEntries),
                    StoredVariantKey.CODEC
                            .listOf()
                            .optionalFieldOf("favorites", List.of())
                            .forGetter(data -> new ArrayList<>(data.favorites)))
            .apply(instance, PlayerStorageData::restore));

    private final Map<StoredVariantKey, StoredEntry> entries = new LinkedHashMap<>();
    private final Set<StoredVariantKey> favorites = new LinkedHashSet<>();
    private final List<Dynamic<?>> quarantinedEntries = new ArrayList<>();
    private StorageTier tier;
    private long totalItems;
    private long revision;
    private long depositSequence;
    private int duplicateEntriesMerged;
    private int zeroEntriesRemoved;

    public PlayerStorageData() {
        this(StorageTier.BASIC);
    }

    public PlayerStorageData(StorageTier tier) {
        this.tier = tier == null ? StorageTier.BASIC : tier;
    }

    public StorageInsertResult simulateInsert(ItemStack source) {
        return simulateInsert(source, StorageCapacity.defaultsFor(tier));
    }

    public StorageInsertResult insert(ItemStack source) {
        return insert(source, StorageCapacity.defaultsFor(tier));
    }

    public StorageInsertResult simulateInsert(ItemStack source, StorageCapacity capacity) {
        return calculateInsert(source, capacity, false);
    }

    public StorageInsertResult insert(ItemStack source, StorageCapacity capacity) {
        return calculateInsert(source, capacity, true);
    }

    private StorageInsertResult calculateInsert(ItemStack source, StorageCapacity capacity, boolean commit) {
        if (source == null || source.isEmpty()) {
            return new StorageInsertResult(0, 0, ItemStack.EMPTY, StorageRejection.EMPTY_SOURCE, revision);
        }

        StoredVariantKey key = StoredVariantKey.of(source);
        long requested = source.getCount();
        boolean existing = entries.containsKey(key);
        if (entries.size() > capacity.variants()) {
            return new StorageInsertResult(
                    requested, 0, source.copy(), StorageRejection.VARIANT_CAPACITY, revision);
        }
        if (totalItems > capacity.items()) {
            return new StorageInsertResult(
                    requested, 0, source.copy(), StorageRejection.TOTAL_CAPACITY, revision);
        }
        if (!existing && entries.size() >= capacity.variants()) {
            return new StorageInsertResult(
                    requested, 0, source.copy(), StorageRejection.VARIANT_CAPACITY, revision);
        }

        long availableItems = Math.max(0, capacity.items() - totalItems);
        long accepted = Math.min(requested, availableItems);
        StorageRejection rejection = accepted < requested ? StorageRejection.TOTAL_CAPACITY : StorageRejection.NONE;
        ItemStack remainder = accepted == requested
                ? ItemStack.EMPTY
                : source.copyWithCount(Math.toIntExact(requested - accepted));

        if (commit && accepted > 0) {
            long sequence = ++depositSequence;
            StoredEntry current = entries.get(key);
            long newQuantity = accepted + (current == null ? 0 : current.quantity());
            entries.put(key, new StoredEntry(key, newQuantity, sequence));
            totalItems += accepted;
            revision++;
        }

        return new StorageInsertResult(requested, accepted, remainder, rejection, revision);
    }

    public StorageExtractResult simulateExtract(StoredVariantKey key, long requested) {
        return calculateExtract(key, requested, false);
    }

    public StorageExtractResult extract(StoredVariantKey key, long requested) {
        return calculateExtract(key, requested, true);
    }

    private StorageExtractResult calculateExtract(StoredVariantKey key, long requested, boolean commit) {
        if (requested <= 0) {
            return new StorageExtractResult(
                    Math.max(0, requested), 0, ItemStack.EMPTY, quantityOf(key), StorageRejection.INVALID_AMOUNT, revision);
        }
        StoredEntry entry = entries.get(key);
        if (entry == null) {
            return new StorageExtractResult(
                    requested, 0, ItemStack.EMPTY, 0, StorageRejection.UNKNOWN_VARIANT, revision);
        }

        int stackLimit = entry.variant().prototype().getMaxStackSize();
        long extracted = Math.min(Math.min(requested, entry.quantity()), stackLimit);
        long remaining = entry.quantity() - extracted;
        ItemStack stack = entry.variant().variant().toStack(Math.toIntExact(extracted));

        if (commit && extracted > 0) {
            if (remaining == 0) {
                entries.remove(key);
            } else {
                entries.put(key, entry.withQuantity(remaining));
            }
            totalItems -= extracted;
            revision++;
        }
        return new StorageExtractResult(requested, extracted, stack, remaining, StorageRejection.NONE, revision);
    }

    public StorageUpgradeResult upgradeTo(StorageTier target) {
        StorageTier previous = tier;
        Optional<StorageTier> required = tier.next();
        if (required.isEmpty() || target != required.get()) {
            return new StorageUpgradeResult(false, previous, tier, required.orElse(tier), revision);
        }
        tier = target;
        revision++;
        return new StorageUpgradeResult(true, previous, tier, tier.next().orElse(tier), revision);
    }

    public boolean setTierByAdministrator(StorageTier target) {
        if (target == null || target == tier) {
            return false;
        }
        tier = target;
        revision++;
        return true;
    }

    public boolean toggleFavorite(StoredVariantKey key) {
        if (key == null) {
            return false;
        }
        boolean favorite;
        if (favorites.remove(key)) {
            favorite = false;
        } else {
            favorites.add(key);
            favorite = true;
        }
        revision++;
        return favorite;
    }

    public boolean removeEmptyFavorite(StoredVariantKey key) {
        if (entries.containsKey(key) || !favorites.remove(key)) {
            return false;
        }
        revision++;
        return true;
    }

    public boolean isFavorite(StoredVariantKey key) {
        return favorites.contains(key);
    }

    public long quantityOf(StoredVariantKey key) {
        StoredEntry entry = entries.get(key);
        return entry == null ? 0 : entry.quantity();
    }

    public StorageTier tier() {
        return tier;
    }

    public int occupiedVariants() {
        return entries.size();
    }

    public long totalItems() {
        return totalItems;
    }

    public long revision() {
        return revision;
    }

    public boolean isOverCapacity() {
        return isOverCapacity(StorageCapacity.defaultsFor(tier));
    }

    public boolean isOverCapacity(StorageCapacity capacity) {
        return occupiedVariants() > capacity.variants() || totalItems > capacity.items();
    }

    public List<StoredEntry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(entries.values()));
    }

    public PlayerStorageData copy() {
        PlayerStorageData copy = restore(
                tier,
                revision,
                depositSequence,
                entries.values().stream().map(SerializedEntry::valid).toList(),
                favorites);
        copy.quarantinedEntries.addAll(quarantinedEntries);
        copy.duplicateEntriesMerged = duplicateEntriesMerged;
        copy.zeroEntriesRemoved = zeroEntriesRemoved;
        return copy;
    }

    public Set<StoredVariantKey> favorites() {
        return Collections.unmodifiableSet(favorites);
    }

    public int quarantinedEntryCount() {
        return quarantinedEntries.size();
    }

    public StorageIntegrityReport integrityReport(StorageCapacity capacity) {
        long recalculated = 0;
        for (StoredEntry entry : entries.values()) {
            recalculated = Math.addExact(recalculated, entry.quantity());
        }
        int invalidQuantities = zeroEntriesRemoved + quarantinedEntries.size();
        return new StorageIntegrityReport(
                PlayerStorageDatabase.DATA_VERSION,
                entries.size(),
                totalItems,
                recalculated,
                duplicateEntriesMerged,
                invalidQuantities,
                quarantinedEntries.size(),
                isOverCapacity(capacity),
                quarantinedEntries.size(),
                totalItems != recalculated
                        || duplicateEntriesMerged > 0
                        || zeroEntriesRemoved > 0
                        || !quarantinedEntries.isEmpty());
    }

    public boolean acknowledgeSafeIntegrityRepairs() {
        if (duplicateEntriesMerged == 0 && zeroEntriesRemoved == 0) {
            return false;
        }
        duplicateEntriesMerged = 0;
        zeroEntriesRemoved = 0;
        revision++;
        return true;
    }

    void ensureRevisionAfter(long previousRevision) {
        revision = Math.max(revision, Math.addExact(previousRevision, 1));
    }

    private List<SerializedEntry> serializedEntries() {
        List<SerializedEntry> serialized = new ArrayList<>(entries.size() + quarantinedEntries.size());
        entries.values().forEach(entry -> serialized.add(SerializedEntry.valid(entry)));
        quarantinedEntries.forEach(dynamic -> serialized.add(SerializedEntry.malformed(dynamic)));
        return serialized;
    }

    private static SerializedEntry decodeEntry(Dynamic<?> dynamic) {
        try {
            return StoredEntry.CODEC
                    .parse(dynamic)
                    .result()
                    .map(entry -> SerializedEntry.valid(entry, dynamic))
                    .orElseGet(() -> SerializedEntry.malformed(dynamic));
        } catch (RuntimeException exception) {
            return SerializedEntry.malformed(dynamic);
        }
    }

    static PlayerStorageData restore(
            StorageTier tier,
            long revision,
            long depositSequence,
            Collection<SerializedEntry> restoredEntries,
            Collection<StoredVariantKey> restoredFavorites) {
        PlayerStorageData data = new PlayerStorageData(tier);
        data.revision = Math.max(0, revision);
        data.depositSequence = Math.max(0, depositSequence);
        for (SerializedEntry serialized : restoredEntries) {
            if (serialized == null || serialized.entry() == null) {
                if (serialized != null && serialized.original() != null) {
                    data.quarantinedEntries.add(serialized.original());
                }
                continue;
            }
            StoredEntry entry = serialized.entry();
            if (entry.quantity() == 0) {
                data.zeroEntriesRemoved++;
                continue;
            }
            if (entry.quantity() > 0) {
                if (data.entries.containsKey(entry.variant())) {
                    data.duplicateEntriesMerged++;
                }
                data.entries.merge(
                        entry.variant(),
                        entry,
                        (left, right) -> new StoredEntry(
                                left.variant(),
                                Math.addExact(left.quantity(), right.quantity()),
                                Math.max(left.lastDepositedSequence(), right.lastDepositedSequence())));
                data.totalItems = Math.addExact(data.totalItems, entry.quantity());
                data.depositSequence = Math.max(data.depositSequence, entry.lastDepositedSequence());
            }
        }
        data.favorites.addAll(restoredFavorites);
        return data;
    }

    private record SerializedEntry(StoredEntry entry, Dynamic<?> original) {
        private static SerializedEntry valid(StoredEntry entry) {
            return new SerializedEntry(entry, null);
        }

        private static SerializedEntry valid(StoredEntry entry, Dynamic<?> original) {
            return new SerializedEntry(entry, original);
        }

        private static SerializedEntry malformed(Dynamic<?> original) {
            return new SerializedEntry(null, original);
        }

        private Dynamic<?> encode() {
            if (entry == null) {
                return original;
            }
            return new Dynamic<>(JsonOps.INSTANCE, StoredEntry.CODEC.encodeStart(JsonOps.INSTANCE, entry).getOrThrow());
        }
    }
}
