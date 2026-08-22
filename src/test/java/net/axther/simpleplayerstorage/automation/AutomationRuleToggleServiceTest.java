package net.axther.simpleplayerstorage.automation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.axther.simpleplayerstorage.rules.RuleAction;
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

class AutomationRuleToggleServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void exactDepositRuleTogglesAndHonorsLimit() {
        PlayerStorageData data = new PlayerStorageData();
        StoredVariantKey apple = StoredVariantKey.of(new ItemStack(Items.APPLE));

        assertTrue(AutomationRuleToggleService.toggleDeposit(data, apple, RuleAction.ALLOW, 8, 1));
        assertEquals(1, data.depositRules().size());
        assertTrue(AutomationRuleToggleService.toggleDeposit(data, apple, RuleAction.ALLOW, 8, 2));
        assertEquals(0, data.depositRules().size());
        assertFalse(AutomationRuleToggleService.toggleDeposit(data, apple, RuleAction.ALLOW, 0, 3));
    }

    @Test
    void refillRuleReplacesAHotbarTemplateThenTogglesOff() {
        PlayerStorageData data = new PlayerStorageData();
        StoredVariantKey apple = StoredVariantKey.of(new ItemStack(Items.APPLE));
        StoredVariantKey stone = StoredVariantKey.of(new ItemStack(Items.STONE));

        assertTrue(AutomationRuleToggleService.toggleRefill(data, apple, 2, 9));
        assertTrue(AutomationRuleToggleService.toggleRefill(data, stone, 2, 9));
        assertEquals(stone, data.refillRules().getFirst().exactVariant());
        assertTrue(AutomationRuleToggleService.toggleRefill(data, stone, 2, 9));
        assertEquals(0, data.refillRules().size());
    }
}
