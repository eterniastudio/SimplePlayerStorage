package net.axther.simpleplayerstorage.mixin;

import java.util.Set;
import net.axther.simpleplayerstorage.automation.AutoPickupResult;
import net.axther.simpleplayerstorage.automation.AutoPickupService;
import net.axther.simpleplayerstorage.config.ServerConfig;
import net.axther.simpleplayerstorage.config.ServerConfigManager;
import net.axther.simpleplayerstorage.rules.RuleEvaluationContext;
import net.axther.simpleplayerstorage.storage.PlayerStorageDatabase;
import net.axther.simpleplayerstorage.network.StoragePageLimiter;
import net.axther.simpleplayerstorage.storage.StoredVariantKey;
import net.axther.simpleplayerstorage.automation.PickupBypassState;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    @Redirect(
            method = "playerTouch",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean simpleplayerstorage$routeEligiblePickup(
            Inventory inventory, ItemStack entityStack, Player touchingPlayer) {
        if (!(touchingPlayer instanceof ServerPlayer player)) {
            return inventory.add(entityStack);
        }
        ServerConfig config = ServerConfigManager.get();
        if (!config.enableAutomaticPickup()
                || (!config.allowNestedContainers()
                        && (entityStack.has(DataComponents.CONTAINER)
                                || entityStack.has(DataComponents.BUNDLE_CONTENTS)))
                || StoragePageLimiter.encodedSize(ItemVariant.of(entityStack), player.registryAccess())
                        > config.maximumSerializedVariantBytes()) {
            return inventory.add(entityStack);
        }

        Set<String> tags = ItemVariant.of(entityStack).typeHolder().tags()
                .map(tag -> tag.location().toString())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        PlayerStorageDatabase database = PlayerStorageDatabase.get(player.level().getServer());
        AutoPickupResult result = database.mutate(player.getUUID(), data -> AutoPickupService.route(
                data,
                entityStack,
                PickupBypassState.effectiveMode(player.getUUID(), data.pickupMode()),
                data.depositRules(),
                new RuleEvaluationContext(
                        tags,
                        java.util.List.of(),
                        data.isFavorite(StoredVariantKey.of(entityStack)),
                        data.quantityOf(StoredVariantKey.of(entityStack)) > 0),
                config.capacity(data.tier())));
        boolean inventoryAccepted = entityStack.isEmpty() || inventory.add(entityStack);
        return result.stored() > 0 || inventoryAccepted;
    }
}
