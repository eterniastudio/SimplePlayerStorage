package net.axther.simpleplayerstorage.menu;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.axther.simpleplayerstorage.content.StorageUpgradeItem;
import net.axther.simpleplayerstorage.storage.StorageTier;

final class UpgradeSlot extends Slot {
    private final StorageMenu menu;

    UpgradeSlot(StorageMenu menu, Container container, int slot, int x, int y) {
        super(container, slot, x, y);
        this.menu = menu;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (!(stack.getItem() instanceof StorageUpgradeItem upgradeItem)) {
            return false;
        }
        StorageTier current = menu.page().tier();
        return current.next().filter(next -> next == upgradeItem.targetTier()).isPresent();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
