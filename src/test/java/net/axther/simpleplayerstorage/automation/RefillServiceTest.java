package net.axther.simpleplayerstorage.automation;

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

class RefillServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void thresholdRefillExtractsOnlyAmountDestinationCanAccept() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack arrows = new ItemStack(Items.ARROW, 20);
        StoredVariantKey key = StoredVariantKey.of(arrows);
        storage.insert(arrows);
        ItemStack destination = new ItemStack(Items.ARROW, 2);
        RefillRule rule = RefillRule.exact(0, key, 4, 16, true);
        RefillState state = new RefillState(250);

        RefillResult result = RefillService.refill(storage, destination, rule, 1_000, state, ignored -> false);

        assertEquals(14, result.moved());
        assertEquals(16, result.destinationStack().getCount());
        assertEquals(6, storage.totalItems());
        assertEquals(RefillStatus.REFILLED, result.status());
    }

    @Test
    void perSlotCooldownPreventsRapidRecursiveAttempts() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack arrows = new ItemStack(Items.ARROW, 20);
        StoredVariantKey key = StoredVariantKey.of(arrows);
        storage.insert(arrows);
        RefillRule rule = RefillRule.exact(2, key, 4, 16, true);
        RefillState state = new RefillState(250);

        RefillService.refill(storage, new ItemStack(Items.ARROW, 1), rule, 1_000, state, ignored -> false);
        RefillResult repeated = RefillService.refill(
                storage, new ItemStack(Items.ARROW, 1), rule, 1_100, state, ignored -> false);

        assertEquals(0, repeated.moved());
        assertEquals(RefillStatus.COOLDOWN, repeated.status());
    }
}
