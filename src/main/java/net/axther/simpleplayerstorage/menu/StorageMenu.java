package net.axther.simpleplayerstorage.menu;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.axther.simpleplayerstorage.content.StorageUpgradeItem;
import net.axther.simpleplayerstorage.network.StorageOpenData;
import net.axther.simpleplayerstorage.network.StoragePageResponse;
import net.axther.simpleplayerstorage.network.StorageStatusResponse;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.storage.StorageQuery;
import net.axther.simpleplayerstorage.storage.StorageQueryService;
import net.axther.simpleplayerstorage.storage.StorageSearchMetadata;
import net.axther.simpleplayerstorage.storage.StorageSortMode;
import net.axther.simpleplayerstorage.storage.StorageUpgradeResult;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.network.StorageAction;
import net.axther.simpleplayerstorage.network.OperationDecision;
import net.axther.simpleplayerstorage.network.OperationTracker;
import net.axther.simpleplayerstorage.network.StoragePageLimiter;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.storage.StorageCapacity;
import net.axther.simpleplayerstorage.storage.StorageRejection;
import net.axther.simpleplayerstorage.transaction.StorageEndpoint;
import net.axther.simpleplayerstorage.transaction.StorageTransactionResult;
import net.axther.simpleplayerstorage.transaction.StorageTransactionService;
import net.axther.simpleplayerstorage.transaction.MultiStackExtractionResult;
import net.axther.simpleplayerstorage.transaction.MultiStackExtractionService;
import net.axther.simpleplayerstorage.transaction.BulkSelectionValidator;
import net.axther.simpleplayerstorage.automation.PickupMode;
import net.axther.simpleplayerstorage.crafting.CraftBatchLimiter;
import net.axther.simpleplayerstorage.crafting.CraftBatchMode;
import net.axther.simpleplayerstorage.crafting.CraftDestination;
import net.axther.simpleplayerstorage.network.AutomationRuleAction;
import net.axther.simpleplayerstorage.rules.RuleAction;
import net.axther.simpleplayerstorage.automation.AutomationRuleToggleService;

public final class StorageMenu extends AbstractCraftingMenu {
    public static final int BUTTON_DEPOSIT_MAIN = 0;
    public static final int BUTTON_DEPOSIT_ALL = 1;
    public static final int BUTTON_CLEAR_CRAFTING = 2;
    public static final int BUTTON_APPLY_UPGRADE = 3;

    private static final int RESULT_SLOT = 0;
    private static final int CRAFT_START = 1;
    private static final int CRAFT_END = 10;
    private static final int ARMOR_START = 10;
    private static final int ARMOR_END = 14;
    private static final int PLAYER_START = 14;
    private static final int PLAYER_END = 50;
    private static final int OFFHAND_SLOT = 50;
    private static final int UPGRADE_SLOT = 51;

    private final Player player;
    private final Inventory playerInventory;
    private final SimpleContainer upgradeInventory = new SimpleContainer(1);
    private final long sessionNonce;
    private final PlayerStorageData serverStorage;
    private final PlayerStorageDatabase database;
    private final OperationTracker operationTracker = new OperationTracker(
            ServerConfigManager.get().maximumOperationIdsRetained(),
            ServerConfigManager.get().operationIdExpirationMillis());
    private StoragePage page;
    private StorageQuery query = new StorageQuery("", StorageSortMode.NAME, true, false, true, 0, 48);
    private StorageSearchMetadata searchMetadata;
    private long lastQueryNanos;

    public StorageMenu(int containerId, Inventory inventory, StorageOpenData data) {
        this(containerId, inventory, data.sessionNonce(), data.page(), null, null);
    }

    public StorageMenu(
            int containerId,
            Inventory inventory,
            long sessionNonce,
            StoragePage initialPage,
            PlayerStorageData serverStorage,
            PlayerStorageDatabase database) {
        super(ModMenus.STORAGE, containerId, 3, 3);
        this.player = inventory.player;
        this.playerInventory = inventory;
        this.sessionNonce = sessionNonce;
        this.page = initialPage;
        this.serverStorage = serverStorage;
        this.database = database;

        addSlot(new RefillResultSlot(player, 265, 157));
        addCraftingGridSlots(207, 139);
        addArmorSlots(inventory);
        addStandardInventorySlots(inventory, 28, 139);
        addSlot(new Slot(inventory, Inventory.SLOT_OFFHAND, 8, 211) {
            @Override
            public net.minecraft.resources.Identifier getNoItemIcon() {
                return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
            }
        });
        addSlot(new UpgradeSlot(this, upgradeInventory, 0, 276, 211));

        if (player instanceof ServerPlayer serverPlayer) {
            this.searchMetadata = new ServerStorageSearchMetadata(serverPlayer);
        }
    }

