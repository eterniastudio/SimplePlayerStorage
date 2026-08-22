package net.axther.simpleplayerstorage.storage;

public enum StorageRejection {
    NONE,
    EMPTY_SOURCE,
    VARIANT_CAPACITY,
    TOTAL_CAPACITY,
    UNKNOWN_VARIANT,
    INVALID_AMOUNT,
    RULE_DENIED,
    AUTOMATION_DISABLED,
    DESTINATION_FULL
}
