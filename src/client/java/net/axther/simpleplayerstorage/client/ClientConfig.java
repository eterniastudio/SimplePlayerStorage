package net.axther.simpleplayerstorage.client;

import net.axther.simpleplayerstorage.storage.StorageSortMode;

public record ClientConfig(
        boolean replaceVanillaInventory,
        boolean rememberSearch,
        boolean compactCountDisplay,
        int defaultVisibleRows,
        boolean favoritePrioritization,
        boolean searchAutofocus,
        StorageSortMode sortMode,
        boolean sortAscending) {
    public ClientConfig {
        defaultVisibleRows = Math.clamp(defaultVisibleRows, 2, 4);
        sortMode = sortMode == null ? StorageSortMode.NAME : sortMode;
    }

    public static ClientConfig defaults() {
        return new ClientConfig(false, true, true, 4, true, true, StorageSortMode.NAME, true);
    }

    public ClientConfig withSort(StorageSortMode mode, boolean ascending) {
        return new ClientConfig(
                replaceVanillaInventory,
                rememberSearch,
                compactCountDisplay,
                defaultVisibleRows,
                favoritePrioritization,
                searchAutofocus,
                mode,
                ascending);
    }

    public ClientConfig withVisibleRows(int rows) {
        return new ClientConfig(
                replaceVanillaInventory,
                rememberSearch,
                compactCountDisplay,
                rows,
                favoritePrioritization,
                searchAutofocus,
                sortMode,
                sortAscending);
    }

    public ClientConfig withOptions(
            boolean replaceInventory,
            boolean remember,
            boolean compact,
            boolean prioritize,
            boolean autofocus) {
        return new ClientConfig(
                replaceInventory,
                remember,
                compact,
                defaultVisibleRows,
                prioritize,
                autofocus,
                sortMode,
                sortAscending);
    }
}
