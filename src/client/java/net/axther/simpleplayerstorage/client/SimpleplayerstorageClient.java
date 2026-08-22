package net.axther.simpleplayerstorage.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import org.lwjgl.glfw.GLFW;
import net.axther.simpleplayerstorage.Simpleplayerstorage;
import net.axther.simpleplayerstorage.menu.ModMenus;
import net.axther.simpleplayerstorage.menu.StorageMenu;
import net.axther.simpleplayerstorage.network.OpenStorageRequest;
import net.axther.simpleplayerstorage.network.StoragePageResponse;
import net.axther.simpleplayerstorage.network.StorageStatusResponse;
import net.axther.simpleplayerstorage.network.PickupBypassRequest;

public class SimpleplayerstorageClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Simpleplayerstorage.id("storage"));
    private static final KeyMapping OPEN_STORAGE = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.simpleplayerstorage.open_storage",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_I,
            CATEGORY));
    private static final KeyMapping PICKUP_BYPASS = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.simpleplayerstorage.pickup_bypass",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY));
    private static boolean replacementRequested;
    private static boolean lastBypassHeld;
    private static long bypassSequence;

    @Override
    public void onInitializeClient() {
        ClientConfigManager.load();
        MenuScreens.register(ModMenus.STORAGE, StorageScreen::new);

        ClientPlayNetworking.registerGlobalReceiver(StoragePageResponse.TYPE, (response, context) -> {
            if (context.client().gui.screen() instanceof StorageScreen screen
                    && screen.getMenu().validates(response.containerId(), response.sessionNonce())) {
                screen.acceptPage(response.page());
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(StorageStatusResponse.TYPE, (response, context) -> {
            if (context.client().gui.screen() instanceof StorageScreen screen
                    && screen.getMenu().validates(response.containerId(), response.sessionNonce())) {
                screen.acceptStatus(response.message());
            } else {
                context.player().sendSystemMessage(response.message());
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.getConnection() == null) {
                lastBypassHeld = false;
                return;
            }
            boolean bypassHeld = PICKUP_BYPASS.isDown();
            if (bypassHeld != lastBypassHeld && ClientPlayNetworking.canSend(PickupBypassRequest.TYPE)) {
                lastBypassHeld = bypassHeld;
                ClientPlayNetworking.send(new PickupBypassRequest(++bypassSequence, bypassHeld));
            }
            while (OPEN_STORAGE.consumeClick()) {
                if (!(client.player.containerMenu instanceof StorageMenu)
                        && ClientPlayNetworking.canSend(OpenStorageRequest.TYPE)) {
                    ClientPlayNetworking.send(new OpenStorageRequest(false));
                }
            }
            boolean vanillaInventory = client.gui.screen() != null
                    && client.gui.screen().getClass() == net.minecraft.client.gui.screens.inventory.InventoryScreen.class;
            if (ClientConfigManager.get().replaceVanillaInventory()
                    && vanillaInventory
                    && !replacementRequested
                    && ClientPlayNetworking.canSend(OpenStorageRequest.TYPE)) {
                replacementRequested = true;
                ClientPlayNetworking.send(new OpenStorageRequest(true));
            } else if (!vanillaInventory) {
                replacementRequested = false;
            }
        });
    }
}
