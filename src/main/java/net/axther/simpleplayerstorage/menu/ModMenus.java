package net.axther.simpleplayerstorage.menu;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.network.StorageOpenData;

public final class ModMenus {
    public static final ExtendedMenuType<StorageMenu, StorageOpenData> STORAGE =
            new ExtendedMenuType<>(StorageMenu::new, StorageOpenData.PACKET_CODEC);

    private ModMenus() {}

    public static void register() {
        Registry.register(BuiltInRegistries.MENU, Simpleplayerstorage.id("storage"), STORAGE);
    }
}
