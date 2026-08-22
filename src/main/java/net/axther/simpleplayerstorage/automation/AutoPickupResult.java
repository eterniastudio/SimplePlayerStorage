package net.axther.simpleplayerstorage.automation;

import net.axther.simpleplayerstorage.storage.StorageRejection;

public record AutoPickupResult(
        long requested, long stored, long entityRemainder, StorageRejection rejection, long revisionBefore, long revisionAfter) {
    public AutoPickupResult {
        rejection = rejection == null ? StorageRejection.NONE : rejection;
    }
}
