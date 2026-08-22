package net.axther.simpleplayerstorage.api;

import java.util.UUID;

@FunctionalInterface
public interface StorageChangeListener {
    void onStorageChanged(UUID playerId, long revisionBefore, PlayerStorageView currentView);
}
