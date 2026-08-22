package net.axther.simpleplayerstorage.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClientConfigTest {
    @Test
    void phaseTwoDefaultsAreConservativeAndReadable() {
        ClientConfig config = ClientConfig.defaults();

        assertEquals(StorageTab.STORAGE, config.defaultStorageTab());
        assertTrue(config.searchSuggestions());
        assertTrue(config.exactCountDisplay());
        assertTrue(config.confirmLargeWithdrawals());
        assertTrue(config.interfaceSounds());
    }
}
