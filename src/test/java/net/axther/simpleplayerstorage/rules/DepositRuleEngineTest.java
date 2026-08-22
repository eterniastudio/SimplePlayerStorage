package net.axther.simpleplayerstorage.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import net.axther.simpleplayerstorage.automation.PickupMode;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.Identifier;
import net.axther.simpleplayerstorage.api.internal.StorageExtensionRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DepositRuleEngineTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void explicitDenyOverridesBroadAllowRegardlessOfPriority() {
        DepositRule allowMinecraft = new DepositRule(
                "allow-minecraft", "Minecraft items", RuleMatchType.MOD_NAMESPACE, "minecraft", RuleAction.ALLOW, true, 100, false);
        DepositRule denyApples = new DepositRule(
                "deny-apples", "No apples", RuleMatchType.REGISTRY_ID, "minecraft:apple", RuleAction.DENY, true, 1, true);

        RuleEvaluation result = DepositRuleEngine.evaluate(
                new ItemStack(Items.APPLE),
                List.of(allowMinecraft, denyApples),
                RuleEvaluationContext.empty(),
                DepositPolicy.MANUAL_ALLOW);

        assertFalse(result.allowed());
        assertEquals("deny-apples", result.decisiveRuleId());
    }

    @Test
    void tooltipTagAndFavoritePredicatesUseServerProvidedContext() {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        StoredVariantKey key = StoredVariantKey.of(pickaxe);
        RuleEvaluationContext context = new RuleEvaluationContext(
                Set.of("minecraft:tools"), List.of("Durable mining tool"), true, true);
        List<DepositRule> rules = List.of(
                new DepositRule("tooltip", "Mining", RuleMatchType.TOOLTIP_TEXT, "mining", RuleAction.ALLOW, true, 10, false),
                new DepositRule("favorite", "Favorites", RuleMatchType.FAVORITE, "", RuleAction.ALLOW, true, 5, false));

        RuleEvaluation result = DepositRuleEngine.evaluate(
                key.prototype(), rules, context, DepositPolicy.MANUAL_DENY);

        assertTrue(result.allowed());
        assertEquals(2, result.matchingRuleIds().size());
    }

    @Test
    void existingVariantPickupModeRejectsNewVariantsByDefault() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(new ItemStack(Items.STONE, 1));

        assertTrue(DepositRuleEngine.allowsAutomatic(
                new ItemStack(Items.STONE), storage, PickupMode.EXISTING_VARIANTS_ONLY, List.of(), RuleEvaluationContext.empty()));
        assertFalse(DepositRuleEngine.allowsAutomatic(
                new ItemStack(Items.APPLE), storage, PickupMode.EXISTING_VARIANTS_ONLY, List.of(), RuleEvaluationContext.empty()));
    }

    @Test
    void registeredCustomPredicateReceivesADefensiveStackAndOperand() {
        Identifier id = Identifier.fromNamespaceAndPath("test", "apple_name");
        StorageExtensionRegistry.registerRulePredicate(id, (stack, operand) -> {
            stack.setCount(0);
            return operand.equals("orchard") && stack.isEmpty();
        });
        ItemStack apple = new ItemStack(Items.APPLE, 5);
        DepositRule rule = new DepositRule(
                "custom", "External predicate", RuleMatchType.CUSTOM_PREDICATE,
                "test:apple_name orchard", RuleAction.ALLOW, true, 0, true);

        assertTrue(DepositRuleEngine.evaluate(
                apple, List.of(rule), RuleEvaluationContext.empty(), DepositPolicy.MANUAL_DENY).allowed());
        assertEquals(5, apple.getCount());
    }
}
