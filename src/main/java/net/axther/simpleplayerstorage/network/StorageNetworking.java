package net.axther.simpleplayerstorage.network;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.axther.simpleplayerstorage.automation.PickupBypassState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.axther.simpleplayerstorage.menu.StorageMenu;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

public final class StorageNetworking {
    private static final Logger LOGGER = LogUtils.getLogger();

    private StorageNetworking() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(OpenStorageRequest.TYPE, OpenStorageRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StorageQueryRequest.TYPE, StorageQueryRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StorageActionRequest.TYPE, StorageActionRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(FavoriteToggleRequest.TYPE, FavoriteToggleRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PickupModeRequest.TYPE, PickupModeRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ExactWithdrawalRequest.TYPE, ExactWithdrawalRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BulkWithdrawalRequest.TYPE, BulkWithdrawalRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CraftBatchRequest.TYPE, CraftBatchRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AutomationRuleRequest.TYPE, AutomationRuleRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PickupBypassRequest.TYPE, PickupBypassRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(StoragePageResponse.TYPE, StoragePageResponse.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(StorageStatusResponse.TYPE, StorageStatusResponse.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(OpenStorageRequest.TYPE, (request, context) -> {
            boolean allowed = request.vanillaInventoryReplacement()
                    ? ServerConfigManager.get().allowVanillaInventoryReplacement()
                    : ServerConfigManager.get().allowStorageKeybind();
            if (allowed) {
                open(context.player());
            } else {
                logRejected(context.player(), "storage opening is disabled by server configuration");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(StorageQueryRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (!(validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu)) {
                logRejected(player, "query for an invalid storage session");
            } else if (!menu.revisionMatches(request.expectedRevision())) {
                logRejected(player, "query with a stale storage revision");
                menu.refreshPage();
            } else if (menu.allowQueryNow(System.nanoTime())) {
                menu.applyQuery(request.toQuery());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(StorageActionRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.performAction(
                        player,
                        request.action(),
                        request.pageIndex(),
                        request.expectedRevision(),
                        request.operationId())) {
                    logRejected(player, "invalid, stale, or inapplicable storage action");
                }
            } else {
                logRejected(player, "action for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(FavoriteToggleRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.toggleFavorite(
                        player, request.pageIndex(), request.expectedRevision(), request.operationId())) {
                    logRejected(player, "invalid or stale favorite action");
                }
            } else {
                logRejected(player, "favorite action for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(PickupModeRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.setPickupMode(player, request.modeOrdinal(), request.expectedRevision(), request.operationId())) {
                    logRejected(player, "invalid, duplicate, or stale pickup-mode action");
                }
            } else {
                logRejected(player, "pickup-mode action for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ExactWithdrawalRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.performExactWithdrawal(
                        player,
                        request.pageIndex(),
                        request.amount(),
                        request.toInventory(),
                        request.expectedRevision(),
                        request.operationId())) {
                    logRejected(player, "invalid, duplicate, stale, or inapplicable exact withdrawal");
                }
            } else {
                logRejected(player, "exact withdrawal for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(BulkWithdrawalRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.performBulkWithdrawal(
                        player, request.pageIndices(), request.expectedRevision(), request.operationId())) {
                    logRejected(player, "invalid, duplicate, stale, or inapplicable bulk withdrawal");
                }
            } else {
                logRejected(player, "bulk withdrawal for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(CraftBatchRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.performBatchCraft(
                        player,
                        request.modeOrdinal(),
                        request.destinationOrdinal(),
                        request.expectedRevision(),
                        request.operationId())) {
                    logRejected(player, "invalid, duplicate, stale, or inapplicable batch craft");
                }
            } else {
                logRejected(player, "batch craft for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(AutomationRuleRequest.TYPE, (request, context) -> {
            ServerPlayer player = context.player();
            if (validatedMenu(player, request.containerId(), request.sessionNonce()) instanceof StorageMenu menu) {
                if (!menu.toggleAutomationRule(
                        player,
                        request.pageIndex(),
                        request.actionOrdinal(),
                        request.expectedRevision(),
                        request.operationId())) {
                    logRejected(player, "invalid, duplicate, stale, or over-limit automation rule toggle");
                }
            } else {
                logRejected(player, "automation rule toggle for an invalid storage session");
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(PickupBypassRequest.TYPE, (request, context) -> {
            if (!PickupBypassState.update(context.player().getUUID(), request.sequence(), request.held())) {
                logRejected(context.player(), "stale or invalid pickup-bypass state");
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> PickupBypassState.clear(handler.getPlayer().getUUID()));
    }

    private static StorageMenu validatedMenu(ServerPlayer player, int containerId, long sessionNonce) {
        if (player.containerMenu instanceof StorageMenu menu && menu.validates(containerId, sessionNonce)) {
            return menu;
        }
        return null;
    }

    private static void logRejected(ServerPlayer player, String reason) {
        if (ServerConfigManager.get().logRejectedPackets()) {
            LOGGER.warn(
                    "Rejected SimplePlayerStorage packet from {} ({}): {}",
                    player.getScoreboardName(),
                    player.getUUID(),
                    reason);
        }
    }

    private static void open(ServerPlayer player) {
        if (player.isRemoved() || player.hasDisconnected()) {
            return;
        }
        if (player.containerMenu instanceof StorageMenu) {
            return;
        }
        PlayerStorageDatabase database = PlayerStorageDatabase.get(player.level().getServer());
        PlayerStorageData storage = database.getOrCreate(player.getUUID());
        long nonce = ThreadLocalRandom.current().nextLong();
        StoragePage page = StorageMenu.initialPage(storage, player);
        player.openMenu(new ExtendedMenuProvider<StorageOpenData>() {
            @Override
            public StorageOpenData getScreenOpeningData(ServerPlayer openingPlayer) {
                return new StorageOpenData(nonce, page);
            }

            @Override
            public Component getDisplayName() {
                return Component.translatable("screen.simpleplayerstorage.title");
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player owner) {
                return new StorageMenu(containerId, inventory, nonce, page, storage, database);
            }
        });
    }
}
