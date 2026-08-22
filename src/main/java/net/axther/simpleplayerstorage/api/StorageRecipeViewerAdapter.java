package net.axther.simpleplayerstorage.api;

import net.minecraft.resources.Identifier;

/** Classloading-safe descriptor implemented by an isolated client compatibility module. */
public interface StorageRecipeViewerAdapter {
    Identifier viewerId();
}