    public static StoragePage initialPage(PlayerStorageData storage, ServerPlayer player) {
        StorageCapacity capacity = ServerConfigManager.get().capacity(storage.tier());
        StorageCapacity nextCapacity = storage.tier().next()
                .map(ServerConfigManager.get()::capacity)
                .orElse(new StorageCapacity(0, 0));
        StoragePage page = StorageQueryService.query(
                storage,
                new StorageQuery("", StorageSortMode.NAME, true, false, true, 0, 48),
                new ServerStorageSearchMetadata(player),
                ServerConfigManager.get().maximumSearchLength(),
                ServerConfigManager.get().maximumQueryComplexity(),
                capacity,
                nextCapacity);
        return StoragePageLimiter.limit(
                page, player.registryAccess(), ServerConfigManager.get().maximumSerializedVariantBytes());
    }

    private void addArmorSlots(Inventory inventory) {
        EquipmentSlot[] slots = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        net.minecraft.resources.Identifier[] icons = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
            InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
            InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS
        };
        for (int index = 0; index < slots.length; index++) {
            addSlot(new ArmorSlot(inventory, player, slots[index], 39 - index, 8, 139 + index * 18, icons[index]));
        }
    }

    public long sessionNonce() {
        return sessionNonce;
    }

    public StoragePage page() {
        return page;
    }

    public StorageQuery query() {
        return query;
    }

    public void updateClientPage(StoragePage newPage) {
        this.page = newPage;
    }

    public boolean validates(int requestedContainerId, long requestedNonce) {
        return containerId == requestedContainerId && sessionNonce == requestedNonce;
    }

    public boolean revisionMatches(long expectedRevision) {
        return serverStorage != null && serverStorage.revision() == expectedRevision;
    }

    public void applyQuery(StorageQuery requestedQuery) {
        if (serverStorage == null || searchMetadata == null) {
            return;
        }
        query = requestedQuery;
        refreshPage();
    }

    public boolean allowQueryNow(long nowNanos) {
        if (nowNanos - lastQueryNanos < 50_000_000L) {
            return false;
        }
        lastQueryNanos = nowNanos;
        return true;
    }

    public boolean performAction(
            ServerPlayer serverPlayer,
            StorageAction action,
            int pageIndex,
            long expectedRevision,
            long operationId) {
        if (!acceptOperation(operationId)
                || action == null
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision) {
            refreshPage();
            return false;
        }
        return switch (action) {
            case DEPOSIT_CURSOR_ALL -> depositCursor(serverPlayer, false);
            case DEPOSIT_CURSOR_ONE -> depositCursor(serverPlayer, true);
            case WITHDRAW_STACK_TO_CURSOR -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.STACK, false);
            case WITHDRAW_HALF_TO_CURSOR -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.HALF, false);
            case WITHDRAW_ONE_TO_CURSOR -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.ONE, false);
            case WITHDRAW_STACK_TO_INVENTORY -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.STACK, true);
            case WITHDRAW_HALF_TO_INVENTORY -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.HALF, true);
            case WITHDRAW_ONE_TO_INVENTORY -> withdraw(serverPlayer, pageIndex, WithdrawalAmount.ONE, true);
            case DEPOSIT_MAIN_INVENTORY -> {
                depositInventory(
                        serverPlayer, ServerConfigManager.get().depositAllIncludesHotbarByDefault());
                yield true;
            }
            case DEPOSIT_MAIN_AND_HOTBAR -> {
                depositInventory(serverPlayer, true);
                yield true;
            }
            case DEPOSIT_ALL_MATCHING_FROM_SLOT -> depositMatching(serverPlayer, pageIndex);
            case APPLY_UPGRADE -> clickMenuButton(serverPlayer, BUTTON_APPLY_UPGRADE);
            case CLEAR_CRAFTING -> clickMenuButton(serverPlayer, BUTTON_CLEAR_CRAFTING);
        };
    }

    public boolean toggleFavorite(
            ServerPlayer serverPlayer, int pageIndex, long expectedRevision, long operationId) {
        if (!ServerConfigManager.get().enableFavorites()) {
            return false;
        }
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision) {
            refreshPage();
            return false;
        }
        Optional<StoredVariantKey> key = pageKey(pageIndex);
        if (key.isEmpty()) {
            refreshPage();
            return false;
        }
        database.mutate(serverPlayer.getUUID(), data -> data.toggleFavorite(key.get()));
        refreshPage();
        return true;
    }

    public boolean acceptOperation(long operationId) {
        return operationTracker.accept(operationId, System.currentTimeMillis()) == OperationDecision.ACCEPTED;
    }

    public long duplicateOperationRejections() {
        return operationTracker.duplicateRejections();
    }

    public boolean setPickupMode(
            ServerPlayer serverPlayer, int modeOrdinal, long expectedRevision, long operationId) {
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision
                || modeOrdinal < 0
                || modeOrdinal >= PickupMode.values().length) {
            refreshPage();
            return false;
        }
        PickupMode mode = PickupMode.values()[modeOrdinal];
        database.mutate(serverPlayer.getUUID(), data -> data.setPickupMode(mode));
        refreshPage();
        sendStatus(
                serverPlayer,
                true,
                "message.simpleplayerstorage.pickup_mode",
                net.minecraft.network.chat.Component.translatable(
                        "pickup_mode.simpleplayerstorage." + mode.serializedName()));
        return true;
    }

    public boolean performExactWithdrawal(
            ServerPlayer serverPlayer,
            int pageIndex,
            long amount,
            boolean toInventory,
            long expectedRevision,
            long operationId) {
        long maximumAction = Math.multiplyExact(
                (long) ServerConfigManager.get().maximumBulkSelectionSize(), 64L);
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision
                || amount <= 0
                || amount > maximumAction) {
            refreshPage();
            return false;
        }
        Optional<StoredVariantKey> optionalKey = pageKey(pageIndex);
        if (optionalKey.isEmpty()) {
            refreshPage();
            return false;
        }
        StoredVariantKey key = optionalKey.get();
        long destinationAcceptance = toInventory
                ? inventorySpaceAll(key.prototype())
                : cursorSpace(key.prototype());
        StorageEndpoint destination = toInventory ? StorageEndpoint.PLAYER_INVENTORY : StorageEndpoint.CURSOR;
        MultiStackExtractionResult result = database.mutate(
                serverPlayer.getUUID(),
                data -> MultiStackExtractionService.extract(
                        data, key, amount, destinationAcceptance, maximumAction, destination));
        if (result.committed() == 0) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.destination_full");
            refreshPage();
            return false;
        }
        if (toInventory) {
            for (ItemStack stack : result.stacks()) {
                ItemStack remainder = stack.copy();
                playerInventory.add(remainder);
                if (!remainder.isEmpty()) {
                    database.mutate(
                            serverPlayer.getUUID(),
                            data -> StorageTransactionService.insert(
                                    data,
                                    remainder,
                                    remainder.getCount(),
                                    capacity(),
                                    StorageEndpoint.PLAYER_INVENTORY,
                                    StorageEndpoint.STORAGE));
                }
            }
            playerInventory.setChanged();
        } else {
            ItemStack extracted = result.stacks().getFirst();
            ItemStack carried = getCarried();
            if (carried.isEmpty()) {
                setCarried(extracted);
            } else {
                carried.grow(extracted.getCount());
                setCarried(carried);
            }
        }
        serverPlayer.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.6F, 1.0F);
        refreshPage();
        sendStatus(
                serverPlayer,
                true,
                "message.simpleplayerstorage.exact_withdrawal",
                result.committed(),
                result.storageRemainder());
        return true;
    }

    public boolean performBulkWithdrawal(
            ServerPlayer serverPlayer,
            List<Integer> requestedIndices,
            long expectedRevision,
            long operationId) {
        int maximumSelection = ServerConfigManager.get().maximumBulkSelectionSize();
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision) {
            refreshPage();
            return false;
        }
        final List<Integer> indices;
        try {
            indices = BulkSelectionValidator.validate(requestedIndices, maximumSelection, page.entries().size());
        } catch (IllegalArgumentException invalidSelection) {
            refreshPage();
            return false;
        }

        long remainingActionLimit = Math.multiplyExact((long) maximumSelection, 64L);
        long moved = 0;
        for (int index : indices) {
            if (remainingActionLimit <= 0) {
                break;
            }
            StoredVariantKey key = page.entries().get(index).key();
            long requested = Math.min(serverStorage.quantityOf(key), remainingActionLimit);
            long acceptance = inventorySpaceAll(key.prototype());
            MultiStackExtractionResult result = database.mutate(
                    serverPlayer.getUUID(),
                    data -> MultiStackExtractionService.extract(
                            data,
                            key,
                            requested,
                            acceptance,
                            requested,
                            StorageEndpoint.PLAYER_INVENTORY));
            for (ItemStack stack : result.stacks()) {
                ItemStack remainder = stack.copy();
                playerInventory.add(remainder);
                if (!remainder.isEmpty()) {
                    database.mutate(
                            serverPlayer.getUUID(),
                            data -> StorageTransactionService.insert(
                                    data,
                                    remainder,
                                    remainder.getCount(),
                                    capacity(),
                                    StorageEndpoint.PLAYER_INVENTORY,
                                    StorageEndpoint.STORAGE));
                }
            }
            moved += result.committed();
            remainingActionLimit -= result.committed();
        }
        playerInventory.setChanged();
        refreshPage();
        if (moved == 0) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.destination_full");
            return false;
        }
        serverPlayer.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.6F, 1.0F);
        sendStatus(serverPlayer, true, "message.simpleplayerstorage.bulk_withdrawal", moved, indices.size());
        return true;
    }

    public boolean performBatchCraft(
            ServerPlayer serverPlayer,
            int modeOrdinal,
            int destinationOrdinal,
            long expectedRevision,
            long operationId) {
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision
                || !ServerConfigManager.get().enableCraftingFromStorage()
                || modeOrdinal < 0
                || modeOrdinal >= CraftBatchMode.values().length
                || destinationOrdinal < 0
                || destinationOrdinal >= CraftDestination.values().length) {
            refreshPage();
            return false;
        }
        CraftBatchMode mode = CraftBatchMode.values()[modeOrdinal];
        CraftDestination destination = CraftDestination.values()[destinationOrdinal];
        ItemStack initialOutput = resultSlots.getItem(0);
        if (initialOutput.isEmpty()) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.crafting_missing");
            return false;
        }
        int craftsPerOutputStack = Math.max(1,
                (initialOutput.getMaxStackSize() + initialOutput.getCount() - 1) / initialOutput.getCount());
        int limit = CraftBatchLimiter.resolve(
                mode,
                craftsPerOutputStack,
                ServerConfigManager.get().batchCraftLimit(),
                ServerConfigManager.get().batchCraftLimit());
        int completed = 0;
        long outputItems = 0;
        for (int iteration = 0; iteration < limit; iteration++) {
            ItemStack output = resultSlots.getItem(0).copy();
            if (output.isEmpty() || !canAcceptCraftOutput(output, destination)) {
                break;
            }
            getResultSlot().onTake(serverPlayer, output.copy());
            routeCraftOutput(serverPlayer, output, destination);
            completed++;
            outputItems += output.getCount();
            database.mutate(serverPlayer.getUUID(), data -> {
                data.recordCraftingOperation();
                return null;
            });
            slotsChanged(craftSlots);
        }
        refreshPage();
        if (completed == 0) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.crafting_destination_full");
            return false;
        }
        sendStatus(serverPlayer, true, "message.simpleplayerstorage.crafting_completed", completed, outputItems);
        return true;
    }

    public boolean toggleAutomationRule(
            ServerPlayer serverPlayer,
            int pageIndex,
            int actionOrdinal,
            long expectedRevision,
            long operationId) {
        if (!acceptOperation(operationId)
                || serverStorage == null
                || database == null
                || serverStorage.revision() != expectedRevision
                || actionOrdinal < 0
                || actionOrdinal >= AutomationRuleAction.values().length) {
            refreshPage();
            return false;
        }
        Optional<StoredVariantKey> selected = pageKey(pageIndex);
        if (selected.isEmpty()) {
            return false;
        }
        StoredVariantKey key = selected.get();
        AutomationRuleAction action = AutomationRuleAction.values()[actionOrdinal];
        boolean changed = database.mutate(serverPlayer.getUUID(), data -> switch (action) {
            case TOGGLE_ALLOW_EXACT -> AutomationRuleToggleService.toggleDeposit(
                    data, key, RuleAction.ALLOW, ServerConfigManager.get().maximumDepositRulesPerPlayer(), operationId);
            case TOGGLE_DENY_EXACT -> AutomationRuleToggleService.toggleDeposit(
                    data, key, RuleAction.DENY, ServerConfigManager.get().maximumDepositRulesPerPlayer(), operationId);
            case TOGGLE_HOTBAR_REFILL -> AutomationRuleToggleService.toggleRefill(
                    data, key, playerInventory.getSelectedSlot(), ServerConfigManager.get().maximumRefillRulesPerPlayer());
        });
        refreshPage();
        if (!changed) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.rule_limit");
            return false;
        }
        sendStatus(serverPlayer, true, switch (action) {
            case TOGGLE_ALLOW_EXACT -> "message.simpleplayerstorage.rule_allow_toggled";
            case TOGGLE_DENY_EXACT -> "message.simpleplayerstorage.rule_deny_toggled";
            case TOGGLE_HOTBAR_REFILL -> "message.simpleplayerstorage.refill_toggled";
        }, key.prototype().getHoverName());
        return true;
    }

    private boolean canAcceptCraftOutput(ItemStack output, CraftDestination destination) {
        return switch (destination) {
            case CURSOR -> cursorSpace(output) >= output.getCount();
            case INVENTORY -> inventorySpaceAll(output) >= output.getCount();
            case STORAGE -> serverStorage.simulateInsert(output, capacity()).inserted() == output.getCount();
        };
    }

    private void routeCraftOutput(ServerPlayer serverPlayer, ItemStack output, CraftDestination destination) {
        switch (destination) {
            case CURSOR -> {
                ItemStack carried = getCarried();
                if (carried.isEmpty()) {
                    setCarried(output);
                } else {
                    carried.grow(output.getCount());
                    setCarried(carried);
                }
            }
            case INVENTORY -> {
                ItemStack remainder = output.copy();
                playerInventory.add(remainder);
                if (!remainder.isEmpty()) {
                    playerInventory.placeItemBackInInventory(remainder);
                }
            }
            case STORAGE -> {
                StorageTransactionResult inserted = database.mutate(
                        serverPlayer.getUUID(),
                        data -> StorageTransactionService.insert(
                                data,
                                output,
                                output.getCount(),
                                capacity(),
                                StorageEndpoint.CRAFTING_GRID,
                                StorageEndpoint.STORAGE));
                if (inserted.committed() < output.getCount()) {
                    ItemStack remainder = output.copyWithCount(Math.toIntExact(output.getCount() - inserted.committed()));
                    playerInventory.placeItemBackInInventory(remainder);
                }
            }
        }
    }

    private boolean depositCursor(ServerPlayer player, boolean oneOnly) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            return false;
        }
        if (!isAllowedSource(player, carried)) {
            return false;
        }
        int requested = oneOnly ? 1 : carried.getCount();
        StorageTransactionResult result = database.mutate(
                player.getUUID(),
                data -> StorageTransactionService.insert(
                        data, carried, requested, capacity(), StorageEndpoint.CURSOR, StorageEndpoint.STORAGE));
        if (result.committed() <= 0) {
            sendCapacityStatus(player, result.failureReason());
            return false;
        }
        carried.shrink(Math.toIntExact(result.committed()));
        setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.6F, 1.0F);
        refreshPage();
        return true;
    }

    private boolean withdraw(
            ServerPlayer player, int pageIndex, WithdrawalAmount amount, boolean directlyToInventory) {
        Optional<StoredVariantKey> optionalKey = pageKey(pageIndex);
        if (optionalKey.isEmpty()) {
            refreshPage();
            return false;
        }
        StoredVariantKey key = optionalKey.get();
        long available = serverStorage.quantityOf(key);
        int stackLimit = key.prototype().getMaxStackSize();
        long desired = switch (amount) {
            case STACK -> stackLimit;
            case HALF -> (Math.min(available, stackLimit) + 1) / 2;
            case ONE -> 1;
        };
        long accepted = directlyToInventory
                ? inventorySpace(key.prototype())
                : cursorSpace(key.prototype());
        if (accepted <= 0) {
            sendStatus(player, false, "message.simpleplayerstorage.destination_full");
            return false;
        }

        StorageEndpoint destination = directlyToInventory ? StorageEndpoint.PLAYER_INVENTORY : StorageEndpoint.CURSOR;
        StorageTransactionResult result = database.mutate(
                player.getUUID(),
                data -> StorageTransactionService.extract(
                        data, key, desired, accepted, StorageEndpoint.STORAGE, destination));
        if (result.committed() <= 0) {
            refreshPage();
            return false;
        }
        ItemStack extracted = key.variant().toStack(Math.toIntExact(result.committed()));
        if (directlyToInventory) {
            boolean inserted = playerInventory.add(extracted);
            if (!inserted || !extracted.isEmpty()) {
                if (!extracted.isEmpty()) {
                    database.mutate(
                            player.getUUID(),
                            data -> StorageTransactionService.insert(
                                    data,
                                    extracted.copy(),
                                    extracted.getCount(),
                                    capacity(),
                                    StorageEndpoint.PLAYER_INVENTORY,
                                    StorageEndpoint.STORAGE));
                }
                refreshPage();
                return false;
            }
        } else {
            ItemStack carried = getCarried();
            if (carried.isEmpty()) {
                setCarried(extracted);
            } else {
                carried.grow(Math.toIntExact(result.committed()));
                setCarried(carried);
            }
        }
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.6F, 1.0F);
        refreshPage();
        return true;
    }

    private long cursorSpace(ItemStack prototype) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            return prototype.getMaxStackSize();
        }
        if (!ItemStack.isSameItemSameComponents(carried, prototype)) {
            return 0;
        }
        return Math.max(0, carried.getMaxStackSize() - carried.getCount());
    }

    private long inventorySpace(ItemStack prototype) {
        long space = 0;
        for (int inventoryIndex = 0; inventoryIndex < 36; inventoryIndex++) {
            ItemStack stack = playerInventory.getItem(inventoryIndex);
            if (stack.isEmpty()) {
                space += prototype.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(stack, prototype)) {
                space += Math.max(0, stack.getMaxStackSize() - stack.getCount());
            }
            if (space >= prototype.getMaxStackSize()) {
                return prototype.getMaxStackSize();
            }
        }
        return space;
    }

    private long inventorySpaceAll(ItemStack prototype) {
        long space = 0;
        for (int inventoryIndex = 0; inventoryIndex < 36; inventoryIndex++) {
            ItemStack stack = playerInventory.getItem(inventoryIndex);
            if (stack.isEmpty()) {
                space += prototype.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(stack, prototype)) {
                space += Math.max(0, stack.getMaxStackSize() - stack.getCount());
            }
        }
        return space;
    }

    private void sendCapacityStatus(ServerPlayer player, StorageRejection rejection) {
        String key = switch (rejection) {
            case VARIANT_CAPACITY -> "message.simpleplayerstorage.variant_full";
            case TOTAL_CAPACITY -> "message.simpleplayerstorage.item_full";
            default -> "message.simpleplayerstorage.rejected";
        };
        sendStatus(player, false, key);
    }

    public void refreshPage() {
        if (!(player instanceof ServerPlayer serverPlayer) || serverStorage == null || searchMetadata == null) {
            return;
        }
        page = StorageQueryService.query(
                serverStorage,
                query,
                searchMetadata,
                ServerConfigManager.get().maximumSearchLength(),
                ServerConfigManager.get().maximumQueryComplexity(),
                capacity(),
                serverStorage.tier().next()
                        .map(ServerConfigManager.get()::capacity)
                        .orElse(new StorageCapacity(0, 0)));
        page = StoragePageLimiter.limit(
                page,
                serverPlayer.registryAccess(),
                ServerConfigManager.get().maximumSerializedVariantBytes());
        ServerPlayNetworking.send(serverPlayer, new StoragePageResponse(containerId, sessionNonce, page));
    }

    public Optional<net.axther.simpleplayerstorage.storage.StoredVariantKey> pageKey(int pageIndex) {
        if (pageIndex < 0 || pageIndex >= page.entries().size()) {
            return Optional.empty();
        }
        return Optional.of(page.entries().get(pageIndex).key());
    }

    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer serverPlayer) || serverStorage == null || database == null) {
            return false;
        }
        return switch (id) {
            case BUTTON_DEPOSIT_MAIN -> {
                depositInventory(
                        serverPlayer, ServerConfigManager.get().depositAllIncludesHotbarByDefault());
                yield true;
            }
            case BUTTON_DEPOSIT_ALL -> {
                depositInventory(serverPlayer, true);
                yield true;
            }
            case BUTTON_CLEAR_CRAFTING -> {
                clearCrafting(serverPlayer);
                yield true;
            }
            case BUTTON_APPLY_UPGRADE -> {
                applyUpgrade(serverPlayer);
                yield true;
            }
            default -> false;
        };
    }

    private void depositInventory(ServerPlayer serverPlayer, boolean includeHotbar) {
        int start = includeHotbar ? 0 : 9;
        PlayerStorageData simulation = serverStorage.copy();
        java.util.Map<Integer, Integer> planned = new java.util.LinkedHashMap<>();
        for (int inventoryIndex = start; inventoryIndex < 36; inventoryIndex++) {
            ItemStack source = playerInventory.getItem(inventoryIndex);
            if (source.isEmpty()) {
                continue;
            }
            if (!isAllowedSource(serverPlayer, source)) {
                continue;
            }
            StorageTransactionResult simulated = StorageTransactionService.insert(
                    simulation,
                    source.copy(),
                    source.getCount(),
                    capacity(),
                    StorageEndpoint.PLAYER_INVENTORY,
                    StorageEndpoint.STORAGE);
            if (simulated.committed() > 0) {
                planned.put(inventoryIndex, Math.toIntExact(simulated.committed()));
            }
        }

        long deposited = 0;
        java.util.Set<StoredVariantKey> variants = new java.util.HashSet<>();
        for (java.util.Map.Entry<Integer, Integer> plan : planned.entrySet()) {
            ItemStack source = playerInventory.getItem(plan.getKey());
            if (source.isEmpty() || source.getCount() < plan.getValue()) {
                continue;
            }
            StorageTransactionResult committed = database.mutate(
                    serverPlayer.getUUID(),
                    data -> StorageTransactionService.insert(
                            data,
                            source,
                            plan.getValue(),
                            capacity(),
                            StorageEndpoint.PLAYER_INVENTORY,
                            StorageEndpoint.STORAGE));
            if (committed.committed() != plan.getValue()) {
                continue;
            }
            variants.add(StoredVariantKey.of(source));
            source.shrink(plan.getValue());
            deposited += plan.getValue();
        }
        playerInventory.setChanged();
        if (deposited > 0) {
            serverPlayer.playSound(SoundEvents.BUNDLE_INSERT, 0.6F, 1.0F);
        }
        refreshPage();
        sendStatus(serverPlayer, deposited > 0, "message.simpleplayerstorage.deposited", deposited, variants.size());
    }

    private boolean depositMatching(ServerPlayer serverPlayer, int menuSlotIndex) {
        if (menuSlotIndex < PLAYER_START || menuSlotIndex >= PLAYER_END) {
            return false;
        }
        ItemStack selected = slots.get(menuSlotIndex).getItem();
        if (selected.isEmpty() || !isAllowedSource(serverPlayer, selected)) {
            return false;
        }
        StoredVariantKey selectedKey = StoredVariantKey.of(selected);
        PlayerStorageData simulation = serverStorage.copy();
        java.util.Map<Integer, Integer> planned = new java.util.LinkedHashMap<>();
        for (int inventoryIndex = 0; inventoryIndex < 36; inventoryIndex++) {
            ItemStack source = playerInventory.getItem(inventoryIndex);
            if (source.isEmpty() || !StoredVariantKey.of(source).equals(selectedKey)) {
                continue;
            }
            StorageTransactionResult simulated = StorageTransactionService.insert(
                    simulation,
                    source.copy(),
                    source.getCount(),
                    capacity(),
                    StorageEndpoint.PLAYER_INVENTORY,
                    StorageEndpoint.STORAGE);
            if (simulated.committed() > 0) {
                planned.put(inventoryIndex, Math.toIntExact(simulated.committed()));
            }
        }
        long deposited = 0;
        for (java.util.Map.Entry<Integer, Integer> plan : planned.entrySet()) {
            ItemStack source = playerInventory.getItem(plan.getKey());
            if (source.isEmpty() || source.getCount() < plan.getValue()) {
                continue;
            }
            StorageTransactionResult committed = database.mutate(
                    serverPlayer.getUUID(),
                    data -> StorageTransactionService.insert(
                            data,
                            source,
                            plan.getValue(),
                            capacity(),
                            StorageEndpoint.PLAYER_INVENTORY,
                            StorageEndpoint.STORAGE));
            if (committed.committed() == plan.getValue()) {
                source.shrink(plan.getValue());
                deposited += plan.getValue();
            }
        }
        playerInventory.setChanged();
        if (deposited > 0) {
            serverPlayer.playSound(SoundEvents.BUNDLE_INSERT, 0.6F, 1.0F);
        }
        refreshPage();
        sendStatus(serverPlayer, deposited > 0, "message.simpleplayerstorage.deposited", deposited, deposited > 0 ? 1 : 0);
        return deposited > 0;
    }

    private void clearCrafting(ServerPlayer serverPlayer) {
        long stored = 0;
        for (int slot = 0; slot < craftSlots.getContainerSize(); slot++) {
            ItemStack stack = craftSlots.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!isAllowedSource(serverPlayer, stack)) {
                playerInventory.placeItemBackInInventory(stack);
                craftSlots.setItem(slot, ItemStack.EMPTY);
                continue;
            }
            StorageTransactionResult result = database.mutate(
                    serverPlayer.getUUID(),
                    data -> StorageTransactionService.insert(
                            data,
                            stack,
                            stack.getCount(),
                            capacity(),
                            StorageEndpoint.CRAFTING_GRID,
                            StorageEndpoint.STORAGE));
            if (result.committed() > 0) {
                stack.shrink(Math.toIntExact(result.committed()));
                stored += result.committed();
            }
            if (!stack.isEmpty()) {
                playerInventory.placeItemBackInInventory(stack);
            }
            craftSlots.setItem(slot, ItemStack.EMPTY);
        }
        slotsChanged(craftSlots);
        refreshPage();
        sendStatus(serverPlayer, true, "message.simpleplayerstorage.crafting_cleared", stored);
    }

    private void applyUpgrade(ServerPlayer serverPlayer) {
        ItemStack stack = upgradeInventory.getItem(0);
        if (!(stack.getItem() instanceof StorageUpgradeItem upgradeItem)) {
            sendStatus(serverPlayer, false, "message.simpleplayerstorage.upgrade_missing");
            return;
        }
        StorageUpgradeResult result = database.mutate(
                serverPlayer.getUUID(), data -> data.upgradeTo(upgradeItem.targetTier()));
        if (result.upgraded()) {
            stack.shrink(1);
            upgradeInventory.setChanged();
            serverPlayer.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.15F);
            refreshPage();
            StorageCapacity upgradedCapacity = ServerConfigManager.get().capacity(result.currentTier());
            sendStatus(
                    serverPlayer,
                    true,
                    "message.simpleplayerstorage.upgrade_success",
                    net.minecraft.network.chat.Component.translatable(
                            "tier.simpleplayerstorage."
                                    + result.currentTier().name().toLowerCase(java.util.Locale.ROOT)),
                    upgradedCapacity.variants(),
                    upgradedCapacity.items());
        } else {
            sendStatus(
                    serverPlayer,
                    false,
                    "message.simpleplayerstorage.upgrade_required",
                    net.minecraft.network.chat.Component.translatable(
                            "tier.simpleplayerstorage."
                                    + result.requiredTarget().name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    private void sendStatus(ServerPlayer player, boolean success, String translationKey, Object... arguments) {
        if (!success) {
            player.playSound(SoundEvents.VILLAGER_NO, 0.5F, 1.25F);
        }
        ServerPlayNetworking.send(
                player,
                new StorageStatusResponse(
                        containerId,
                        sessionNonce,
                        success,
                        net.minecraft.network.chat.Component.translatable(translationKey, arguments)));
    }

    @Override
    public void slotsChanged(Container container) {
        if (!(player.level() instanceof ServerLevel level) || player.isRemoved()) {
            return;
        }
        CraftingInput input = craftSlots.asCraftInput();
        ItemStack output = ItemStack.EMPTY;
        Optional<RecipeHolder<CraftingRecipe>> recipe =
                level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        if (recipe.isPresent()
                && resultSlots.setRecipeUsed((ServerPlayer) player, recipe.get())) {
            ItemStack assembled = recipe.get().value().assemble(input);
            if (assembled.isItemEnabled(level.enabledFeatures())) {
                output = assembled;
            }
        }
        resultSlots.setItem(0, output);
        setRemoteSlot(RESULT_SLOT, output);
        ((ServerPlayer) player)
                .connection
                .send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), RESULT_SLOT, output));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer serverPlayer) {
            clearCrafting(serverPlayer);
            ItemStack upgrade = upgradeInventory.removeItemNoUpdate(0);
            if (!upgrade.isEmpty()) {
                playerInventory.placeItemBackInInventory(upgrade);
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack source = slot.getItem();
        ItemStack original = source.copy();

        if (slotIndex >= PLAYER_START && slotIndex < PLAYER_END && player instanceof ServerPlayer serverPlayer) {
            if (!isAllowedSource(serverPlayer, source)) {
                return ItemStack.EMPTY;
            }
            StorageTransactionResult result = database.mutate(
                    serverPlayer.getUUID(),
                    data -> StorageTransactionService.insert(
                            data,
                            source,
                            source.getCount(),
                            capacity(),
                            StorageEndpoint.PLAYER_SLOT,
                            StorageEndpoint.STORAGE));
            if (result.committed() <= 0) {
                return ItemStack.EMPTY;
            }
            source.shrink(Math.toIntExact(result.committed()));
            slot.setChanged();
            refreshPage();
            return original;
        }

        if (!moveItemStackTo(source, PLAYER_START, PLAYER_END, false)) {
            return ItemStack.EMPTY;
        }
        if (source.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, source);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !player.isRemoved();
    }

    @Override
    public Slot getResultSlot() {
        return slots.get(RESULT_SLOT);
    }

    @Override
    public List<Slot> getInputGridSlots() {
        return slots.subList(CRAFT_START, CRAFT_END);
    }

    @Override
    public RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    @Override
    protected Player owner() {
        return player;
    }

    private StorageCapacity capacity() {
        return ServerConfigManager.get().capacity(serverStorage == null ? page.tier() : serverStorage.tier());
    }

    private boolean isAllowedSource(ServerPlayer player, ItemStack stack) {
        if (!ServerConfigManager.get().allowNestedContainers()
                && (stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS))) {
            sendStatus(player, false, "message.simpleplayerstorage.nested_disabled");
            return false;
        }
        int size = StoragePageLimiter.encodedSize(
                net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(stack), player.registryAccess());
        if (size > ServerConfigManager.get().maximumSerializedVariantBytes()) {
            sendStatus(player, false, "message.simpleplayerstorage.variant_too_large", size);
            return false;
        }
        return true;
    }

    private static final class ServerStorageSearchMetadata implements StorageSearchMetadata {
        private final ServerPlayer player;
        private final java.util.Map<StoredVariantKey, String> names = new java.util.HashMap<>();
        private final java.util.Map<StoredVariantKey, List<String>> tooltips = new java.util.HashMap<>();
        private final java.util.Map<StoredVariantKey, java.util.Set<String>> tags = new java.util.HashMap<>();

        private ServerStorageSearchMetadata(ServerPlayer player) {
            this.player = player;
        }

        @Override
        public String displayName(net.axther.simpleplayerstorage.storage.StoredVariantKey key) {
            return names.computeIfAbsent(key, variant -> variant.prototype().getHoverName().getString());
        }

        @Override
        public List<String> tooltipLines(net.axther.simpleplayerstorage.storage.StoredVariantKey key) {
            return tooltips.computeIfAbsent(
                    key,
                    variant -> variant.prototype().getTooltipLines(
                                    net.minecraft.world.item.Item.TooltipContext.of(player.level()),
                                    player,
                                    net.minecraft.world.item.TooltipFlag.NORMAL)
                            .stream()
                            .map(net.minecraft.network.chat.Component::getString)
                            .toList());
        }

        @Override
        public java.util.Set<String> tags(net.axther.simpleplayerstorage.storage.StoredVariantKey key) {
            return tags.computeIfAbsent(
                    key,
                    variant -> variant.variant().typeHolder().tags()
                            .map(tag -> tag.location().toString())
                            .collect(java.util.stream.Collectors.toUnmodifiableSet()));
        }
    }

    private enum WithdrawalAmount {
        STACK,
        HALF,
        ONE
    }

    private final class RefillResultSlot extends ResultSlot {
        private RefillResultSlot(Player player, int x, int y) {
            super(player, craftSlots, resultSlots, 0, x, y);
        }

        @Override
        public void onTake(Player player, ItemStack crafted) {
            List<StoredVariantKey> consumedVariants = new java.util.ArrayList<>(craftSlots.getContainerSize());
            for (int index = 0; index < craftSlots.getContainerSize(); index++) {
                ItemStack ingredient = craftSlots.getItem(index);
                consumedVariants.add(ingredient.isEmpty() ? null : StoredVariantKey.of(ingredient));
            }
            super.onTake(player, crafted);
            if (!(player instanceof ServerPlayer serverPlayer)
                    || serverStorage == null
                    || database == null
                    || (!ServerConfigManager.get().enableCraftingRefill()
                            && !ServerConfigManager.get().enableCraftingFromStorage())) {
                return;
            }
            for (int index = 0; index < consumedVariants.size(); index++) {
                StoredVariantKey key = consumedVariants.get(index);
                if (key == null || !craftSlots.getItem(index).isEmpty()) {
                    continue;
                }
                boolean filledFromInventory = false;
                for (int inventoryIndex = 0; inventoryIndex < 36; inventoryIndex++) {
                    ItemStack candidate = playerInventory.getItem(inventoryIndex);
                    if (!candidate.isEmpty() && key.equals(StoredVariantKey.of(candidate))) {
                        craftSlots.setItem(index, candidate.copyWithCount(1));
                        candidate.shrink(1);
                        playerInventory.setItem(inventoryIndex, candidate.isEmpty() ? ItemStack.EMPTY : candidate);
                        filledFromInventory = true;
                        break;
                    }
                }
                if (filledFromInventory) {
                    continue;
                }
                StorageTransactionResult refill = database.mutate(
                        serverPlayer.getUUID(),
                        data -> StorageTransactionService.extract(
                                data,
                                key,
                                1,
                                1,
                                StorageEndpoint.STORAGE,
                                StorageEndpoint.CRAFTING_GRID));
                if (refill.committed() == 1) {
                    craftSlots.setItem(index, key.variant().toStack(1));
                }
            }
            playerInventory.setChanged();
            slotsChanged(craftSlots);
            refreshPage();
        }
    }
}
