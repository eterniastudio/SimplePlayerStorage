package net.axther.simpleplayerstorage.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DefensiveApiViewTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void variantPrototypeCannotMutateThePublishedView() {
        StorageVariantView view = new StorageVariantView(new ItemStack(Items.APPLE, 32), 400, true, 9);

        view.prototype().setCount(63);

        assertEquals(1, view.prototype().getCount());
        assertEquals(400, view.quantity());
    }

    @Test
    void transferStacksAndSimulatedRevisionAreDefensive() {
        StorageTransferResult result = new StorageTransferResult(
                10, 8, 4, 4, "none", List.of(new ItemStack(Items.STONE, 8)));

        result.transferredStacks().getFirst().setCount(1);

        assertEquals(8, result.transferredStacks().getFirst().getCount());
        assertEquals(2, result.remainder());
        assertFalse(result.changed());
    }
}
