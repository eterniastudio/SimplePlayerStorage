package net.axther.simpleplayerstorage.storage;

import com.mojang.serialization.JsonOps;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.axther.simpleplayerstorage.api.internal.StorageApiChangeDispatcher;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.slf4j.Logger;

/** Server-owned, UUID-keyed storage shared by every dimension. */
public final class PlayerStorageDatabase extends SavedData {
    public static final int DATA_VERSION = 2;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Codec<SerializedRecord> SERIALIZED_RECORD_CODEC = Codec.PASSTHROUGH.xmap(
            dynamic -> PlayerStorageData.CODEC
                    .parse(dynamic)
                    .result()
                    .map(data -> SerializedRecord.valid(data, dynamic))
                    .orElseGet(() -> SerializedRecord.malformed(dynamic)),
            SerializedRecord::encode);
    private static final Codec<Map<String, SerializedRecord>> PLAYER_MAP_CODEC =
            Codec.unboundedMap(Codec.STRING, SERIALIZED_RECORD_CODEC);

    public static final Codec<PlayerStorageDatabase> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.optionalFieldOf("dataVersion", 1).forGetter(database -> DATA_VERSION),
                    PLAYER_MAP_CODEC
                            .optionalFieldOf("players", Map.of())
                            .forGetter(PlayerStorageDatabase::serializedRecords))
            .apply(instance, PlayerStorageDatabase::load));
    public static final SavedDataType<PlayerStorageDatabase> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("simpleplayerstorage", "player_storage"),
            PlayerStorageDatabase::new,
            CODEC,
            null);

    private final Map<UUID, PlayerStorageData> players = new LinkedHashMap<>();
    private final Map<String, Dynamic<?>> malformedRecords = new LinkedHashMap<>();
    private StorageMigrationReport migrationReport = StorageMigrationReport.empty();
    private transient MinecraftServer owner;

    public PlayerStorageDatabase() {}

    private static PlayerStorageDatabase load(int dataVersion, Map<String, SerializedRecord> records) {
        PlayerStorageDatabase database = new PlayerStorageDatabase();
        for (Map.Entry<String, SerializedRecord> entry : records.entrySet()) {
            UUID playerId;
            try {
                playerId = UUID.fromString(entry.getKey());
            } catch (IllegalArgumentException exception) {
                database.retainMalformed(entry.getKey(), entry.getValue().original(), "invalid UUID");
                continue;
            }
            if (entry.getValue().data() == null) {
                database.retainMalformed(entry.getKey(), entry.getValue().original(), "invalid storage record");
            } else {
                database.players.put(playerId, entry.getValue().data());
            }
        }
        int quarantinedEntries = database.players.values().stream()
                .mapToInt(PlayerStorageData::quarantinedEntryCount)
                .sum();
        if (dataVersion > DATA_VERSION) {
            LOGGER.warn(
                    "SimplePlayerStorage data version {} is newer than supported version {}; preserving decoded records",
                    dataVersion,
                    DATA_VERSION);
            database.migrationReport = new StorageMigrationReport(
                    records.size(), 0, 0, database.malformedRecords.size(), quarantinedEntries);
        } else if (dataVersion < DATA_VERSION) {
            migrate(dataVersion, database);
        } else {
            database.migrationReport = new StorageMigrationReport(
                    records.size(), 0, database.players.size(), database.malformedRecords.size(), quarantinedEntries);
        }
        StorageMigrationReport report = database.migrationReport;
        LOGGER.info(
                "SimplePlayerStorage migration report: checked={}, migrated={}, current={}, failed={}, quarantinedEntries={}",
                report.recordsChecked(),
                report.recordsMigrated(),
                report.recordsAlreadyCurrent(),
                report.recordsFailed(),
                report.entriesQuarantined());
        return database;
    }

    private static void migrate(int dataVersion, PlayerStorageDatabase database) {
        int version = dataVersion;
        while (version < DATA_VERSION) {
            switch (version) {
                case 1 -> version = 2;
                default -> {
                    LOGGER.error("No SimplePlayerStorage migration path from data version {}", version);
                    database.migrationReport = new StorageMigrationReport(
                            database.players.size() + database.malformedRecords.size(),
                            0,
                            0,
                            database.players.size() + database.malformedRecords.size(),
                            database.players.values().stream()
                                    .mapToInt(PlayerStorageData::quarantinedEntryCount)
                                    .sum());
                    return;
                }
            }
        }
        LOGGER.info(
                "Migrating {} SimplePlayerStorage player records from data version {} to {}",
                database.players.size(),
                dataVersion,
                DATA_VERSION);
        database.migrationReport = new StorageMigrationReport(
                database.players.size() + database.malformedRecords.size(),
                database.players.size(),
                0,
                database.malformedRecords.size(),
                database.players.values().stream()
                        .mapToInt(PlayerStorageData::quarantinedEntryCount)
                        .sum());
    }

    private void retainMalformed(String key, Dynamic<?> original, String reason) {
        malformedRecords.put(key, original);
        LOGGER.error(
                "Preserving malformed SimplePlayerStorage player record '{}' without loading it: {}",
                key,
                reason);
    }

    private Map<String, SerializedRecord> serializedRecords() {
        Map<String, SerializedRecord> records = new LinkedHashMap<>();
        players.forEach((uuid, data) -> records.put(uuid.toString(), SerializedRecord.valid(data)));
        malformedRecords.forEach((key, raw) -> records.putIfAbsent(key, SerializedRecord.malformed(raw)));
        return records;
    }

    public static PlayerStorageDatabase get(MinecraftServer server) {
        PlayerStorageDatabase database = server.getDataStorage().computeIfAbsent(TYPE);
        database.owner = server;
        return database;
    }

    public PlayerStorageData getOrCreate(UUID playerId) {
        PlayerStorageData existing = players.get(playerId);
        if (existing != null) {
            return existing;
        }
        String key = playerId.toString();
        Dynamic<?> corrupt = malformedRecords.remove(key);
        if (corrupt != null) {
            String backupKey = key + ".corrupt-backup";
            int suffix = 1;
            while (malformedRecords.containsKey(backupKey)) {
                backupKey = key + ".corrupt-backup-" + suffix++;
            }
            malformedRecords.put(backupKey, corrupt);
            LOGGER.error(
                    "Player {} has a malformed storage record; retained it as '{}' and created a fresh BASIC record",
                    playerId,
                    backupKey);
        }
        PlayerStorageData created = new PlayerStorageData();
        players.put(playerId, created);
        setDirty();
        return created;
    }

    public Optional<PlayerStorageData> find(UUID playerId) {
        return Optional.ofNullable(players.get(playerId));
    }

    public <T> T mutate(UUID playerId, Function<PlayerStorageData, T> mutation) {
        PlayerStorageData data = getOrCreate(playerId);
        long revisionBefore = data.revision();
        T result = mutation.apply(data);
        if (data.revision() != revisionBefore) {
            setDirty();
            StorageApiChangeDispatcher.fire(owner, playerId, revisionBefore);
        }
        return result;
    }

    public int playerCount() {
        return players.size();
    }

    public Set<UUID> playerIds() {
        return Set.copyOf(players.keySet());
    }

    public int malformedRecordCount() {
        return malformedRecords.size();
    }

    public StorageMigrationReport migrationReport() {
        return migrationReport;
    }

    public void clear(UUID playerId) {
        if (players.remove(playerId) != null) {
            setDirty();
        }
    }

    public PlayerStorageData replace(UUID playerId, PlayerStorageData replacement) {
        PlayerStorageData current = getOrCreate(playerId);
        PlayerStorageData safeCopy = replacement.copy();
        safeCopy.ensureRevisionAfter(current.revision());
        players.put(playerId, safeCopy);
        setDirty();
        return safeCopy;
    }

    private record SerializedRecord(PlayerStorageData data, Dynamic<?> original) {
        private static SerializedRecord valid(PlayerStorageData data) {
            return new SerializedRecord(data, null);
        }

        private static SerializedRecord valid(PlayerStorageData data, Dynamic<?> original) {
            return new SerializedRecord(data, original);
        }

        private static SerializedRecord malformed(Dynamic<?> original) {
            return new SerializedRecord(null, original);
        }

        private Dynamic<?> encode() {
            if (data == null) {
                return original;
            }
            return new Dynamic<>(
                    JsonOps.INSTANCE,
                    PlayerStorageData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow());
        }
    }
}
