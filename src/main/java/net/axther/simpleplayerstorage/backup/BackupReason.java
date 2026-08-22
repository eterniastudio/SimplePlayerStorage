package net.axther.simpleplayerstorage.backup;

public enum BackupReason {
    MANUAL,
    MIGRATION,
    INTEGRITY_REPAIR,
    PRE_CLEAR,
    PRE_RESTORE,
    PERIODIC
}
