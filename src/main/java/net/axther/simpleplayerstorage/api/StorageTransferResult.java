package net.axther.simpleplayerstorage.api;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Defensive result of a simulated or committed integration transaction. */
public final class StorageTransferResult {
    private final long requested;
    private final long accepted;
    private final long revisionBefore;
    private final long revisionAfter;
    private final String rejectionId;
    private final List<ItemStack> transferredStacks;

    public StorageTransferResult(
            long requested,
            long accepted,
            long revisionBefore,
            long revisionAfter,
            String rejectionId,
            List<ItemStack> transferredStacks) {
        this.requested = requested;
        this.accepted = accepted;
        this.revisionBefore = revisionBefore;
        this.revisionAfter = revisionAfter;
        this.rejectionId = rejectionId;
        this.transferredStacks = transferredStacks.stream().map(ItemStack::copy).toList();
    }

    public long requested() { return requested; }
    public long accepted() { return accepted; }
    public long remainder() { return requested - accepted; }
    public long revisionBefore() { return revisionBefore; }
    public long revisionAfter() { return revisionAfter; }
    public String rejectionId() { return rejectionId; }
    public boolean changed() { return revisionAfter != revisionBefore; }
    public List<ItemStack> transferredStacks() { return transferredStacks.stream().map(ItemStack::copy).toList(); }
}
