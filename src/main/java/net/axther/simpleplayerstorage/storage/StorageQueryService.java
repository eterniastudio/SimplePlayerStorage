package net.axther.simpleplayerstorage.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;

public final class StorageQueryService {
    private static final int ABSOLUTE_MAX_PAGE_SIZE = 96;

    private StorageQueryService() {}

    public static StoragePage query(
            PlayerStorageData storage,
            StorageQuery request,
            StorageSearchMetadata metadata,
            int maximumSearchLength) {
        return query(
                storage,
                request,
                metadata,
                maximumSearchLength,
                StorageCapacity.defaultsFor(storage.tier()));
    }

    public static StoragePage query(
            PlayerStorageData storage,
            StorageQuery request,
            StorageSearchMetadata metadata,
            int maximumSearchLength,
            StorageCapacity capacity) {
        StorageCapacity nextCapacity = storage.tier().next()
                .map(StorageCapacity::defaultsFor)
                .orElse(new StorageCapacity(0, 0));
        return query(storage, request, metadata, maximumSearchLength, capacity, nextCapacity);
    }

    public static StoragePage query(
            PlayerStorageData storage,
            StorageQuery request,
            StorageSearchMetadata metadata,
            int maximumSearchLength,
            StorageCapacity capacity,
            StorageCapacity nextCapacity) {
        return query(storage, request, metadata, maximumSearchLength, 16, capacity, nextCapacity);
    }

    public static StoragePage query(
            PlayerStorageData storage,
            StorageQuery request,
            StorageSearchMetadata metadata,
            int maximumSearchLength,
            int maximumQueryComplexity,
            StorageCapacity capacity,
            StorageCapacity nextCapacity) {
        int safeSearchLength = Math.max(0, maximumSearchLength);
        String text = request.text().substring(0, Math.min(request.text().length(), safeSearchLength));
        int pageSize = Math.clamp(request.pageSize(), 1, ABSOLUTE_MAX_PAGE_SIZE);
        AdvancedStorageQuery parsed = AdvancedStorageQueryParser.parse(text, maximumQueryComplexity);

        List<IndexedEntry> matches = new ArrayList<>();
        int index = 0;
        for (StoredEntry entry : storage.entries()) {
            boolean favorite = storage.isFavorite(entry.variant());
            SearchDocument document = SearchDocument.create(entry, favorite, metadata, index++);
            if ((!request.favoritesOnly() || favorite) && matches(document, parsed)) {
                matches.add(new IndexedEntry(entry, favorite, document));
            }
        }
        if (request.favoritesOnly()) {
            for (StoredVariantKey favorite : storage.favorites()) {
                if (storage.quantityOf(favorite) != 0) {
                    continue;
                }
                StoredEntry emptyFavorite = new StoredEntry(favorite, 0, 0);
                SearchDocument document = SearchDocument.create(emptyFavorite, true, metadata, index++);
                if (matches(document, parsed)) {
                    matches.add(new IndexedEntry(emptyFavorite, true, document));
                }
            }
        }

        StorageSortMode effectiveSort = parsed.sortOverride() == null ? request.sortMode() : parsed.sortOverride();
        boolean effectiveAscending = parsed.ascendingOverride() == null ? request.ascending() : parsed.ascendingOverride();
        Comparator<IndexedEntry> comparator = comparator(effectiveSort);
        if (!effectiveAscending) {
            comparator = comparator.reversed();
        }
        if (request.prioritizeFavorites()) {
            comparator = Comparator.comparing(IndexedEntry::favorite).reversed().thenComparing(comparator);
        }
        matches.sort(comparator.thenComparingInt(entry -> entry.document().originalIndex()));

        int offset = Math.clamp(request.offset(), 0, matches.size());
        int end = Math.min(matches.size(), offset + pageSize);
        List<StoragePageEntry> pageEntries = matches.subList(offset, end).stream()
                .map(entry -> new StoragePageEntry(
                        entry.entry().variant(),
                        entry.entry().quantity(),
                        entry.entry().lastDepositedSequence(),
                        entry.entry().lastDepositedAtEpochMillis(),
                        entry.entry().lastWithdrawnAtEpochMillis(),
                        entry.entry().lastInteractedAtEpochMillis(),
                        entry.favorite()))
                .toList();
        return new StoragePage(
                storage.revision(),
                storage.tier(),
                capacity.variants(),
                capacity.items(),
                nextCapacity.variants(),
                nextCapacity.items(),
                storage.occupiedVariants(),
                storage.totalItems(),
                storage.isOverCapacity(capacity),
                parsed.valid() ? "" : parsed.error(),
                storage.pickupMode().ordinal(),
                storage.depositRules().size(),
                storage.refillRules().size(),
                storage.statistics(),
                matches.size(),
                offset,
                pageSize,
                pageEntries);
    }

