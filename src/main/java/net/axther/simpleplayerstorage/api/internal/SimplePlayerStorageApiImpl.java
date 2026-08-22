package net.axther.simpleplayerstorage.api.internal;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.axther.simpleplayerstorage.api.ListenerRegistration;
import net.axther.simpleplayerstorage.api.PlayerStorageTransaction;
import net.axther.simpleplayerstorage.api.PlayerStorageView;
import net.axther.simpleplayerstorage.api.SimplePlayerStorageApi;
import net.axther.simpleplayerstorage.api.StorageCapacityView;
import net.axther.simpleplayerstorage.api.StorageChangeListener;
import net.axther.simpleplayerstorage.api.StorageCompatibilityProvider;
import net.axther.simpleplayerstorage.api.StorageRulePredicate;
import net.axther.simpleplayerstorage.api.StorageTransferResult;
import net.axther.simpleplayerstorage.api.StorageVariantView;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.transaction.MultiStackExtractionResult;
import net.axther.simpleplayerstorage.transaction.MultiStackExtractionService;
import net.axther.simpleplayerstorage.transaction.StorageEndpoint;
import net.axther.simpleplayerstorage.transaction.StorageTransactionResult;
import net.axther.simpleplayerstorage.transaction.StorageTransactionService;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

public final class SimplePlayerStorageApiImpl implements SimplePlayerStorageApi {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<MinecraftServer, SimplePlayerStorageApiImpl> INSTANCES = new WeakHashMap<>();

    private final MinecraftServer server;
    private final CopyOnWriteArrayList<StorageChangeListener> listeners = new CopyOnWriteArrayList<>();

    private SimplePlayerStorageApiImpl(MinecraftServer server) {
        this.server = server;
    }

    public static synchronized SimplePlayerStorageApi get(MinecraftServer server) {
        return INSTANCES.computeIfAbsent(server, SimplePlayerStorageApiImpl::new);
    }

    static synchronized Optional<SimplePlayerStorageApiImpl> findExisting(MinecraftServer server) {
        return Optional.ofNullable(INSTANCES.get(server));
    }

    @Override
    public Optional<PlayerStorageView> findView(UUID playerId) {
        requireServerThread();
        return database().find(playerId).map(ignored -> new LiveView(playerId));
    }

    @Override
    public PlayerStorageView getOrCreateView(UUID playerId) {
        requireServerThread();
        database().getOrCreate(playerId);
        return new LiveView(playerId);
    }

    @Override
    public PlayerStorageTransaction transactions(UUID playerId) {
        requireServerThread();
        return new Transaction(playerId);
    }

    @Override
    public ListenerRegistration registerChangeListener(StorageChangeListener listener) {
        requireServerThread();
        listeners.add(java.util.Objects.requireNonNull(listener, "listener"));
        return () -> listeners.remove(listener);
    }

    @Override
    public void registerRulePredicate(Identifier id, StorageRulePredicate predicate) {
        requireServerThread();
        StorageExtensionRegistry.registerRulePredicate(id, predicate);
    }

    @Override
    public void registerCompatibilityProvider(StorageCompatibilityProvider provider) {
        requireServerThread();
        StorageExtensionRegistry.registerCompatibilityProvider(provider);
    }

    void fireChange(UUID playerId, long revisionBefore) {
        PlayerStorageView view = new LiveView(playerId);
        for (StorageChangeListener listener : listeners) {
            try {
                listener.onStorageChanged(playerId, revisionBefore, view);
            } catch (RuntimeException exception) {
                LOGGER.error("SimplePlayerStorage API change listener failed for {}", playerId, exception);
            }
        }
    }

    private PlayerStorageDatabase database() {
        return PlayerStorageDatabase.get(server);
    }

    private void requireServerThread() {
        if (!server.isSameThread()) {
            throw new IllegalStateException("SimplePlayerStorage API calls must run on the owning server thread");
        }
    }

    private final class LiveView implements PlayerStorageView {
        private final UUID playerId;

        private LiveView(UUID playerId) {
            this.playerId = playerId;
        }

        private PlayerStorageData data() {
            requireServerThread();
            return database().find(playerId)
                    .orElseThrow(() -> new IllegalStateException("Player storage no longer exists: " + playerId));
        }

