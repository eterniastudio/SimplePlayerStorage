package net.axther.simpleplayerstorage.api;

import java.util.Optional;
import java.util.UUID;
import net.axther.simpleplayerstorage.api.internal.SimplePlayerStorageApiImpl;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/**
 * Entrypoint for authorized server-side integrations. View reads and all transactions must run on the owning
 * Minecraft server thread. This API does not expose a block inventory, automation endpoint, or PersistentState.
 */
@ExperimentalApi
public interface SimplePlayerStorageApi {
    static SimplePlayerStorageApi get(MinecraftServer server) {
        return SimplePlayerStorageApiImpl.get(server);
    }

    Optional<PlayerStorageView> findView(UUID playerId);

    PlayerStorageView getOrCreateView(UUID playerId);

    PlayerStorageTransaction transactions(UUID playerId);

    ListenerRegistration registerChangeListener(StorageChangeListener listener);

    void registerRulePredicate(Identifier id, StorageRulePredicate predicate);

    void registerCompatibilityProvider(StorageCompatibilityProvider provider);
}
