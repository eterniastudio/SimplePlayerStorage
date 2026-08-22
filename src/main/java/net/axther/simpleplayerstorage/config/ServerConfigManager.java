package net.axther.simpleplayerstorage.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.EnumMap;
import net.fabricmc.loader.api.FabricLoader;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.axther.simpleplayerstorage.automation.PickupMode;
import org.slf4j.Logger;

public final class ServerConfigManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("simpleplayerstorage-server.json");
    private static volatile ServerConfig current = ServerConfig.defaults();

    private ServerConfigManager() {}

    public static ServerConfig get() {
        return current;
    }

    public static synchronized ServerConfig load() {
        if (!Files.exists(PATH)) {
            current = ServerConfig.defaults();
            write(current);
            return current;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(PATH, StandardCharsets.UTF_8)).getAsJsonObject();
            current = parse(root);
            write(current);
        } catch (Exception exception) {
            Path backup = PATH.resolveSibling(
                    PATH.getFileName() + ".invalid-" + Instant.now().toEpochMilli() + ".bak");
            try {
                Files.copy(PATH, backup, StandardCopyOption.COPY_ATTRIBUTES);
            } catch (IOException backupException) {
                LOGGER.error("Could not back up invalid SimplePlayerStorage configuration", backupException);
            }
            LOGGER.error(
                    "Invalid SimplePlayerStorage server configuration at {}; using defaults. Original retained at {}",
                    PATH,
                    backup,
                    exception);
            current = ServerConfig.defaults();
        }
        return current;
    }

    private static ServerConfig parse(JsonObject root) {
        ServerConfig defaults = ServerConfig.defaults();
        EnumMap<StorageTier, StorageCapacity> capacities = new EnumMap<>(StorageTier.class);
        JsonObject capacityRoot = object(root, "capacities");
        for (StorageTier tier : StorageTier.values()) {
            JsonObject tierObject = object(capacityRoot, tier.name().toLowerCase(java.util.Locale.ROOT));
            StorageCapacity fallback = defaults.capacity(tier);
            capacities.put(
                    tier,
                    new StorageCapacity(
                            integer(tierObject, "variants", fallback.variants()),
                            longValue(tierObject, "items", fallback.items())));
        }
        ServerConfig parsed = new ServerConfig(
                capacities,
                bool(root, "allowStorageKeybind", defaults.allowStorageKeybind()),
                bool(root, "allowVanillaInventoryReplacement", defaults.allowVanillaInventoryReplacement()),
                bool(root, "allowNestedContainers", defaults.allowNestedContainers()),
                bool(root, "depositAllIncludesHotbarByDefault", defaults.depositAllIncludesHotbarByDefault()),
                bool(root, "enableCraftingRefill", defaults.enableCraftingRefill()),
                bool(root, "enableFavorites", defaults.enableFavorites()),
                integer(root, "maximumSearchLength", defaults.maximumSearchLength()),
                integer(root, "maximumSerializedVariantBytes", defaults.maximumSerializedVariantBytes()),
                integer(root, "operatorPermissionLevel", defaults.operatorPermissionLevel()),
                bool(root, "logRejectedPackets", defaults.logRejectedPackets()),
                bool(root, "enableAutomaticPickup", defaults.enableAutomaticPickup()),
                pickupMode(root, "defaultAutomaticPickupMode", defaults.defaultAutomaticPickupMode()),
                integer(root, "maximumDepositRulesPerPlayer", defaults.maximumDepositRulesPerPlayer()),
                bool(root, "enableHotbarRefill", defaults.enableHotbarRefill()),
                integer(root, "maximumRefillRulesPerPlayer", defaults.maximumRefillRulesPerPlayer()),
                bool(root, "enableCraftingFromStorage", defaults.enableCraftingFromStorage()),
                integer(root, "batchCraftLimit", defaults.batchCraftLimit()),
                bool(root, "enableBackups", defaults.enableBackups()),
                longValue(root, "backupIntervalMinutes", defaults.backupIntervalMinutes()),
                integer(root, "backupRetentionCount", defaults.backupRetentionCount()),
                bool(root, "backupCompression", defaults.backupCompression()),
                integer(root, "maximumOperationIdsRetained", defaults.maximumOperationIdsRetained()),
                longValue(root, "operationIdExpirationMillis", defaults.operationIdExpirationMillis()),
                integer(root, "maximumBulkSelectionSize", defaults.maximumBulkSelectionSize()),
                integer(root, "maximumQueryComplexity", defaults.maximumQueryComplexity()),
                integer(root, "maximumEntrySearchIndexBytes", defaults.maximumEntrySearchIndexBytes()),
                bool(root, "enableStatistics", defaults.enableStatistics()),
                bool(root, "enableDiagnosticLogging", defaults.enableDiagnosticLogging()),
                longValue(root, "capacityFeedbackRateLimitMillis", defaults.capacityFeedbackRateLimitMillis()));
        if (!toJson(parsed).equals(root)) {
            LOGGER.warn("Repaired missing or invalid values in {}", PATH);
        }
        return parsed;
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    private static int integer(JsonObject root, String key, int fallback) {
        try {
            return root.has(key) ? root.get(key).getAsInt() : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static long longValue(JsonObject root, String key, long fallback) {
        try {
            return root.has(key) ? root.get(key).getAsLong() : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static boolean bool(JsonObject root, String key, boolean fallback) {
        try {
            return root.has(key) ? root.get(key).getAsBoolean() : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static PickupMode pickupMode(JsonObject root, String key, PickupMode fallback) {
        try {
            return root.has(key) ? PickupMode.byName(root.get(key).getAsString()) : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static void write(ServerConfig config) {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(toJson(config)) + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            LOGGER.error("Could not write SimplePlayerStorage server configuration at {}", PATH, exception);
        }
    }

    private static JsonObject toJson(ServerConfig config) {
        JsonObject root = new JsonObject();
        JsonObject capacities = new JsonObject();
        for (StorageTier tier : StorageTier.values()) {
            JsonObject capacity = new JsonObject();
            capacity.addProperty("variants", config.capacity(tier).variants());
            capacity.addProperty("items", config.capacity(tier).items());
            capacities.add(tier.name().toLowerCase(java.util.Locale.ROOT), capacity);
        }
        root.add("capacities", capacities);
        root.addProperty("allowStorageKeybind", config.allowStorageKeybind());
        root.addProperty("allowVanillaInventoryReplacement", config.allowVanillaInventoryReplacement());
        root.addProperty("allowNestedContainers", config.allowNestedContainers());
        root.addProperty("depositAllIncludesHotbarByDefault", config.depositAllIncludesHotbarByDefault());
        root.addProperty("enableCraftingRefill", config.enableCraftingRefill());
        root.addProperty("enableFavorites", config.enableFavorites());
        root.addProperty("maximumSearchLength", config.maximumSearchLength());
        root.addProperty("maximumSerializedVariantBytes", config.maximumSerializedVariantBytes());
        root.addProperty("operatorPermissionLevel", config.operatorPermissionLevel());
        root.addProperty("logRejectedPackets", config.logRejectedPackets());
        root.addProperty("enableAutomaticPickup", config.enableAutomaticPickup());
        root.addProperty("defaultAutomaticPickupMode", config.defaultAutomaticPickupMode().serializedName());
        root.addProperty("maximumDepositRulesPerPlayer", config.maximumDepositRulesPerPlayer());
        root.addProperty("enableHotbarRefill", config.enableHotbarRefill());
        root.addProperty("maximumRefillRulesPerPlayer", config.maximumRefillRulesPerPlayer());
        root.addProperty("enableCraftingFromStorage", config.enableCraftingFromStorage());
        root.addProperty("batchCraftLimit", config.batchCraftLimit());
        root.addProperty("enableBackups", config.enableBackups());
        root.addProperty("backupIntervalMinutes", config.backupIntervalMinutes());
        root.addProperty("backupRetentionCount", config.backupRetentionCount());
        root.addProperty("backupCompression", config.backupCompression());
        root.addProperty("maximumOperationIdsRetained", config.maximumOperationIdsRetained());
        root.addProperty("operationIdExpirationMillis", config.operationIdExpirationMillis());
        root.addProperty("maximumBulkSelectionSize", config.maximumBulkSelectionSize());
        root.addProperty("maximumQueryComplexity", config.maximumQueryComplexity());
        root.addProperty("maximumEntrySearchIndexBytes", config.maximumEntrySearchIndexBytes());
        root.addProperty("enableStatistics", config.enableStatistics());
        root.addProperty("enableDiagnosticLogging", config.enableDiagnosticLogging());
        root.addProperty("capacityFeedbackRateLimitMillis", config.capacityFeedbackRateLimitMillis());
        return root;
    }
}