        @Override public UUID playerId() { return playerId; }
        @Override public String tierId() { return data().tier().name().toLowerCase(java.util.Locale.ROOT); }
        @Override public int occupiedVariants() { return data().occupiedVariants(); }
        @Override public long totalItems() { return data().totalItems(); }
        @Override public long revision() { return data().revision(); }

        @Override
        public StorageCapacityView capacity() {
            StorageCapacity capacity = ServerConfigManager.get().capacity(data().tier());
            return new StorageCapacityView(capacity.variants(), capacity.items());
        }

        @Override
        public List<StorageVariantView> variants() {
            PlayerStorageData data = data();
            return data.entries().stream()
                    .map(entry -> new StorageVariantView(
                            entry.variant().prototype(),
                            entry.quantity(),
                            data.favorites().contains(entry.variant()),
                            entry.lastInteractedAtEpochMillis()))
                    .toList();
        }
    }

    private final class Transaction implements PlayerStorageTransaction {
        private final UUID playerId;

        private Transaction(UUID playerId) {
            this.playerId = playerId;
        }

        @Override
        public StorageTransferResult simulateInsertion(ItemStack source, long amount) {
            requireServerThread();
            PlayerStorageData copy = database().getOrCreate(playerId).copy();
            long actualRevision = copy.revision();
            StorageTransactionResult result = insertInto(copy, source, amount);
            return insertionResult(result, source, actualRevision, false);
        }

        @Override
        public StorageTransferResult insert(ItemStack source, long amount) {
            requireServerThread();
            StorageTransactionResult result = database().mutate(playerId, data -> insertInto(data, source, amount));
            return insertionResult(result, source, result.revisionAfter(), true);
        }

        @Override
        public StorageTransferResult simulateExtraction(ItemStack variant, long amount) {
            requireServerThread();
            PlayerStorageData copy = database().getOrCreate(playerId).copy();
            long actualRevision = copy.revision();
            MultiStackExtractionResult result = extractFrom(copy, variant, amount);
            return extractionResult(result, actualRevision, false);
        }

        @Override
        public StorageTransferResult extract(ItemStack variant, long amount) {
            requireServerThread();
            MultiStackExtractionResult result = database().mutate(playerId, data -> extractFrom(data, variant, amount));
            return extractionResult(result, result.revisionAfter(), true);
        }

        private StorageTransactionResult insertInto(PlayerStorageData data, ItemStack source, long amount) {
            return StorageTransactionService.insert(
                    data,
                    source.copy(),
                    amount,
                    ServerConfigManager.get().capacity(data.tier()),
                    StorageEndpoint.INTEGRATION,
                    StorageEndpoint.STORAGE);
        }

        private MultiStackExtractionResult extractFrom(PlayerStorageData data, ItemStack variant, long amount) {
            if (variant == null || variant.isEmpty()) {
                throw new IllegalArgumentException("Extraction requires a non-empty variant prototype");
            }
            return MultiStackExtractionService.extract(
                    data,
                    StoredVariantKey.of(variant),
                    amount,
                    amount,
                    amount,
                    StorageEndpoint.INTEGRATION);
        }

        private StorageTransferResult insertionResult(
                StorageTransactionResult result, ItemStack source, long exposedRevisionAfter, boolean committed) {
            List<ItemStack> stacks = result.committed() == 0
                    ? List.of()
                    : List.of(source.copyWithCount(Math.toIntExact(result.committed())));
            return new StorageTransferResult(
                    result.requested(),
                    result.committed(),
                    result.revisionBefore(),
                    committed ? exposedRevisionAfter : result.revisionBefore(),
                    result.failureReason().name().toLowerCase(java.util.Locale.ROOT),
                    stacks);
        }

        private StorageTransferResult extractionResult(
                MultiStackExtractionResult result, long exposedRevisionAfter, boolean committed) {
            return new StorageTransferResult(
                    result.requested(),
                    result.committed(),
                    result.revisionBefore(),
                    committed ? exposedRevisionAfter : result.revisionBefore(),
                    result.failureReason().name().toLowerCase(java.util.Locale.ROOT),
                    new ArrayList<>(result.stacks()));
        }
    }
}
