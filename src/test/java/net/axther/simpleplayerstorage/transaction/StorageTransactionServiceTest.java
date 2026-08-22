package net.axther.simpleplayerstorage.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageRejection;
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

class StorageTransactionServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void insertionReportsSimulationCommitRemainderAndRevisions() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(new ItemStack(Items.STONE, 64), new StorageCapacity(64, 500));
        long revisionBefore = storage.revision();

        StorageTransactionResult result = StorageTransactionService.insert(
                storage,
                new ItemStack(Items.STONE, 64),
                64,
                new StorageCapacity(64, 70),
                StorageEndpoint.PLAYER_SLOT,
                StorageEndpoint.STORAGE);

        assertEquals(6, result.simulatedAccepted());
        assertEquals(6, result.committed());
        assertEquals(58, result.remainder());
        assertEquals(revisionBefore, result.revisionBefore());
        assertEquals(revisionBefore + 1, result.revisionAfter());
        assertEquals(StorageRejection.TOTAL_CAPACITY, result.failureReason());
        assertEquals(70, storage.totalItems());
    }

    @Test
    void extractionNeverExceedsDestinationAcceptance() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack apples = new ItemStack(Items.APPLE, 20);
        storage.insert(apples);
        StoredVariantKey key = StoredVariantKey.of(apples);

        StorageTransactionResult result = StorageTransactionService.extract(
                storage,
                key,
                20,
                5,
                StorageEndpoint.STORAGE,
                StorageEndpoint.PLAYER_INVENTORY);

        assertEquals(5, result.simulatedAccepted());
        assertEquals(5, result.committed());
        assertEquals(15, result.remainder());
        assertEquals(15, storage.totalItems());
    }

    @Test
    void rejectedInsertionDoesNotAdvanceRevision() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(new ItemStack(Items.STONE, 1), new StorageCapacity(1, 1));
        long revisionBefore = storage.revision();

        StorageTransactionResult result = StorageTransactionService.insert(
                storage,
                new ItemStack(Items.APPLE, 1),
                1,
                new StorageCapacity(1, 1),
                StorageEndpoint.CURSOR,
                StorageEndpoint.STORAGE);

        assertEquals(0, result.committed());
        assertEquals(1, result.remainder());
        assertEquals(revisionBefore, result.revisionAfter());
        assertEquals(StorageRejection.VARIANT_CAPACITY, result.failureReason());
    }
}
