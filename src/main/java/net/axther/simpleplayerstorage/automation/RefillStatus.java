package net.axther.simpleplayerstorage.automation;

public enum RefillStatus {
    REFILLED,
    NOT_NEEDED,
    COOLDOWN,
    RECURSIVE,
    INVALID_RULE,
    DESTINATION_MISMATCH,
    MISSING_ITEM,
    DESTINATION_FULL
}
