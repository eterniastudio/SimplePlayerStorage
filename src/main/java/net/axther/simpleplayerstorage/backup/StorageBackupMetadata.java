package net.axther.simpleplayerstorage.backup;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import net.axther.simpleplayerstorage.storage.StorageTier;

public record StorageBackupMetadata(
        String backupId,
        UUID playerId,
        String playerName,
        Instant createdAt,
        BackupReason reason,
        String modVersion,
        String minecraftVersion,
        int dataVersion,
        StorageTier tier,
        int entryCount,
        long totalItems) {
    public StorageBackupMetadata {
        Objects.requireNonNull(backupId, "backupId");
        Objects.requireNonNull(playerId, "playerId");
        playerName = playerName == null ? "" : playerName;
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(tier, "tier");
    }
}
