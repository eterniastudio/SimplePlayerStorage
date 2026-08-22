package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void versionOneRecordMigratesToVersionTwoWithoutChangingItems() {
        UUID playerId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
        PlayerStorageData legacyData = new PlayerStorageData(StorageTier.DIAMOND);
        legacyData.insert(new ItemStack(Items.APPLE, 23));
        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);
        JsonObject root = new JsonObject();
        root.addProperty("dataVersion", 1);
        JsonObject players = new JsonObject();
        players.add(playerId.toString(), PlayerStorageData.CODEC.encodeStart(ops, legacyData).getOrThrow());
        root.add("players", players);

        PlayerStorageDatabase migrated = PlayerStorageDatabase.CODEC.parse(ops, root).getOrThrow();
        JsonObject reencoded = PlayerStorageDatabase.CODEC
                .encodeStart(ops, migrated)
                .getOrThrow()
                .getAsJsonObject();

        assertEquals(2, reencoded.get("dataVersion").getAsInt());
        assertEquals(StorageTier.DIAMOND, migrated.getOrCreate(playerId).tier());
        assertEquals(23, migrated.getOrCreate(playerId).totalItems());
        assertEquals(1, migrated.migrationReport().recordsMigrated());
    }

    @Test
    void malformedEntryIsQuarantinedWhileValidEntriesRemainUsable() {
        UUID playerId = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
        PlayerStorageData source = new PlayerStorageData();
        source.insert(new ItemStack(Items.APPLE, 7));
        source.insert(new ItemStack(Items.STONE, 9));
        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);
        JsonObject record = PlayerStorageData.CODEC
                .encodeStart(ops, source)
                .getOrThrow()
                .getAsJsonObject();
        record.getAsJsonArray("entries").get(1).getAsJsonObject().addProperty("quantity", -99);
        JsonObject players = new JsonObject();
        players.add(playerId.toString(), record);
        JsonObject root = new JsonObject();
        root.addProperty("dataVersion", 1);
        root.add("players", players);

        PlayerStorageDatabase database = PlayerStorageDatabase.CODEC.parse(ops, root).getOrThrow();
        PlayerStorageData recovered = database.getOrCreate(playerId);

        assertEquals(7, recovered.totalItems());
        assertEquals(1, recovered.occupiedVariants());
        assertEquals(1, recovered.quarantinedEntryCount());
        assertTrue(recovered.integrityReport(new StorageCapacity(64, 512)).repairRecommended());
    }
}
