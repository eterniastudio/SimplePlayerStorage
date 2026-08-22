package net.axther.simpleplayerstorage.storage;

public enum StorageSortMode {
    NAME,
    QUANTITY,
    NAMESPACE,
    RECENT;

    public static StorageSortMode byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NAME;
    }
}
