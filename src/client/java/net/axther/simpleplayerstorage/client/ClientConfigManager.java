package net.axther.simpleplayerstorage.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.fabricmc.loader.api.FabricLoader;
import net.axther.simpleplayerstorage.storage.StorageSortMode;
import org.slf4j.Logger;

public final class ClientConfigManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("simpleplayerstorage-client.json");
    private static volatile ClientConfig current = ClientConfig.defaults();

    private ClientConfigManager() {}

    public static ClientConfig get() {
        return current;
    }

    public static synchronized ClientConfig load() {
        ClientConfig defaults = ClientConfig.defaults();
        try {
            if (Files.exists(PATH)) {
                JsonObject root = JsonParser.parseString(Files.readString(PATH, StandardCharsets.UTF_8)).getAsJsonObject();
                current = new ClientConfig(
                        bool(root, "replaceVanillaInventory", defaults.replaceVanillaInventory()),
                        bool(root, "rememberSearch", defaults.rememberSearch()),
                        bool(root, "compactCountDisplay", defaults.compactCountDisplay()),
                        integer(root, "defaultVisibleRows", defaults.defaultVisibleRows()),
                        bool(root, "favoritePrioritization", defaults.favoritePrioritization()),
                        bool(root, "searchAutofocus", defaults.searchAutofocus()),
                        sortMode(root, "sortMode", defaults.sortMode()),
                        bool(root, "sortAscending", defaults.sortAscending()));
            } else {
                current = defaults;
            }
            write(current);
        } catch (Exception exception) {
            LOGGER.error("Invalid SimplePlayerStorage client configuration at {}; using defaults", PATH, exception);
            current = defaults;
        }
        return current;
    }

    public static synchronized ClientConfig update(UnaryOperator<ClientConfig> update) {
        current = update.apply(current);
        write(current);
        return current;
    }

    private static void write(ClientConfig config) {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(config) + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            LOGGER.error("Could not write SimplePlayerStorage client configuration at {}", PATH, exception);
        }
    }

    private static StorageSortMode sortMode(JsonObject root, String key, StorageSortMode fallback) {
        try {
            return root.has(key)
                    ? StorageSortMode.valueOf(root.get(key).getAsString().toUpperCase(Locale.ROOT))
                    : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static int integer(JsonObject root, String key, int fallback) {
        try {
            return root.has(key) ? root.get(key).getAsInt() : fallback;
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
}
