package net.axther.simpleplayerstorage.storage;

public record StorageQuery(
        String text,
        StorageSortMode sortMode,
        boolean ascending,
        boolean favoritesOnly,
        boolean prioritizeFavorites,
        int offset,
        int pageSize) {
    public StorageQuery {
        text = text == null ? "" : text;
        sortMode = sortMode == null ? StorageSortMode.NAME : sortMode;
    }
}
