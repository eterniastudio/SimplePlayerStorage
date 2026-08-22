package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlayerStorageDatabaseTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void uuidRecordsAreIsolatedAndCreatedAtBasicTier() {
        PlayerStorageDatabase database = new PlayerStorageDatabase();
        UUID firstId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID secondId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

        PlayerStorageData first = database.getOrCreate(firstId);
        PlayerStorageData second = database.getOrCreate(secondId);

        assertNotSame(first, second);
        assertEquals(StorageTier.BASIC, first.tier());
        assertEquals(StorageTier.BASIC, second.tier());
        assertEquals(2, database.playerCount());
    }

    @Test
    void malformedRecordIsPreservedWithoutBreakingOtherWorldData() {
        JsonObject players = new JsonObject();
        players.add("not-a-uuid", new JsonPrimitive("recover-me"));
        JsonObject root = new JsonObject();
        root.addProperty("dataVersion", 1);
        root.add("players", players);

        PlayerStorageDatabase database = PlayerStorageDatabase.CODEC.parse(JsonOps.INSTANCE, root).getOrThrow();
        JsonObject encoded = PlayerStorageDatabase.CODEC
                .encodeStart(JsonOps.INSTANCE, database)
                .getOrThrow()
                .getAsJsonObject();

        assertEquals(0, database.playerCount());
        assertEquals(1, database.malformedRecordCount());
        assertEquals("recover-me", encoded.getAsJsonObject("players").get("not-a-uuid").getAsString());
    }

    @Test
    void databaseCodecRoundTripPreservesPlayerStorage() {
        PlayerStorageDatabase database = new PlayerStorageDatabase();
        UUID playerId = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
        database.getOrCreate(playerId).insert(new ItemStack(Items.APPLE, 17));
        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);

        var encoded = PlayerStorageDatabase.CODEC.encodeStart(ops, database).getOrThrow();
        PlayerStorageDatabase decoded = PlayerStorageDatabase.CODEC.parse(ops, encoded).getOrThrow();

        assertEquals(17, decoded.getOrCreate(playerId).totalItems());
    }
}
