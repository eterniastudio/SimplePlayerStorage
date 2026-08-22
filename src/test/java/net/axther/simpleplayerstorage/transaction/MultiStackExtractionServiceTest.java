package net.axther.simpleplayerstorage.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MultiStackExtractionServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void exactWithdrawalSplitsAcrossVanillaStacksAndConservesItems() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack apples = new ItemStack(Items.APPLE, 64);
        storage.insert(apples);
        storage.insert(apples);
        storage.insert(apples);
        storage.insert(new ItemStack(Items.APPLE, 8));
        StoredVariantKey key = StoredVariantKey.of(apples);

        MultiStackExtractionResult result = MultiStackExtractionService.extract(
                storage, key, 130, 200, 512, StorageEndpoint.PLAYER_INVENTORY);

        assertEquals(130, result.committed());
        assertEquals(3, result.stacks().size());
        assertEquals(64, result.stacks().get(0).getCount());
        assertEquals(64, result.stacks().get(1).getCount());
        assertEquals(2, result.stacks().get(2).getCount());
        assertEquals(70, storage.totalItems());
    }

    @Test
    void actionAndDestinationLimitsClampBeforeMutation() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack stone = new ItemStack(Items.STONE, 64);
        storage.insert(stone);
        storage.insert(stone);
        StoredVariantKey key = StoredVariantKey.of(stone);

        MultiStackExtractionResult result = MultiStackExtractionService.extract(
                storage, key, 120, 20, 64, StorageEndpoint.PLAYER_INVENTORY);

        assertEquals(20, result.committed());
        assertEquals(108, storage.totalItems());
    }
}
