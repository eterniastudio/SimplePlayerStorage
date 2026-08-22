package net.axther.simpleplayerstorage.automation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.storage.PlayerStorageData;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** End-of-tick refill scheduling keeps automation outside active container transactions. */
public final class RefillManager {
    private static final Map<UUID, RefillState> STATES = new HashMap<>();

    private RefillManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!ServerConfigManager.get().enableHotbarRefill()) {
                STATES.clear();
                return;
            }
            Set<UUID> online = new HashSet<>();
            for (var player : server.getPlayerList().getPlayers()) {
                online.add(player.getUUID());
                if (player.isRemoved() || player.hasDisconnected() || player.containerMenu != player.inventoryMenu) {
                    continue;
                }
                PlayerStorageDatabase database = PlayerStorageDatabase.get(server);
                PlayerStorageData data = database.getOrCreate(player.getUUID());
                if (data.refillRules().isEmpty()) {
                    continue;
                }
                RefillState state = STATES.computeIfAbsent(player.getUUID(), ignored -> new RefillState(250));
                for (RefillRule rule : data.refillRules()) {
                    ItemStack current = player.getInventory().getItem(rule.inventorySlot());
                    if (!current.isEmpty() && current.getCount() > rule.minimumThreshold()) {
                        continue;
                    }
                    RefillResult result = database.mutate(player.getUUID(), storage -> RefillService.refill(
                            storage,
                            current,
                            rule,
                            System.currentTimeMillis(),
                            state,
                            key -> matchesTag(key, rule.selector())));
                    if (result.moved() > 0) {
                        player.getInventory().setItem(rule.inventorySlot(), result.destinationStack());
                        player.getInventory().setChanged();
                    }
                }
            }
            STATES.keySet().retainAll(online);
        });
    }

    private static boolean matchesTag(StoredVariantKey key, String tagName) {
        Identifier identifier = Identifier.tryParse(tagName);
        if (identifier == null) {
            return false;
        }
        TagKey<Item> tag = TagKey.create(Registries.ITEM, identifier);
        return key.variant().typeHolder().is(tag);
    }
}
