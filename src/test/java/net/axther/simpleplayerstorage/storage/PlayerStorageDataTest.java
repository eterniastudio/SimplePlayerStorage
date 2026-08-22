package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.axther.simpleplayerstorage.automation.PickupMode;
import net.axther.simpleplayerstorage.automation.RefillRule;
import net.axther.simpleplayerstorage.rules.DepositRule;
import net.axther.simpleplayerstorage.rules.RuleAction;
import net.axther.simpleplayerstorage.rules.RuleMatchType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerStorageDataTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void basicRejectsSixtyFifthVariantWithoutChangingStorage() {
        PlayerStorageData storage = new PlayerStorageData();
        for (int index = 0; index < 64; index++) {
            assertEquals(1, storage.insert(namedStone("variant-" + index, 1)).inserted());
        }

        long revisionBefore = storage.revision();
        StorageInsertResult result = storage.insert(namedStone("variant-64", 1));

        assertEquals(0, result.inserted());
        assertEquals(1, result.remainder().getCount());
        assertEquals(StorageRejection.VARIANT_CAPACITY, result.rejection());
        assertEquals(64, storage.occupiedVariants());
        assertEquals(revisionBefore, storage.revision());
    }

    @Test
    void basicAcceptsExistingVariantAtVariantLimit() {
        PlayerStorageData storage = storageWithDistinctVariants(64);
        ItemStack existing = namedStone("variant-0", 32);

        StorageInsertResult result = storage.insert(existing);

        assertEquals(32, result.inserted());
        assertTrue(result.remainder().isEmpty());
        assertEquals(64, storage.occupiedVariants());
        assertEquals(96, storage.totalItems());
    }

    @Test
    void basicPartiallyInsertsAtTotalItemLimit() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack stone = new ItemStack(Items.STONE, 64);
        for (int index = 0; index < 7; index++) {
            storage.insert(stone);
        }
        storage.insert(new ItemStack(Items.STONE, 52));

        StorageInsertResult simulated = storage.simulateInsert(stone);
        assertEquals(12, simulated.inserted());
        assertEquals(52, simulated.remainder().getCount());
        assertEquals(500, storage.totalItems());

        StorageInsertResult committed = storage.insert(stone);
        assertEquals(12, committed.inserted());
        assertEquals(52, committed.remainder().getCount());
        assertEquals(StorageRejection.TOTAL_CAPACITY, committed.rejection());
        assertEquals(512, storage.totalItems());
        StorageInsertResult rejected = storage.insert(new ItemStack(Items.STONE, 1));
        assertEquals(0, rejected.inserted());
        assertEquals(1, rejected.remainder().getCount());
        assertEquals(512, storage.totalItems());
    }

    @Test
    void simulationNeverMutatesQuantityOrRevision() {
        PlayerStorageData storage = new PlayerStorageData();

        StorageInsertResult result = storage.simulateInsert(new ItemStack(Items.STONE, 10));

        assertEquals(10, result.inserted());
        assertEquals(0, storage.totalItems());
        assertEquals(0, storage.occupiedVariants());
        assertEquals(0, storage.revision());
    }

    @Test
    void extractionClampsToRequestedAndAvailableAmount() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack named = namedStone("kept", 20);
        storage.insert(named);
        StoredVariantKey key = StoredVariantKey.of(named);

        StorageExtractResult first = storage.extract(key, 7);
        StorageExtractResult second = storage.extract(key, 99);

        assertEquals(7, first.extracted());
        assertEquals(7, first.stack().getCount());
        assertEquals(13, second.extracted());
        assertEquals(13, second.stack().getCount());
        assertEquals(0, storage.totalItems());
        assertEquals(0, storage.occupiedVariants());
    }

    @Test
    void customNameParticipatesInVariantIdentity() {
        StoredVariantKey first = StoredVariantKey.of(namedStone("first", 1));
        StoredVariantKey same = StoredVariantKey.of(namedStone("first", 32));
        StoredVariantKey different = StoredVariantKey.of(namedStone("second", 1));

        assertEquals(first, same);
        assertNotEquals(first, different);
        assertEquals(1, first.prototype().getCount());
    }

    @Test
    void identicalPlainStacksMergeIntoOneVariant() {
        PlayerStorageData storage = new PlayerStorageData();

        storage.insert(new ItemStack(Items.APPLE, 12));
        storage.insert(new ItemStack(Items.APPLE, 8));

        assertEquals(1, storage.occupiedVariants());
        assertEquals(20, storage.totalItems());
    }

    @Test
    void damageContainerContentsAndCustomDataParticipateInIdentity() {
        ItemStack damagedOne = new ItemStack(Items.IRON_PICKAXE);
        damagedOne.set(DataComponents.DAMAGE, 1);
        ItemStack damagedTwo = new ItemStack(Items.IRON_PICKAXE);
        damagedTwo.set(DataComponents.DAMAGE, 2);

        ItemStack appleBox = new ItemStack(Items.SHULKER_BOX);
        appleBox.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.APPLE))));
        ItemStack stoneBox = new ItemStack(Items.SHULKER_BOX);
        stoneBox.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE))));

        CompoundTag tag = new CompoundTag();
        tag.putString("energy", "1000");
        ItemStack moddedOne = new ItemStack(Items.STICK);
        moddedOne.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        ItemStack moddedSame = moddedOne.copyWithCount(32);

        assertNotEquals(StoredVariantKey.of(damagedOne), StoredVariantKey.of(damagedTwo));
        assertNotEquals(StoredVariantKey.of(appleBox), StoredVariantKey.of(stoneBox));
        assertEquals(StoredVariantKey.of(moddedOne), StoredVariantKey.of(moddedSame));
    }

    @Test
    void emptyFavoriteRemainsRememberedWithoutUsingVariantCapacity() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack stack = namedStone("favorite", 1);
        StoredVariantKey key = StoredVariantKey.of(stack);
        storage.insert(stack);
        assertTrue(storage.toggleFavorite(key));

        storage.extract(key, 1);

        assertEquals(0, storage.occupiedVariants());
        assertTrue(storage.isFavorite(key));
        assertTrue(storage.removeEmptyFavorite(key));
        assertFalse(storage.isFavorite(key));
    }

    @Test
    void upgradesAreSequentialAndPreserveContents() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(namedStone("preserved", 12));

        StorageUpgradeResult wrong = storage.upgradeTo(StorageTier.GOLD);
        StorageUpgradeResult iron = storage.upgradeTo(StorageTier.IRON);
        StorageUpgradeResult replay = storage.upgradeTo(StorageTier.IRON);

        assertFalse(wrong.upgraded());
        assertEquals(StorageTier.IRON, wrong.requiredTarget());
        assertTrue(iron.upgraded());
        assertEquals(StorageTier.IRON, storage.tier());
        assertFalse(replay.upgraded());
        assertEquals(12, storage.totalItems());
        assertEquals(1, storage.occupiedVariants());
    }

    @Test
    void maximumTierRejectsFurtherUpgrade() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.upgradeTo(StorageTier.IRON);
        storage.upgradeTo(StorageTier.GOLD);
        storage.upgradeTo(StorageTier.DIAMOND);
        storage.upgradeTo(StorageTier.NETHERITE);
        long revision = storage.revision();

        StorageUpgradeResult result = storage.upgradeTo(StorageTier.NETHERITE);

        assertFalse(result.upgraded());
        assertEquals(StorageTier.NETHERITE, storage.tier());
        assertEquals(revision, storage.revision());
    }

    @Test
    void codecRoundTripPreservesVariantComponentsQuantitiesAndFavorites() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack stack = namedStone("serialized", 37);
        StoredVariantKey key = StoredVariantKey.of(stack);
        storage.insert(stack);
        storage.toggleFavorite(key);
        storage.upgradeTo(StorageTier.IRON);
        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);

        JsonElement encoded = PlayerStorageData.CODEC.encodeStart(ops, storage).getOrThrow();
        PlayerStorageData decoded = PlayerStorageData.CODEC.parse(ops, encoded).getOrThrow();

        assertEquals(StorageTier.IRON, decoded.tier());
        assertEquals(37, decoded.totalItems());
        assertEquals(37, decoded.quantityOf(key));
        assertTrue(decoded.isFavorite(key));
        assertEquals(storage.revision(), decoded.revision());
    }

    @Test
    void codecRoundTripPreservesPhaseTwoRulesAndPickupPreference() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.setDepositRules(
                List.of(new DepositRule(
                        "deny-apples",
                        "No apples",
                        RuleMatchType.REGISTRY_ID,
                        "minecraft:apple",
                        RuleAction.DENY,
                        true,
                        10,
                        true)),
                64);
        storage.setPickupMode(PickupMode.RULE_MATCHED_ITEMS);
        storage.setRefillRules(
                List.of(RefillRule.exact(0, StoredVariantKey.of(new ItemStack(Items.APPLE)), 2, 16, true)),
                9);
        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);

        JsonElement encoded = PlayerStorageData.CODEC.encodeStart(ops, storage).getOrThrow();
        PlayerStorageData decoded = PlayerStorageData.CODEC.parse(ops, encoded).getOrThrow();

        assertEquals(PickupMode.RULE_MATCHED_ITEMS, decoded.pickupMode());
        assertEquals(1, decoded.depositRules().size());
        assertEquals("deny-apples", decoded.depositRules().getFirst().id());
        assertEquals(1, decoded.refillRules().size());
    }

    @Test
    void upgradeServiceConsumesExactlyOneOnlyAfterSuccessfulUpgrade() {
        PlayerStorageData storage = new PlayerStorageData();
        ItemStack correct = new ItemStack(Items.IRON_INGOT, 2);
        ItemStack wrong = new ItemStack(Items.GOLD_INGOT, 2);

        StorageUpgradeResult rejected = StorageUpgradeService.tryApply(
                storage, wrong, Items.IRON_INGOT, StorageTier.IRON);
        StorageUpgradeResult applied = StorageUpgradeService.tryApply(
                storage, correct, Items.IRON_INGOT, StorageTier.IRON);
        StorageUpgradeResult replayed = StorageUpgradeService.tryApply(
                storage, correct, Items.IRON_INGOT, StorageTier.IRON);

        assertFalse(rejected.upgraded());
        assertEquals(2, wrong.getCount());
        assertTrue(applied.upgraded());
        assertEquals(1, correct.getCount());
        assertFalse(replayed.upgraded());
        assertEquals(1, correct.getCount());
    }

    @Test
    void reducedConfiguredCapacityPreservesContentsAndBlocksNewDeposits() {
        PlayerStorageData storage = new PlayerStorageData();
        storage.insert(namedStone("preserved", 20));
        StorageCapacity reduced = new StorageCapacity(1, 10);

        StorageInsertResult result = storage.insert(namedStone("preserved", 1), reduced);

        assertTrue(storage.isOverCapacity(reduced));
        assertEquals(20, storage.totalItems());
        assertEquals(0, result.inserted());
        assertEquals(StorageRejection.TOTAL_CAPACITY, result.rejection());
    }

    @Test
    void reducedVariantCapacityBlocksEvenMatchingDepositsUntilUsageFallsBelowLimit() {
        PlayerStorageData storage = storageWithDistinctVariants(2);
        StorageCapacity reduced = new StorageCapacity(1, 512);

        StorageInsertResult result = storage.insert(namedStone("variant-0", 1), reduced);

        assertTrue(storage.isOverCapacity(reduced));
        assertEquals(0, result.inserted());
        assertEquals(2, storage.totalItems());
        assertEquals(StorageRejection.VARIANT_CAPACITY, result.rejection());
    }

    private static PlayerStorageData storageWithDistinctVariants(int variants) {
        PlayerStorageData storage = new PlayerStorageData();
        for (int index = 0; index < variants; index++) {
            storage.insert(namedStone("variant-" + index, 1));
        }
        return storage;
    }

    private static ItemStack namedStone(String name, int count) {
        ItemStack stack = new ItemStack(Items.STONE, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }
}
