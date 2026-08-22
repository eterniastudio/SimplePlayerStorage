package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageStatisticsTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void successfulTransfersUpdateCompactStatisticsAndEntryTimestamps() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack apples = new ItemStack(Items.APPLE, 10);
        StoredVariantKey key = StoredVariantKey.of(apples);

        storage.insert(apples);
        storage.extract(key, 3);
        StoredEntry entry = storage.entries().getFirst();

        assertEquals(10, storage.statistics().totalDeposited());
        assertEquals(3, storage.statistics().totalWithdrawn());
        assertTrue(storage.statistics().firstStorageUseEpochMillis() > 0);
        assertTrue(storage.statistics().lastStorageActivityEpochMillis() >= storage.statistics().firstStorageUseEpochMillis());
        assertTrue(entry.lastDepositedAtEpochMillis() > 0);
        assertTrue(entry.lastWithdrawnAtEpochMillis() > 0);
        assertEquals(10, entry.totalDeposited());
        assertEquals(3, entry.totalWithdrawn());
    }
}
