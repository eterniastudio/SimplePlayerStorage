package net.axther.simpleplayerstorage.backup;

import com.mojang.serialization.DynamicOps;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/** Lossless, compressed, rotating player-record backups rooted inside a world save. */
public final class StorageBackupService {
    private static final Pattern SAFE_ID = Pattern.compile("[0-9]+-[0-9a-f]{16}");
    private static final long MAX_BACKUP_BYTES = 128L * 1024 * 1024;
    private static final AtomicLong IDS = new AtomicLong();

    private final Path backupRoot;
    private final DynamicOps<Tag> registryOps;
    private final int retention;

    public StorageBackupService(Path worldRoot, DynamicOps<Tag> registryOps, int retention) {
        Objects.requireNonNull(worldRoot, "worldRoot");
        this.backupRoot = worldRoot.toAbsolutePath().normalize().resolve("simpleplayerstorage").resolve("backups");
        this.registryOps = Objects.requireNonNull(registryOps, "registryOps");
        this.retention = Math.clamp(retention, 1, 1_000);
    }

    public StorageBackupMetadata create(
            UUID playerId,
            String playerName,
            PlayerStorageData data,
            BackupReason reason,
            Instant createdAt)
            throws IOException {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(createdAt, "createdAt");
        String backupId = createdAt.toEpochMilli() + "-" + String.format(Locale.ROOT, "%016x", IDS.incrementAndGet());
        StorageBackupMetadata metadata = metadata(backupId, playerId, playerName, data, reason, createdAt);
        CompoundTag root = encode(metadata, data);
        Path target = backupPath(playerId, backupId);
        Files.createDirectories(target.getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            NbtIo.writeCompressed(root, temporary);
            moveAtomically(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
        enforceRetention(playerId);
        return metadata;
    }

    public List<StorageBackupMetadata> list(UUID playerId) throws IOException {
        Path directory = playerDirectory(playerId);
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<StorageBackupMetadata> backups = new ArrayList<>();
        try (var paths = Files.list(directory)) {
            for (Path path : paths.filter(path -> path.getFileName().toString().endsWith(".nbt")).toList()) {
                backups.add(readMetadata(path));
            }
        }
        backups.sort(Comparator.comparing(StorageBackupMetadata::createdAt)
                .reversed()
                .thenComparing(StorageBackupMetadata::backupId));
        return List.copyOf(backups);
    }

    public StorageBackupMetadata inspect(UUID playerId, String backupId) throws IOException {
        StorageBackupMetadata metadata = readMetadata(backupPath(playerId, backupId));
        if (!metadata.playerId().equals(playerId)) {
            throw new IOException("Backup UUID does not match requested player");
        }
        return metadata;
    }

    public PlayerStorageData restore(UUID playerId, String backupId) throws IOException {
        CompoundTag root = read(backupPath(playerId, backupId));
        UUID encodedPlayerId = parseUuid(root);
        if (!encodedPlayerId.equals(playerId)) {
            throw new IOException("Backup UUID does not match requested player");
        }
        Tag storageTag = root.get("storage");
        if (storageTag == null) {
            throw new IOException("Backup has no storage payload");
        }
        return PlayerStorageData.CODEC
                .parse(registryOps, storageTag)
                .getOrThrow(message -> new IllegalArgumentException("Invalid storage payload: " + message));
    }

    public Path backupPath(UUID playerId, String backupId) {
        validateBackupId(backupId);
        Path directory = playerDirectory(playerId);
        Path resolved = directory.resolve(backupId + ".nbt").normalize();
        if (!resolved.startsWith(directory)) {
            throw new IllegalArgumentException("Backup path escapes the player directory");
        }
        return resolved;
    }

    private CompoundTag encode(StorageBackupMetadata metadata, PlayerStorageData data) {
        CompoundTag root = new CompoundTag();
        root.putString("backupId", metadata.backupId());
        root.putString("playerUuid", metadata.playerId().toString());
        root.putString("playerName", metadata.playerName());
        root.putLong("createdAt", metadata.createdAt().toEpochMilli());
        root.putString("reason", metadata.reason().name());
        root.putString("modVersion", metadata.modVersion());
        root.putString("minecraftVersion", metadata.minecraftVersion());
        root.putInt("storageDataVersion", metadata.dataVersion());
        root.putString("tier", metadata.tier().name());
        root.putInt("entryCount", metadata.entryCount());
        root.putLong("totalItems", metadata.totalItems());
        root.put("storage", PlayerStorageData.CODEC.encodeStart(registryOps, data).getOrThrow());
        return root;
    }

    private StorageBackupMetadata readMetadata(Path path) throws IOException {
        CompoundTag root = read(path);
        UUID playerId = parseUuid(root);
        String backupId = root.getStringOr("backupId", "");
        validateBackupId(backupId);
        BackupReason reason;
        StorageTier tier;
        try {
            reason = BackupReason.valueOf(root.getStringOr("reason", ""));
            tier = StorageTier.valueOf(root.getStringOr("tier", ""));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Backup metadata contains an invalid enum value", exception);
        }
        return new StorageBackupMetadata(
                backupId,
                playerId,
                root.getStringOr("playerName", ""),
                Instant.ofEpochMilli(root.getLongOr("createdAt", 0)),
                reason,
                root.getStringOr("modVersion", "unknown"),
                root.getStringOr("minecraftVersion", "unknown"),
                root.getIntOr("storageDataVersion", 1),
                tier,
                root.getIntOr("entryCount", 0),
                root.getLongOr("totalItems", 0));
    }

    private CompoundTag read(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Backup does not exist");
        }
        return NbtIo.readCompressed(path, NbtAccounter.create(MAX_BACKUP_BYTES));
    }

    private void enforceRetention(UUID playerId) throws IOException {
        List<StorageBackupMetadata> backups = list(playerId);
        for (int index = retention; index < backups.size(); index++) {
            Files.deleteIfExists(backupPath(playerId, backups.get(index).backupId()));
        }
    }

    private Path playerDirectory(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return backupRoot.resolve(playerId.toString()).toAbsolutePath().normalize();
    }

    private static void validateBackupId(String backupId) {
        if (backupId == null || !SAFE_ID.matcher(backupId).matches()) {
            throw new IllegalArgumentException("Invalid server-generated backup ID");
        }
    }

    private static UUID parseUuid(CompoundTag root) throws IOException {
        try {
            return UUID.fromString(root.getStringOr("playerUuid", ""));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Backup has an invalid player UUID", exception);
        }
    }

    private static StorageBackupMetadata metadata(
            String backupId,
            UUID playerId,
            String playerName,
            PlayerStorageData data,
            BackupReason reason,
            Instant createdAt) {
        String modVersion = FabricLoader.getInstance()
                .getModContainer(Simpleplayerstorage.MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
        String minecraftVersion;
        try {
            minecraftVersion = SharedConstants.getCurrentVersion().name();
        } catch (IllegalStateException exception) {
            minecraftVersion = "unknown";
        }
        return new StorageBackupMetadata(
                backupId,
                playerId,
                playerName,
                createdAt,
                reason,
                modVersion,
                minecraftVersion,
                PlayerStorageDatabase.DATA_VERSION,
                data.tier(),
                data.occupiedVariants(),
                data.totalItems());
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
