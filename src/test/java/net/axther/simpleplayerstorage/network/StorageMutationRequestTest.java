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

    @Test
    void pickupPreferenceRequestCarriesOperationAndMode() {
        PickupModeRequest request = new PickupModeRequest(4, 9L, 12L, 39L, 2);

        assertEquals(39L, request.operationId());
        assertEquals(2, request.modeOrdinal());
    }

    @Test
    void exactWithdrawalRequestCarriesBoundedServerValidatedAmount() {
        ExactWithdrawalRequest request = new ExactWithdrawalRequest(4, 9L, 12L, 40L, 3, 130L, true);

        assertEquals(130L, request.amount());
        assertEquals(3, request.pageIndex());
        assertEquals(true, request.toInventory());
    }

    @Test
    void bulkWithdrawalCarriesSelectedPageIndices() {
        BulkWithdrawalRequest request = new BulkWithdrawalRequest(4, 9L, 12L, 41L, java.util.List.of(2, 5, 7));

        assertEquals(java.util.List.of(2, 5, 7), request.pageIndices());
        assertEquals(41L, request.operationId());
    }

    @Test
    void batchCraftRequestCarriesModeAndDestination() {
        CraftBatchRequest request = new CraftBatchRequest(4, 9L, 12L, 42L, 2, 1);

        assertEquals(2, request.modeOrdinal());
        assertEquals(1, request.destinationOrdinal());
    }

    @Test
    void automationRuleRequestCarriesServerDerivedPageReference() {
        AutomationRuleRequest request = new AutomationRuleRequest(4, 9L, 12L, 43L, 6, 2);

        assertEquals(6, request.pageIndex());
        assertEquals(2, request.actionOrdinal());
    }
}
