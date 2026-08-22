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
        boolean sortAscending,
        StorageTab defaultStorageTab,
        boolean rememberLastTab,
        boolean searchHistory,
        boolean searchSuggestions,
        boolean exactCountDisplay,
        boolean recentItemPrioritization,
        boolean reducedAnimations,
        boolean interfaceSounds,
        boolean confirmLargeWithdrawals,
        boolean confirmLargeBulkActions,
        boolean detailsPanelVisible) {
    public ClientConfig {
        defaultVisibleRows = Math.clamp(defaultVisibleRows, 2, 4);
        sortMode = sortMode == null ? StorageSortMode.NAME : sortMode;
        defaultStorageTab = defaultStorageTab == null ? StorageTab.STORAGE : defaultStorageTab;
    }

    public static ClientConfig defaults() {
        return new ClientConfig(
                false, true, true, 4, true, true, StorageSortMode.NAME, true,
                StorageTab.STORAGE, true, true, true, true, false, false, true, true, true, true);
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
                ascending,
                defaultStorageTab,
                rememberLastTab,
                searchHistory,
                searchSuggestions,
                exactCountDisplay,
                recentItemPrioritization,
                reducedAnimations,
                interfaceSounds,
                confirmLargeWithdrawals,
                confirmLargeBulkActions,
                detailsPanelVisible);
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
                sortAscending,
                defaultStorageTab,
                rememberLastTab,
                searchHistory,
                searchSuggestions,
                exactCountDisplay,
                recentItemPrioritization,
                reducedAnimations,
                interfaceSounds,
                confirmLargeWithdrawals,
                confirmLargeBulkActions,
                detailsPanelVisible);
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
                sortAscending,
                defaultStorageTab,
                rememberLastTab,
                searchHistory,
                searchSuggestions,
                exactCountDisplay,
                recentItemPrioritization,
                reducedAnimations,
                interfaceSounds,
                confirmLargeWithdrawals,
                confirmLargeBulkActions,
                detailsPanelVisible);
    }
}
