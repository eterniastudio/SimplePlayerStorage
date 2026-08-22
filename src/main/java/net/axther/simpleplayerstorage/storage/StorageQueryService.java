package net.axther.simpleplayerstorage.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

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
        int safeSearchLength = Math.max(0, maximumSearchLength);
        String text = request.text().substring(0, Math.min(request.text().length(), safeSearchLength));
        int pageSize = Math.clamp(request.pageSize(), 1, ABSOLUTE_MAX_PAGE_SIZE);

        List<IndexedEntry> matches = new ArrayList<>();
        int index = 0;
        for (StoredEntry entry : storage.entries()) {
            boolean favorite = storage.isFavorite(entry.variant());
            SearchDocument document = SearchDocument.create(entry, favorite, metadata, index++);
            if ((!request.favoritesOnly() || favorite) && matches(document, text)) {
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
                if (matches(document, text)) {
                    matches.add(new IndexedEntry(emptyFavorite, true, document));
                }
            }
        }

        Comparator<IndexedEntry> comparator = comparator(request.sortMode());
        if (!request.ascending()) {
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
                matches.size(),
                offset,
                pageSize,
                pageEntries);
    }

    private static boolean matches(SearchDocument document, String rawQuery) {
        String normalized = normalize(rawQuery);
        if (normalized.isBlank()) {
            return true;
        }
        for (String rawBranch : normalized.split("\\|")) {
            String branch = rawBranch.trim();
            if (branch.isEmpty()) {
                continue;
            }
            boolean branchMatches = true;
            for (String term : branch.split("\\s+")) {
                if (!matchesTerm(document, term)) {
                    branchMatches = false;
                    break;
                }
            }
            if (branchMatches) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesTerm(SearchDocument document, String term) {
        if (term.startsWith("@")) {
            return document.namespace().contains(term.substring(1));
        }
        if (term.startsWith("#")) {
            return document.tooltip().contains(term.substring(1));
        }
        if (term.startsWith("$")) {
            String needle = term.substring(1);
            return document.tags().stream().anyMatch(tag -> tag.contains(needle));
        }
        return document.general().contains(term);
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
            String namespace,
            String tooltip,
            Set<String> tags,
            String general,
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
            return new SearchDocument(
                    name,
                    namespace,
                    tooltip,
                    tags,
                    String.join(" ", name, namespace, path, tooltip, String.join(" ", tags)),
                    originalIndex);
        }
    }
}
