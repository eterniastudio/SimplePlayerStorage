package net.axther.simpleplayerstorage.gametest;

import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StorageTier;

public final class StorageGameTests {
    @GameTest
    public void serverStorageEnforcesPartialInsertion(GameTestHelper helper) {
        PlayerStorageData storage = new PlayerStorageData();
        for (int index = 0; index < 8; index++) {
            storage.insert(new ItemStack(Items.STONE, 64));
        }
        helper.assertValueEqual(storage.totalItems(), 512L, "BASIC storage total");
        helper.assertValueEqual(storage.insert(new ItemStack(Items.STONE)).inserted(), 0L, "513th item rejected");
        helper.succeed();
    }

    @GameTest
    public void uuidDatabaseIsGlobalAcrossDimensions(GameTestHelper helper) {
        UUID playerId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
        PlayerStorageDatabase first = PlayerStorageDatabase.get(helper.getLevel().getServer());
        first.clear(playerId);
        first.getOrCreate(playerId).insert(new ItemStack(Items.DIAMOND, 4));
        PlayerStorageDatabase second = PlayerStorageDatabase.get(helper.getLevel().getServer());
        helper.assertTrue(first == second, "Every dimension resolves the server-global saved data");
        helper.assertValueEqual(second.getOrCreate(playerId).totalItems(), 4L, "UUID record quantity");
        helper.assertValueEqual(second.getOrCreate(playerId).tier(), StorageTier.BASIC, "UUID record tier");
        helper.succeed();
    }

    @GameTest
    public void upgradeRecipesAreLoadedFromDataPack(GameTestHelper helper) {
        List<String> recipeNames = List.of(
                "iron_storage_upgrade",
                "gold_storage_upgrade",
                "diamond_storage_upgrade",
                "netherite_storage_upgrade");
        for (String recipeName : recipeNames) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, Simpleplayerstorage.id(recipeName));
            helper.assertTrue(
                    helper.getLevel().getServer().getRecipeManager().byKey(key).isPresent(),
                    "Recipe loaded: " + recipeName);
        }
        helper.succeed();
    }
}
