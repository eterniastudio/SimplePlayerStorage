package net.axther.simpleplayerstorage.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageQueryServiceTest {
    private static final StorageSearchMetadata METADATA = new StorageSearchMetadata() {
        @Override
        public String displayName(StoredVariantKey key) {
            return key.variant().getItem() == Items.APPLE ? "Red Apple" : "Stone Block";
        }

        @Override
        public List<String> tooltipLines(StoredVariantKey key) {
            return key.variant().getItem() == Items.APPLE ? List.of("A crunchy snack") : List.of("Building block");
        }

        @Override
        public Set<String> tags(StoredVariantKey key) {
            return key.variant().getItem() == Items.APPLE ? Set.of("minecraft:foods") : Set.of("minecraft:stone_tool_materials");
        }
    };

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.ITEM.forEach(item -> item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build()));
    }

    @Test
    void supportsAndTermsOrBranchesAndSpecialPrefixes() {
        PlayerStorageData data = sampleStorage();

        assertEquals(1, query(data, "red crunchy").totalMatches());
        assertEquals(2, query(data, "apple | stone").totalMatches());
        assertEquals(2, query(data, "@minecraft").totalMatches());
        assertEquals(1, query(data, "#building").totalMatches());
        assertEquals(1, query(data, "$foods").totalMatches());
    }

    @Test
    void sortsStablyAndPaginatesWithinBounds() {
        PlayerStorageData data = sampleStorage();

        StoragePage page = StorageQueryService.query(
                data,
                new StorageQuery("", StorageSortMode.QUANTITY, false, false, false, 1, 50),
                METADATA,
                100);

        assertEquals(2, page.totalMatches());
        assertEquals(1, page.offset());
        assertEquals(1, page.entries().size());
        assertEquals(Items.STONE, page.entries().getFirst().key().variant().getItem());
    }

    @Test
    void favoritesCanBePrioritizedOrFiltered() {
        PlayerStorageData data = sampleStorage();
        StoredVariantKey stone = StoredVariantKey.of(new ItemStack(Items.STONE));
        data.toggleFavorite(stone);

        StoragePage prioritized = StorageQueryService.query(
                data,
                new StorageQuery("", StorageSortMode.NAME, true, false, true, 0, 48),
                METADATA,
                100);
        StoragePage filtered = StorageQueryService.query(
                data,
                new StorageQuery("", StorageSortMode.NAME, true, true, false, 0, 48),
                METADATA,
                100);

        assertEquals(Items.STONE, prioritized.entries().getFirst().key().variant().getItem());
        assertEquals(1, filtered.totalMatches());
        assertEquals(Items.STONE, filtered.entries().getFirst().key().variant().getItem());
    }

    @Test
    void emptyFavoriteAppearsOnlyInFavoritesFilterSoItCanBeRemoved() {
        PlayerStorageData data = sampleStorage();
        StoredVariantKey apple = StoredVariantKey.of(new ItemStack(Items.APPLE));
        data.toggleFavorite(apple);
        data.extract(apple, 64);

        StoragePage normal = StorageQueryService.query(
                data,
                new StorageQuery("", StorageSortMode.NAME, true, false, false, 0, 48),
                METADATA,
                100);
        StoragePage favorites = StorageQueryService.query(
                data,
                new StorageQuery("", StorageSortMode.NAME, true, true, false, 0, 48),
                METADATA,
                100);

        assertEquals(1, normal.totalMatches());
        assertEquals(1, favorites.totalMatches());
        assertEquals(0, favorites.entries().getFirst().quantity());
    }

    @Test
    void clampsQueryLengthPageSizeAndOffset() {
        PlayerStorageData data = sampleStorage();
        StoragePage page = StorageQueryService.query(
                data,
                new StorageQuery(" ".repeat(500), StorageSortMode.NAME, true, false, false, 999, 999),
                METADATA,
                16);

        assertEquals(96, page.pageSize());
        assertEquals(2, page.offset());
        assertEquals(0, page.entries().size());
    }

    @Test
    void advancedFiltersAndInlineSortAreAppliedServerSide() {
        PlayerStorageData data = sampleStorage();
        data.toggleFavorite(StoredVariantKey.of(new ItemStack(Items.APPLE)));

        StoragePage count = query(data, "count:>5 sort:count order:desc");
        StoragePage exact = query(data, "id:minecraft:stone");
        StoragePage favorite = query(data, "is:favorite");
        StoragePage invalid = query(data, "count:>>5");

        assertEquals(1, count.totalMatches());
        assertEquals(Items.APPLE, count.entries().getFirst().key().prototype().getItem());
        assertEquals(1, exact.totalMatches());
        assertEquals(1, favorite.totalMatches());
        assertEquals(0, invalid.totalMatches());
        assertEquals("invalid search term: count:>>5", invalid.queryError());
    }

    private static StoragePage query(PlayerStorageData data, String query) {
        return StorageQueryService.query(
                data,
                new StorageQuery(query, StorageSortMode.NAME, true, false, false, 0, 48),
                METADATA,
                100);
    }

    private static PlayerStorageData sampleStorage() {
        PlayerStorageData data = new PlayerStorageData();
        data.insert(new ItemStack(Items.STONE, 3));
        data.insert(new ItemStack(Items.APPLE, 12));
        return data;
    }
}
