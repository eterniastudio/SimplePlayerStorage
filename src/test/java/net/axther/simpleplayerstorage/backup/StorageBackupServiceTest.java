package net.axther.simpleplayerstorage.backup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DynamicOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StorageBackupServiceTest {
    @TempDir
    Path worldRoot;

    private static DynamicOps<Tag> ops;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
        ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(NbtOps.INSTANCE);
    }

    @Test
    void compressedBackupRoundTripPreservesStorageAndMetadata() throws Exception {
        StorageBackupService service = new StorageBackupService(worldRoot, ops, 5);
        UUID playerId = UUID.fromString("aaaaaaaa-1111-2222-3333-bbbbbbbbbbbb");
        PlayerStorageData data = new PlayerStorageData();
        data.insert(new ItemStack(Items.APPLE, 31));

        StorageBackupMetadata created =
                service.create(playerId, "TestPlayer", data, BackupReason.MANUAL, Instant.ofEpochMilli(1_000));
        PlayerStorageData restored = service.restore(playerId, created.backupId());

        assertEquals(playerId, created.playerId());
        assertEquals(31, created.totalItems());
        assertEquals(31, restored.totalItems());
        assertEquals(1, service.list(playerId).size());
        assertTrue(Files.size(service.backupPath(playerId, created.backupId())) > 0);
    }

    @Test
    void retentionDeletesOnlyOldestExcessBackups() throws Exception {
        StorageBackupService service = new StorageBackupService(worldRoot, ops, 2);
        UUID playerId = UUID.fromString("cccccccc-1111-2222-3333-dddddddddddd");
        PlayerStorageData data = new PlayerStorageData();
        data.insert(new ItemStack(Items.STONE, 1));

        StorageBackupMetadata first = service.create(playerId, "P", data, BackupReason.MANUAL, Instant.ofEpochMilli(1));
        service.create(playerId, "P", data, BackupReason.MANUAL, Instant.ofEpochMilli(2));
        service.create(playerId, "P", data, BackupReason.MANUAL, Instant.ofEpochMilli(3));

        assertEquals(2, service.list(playerId).size());
        assertTrue(Files.notExists(service.backupPath(playerId, first.backupId())));
    }

    @Test
    void backupIdCannotEscapePlayerDirectory() {
        StorageBackupService service = new StorageBackupService(worldRoot, ops, 2);
        UUID playerId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () -> service.restore(playerId, "../../level.dat"));
        assertThrows(IllegalArgumentException.class, () -> service.backupPath(playerId, "..\\level.dat"));
    }
}
