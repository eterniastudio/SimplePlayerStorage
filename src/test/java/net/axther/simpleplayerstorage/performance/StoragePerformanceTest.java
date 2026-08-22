package net.axther.simpleplayerstorage.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageQuery;
import net.axther.simpleplayerstorage.storage.StorageQueryService;
import net.axther.simpleplayerstorage.storage.StorageSearchMetadata;
import net.axther.simpleplayerstorage.storage.StorageSortMode;
import net.axther.simpleplayerstorage.storage.StorageTier;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StoragePerformanceTest {
    private static final StorageSearchMetadata METADATA = new StorageSearchMetadata() {
        @Override public String displayName(StoredVariantKey key) { return key.prototype().getHoverName().getString(); }
        @Override public List<String> tooltipLines(StoredVariantKey key) { return List.of(); }
        @Override public Set<String> tags(StoredVariantKey key) { return Set.of(); }
    };

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void searchAndSortOneThousandTwentyFourVariantsWithinRegressionBudget() {
        PlayerStorageData storage = new PlayerStorageData(StorageTier.NETHERITE);
        BuiltInRegistries.ITEM.stream()
                .map(ItemStack::new)
                .filter(stack -> !stack.isEmpty())
                .limit(1_024)
                .forEach(storage::insert);
        assertEquals(1_024, storage.occupiedVariants());
        StorageQuery query = new StorageQuery("mod:minecraft sort:name order:asc",
                StorageSortMode.NAME, true, false, false, 0, 48);

        StorageCapacity capacity = StorageCapacity.defaultsFor(StorageTier.NETHERITE);
        StorageQueryService.query(storage, query, METADATA, 100, 32, capacity, new StorageCapacity(0, 0));
        long started = System.nanoTime();
        StoragePage page = assertTimeout(Duration.ofMillis(500),
                () -> StorageQueryService.query(
                        storage, query, METADATA, 100, 32, capacity, new StorageCapacity(0, 0)));
        long elapsedMicros = (System.nanoTime() - started) / 1_000;

        assertEquals(1_024, page.totalMatches());
        System.out.println("PERF search_sort_1024_us=" + elapsedMicros);
    }
}
