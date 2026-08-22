package net.axther.simpleplayerstorage.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.storage.StoragePageEntry;

public final class StoragePageLimiter {
    private static final int MAX_PAGE_VARIANT_BYTES = 900_000;

    private StoragePageLimiter() {}

    public static StoragePage limit(StoragePage page, RegistryAccess registries, int perVariantLimit) {
        int remaining = MAX_PAGE_VARIANT_BYTES;
        List<StoragePageEntry> entries = new ArrayList<>();
        for (StoragePageEntry entry : page.entries()) {
            int size = encodedSize(entry.key().variant(), registries);
            if (size > perVariantLimit || size > remaining) {
                continue;
            }
            remaining -= size;
            entries.add(entry);
        }
        if (entries.size() == page.entries().size()) {
            return page;
        }
        return new StoragePage(
                page.revision(),
                page.tier(),
                page.variantCapacity(),
                page.itemCapacity(),
                page.nextVariantCapacity(),
                page.nextItemCapacity(),
                page.occupiedVariants(),
                page.totalItems(),
                page.overCapacity(),
                page.queryError(),
                page.pickupModeOrdinal(),
                page.depositRuleCount(),
                page.refillRuleCount(),
                page.statistics(),
                page.totalMatches(),
                page.offset(),
                page.pageSize(),
                entries);
    }

    public static int encodedSize(ItemVariant variant, RegistryAccess registries) {
        ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, registries);
            ItemVariant.PACKET_CODEC.encode(buffer, variant);
            return buffer.readableBytes();
        } finally {
            raw.release();
        }
    }
}
