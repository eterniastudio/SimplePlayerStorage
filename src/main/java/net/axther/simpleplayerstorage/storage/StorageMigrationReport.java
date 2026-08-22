package net.axther.simpleplayerstorage.storage;

/** Startup migration summary suitable for logs and diagnostics. */
public record StorageMigrationReport(
        int recordsChecked,
        int recordsMigrated,
        int recordsAlreadyCurrent,
        int recordsFailed,
        int entriesQuarantined) {
    public static StorageMigrationReport empty() {
        return new StorageMigrationReport(0, 0, 0, 0, 0);
    }
}
