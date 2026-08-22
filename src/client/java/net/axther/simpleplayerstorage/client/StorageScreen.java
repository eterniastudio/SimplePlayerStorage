package net.axther.simpleplayerstorage.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.axther.simpleplayerstorage.menu.StorageMenu;
import net.axther.simpleplayerstorage.network.FavoriteToggleRequest;
import net.axther.simpleplayerstorage.network.ExactWithdrawalRequest;
import net.axther.simpleplayerstorage.network.BulkWithdrawalRequest;
import net.axther.simpleplayerstorage.network.CraftBatchRequest;
import net.axther.simpleplayerstorage.crafting.CraftBatchMode;
import net.axther.simpleplayerstorage.crafting.CraftDestination;
import net.axther.simpleplayerstorage.network.AutomationRuleAction;
import net.axther.simpleplayerstorage.network.AutomationRuleRequest;
import net.axther.simpleplayerstorage.network.StorageAction;
import net.axther.simpleplayerstorage.network.StorageActionRequest;
import net.axther.simpleplayerstorage.network.StorageQueryRequest;
import net.axther.simpleplayerstorage.network.PickupModeRequest;
import net.axther.simpleplayerstorage.automation.PickupMode;
import net.axther.simpleplayerstorage.storage.CompactCountFormatter;
import net.axther.simpleplayerstorage.storage.StoragePage;
import net.axther.simpleplayerstorage.storage.StoragePageEntry;
import net.axther.simpleplayerstorage.storage.StorageSortMode;

public final class StorageScreen extends AbstractContainerScreen<StorageMenu> {
    private static final int GRID_X = 28;
    private static final int GRID_Y = 34;
    private static final int COLUMNS = 12;
    private static final int CELL = 18;
    private static String rememberedSearch = "";

    private EditBox searchBox;
    private Button sortButton;
    private Button directionButton;
    private Button applyButton;
    private final List<Button> optionButtons = new ArrayList<>();
    private final List<Button> exactButtons = new ArrayList<>();
    private final java.util.Map<net.axther.simpleplayerstorage.storage.StoredVariantKey, ItemStack> prototypes =
            new java.util.HashMap<>();
    private StorageSortMode sortMode = ClientConfigManager.get().sortMode();
    private boolean ascending = ClientConfigManager.get().sortAscending();
    private boolean favoritesOnly;
    private boolean prioritizeFavorites = ClientConfigManager.get().favoritePrioritization();
    private int visibleRows = ClientConfigManager.get().defaultVisibleRows();
    private int queryDebounceTicks = -1;
    private Component statusMessage = Component.empty();
    private int statusTicks;
    private boolean optionsOpen;
    private boolean helpOpen;
    private boolean statisticsOpen;
    private boolean draggingScrollbar;
    private long nextOperationId = 1;
    private EditBox exactAmountBox;
    private int exactPageIndex = -1;
    private long exactAvailable;
    private boolean exactToInventory = true;
    private Button exactDestinationButton;
    private final Set<Integer> selectedPageIndices = new LinkedHashSet<>();
    private Button withdrawSelectedButton;
    private Button clearSelectionButton;
    private CraftDestination craftDestination = CraftDestination.INVENTORY;
    private Button craftDestinationButton;

