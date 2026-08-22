package net.axther.simpleplayerstorage.api.internal;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;

public final class StorageApiChangeDispatcher {
    private StorageApiChangeDispatcher() {}

    public static void fire(MinecraftServer server, UUID playerId, long revisionBefore) {
        if (server != null) {
            SimplePlayerStorageApiImpl.findExisting(server)
                    .ifPresent(api -> api.fireChange(playerId, revisionBefore));
        }
    }
}
