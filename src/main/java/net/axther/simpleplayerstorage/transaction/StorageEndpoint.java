package net.axther.simpleplayerstorage.transaction;

/** Logical source or destination participating in an item transaction. */
public enum StorageEndpoint {
    STORAGE,
    PLAYER_SLOT,
    PLAYER_INVENTORY,
    CURSOR,
    CRAFTING_GRID,
    PICKUP,
    REFILL,
    UPGRADE,
    INTEGRATION
}
