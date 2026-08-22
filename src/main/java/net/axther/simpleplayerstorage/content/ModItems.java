package net.axther.simpleplayerstorage.content;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;
import java.util.Locale;

public final class ModItems {
    private static final Map<StorageTier, StorageUpgradeItem> UPGRADES = new EnumMap<>(StorageTier.class);

    public static final StorageUpgradeItem IRON_STORAGE_UPGRADE = create("iron_storage_upgrade", StorageTier.IRON);
    public static final StorageUpgradeItem GOLD_STORAGE_UPGRADE = create("gold_storage_upgrade", StorageTier.GOLD);
    public static final StorageUpgradeItem DIAMOND_STORAGE_UPGRADE =
            create("diamond_storage_upgrade", StorageTier.DIAMOND);
    public static final StorageUpgradeItem NETHERITE_STORAGE_UPGRADE =
            create("netherite_storage_upgrade", StorageTier.NETHERITE);

    private ModItems() {}

    private static StorageUpgradeItem create(String path, StorageTier tier) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Simpleplayerstorage.id(path));
        StorageTier required = StorageTier.values()[tier.ordinal() - 1];
        ItemLore lore = new ItemLore(List.of(
                Component.translatable(
                        "tooltip.simpleplayerstorage.upgrade.target", Component.translatable(tierKey(tier))),
                Component.translatable(
                        "tooltip.simpleplayerstorage.upgrade.capacity",
                        tier.variantCapacity(),
                        tier.itemCapacity()),
                Component.translatable(
                        "tooltip.simpleplayerstorage.upgrade.requires", Component.translatable(tierKey(required)))));
        StorageUpgradeItem item = new StorageUpgradeItem(
                tier,
                new Item.Properties()
                        .stacksTo(16)
                        .component(DataComponents.LORE, lore)
                        .setId(key));
        UPGRADES.put(tier, item);
        return item;
    }

    private static String tierKey(StorageTier tier) {
        return "tier.simpleplayerstorage." + tier.name().toLowerCase(Locale.ROOT);
    }

    public static void register() {
        register("iron_storage_upgrade", IRON_STORAGE_UPGRADE);
        register("gold_storage_upgrade", GOLD_STORAGE_UPGRADE);
        register("diamond_storage_upgrade", DIAMOND_STORAGE_UPGRADE);
        register("netherite_storage_upgrade", NETHERITE_STORAGE_UPGRADE);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            entries.accept(IRON_STORAGE_UPGRADE);
            entries.accept(GOLD_STORAGE_UPGRADE);
            entries.accept(DIAMOND_STORAGE_UPGRADE);
            entries.accept(NETHERITE_STORAGE_UPGRADE);
        });
    }

    private static void register(String path, StorageUpgradeItem item) {
        Registry.register(BuiltInRegistries.ITEM, Simpleplayerstorage.id(path), item);
    }

    public static Optional<StorageUpgradeItem> forTier(StorageTier tier) {
        return Optional.ofNullable(UPGRADES.get(tier));
    }
}
