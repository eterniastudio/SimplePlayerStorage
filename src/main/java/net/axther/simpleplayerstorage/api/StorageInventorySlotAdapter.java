package net.axther.simpleplayerstorage.api;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Optional server integration describing extra player-owned slots; never exposes them as pipe endpoints. */
public interface StorageInventorySlotAdapter {
    List<Integer> supportedSlotIds(ServerPlayer player);
}
