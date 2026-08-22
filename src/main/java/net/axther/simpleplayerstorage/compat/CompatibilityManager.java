package net.axther.simpleplayerstorage.compat;

import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** Central classloading-safe discovery for every optional integration. */
public final class CompatibilityManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<String> OPTIONAL_MOD_IDS = List.of(
            "emi", "roughlyenoughitems", "modmenu", "trinkets", "fabric-permissions-api-v0");
    private static CompatibilityReport report;

    private CompatibilityManager() {}

    public static synchronized CompatibilityReport initialize() {
        if (report == null) {
            report = detect(FabricLoader.getInstance()::isModLoaded);
            report.integrations().forEach((modId, loaded) -> LOGGER.info(
                    "SimplePlayerStorage optional integration {}: {}", modId, loaded ? "available" : "absent"));
        }
        return report;
    }

    public static CompatibilityReport detect(Predicate<String> isLoaded) {
        Map<String, Boolean> integrations = new LinkedHashMap<>();
        OPTIONAL_MOD_IDS.forEach(id -> integrations.put(id, isLoaded.test(id)));
        return new CompatibilityReport(integrations);
    }

    public static CompatibilityReport report() {
        return report == null ? initialize() : report;
    }
}
