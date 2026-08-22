package net.axther.simpleplayerstorage.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StorageMutationRequestTest {
    @Test
    void actionRequestCarriesItsOperationId() {
        StorageActionRequest request = new StorageActionRequest(4, 9L, 12L, 37L, 3, StorageAction.CLEAR_CRAFTING.ordinal());

        assertEquals(37L, request.operationId());
    }

    @Test
    void favoriteRequestCarriesItsOperationId() {
        FavoriteToggleRequest request = new FavoriteToggleRequest(4, 9L, 12L, 38L, 3);

        assertEquals(38L, request.operationId());
    }
}
