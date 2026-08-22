package net.axther.simpleplayerstorage;

import net.axther.simpleplayerstorage.content.ModItems;
import net.axther.simpleplayerstorage.menu.ModMenus;
import net.axther.simpleplayerstorage.network.StorageNetworking;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.command.StorageCommands;
import net.fabricmc.api.ModInitializer;
import net.axther.simpleplayerstorage.automation.RefillManager;
import net.minecraft.resources.Identifier;
import net.axther.simpleplayerstorage.compat.CompatibilityManager;
import net.axther.simpleplayerstorage.backup.PeriodicBackupManager;

public class Simpleplayerstorage implements ModInitializer {
    public static final String MOD_ID = "simpleplayerstorage";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ServerConfigManager.load();
        CompatibilityManager.initialize();
        ModItems.register();
        ModMenus.register();
        StorageNetworking.register();
        StorageCommands.register();
        RefillManager.register();
        PeriodicBackupManager.register();
    }
}
