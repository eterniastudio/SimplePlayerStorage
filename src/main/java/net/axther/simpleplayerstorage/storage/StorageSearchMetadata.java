package net.axther.simpleplayerstorage.storage;

import java.util.List;
import java.util.Set;

public interface StorageSearchMetadata {
    String displayName(StoredVariantKey key);

    List<String> tooltipLines(StoredVariantKey key);

    Set<String> tags(StoredVariantKey key);
}
