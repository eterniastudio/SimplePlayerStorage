package net.axther.simpleplayerstorage.network;

public enum StorageAction {
    WITHDRAW_STACK_TO_CURSOR,
    WITHDRAW_HALF_TO_CURSOR,
    WITHDRAW_ONE_TO_CURSOR,
    WITHDRAW_STACK_TO_INVENTORY,
    WITHDRAW_HALF_TO_INVENTORY,
    WITHDRAW_ONE_TO_INVENTORY,
    DEPOSIT_CURSOR_ALL,
    DEPOSIT_CURSOR_ONE,
    DEPOSIT_MAIN_INVENTORY,
    DEPOSIT_MAIN_AND_HOTBAR,
    DEPOSIT_ALL_MATCHING_FROM_SLOT,
    APPLY_UPGRADE,
    CLEAR_CRAFTING;

    public static StorageAction byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : null;
    }
}
