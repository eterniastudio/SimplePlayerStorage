package net.axther.simpleplayerstorage.backup;

import com.mojang.logging.LogUtils;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** Snapshots at most one player per tick and performs compressed file I/O on a dedicated virtual thread. */
public final class PeriodicBackupManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<MinecraftServer, State> STATES = new WeakHashMap<>();

    private PeriodicBackupManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(PeriodicBackupManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            State state;
            synchronized (STATES) {
                state = STATES.remove(server);
            }
            if (state != null) {
                state.executor.shutdown();
            }
        });
    }

    private static void tick(MinecraftServer server) {
        State state;
        synchronized (STATES) {
            state = STATES.computeIfAbsent(server, ignored -> new State());
        }
        long interval = PeriodicBackupSchedule.intervalTicks(ServerConfigManager.get().backupIntervalMinutes());
        if (!ServerConfigManager.get().enableBackups() || interval == 0) {
            state.pending.clear();
            state.nextDueTick = 0;
            return;
        }
        long tick = server.getTickCount();
        if (state.nextDueTick == 0) {
            state.nextDueTick = tick + interval;
        }
        if (PeriodicBackupSchedule.due(tick, state.nextDueTick) && state.pending.isEmpty()) {
            state.pending.addAll(PlayerStorageDatabase.get(server).playerIds());
            state.nextDueTick = tick + interval;
        }
        UUID playerId = state.pending.pollFirst();
        if (playerId == null) {
            return;
        }
        if (state.inFlight.get() >= 2) {
            state.pending.addFirst(playerId);
            return;
        }
        PlayerStorageData snapshot = PlayerStorageDatabase.get(server).find(playerId)
                .map(PlayerStorageData::copy)
                .orElse(null);
        if (snapshot == null) {
            return;
        }
        var online = server.getPlayerList().getPlayer(playerId);
        String playerName = online == null ? playerId.toString() : online.getScoreboardName();
        StorageBackupService service = new StorageBackupService(
                server.getWorldPath(LevelResource.ROOT),
                server.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                ServerConfigManager.get().backupRetentionCount());
        state.inFlight.incrementAndGet();
        state.executor.execute(() -> {
            try {
                service.create(playerId, playerName, snapshot, BackupReason.PERIODIC, Instant.now());
            } catch (Exception exception) {
                LOGGER.error("Periodic SimplePlayerStorage backup failed for {}", playerId, exception);
            } finally {
                state.inFlight.decrementAndGet();
            }
        });
    }

    private static final class State {
        private final ArrayDeque<UUID> pending = new ArrayDeque<>();
        private final ExecutorService executor = Executors.newSingleThreadExecutor(
                Thread.ofVirtual().name("simpleplayerstorage-backup-", 0).factory());
        private final AtomicInteger inFlight = new AtomicInteger();
        private long nextDueTick;
    }
}