    private static boolean matches(SearchDocument document, AdvancedStorageQuery query) {
        if (!query.valid()) {
            return false;
        }
        for (List<SearchTerm> branch : query.branches()) {
            if (branch.stream().allMatch(term -> matchesTerm(document, term))) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesTerm(SearchDocument document, SearchTerm term) {
        return switch (term.field()) {
            case GENERAL -> document.general().contains(term.operand());
            case NAME -> document.name().contains(term.operand());
            case IDENTIFIER -> document.identifier().equals(term.operand());
            case NAMESPACE -> document.namespace().contains(term.operand());
            case TOOLTIP -> document.tooltip().contains(term.operand());
            case TAG -> document.tags().stream().anyMatch(tag -> tag.contains(term.operand()));
            case COUNT -> switch (term.comparison()) {
                case EQUAL -> document.count() == term.count();
                case GREATER -> document.count() > term.count();
                case GREATER_OR_EQUAL -> document.count() >= term.count();
                case LESS -> document.count() < term.count();
                case LESS_OR_EQUAL -> document.count() <= term.count();
            };
            case FAVORITE -> document.favorite();
            case DAMAGEABLE -> document.damageable();
            case ENCHANTED -> document.enchanted();
            case FOOD -> document.food();
            case BLOCK -> document.block();
            case CONTAINER -> document.container();
            case RECENT -> document.recent();
            case CUSTOM_NAME -> document.customName();
            case CUSTOM_DATA -> document.customData();
        };
    }

    private static Comparator<IndexedEntry> comparator(StorageSortMode mode) {
        return switch (mode) {
            case NAME -> Comparator.comparing(entry -> entry.document().name());
            case QUANTITY -> Comparator.comparingLong(entry -> entry.entry().quantity());
            case NAMESPACE -> Comparator.comparing((IndexedEntry entry) -> entry.document().namespace())
                    .thenComparing(entry -> entry.document().name());
            case RECENT -> Comparator.comparingLong(entry -> entry.entry().lastDepositedSequence());
        };
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    private record IndexedEntry(StoredEntry entry, boolean favorite, SearchDocument document) {}

    private record SearchDocument(
            String name,
            String identifier,
            String namespace,
            String tooltip,
            Set<String> tags,
            String general,
            long count,
            boolean favorite,
            boolean damageable,
            boolean enchanted,
            boolean food,
            boolean block,
            boolean container,
            boolean recent,
            boolean customName,
            boolean customData,
            int originalIndex) {
        private static SearchDocument create(
                StoredEntry entry, boolean favorite, StorageSearchMetadata metadata, int originalIndex) {
            Identifier id = BuiltInRegistries.ITEM.getKey(entry.variant().variant().getItem());
            String name = normalize(metadata.displayName(entry.variant()));
            String namespace = normalize(id.getNamespace());
            String path = normalize(id.getPath());
            String tooltip = normalize(String.join(" ", metadata.tooltipLines(entry.variant())));
            Set<String> tags = metadata.tags(entry.variant()).stream()
                    .map(StorageQueryService::normalize)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            var prototype = entry.variant().prototype();
            return new SearchDocument(
                    name,
                    id.toString(),
                    namespace,
                    tooltip,
                    tags,
                    String.join(" ", name, namespace, path, tooltip, String.join(" ", tags)),
                    entry.quantity(),
                    favorite,
                    prototype.isDamageableItem(),
                    prototype.isEnchanted(),
                    prototype.has(DataComponents.CONSUMABLE),
                    prototype.getItem() instanceof BlockItem,
                    prototype.has(DataComponents.CONTAINER) || prototype.has(DataComponents.BUNDLE_CONTENTS),
                    entry.lastInteractedAtEpochMillis() > 0
                            && entry.lastInteractedAtEpochMillis() >= System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1_000,
                    prototype.has(DataComponents.CUSTOM_NAME),
                    prototype.has(DataComponents.CUSTOM_DATA),
                    originalIndex);
        }
    }
}