    public StorageScreen(StorageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 304, 238);
        titleLabelX = 8;
        titleLabelY = 7;
        inventoryLabelX = 28;
        inventoryLabelY = 128;
    }

    @Override
    protected void init() {
        super.init();
        searchBox = new EditBox(
                font,
                leftPos + GRID_X,
                topPos + 112,
                176,
                16,
                Component.translatable("screen.simpleplayerstorage.search"));
        searchBox.setMaxLength(256);
        searchBox.setHint(Component.translatable("screen.simpleplayerstorage.search"));
        searchBox.setValue(ClientConfigManager.get().rememberSearch() ? rememberedSearch : "");
        searchBox.setResponder(value -> {
            rememberedSearch = value;
            queryDebounceTicks = 4;
        });
        addRenderableWidget(searchBox);
        if (ClientConfigManager.get().searchAutofocus()) {
            setInitialFocus(searchBox);
        }

        addControlButton(8, 34, "−", "screen.simpleplayerstorage.rows_decrease", input -> {
            visibleRows = Math.max(2, visibleRows - 1);
            ClientConfigManager.update(config -> config.withVisibleRows(visibleRows));
            sendQuery(0);
        });
        addControlButton(8, 52, "+", "screen.simpleplayerstorage.rows_increase", input -> {
            visibleRows = Math.min(4, visibleRows + 1);
            ClientConfigManager.update(config -> config.withVisibleRows(visibleRows));
            sendQuery(0);
        });
        sortButton = addControlButton(8, 70, "S", "screen.simpleplayerstorage.sort.name", input -> {
            sortMode = StorageSortMode.values()[(sortMode.ordinal() + 1) % StorageSortMode.values().length];
            ClientConfigManager.update(config -> config.withSort(sortMode, ascending));
            updateSortTooltip();
            sendQuery(0);
        });
        directionButton = addControlButton(8, 88, "↕", "screen.simpleplayerstorage.sort.ascending", input -> {
            ascending = !ascending;
            ClientConfigManager.update(config -> config.withSort(sortMode, ascending));
            updateSortTooltip();
            sendQuery(0);
        });
        addControlButton(8, 106, "★", "screen.simpleplayerstorage.favorites_only", input -> {
            favoritesOnly = !favoritesOnly;
            sendQuery(0);
        });
        addControlButton(8, 122, "⚙", "screen.simpleplayerstorage.options", input -> toggleOptions());

        createOptionButtons();
        createExactWithdrawalWidgets();
        createCraftingControls();

        Button deposit = Button.builder(Component.translatable("screen.simpleplayerstorage.deposit_inventory"), input -> {
                    sendMenuAction(
                            minecraft.options.keyShift.isDown()
                                    ? StorageAction.DEPOSIT_MAIN_AND_HOTBAR
                                    : StorageAction.DEPOSIT_MAIN_INVENTORY,
                            -1);
                })
                .bounds(leftPos + 112, topPos + 211, 92, 18)
                .build();
        deposit.setTooltip(Tooltip.create(Component.translatable("tooltip.simpleplayerstorage.deposit_inventory")));
        addRenderableWidget(deposit);

        withdrawSelectedButton = Button.builder(Component.empty(), input -> withdrawSelected())
                .bounds(leftPos + 28, topPos + 211, 62, 18)
                .build();
        addRenderableWidget(withdrawSelectedButton);
        clearSelectionButton = Button.builder(Component.literal("×"), input -> {
                    selectedPageIndices.clear();
                    updateSelectionButtons();
                })
                .bounds(leftPos + 92, topPos + 211, 18, 18)
                .build();
        clearSelectionButton.setTooltip(Tooltip.create(Component.translatable("screen.simpleplayerstorage.clear_selection")));
        addRenderableWidget(clearSelectionButton);
        updateSelectionButtons();

        addRenderableWidget(Button.builder(Component.translatable("screen.simpleplayerstorage.clear_crafting"), input -> {
                    sendMenuAction(StorageAction.CLEAR_CRAFTING, -1);
                })
                .bounds(leftPos + 206, topPos + 193, 66, 18)
                .build());
        applyButton = Button.builder(Component.translatable("screen.simpleplayerstorage.apply_upgrade"), input -> {
                    sendMenuAction(StorageAction.APPLY_UPGRADE, -1);
                })
                .bounds(leftPos + 240, topPos + 211, 34, 18)
                .build();
        addRenderableWidget(applyButton);
        updateSortTooltip();
        updateUpgradeState();
        queryDebounceTicks = 1;
    }

    private void createExactWithdrawalWidgets() {
        exactAmountBox = new EditBox(
                font,
                leftPos + GRID_X + 8,
                topPos + GRID_Y + 22,
                70,
                18,
                Component.translatable("screen.simpleplayerstorage.exact_amount"));
        exactAmountBox.setMaxLength(19);
        exactAmountBox.visible = false;
        addRenderableWidget(exactAmountBox);

        addExactButton(82, 22, 24, "1", () -> setExactAmount(1));
        addExactButton(108, 22, 28, "16", () -> setExactAmount(16));
        addExactButton(138, 22, 28, "32", () -> setExactAmount(32));
        addExactButton(168, 22, 28, "64", () -> setExactAmount(64));
        addExactButton(198, 22, 18, "−", () -> adjustExactAmount(-1));
        addExactButton(218, 22, 18, "+", () -> adjustExactAmount(1));
        addExactButton(8, 44, 70, "Max stack", this::setExactMaxStack);
        addExactButton(80, 44, 56, "All", () -> setExactAmount(exactAvailable));
        exactDestinationButton = addExactButton(138, 44, 98, "", () -> {
            exactToInventory = !exactToInventory;
            updateExactDestinationLabel();
        });
        addExactButton(38, 67, 76, "Withdraw", this::submitExactWithdrawal);
        addExactButton(118, 67, 60, "Cancel", this::closeExactWithdrawal);
    }

    private void createCraftingControls() {
        addCraftButton(206, "1", CraftBatchMode.ONE, "screen.simpleplayerstorage.craft_one");
        addCraftButton(224, "S", CraftBatchMode.STACK, "screen.simpleplayerstorage.craft_stack");
        addCraftButton(242, "M", CraftBatchMode.MAXIMUM, "screen.simpleplayerstorage.craft_maximum");
        craftDestinationButton = Button.builder(Component.empty(), ignored -> {
                    craftDestination = CraftDestination.values()[
                            (craftDestination.ordinal() + 1) % CraftDestination.values().length];
                    updateCraftDestination();
                })
                .bounds(leftPos + 260, topPos + 112, 36, 16)
                .build();
        addRenderableWidget(craftDestinationButton);
        updateCraftDestination();
    }

    private void addCraftButton(int x, String label, CraftBatchMode mode, String tooltipKey) {
        Button button = Button.builder(Component.literal(label), ignored -> sendBatchCraft(mode))
                .bounds(leftPos + x, topPos + 112, 16, 16)
                .build();
        button.setTooltip(Tooltip.create(Component.translatable(tooltipKey)));
        addRenderableWidget(button);
    }

    private void updateCraftDestination() {
        craftDestinationButton.setMessage(Component.translatable(
                "screen.simpleplayerstorage.craft_destination_short."
                        + craftDestination.name().toLowerCase(java.util.Locale.ROOT)));
        craftDestinationButton.setTooltip(Tooltip.create(Component.translatable(
                "screen.simpleplayerstorage.craft_destination."
                        + craftDestination.name().toLowerCase(java.util.Locale.ROOT))));
    }

    private void sendBatchCraft(CraftBatchMode mode) {
        if (ClientPlayNetworking.canSend(CraftBatchRequest.TYPE)) {
            ClientPlayNetworking.send(new CraftBatchRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    nextOperationId(),
                    mode.ordinal(),
                    craftDestination.ordinal()));
        }
    }

    private Button addExactButton(int x, int y, int width, String label, Runnable action) {
        Button button = Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(leftPos + GRID_X + x, topPos + GRID_Y + y, width, 18)
                .build();
        button.visible = false;
        exactButtons.add(addRenderableWidget(button));
        return button;
    }

    private void openExactWithdrawal(int pageIndex) {
        StoragePageEntry entry = menu.page().entries().get(pageIndex);
        exactPageIndex = pageIndex;
        exactAvailable = entry.quantity();
        exactToInventory = true;
        setExactAmount(Math.min(entry.quantity(), entry.key().prototype().getMaxStackSize()));
        exactAmountBox.visible = true;
        exactButtons.forEach(button -> button.visible = true);
        updateExactDestinationLabel();
        exactAmountBox.setFocused(true);
        setFocused(exactAmountBox);
    }

    private void closeExactWithdrawal() {
        exactPageIndex = -1;
        exactAvailable = 0;
        exactAmountBox.visible = false;
        exactButtons.forEach(button -> button.visible = false);
        exactAmountBox.setFocused(false);
        setFocused(null);
    }

    private void setExactMaxStack() {
        if (exactPageIndex >= 0 && exactPageIndex < menu.page().entries().size()) {
            setExactAmount(menu.page().entries().get(exactPageIndex).key().prototype().getMaxStackSize());
        }
    }

    private void setExactAmount(long amount) {
        exactAmountBox.setValue(Long.toString(Math.max(1, Math.min(amount, exactAvailable))));
    }

    private void adjustExactAmount(long delta) {
        try {
            setExactAmount(Math.addExact(Long.parseLong(exactAmountBox.getValue()), delta));
        } catch (ArithmeticException | NumberFormatException ignored) {
            setExactAmount(1);
        }
    }

    private void updateExactDestinationLabel() {
        exactDestinationButton.setMessage(Component.translatable(exactToInventory
                ? "screen.simpleplayerstorage.destination_inventory"
                : "screen.simpleplayerstorage.destination_cursor"));
    }

    private void submitExactWithdrawal() {
        try {
            long amount = Long.parseLong(exactAmountBox.getValue());
            if (amount <= 0 || amount > exactAvailable || !ClientPlayNetworking.canSend(ExactWithdrawalRequest.TYPE)) {
                return;
            }
            ClientPlayNetworking.send(new ExactWithdrawalRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    nextOperationId(),
                    exactPageIndex,
                    amount,
                    exactToInventory));
            closeExactWithdrawal();
        } catch (NumberFormatException ignored) {
            exactAmountBox.setValue("");
        }
    }

    private void withdrawSelected() {
        if (selectedPageIndices.isEmpty() || !ClientPlayNetworking.canSend(BulkWithdrawalRequest.TYPE)) {
            return;
        }
        ClientPlayNetworking.send(new BulkWithdrawalRequest(
                menu.containerId,
                menu.sessionNonce(),
                menu.page().revision(),
                nextOperationId(),
                List.copyOf(selectedPageIndices)));
        selectedPageIndices.clear();
        updateSelectionButtons();
    }

    private void updateSelectionButtons() {
        if (withdrawSelectedButton == null || clearSelectionButton == null) {
            return;
        }
        int count = selectedPageIndices.size();
        withdrawSelectedButton.setMessage(Component.translatable("screen.simpleplayerstorage.withdraw_selected", count));
        withdrawSelectedButton.active = count > 0;
        clearSelectionButton.active = count > 0;
    }

    private void createOptionButtons() {
        for (int index = 0; index < 8; index++) {
            final int option = index;
            Button button = Button.builder(Component.empty(), input -> toggleClientOption(option))
                    .bounds(leftPos + GRID_X, topPos + GRID_Y + 1 + index * 15, COLUMNS * CELL, 14)
                    .build();
            button.visible = false;
            optionButtons.add(addRenderableWidget(button));
        }
        updateOptionLabels();
    }

    private void toggleOptions() {
        helpOpen = false;
        statisticsOpen = false;
        optionsOpen = !optionsOpen;
        optionButtons.forEach(button -> button.visible = optionsOpen);
    }

    private void toggleClientOption(int option) {
        if (option == 6 || option == 7) {
            optionsOpen = false;
            optionButtons.forEach(button -> button.visible = false);
            helpOpen = option == 6;
            statisticsOpen = option == 7;
            return;
        }
        if (option == 5) {
            int nextMode = (menu.page().pickupModeOrdinal() + 1) % PickupMode.values().length;
            if (ClientPlayNetworking.canSend(PickupModeRequest.TYPE)) {
                ClientPlayNetworking.send(new PickupModeRequest(
                        menu.containerId,
                        menu.sessionNonce(),
                        menu.page().revision(),
                        nextOperationId(),
                        nextMode));
            }
            return;
        }
        ClientConfig current = ClientConfigManager.get();
        ClientConfigManager.update(config -> switch (option) {
            case 0 -> config.withOptions(
                    !current.replaceVanillaInventory(),
                    current.rememberSearch(),
                    current.compactCountDisplay(),
                    current.favoritePrioritization(),
                    current.searchAutofocus());
            case 1 -> config.withOptions(
                    current.replaceVanillaInventory(),
                    !current.rememberSearch(),
                    current.compactCountDisplay(),
                    current.favoritePrioritization(),
                    current.searchAutofocus());
            case 2 -> config.withOptions(
                    current.replaceVanillaInventory(),
                    current.rememberSearch(),
                    !current.compactCountDisplay(),
                    current.favoritePrioritization(),
                    current.searchAutofocus());
            case 3 -> config.withOptions(
                    current.replaceVanillaInventory(),
                    current.rememberSearch(),
                    current.compactCountDisplay(),
                    !current.favoritePrioritization(),
                    current.searchAutofocus());
            case 4 -> config.withOptions(
                    current.replaceVanillaInventory(),
                    current.rememberSearch(),
                    current.compactCountDisplay(),
                    current.favoritePrioritization(),
                    !current.searchAutofocus());
            default -> config;
        });
        prioritizeFavorites = ClientConfigManager.get().favoritePrioritization();
        updateOptionLabels();
        sendQuery(0);
    }

    private void updateOptionLabels() {
        if (optionButtons.size() != 8) {
            return;
        }
        ClientConfig config = ClientConfigManager.get();
        optionButtons.get(0).setMessage(optionLabel("replace_inventory", config.replaceVanillaInventory()));
        optionButtons.get(1).setMessage(optionLabel("remember_search", config.rememberSearch()));
        optionButtons.get(2).setMessage(optionLabel("compact_counts", config.compactCountDisplay()));
        optionButtons.get(3).setMessage(optionLabel("favorite_priority", config.favoritePrioritization()));
        optionButtons.get(4).setMessage(optionLabel("search_autofocus", config.searchAutofocus()));
        PickupMode mode = PickupMode.values()[Math.clamp(
                menu.page().pickupModeOrdinal(), 0, PickupMode.values().length - 1)];
        optionButtons.get(5).setMessage(Component.translatable(
                "option.simpleplayerstorage.pickup_mode",
                Component.translatable("pickup_mode.simpleplayerstorage." + mode.serializedName())));
        optionButtons.get(6).setMessage(Component.translatable("screen.simpleplayerstorage.help"));
        optionButtons.get(7).setMessage(Component.translatable("screen.simpleplayerstorage.statistics"));
    }

    private Component optionLabel(String option, boolean enabled) {
        return Component.translatable(
                "option.simpleplayerstorage." + option,
                Component.translatable(enabled
                        ? "option.simpleplayerstorage.on"
                        : "option.simpleplayerstorage.off"));
    }

    private Button addControlButton(
            int x,
            int y,
            String label,
            String tooltipKey,
            Button.OnPress onPress) {
        Button button = Button.builder(Component.literal(label), onPress)
                .bounds(leftPos + x, topPos + y, 16, 16)
                .build();
        button.setTooltip(Tooltip.create(Component.translatable(tooltipKey)));
        return addRenderableWidget(button);
    }

    private void updateSortTooltip() {
        if (sortButton == null) {
            return;
        }
        String modeKey = "screen.simpleplayerstorage.sort." + sortMode.name().toLowerCase(java.util.Locale.ROOT);
        String directionKey = ascending
                ? "screen.simpleplayerstorage.sort.ascending"
                : "screen.simpleplayerstorage.sort.descending";
        sortButton.setTooltip(Tooltip.create(Component.translatable(
                "tooltip.simpleplayerstorage.sort",
                Component.translatable(modeKey),
                Component.translatable(directionKey))));
        if (directionButton != null) {
            directionButton.setTooltip(Tooltip.create(Component.translatable(directionKey)));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (queryDebounceTicks >= 0 && --queryDebounceTicks == 0) {
            sendQuery(0);
            queryDebounceTicks = -1;
        }
        if (statusTicks > 0) {
            statusTicks--;
        }
    }

    public void acceptPage(StoragePage page) {
        menu.updateClientPage(page);
        updateOptionLabels();
        if (searchBox != null && !page.queryError().isEmpty()) {
            searchBox.setTooltip(Tooltip.create(Component.literal(page.queryError())));
        }
        updateUpgradeState();
    }

    public void acceptStatus(Component message) {
        statusMessage = message;
        statusTicks = 80;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        extractBackground(graphics, mouseX, mouseY, delta);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        extractVirtualGrid(graphics, mouseX, mouseY);
        extractCapacity(graphics);
        extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF1D1D21);
        graphics.fill(leftPos + 3, topPos + 3, leftPos + imageWidth - 3, topPos + imageHeight - 3, 0xFFC6C6C6);
        graphics.fill(leftPos + 5, topPos + 5, leftPos + imageWidth - 5, topPos + imageHeight - 5, 0xFF8B8B8B);
        graphics.fill(leftPos + 6, topPos + 6, leftPos + imageWidth - 6, topPos + imageHeight - 6, 0xFFC6C6C6);

        for (int row = 0; row < visibleRows; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int x = leftPos + GRID_X + column * CELL;
                int y = topPos + GRID_Y + row * CELL;
                graphics.fill(x, y, x + 18, y + 18, 0xFF373737);
                graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
            }
        }
        graphics.fill(leftPos + 248, topPos + GRID_Y, leftPos + 254, topPos + GRID_Y + visibleRows * CELL, 0xFF4A4A4A);
        int track = visibleRows * CELL;
        int total = Math.max(1, menu.page().totalMatches());
        int thumbHeight = Math.max(8, track * Math.min(menu.page().pageSize(), total) / total);
        int maxOffset = Math.max(1, total - menu.page().pageSize());
        int thumbY = (track - thumbHeight) * menu.page().offset() / maxOffset;
        graphics.fill(
                leftPos + 249,
                topPos + GRID_Y + thumbY,
                leftPos + 253,
                topPos + GRID_Y + thumbY + thumbHeight,
                0xFFE0E0E0);
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.fill(x, y, x + 18, y + 18, 0xFF373737);
            graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
        }
        if (optionsOpen) {
            graphics.fill(
                    leftPos + GRID_X,
                    topPos + GRID_Y,
                    leftPos + GRID_X + COLUMNS * CELL,
                    topPos + GRID_Y + 122,
                    0xEE2B2B2F);
        }
        if (helpOpen) {
            extractHelpPanel(graphics);
        }
        if (statisticsOpen) {
            extractStatisticsPanel(graphics);
        }
        if (exactPageIndex >= 0) {
            graphics.fill(
                    leftPos + GRID_X,
                    topPos + GRID_Y,
                    leftPos + GRID_X + COLUMNS * CELL,
                    topPos + GRID_Y + 90,
                    0xF02B2B2F);
            graphics.centeredText(
                    font,
                    Component.translatable("screen.simpleplayerstorage.exact_withdrawal", exactAvailable),
                    leftPos + GRID_X + COLUMNS * CELL / 2,
                    topPos + GRID_Y + 7,
                    0xFFFFFFFF);
        }
    }

    private void extractVirtualGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (optionsOpen || helpOpen || statisticsOpen || exactPageIndex >= 0) {
            return;
        }
        List<StoragePageEntry> entries = menu.page().entries();
        int limit = Math.min(entries.size(), COLUMNS * visibleRows);
        for (int index = 0; index < limit; index++) {
            StoragePageEntry entry = entries.get(index);
            int x = leftPos + GRID_X + index % COLUMNS * CELL;
            int y = topPos + GRID_Y + index / COLUMNS * CELL;
            boolean hovered = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL;
            if (entry.favorite()) {
                graphics.outline(x, y, 18, 18, 0xFFFFD84D);
            }
            if (selectedPageIndices.contains(index)) {
                graphics.outline(x + 1, y + 1, 16, 16, 0xFF55AAFF);
            }
            if (hovered) {
                graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x55FFFFFF);
            }
            ItemStack prototype = prototypes.computeIfAbsent(entry.key(), key -> key.prototype());
            graphics.item(prototype, x + 1, y + 1);
            String count = ClientConfigManager.get().compactCountDisplay()
                    ? CompactCountFormatter.format(entry.quantity())
                    : Long.toString(entry.quantity());
            graphics.itemDecorations(font, prototype, x + 1, y + 1, count);

            if (hovered) {
                List<Component> tooltip = new ArrayList<>(getTooltipFromContainerItem(prototype));
                tooltip.add(Component.translatable("tooltip.simpleplayerstorage.exact_count", entry.quantity()));
                if (entry.favorite()) {
                    tooltip.add(Component.translatable("tooltip.simpleplayerstorage.favorite"));
                }
                graphics.setComponentTooltipForNextFrame(font, tooltip, mouseX, mouseY);
            }
        }
    }

    private void extractCapacity(GuiGraphicsExtractor graphics) {
        StoragePage page = menu.page();
        graphics.text(
                font,
                Component.translatable("screen.simpleplayerstorage.tier", tierName(page)),
                leftPos + 112,
                topPos + 7,
                0xFF303030,
                false);
        graphics.text(
                font,
                Component.translatable(
                        "screen.simpleplayerstorage.variants", page.occupiedVariants(), page.variantCapacity()),
                leftPos + 8,
                topPos + 19,
                capacityColor(page.occupiedVariants(), page.variantCapacity()),
                false);
        graphics.text(
                font,
                Component.translatable("screen.simpleplayerstorage.items", page.totalItems(), page.itemCapacity()),
                leftPos + 151,
                topPos + 19,
                capacityColor(page.totalItems(), page.itemCapacity()),
                false);
        int barWidth = 72;
        int usedWidth = (int) Math.min(barWidth, barWidth * page.totalItems() / Math.max(1, page.itemCapacity()));
        graphics.fill(leftPos + 224, topPos + 27, leftPos + 224 + barWidth, topPos + 31, 0xFF3A3A3A);
        graphics.fill(leftPos + 224, topPos + 27, leftPos + 224 + usedWidth, topPos + 31, 0xFF4FAF62);
        if (statusTicks > 0) {
            graphics.centeredText(font, statusMessage, leftPos + imageWidth / 2, topPos + 231, 0xFFFFFFFF);
        }
        Component upgradePreview = page.tier().next()
                .<Component>map(next -> Component.translatable(
                        "screen.simpleplayerstorage.upgrade_preview",
                        tierName(page),
                        Component.translatable("tier.simpleplayerstorage." + next.name().toLowerCase(java.util.Locale.ROOT))))
                .orElseGet(() -> Component.translatable("screen.simpleplayerstorage.maximum_tier"));
        graphics.text(font, upgradePreview, leftPos + 206, topPos + 130, 0xFF303030, false);
    }

    private Component tierName(StoragePage page) {
        return Component.translatable("tier.simpleplayerstorage." + page.tier().name().toLowerCase(java.util.Locale.ROOT));
    }

    private void updateUpgradeState() {
        if (applyButton == null) {
            return;
        }
        java.util.Optional<net.axther.simpleplayerstorage.storage.StorageTier> next = menu.page().tier().next();
        applyButton.active = next.isPresent();
        if (next.isEmpty()) {
            applyButton.setTooltip(Tooltip.create(Component.translatable("screen.simpleplayerstorage.maximum_tier")));
            return;
        }
        applyButton.setTooltip(Tooltip.create(Component.translatable(
                "tooltip.simpleplayerstorage.upgrade_preview",
                menu.page().variantCapacity(),
                menu.page().itemCapacity(),
                menu.page().nextVariantCapacity(),
                menu.page().nextItemCapacity())));
    }

    private int capacityColor(long used, long capacity) {
        if (used >= capacity) {
            return 0xFFFF5555;
        }
        return used * 10 >= capacity * 9 ? 0xFFFFAA00 : 0xFF303030;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (exactPageIndex >= 0) {
            return super.mouseClicked(event, doubleClick);
        }
        if (optionsOpen) {
            return super.mouseClicked(event, doubleClick);
        }
        if (helpOpen || statisticsOpen) {
            helpOpen = false;
            statisticsOpen = false;
            return true;
        }
        if (isOverScrollbar(event.x(), event.y()) && event.button() == 0) {
            draggingScrollbar = true;
            scrollTo(event.y());
            return true;
        }
        int index = virtualIndex(event.x(), event.y());
        if (index >= 0 && !menu.getCarried().isEmpty() && (event.button() == 0 || event.button() == 1)) {
            sendMenuAction(event.button() == 0
                    ? StorageAction.DEPOSIT_CURSOR_ALL
                    : StorageAction.DEPOSIT_CURSOR_ONE, -1);
            return true;
        }
        if (index >= 0 && index < menu.page().entries().size()) {
            if (event.hasAltDown() && event.button() >= 0 && event.button() <= 2) {
                AutomationRuleAction ruleAction = switch (event.button()) {
                    case 0 -> AutomationRuleAction.TOGGLE_ALLOW_EXACT;
                    case 1 -> AutomationRuleAction.TOGGLE_DENY_EXACT;
                    default -> AutomationRuleAction.TOGGLE_HOTBAR_REFILL;
                };
                sendAutomationRule(ruleAction, index);
                return true;
            }
            if (event.button() == 0 && event.hasControlDownWithQuirk()) {
                if (!selectedPageIndices.add(index)) {
                    selectedPageIndices.remove(index);
                }
                updateSelectionButtons();
                return true;
            }
            if (event.button() == 1 && event.hasShiftDown()) {
                openExactWithdrawal(index);
                return true;
            }
            if (event.button() == 2) {
                ClientPlayNetworking.send(new FavoriteToggleRequest(
                        menu.containerId,
                        menu.sessionNonce(),
                        menu.page().revision(),
                        nextOperationId(),
                        index));
                return true;
            }
            StorageAction action = actionFor(event);
            if (action != null) {
                sendMenuAction(action, index);
                return true;
            }
        }
        if (searchBox != null && searchBox.isMouseOver(event.x(), event.y()) && event.button() == 1) {
            searchBox.setValue("");
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingScrollbar && event.button() == 0) {
            scrollTo(event.y());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar && event.button() == 0) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private boolean isOverScrollbar(double mouseX, double mouseY) {
        return mouseX >= leftPos + 247
                && mouseX < leftPos + 255
                && mouseY >= topPos + GRID_Y
                && mouseY < topPos + GRID_Y + visibleRows * CELL;
    }

    private void scrollTo(double mouseY) {
        int maxOffset = Math.max(0, menu.page().totalMatches() - COLUMNS * visibleRows);
        if (maxOffset == 0) {
            sendQuery(0);
            return;
        }
        double trackPosition = (mouseY - topPos - GRID_Y) / (visibleRows * (double) CELL);
        int rowOffset = (int) Math.round(Math.clamp(trackPosition, 0.0, 1.0) * maxOffset / COLUMNS);
        sendQuery(Math.clamp(rowOffset * COLUMNS, 0, maxOffset));
    }

    private void sendMenuAction(StorageAction action, int pageIndex) {
        if (ClientPlayNetworking.canSend(StorageActionRequest.TYPE)) {
            ClientPlayNetworking.send(new StorageActionRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    nextOperationId(),
                    pageIndex,
                    action.ordinal()));
        }
    }

    private void sendAutomationRule(AutomationRuleAction action, int pageIndex) {
        if (ClientPlayNetworking.canSend(AutomationRuleRequest.TYPE)) {
            ClientPlayNetworking.send(new AutomationRuleRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    nextOperationId(),
                    pageIndex,
                    action.ordinal()));
        }
    }

    private StorageAction actionFor(MouseButtonEvent event) {
        if (!menu.getCarried().isEmpty()) {
            return event.button() == 0
                    ? StorageAction.DEPOSIT_CURSOR_ALL
                    : event.button() == 1 ? StorageAction.DEPOSIT_CURSOR_ONE : null;
        }
        boolean inventory = event.hasShiftDown();
        if (event.hasControlDownWithQuirk()) {
            return inventory ? StorageAction.WITHDRAW_ONE_TO_INVENTORY : StorageAction.WITHDRAW_ONE_TO_CURSOR;
        }
        if (event.button() == 0) {
            return inventory ? StorageAction.WITHDRAW_STACK_TO_INVENTORY : StorageAction.WITHDRAW_STACK_TO_CURSOR;
        }
        if (event.button() == 1) {
            return inventory ? StorageAction.WITHDRAW_HALF_TO_INVENTORY : StorageAction.WITHDRAW_HALF_TO_CURSOR;
        }
        return null;
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ContainerInput input) {
        if (slot != null && input == ContainerInput.QUICK_MOVE && isControlDown()) {
            ClientPlayNetworking.send(new StorageActionRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    nextOperationId(),
                    slotId,
                    StorageAction.DEPOSIT_ALL_MATCHING_FROM_SLOT.ordinal()));
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, input);
    }

    private boolean isControlDown() {
        com.mojang.blaze3d.platform.Window window = minecraft.getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(
                        window, com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(
                        window, com.mojang.blaze3d.platform.InputConstants.KEY_RCONTROL);
    }

    private long nextOperationId() {
        return nextOperationId++;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int x = leftPos + GRID_X;
        int y = topPos + GRID_Y;
        if (mouseX >= x && mouseX < x + COLUMNS * CELL && mouseY >= y && mouseY < y + visibleRows * CELL) {
            int maxOffset = Math.max(0, menu.page().totalMatches() - COLUMNS * visibleRows);
            int offset = Math.clamp(menu.page().offset() + (vertical < 0 ? COLUMNS : -COLUMNS), 0, maxOffset);
            sendQuery(offset);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((helpOpen || statisticsOpen) && event.isEscape()) {
            helpOpen = false;
            statisticsOpen = false;
            return true;
        }
        if (exactPageIndex >= 0 && event.isEscape()) {
            closeExactWithdrawal();
            return true;
        }
        if (event.isEscape() && searchBox != null && searchBox.isFocused()) {
            searchBox.setFocused(false);
            setFocused(null);
            return true;
        }
        return super.keyPressed(event);
    }

    private void extractHelpPanel(GuiGraphicsExtractor graphics) {
        extractPanelBackground(graphics);
        String[] keys = {
            "help.simpleplayerstorage.withdraw",
            "help.simpleplayerstorage.exact",
            "help.simpleplayerstorage.selection",
            "help.simpleplayerstorage.rules",
            "help.simpleplayerstorage.deposit",
            "help.simpleplayerstorage.search",
            "help.simpleplayerstorage.crafting",
            "help.simpleplayerstorage.close"
        };
        for (int line = 0; line < keys.length; line++) {
            graphics.text(font, Component.translatable(keys[line]),
                    leftPos + GRID_X + 5, topPos + GRID_Y + 3 + line * 9, 0xFFFFFFFF, false);
        }
    }

    private void extractStatisticsPanel(GuiGraphicsExtractor graphics) {
        extractPanelBackground(graphics);
        var statistics = menu.page().statistics();
        Component[] lines = {
            Component.translatable("statistics.simpleplayerstorage.deposited", statistics.totalDeposited()),
            Component.translatable("statistics.simpleplayerstorage.withdrawn", statistics.totalWithdrawn()),
            Component.translatable("statistics.simpleplayerstorage.pickup", statistics.itemsMovedByAutoPickup()),
            Component.translatable("statistics.simpleplayerstorage.refill", statistics.itemsMovedByRefill()),
            Component.translatable("statistics.simpleplayerstorage.crafts", statistics.craftingOperationsCompleted()),
            Component.translatable("statistics.simpleplayerstorage.transactions", statistics.transactionCount()),
            Component.translatable("statistics.simpleplayerstorage.first", formatTimestamp(statistics.firstStorageUseEpochMillis())),
            Component.translatable("statistics.simpleplayerstorage.last", formatTimestamp(statistics.lastStorageActivityEpochMillis()))
        };
        for (int line = 0; line < lines.length; line++) {
            graphics.text(font, lines[line], leftPos + GRID_X + 5,
                    topPos + GRID_Y + 3 + line * 9, 0xFFFFFFFF, false);
        }
    }

    private void extractPanelBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(leftPos + GRID_X, topPos + GRID_Y,
                leftPos + GRID_X + COLUMNS * CELL, topPos + GRID_Y + 76, 0xF02B2B2F);
    }

    private String formatTimestamp(long epochMillis) {
        if (epochMillis <= 0) {
            return "—";
        }
        return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .format(java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()));
    }

    private int virtualIndex(double mouseX, double mouseY) {
        int relativeX = (int) mouseX - leftPos - GRID_X;
        int relativeY = (int) mouseY - topPos - GRID_Y;
        if (relativeX < 0
                || relativeY < 0
                || relativeX >= COLUMNS * CELL
                || relativeY >= visibleRows * CELL) {
            return -1;
        }
        return relativeY / CELL * COLUMNS + relativeX / CELL;
    }

    private void sendQuery(int offset) {
        if (ClientPlayNetworking.canSend(StorageQueryRequest.TYPE)) {
            ClientPlayNetworking.send(new StorageQueryRequest(
                    menu.containerId,
                    menu.sessionNonce(),
                    menu.page().revision(),
                    searchBox == null ? "" : searchBox.getValue(),
                    sortMode,
                    ascending,
                    favoritesOnly,
                    prioritizeFavorites,
                    offset,
                    COLUMNS * visibleRows));
        }
    }
}
