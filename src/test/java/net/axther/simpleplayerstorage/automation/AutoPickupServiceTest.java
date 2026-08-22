package net.axther.simpleplayerstorage.automation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.axther.simpleplayerstorage.rules.RuleEvaluationContext;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AutoPickupServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void partialCapacityStoresAcceptedPortionAndLeavesExactEntityRemainder() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(new ItemStack(Items.STONE, 64), new StorageCapacity(64, 68));
        ItemStack entityStack = new ItemStack(Items.STONE, 10);

        AutoPickupResult result = AutoPickupService.route(
                storage,
                entityStack,
                PickupMode.ALL_ELIGIBLE_ITEMS,
                List.of(),
                RuleEvaluationContext.empty(),
                new StorageCapacity(64, 68));

        assertEquals(4, result.stored());
        assertEquals(6, entityStack.getCount());
        assertEquals(68, storage.totalItems());
        assertEquals(StorageRejection.TOTAL_CAPACITY, result.rejection());
    }

    @Test
    void disabledModeDoesNotMutateEntityOrStorage() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack entityStack = new ItemStack(Items.APPLE, 8);

        AutoPickupResult result = AutoPickupService.route(
                storage,
                entityStack,
                PickupMode.DISABLED,
                List.of(),
                RuleEvaluationContext.empty(),
                new StorageCapacity(64, 512));

        assertEquals(0, result.stored());
        assertEquals(8, entityStack.getCount());
        assertEquals(0, storage.revision());
    }
}
