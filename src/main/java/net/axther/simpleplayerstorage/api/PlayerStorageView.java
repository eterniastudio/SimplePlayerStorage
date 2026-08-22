package net.axther.simpleplayerstorage.api;

import java.util.List;
import java.util.UUID;

/** Read-only live view. Every returned collection and item prototype is defensive. */
public interface PlayerStorageView {
    UUID playerId();

    String tierId();

    StorageCapacityView capacity();

    int occupiedVariants();

    long totalItems();

    long revision();

    List<StorageVariantView> variants();
}
