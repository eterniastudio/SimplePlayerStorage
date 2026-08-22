package net.axther.simpleplayerstorage.api;

import java.util.Optional;
import net.minecraft.resources.Identifier;

public interface StorageCompatibilityProvider {
    Identifier id();

    default Optional<StorageInventorySlotAdapter> inventorySlotAdapter() { return Optional.empty(); }

    default Optional<StorageRecipeViewerAdapter> recipeViewerAdapter() { return Optional.empty(); }
}
