package net.axther.simpleplayerstorage.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.axther.simpleplayerstorage.automation.PickupMode;
import org.junit.jupiter.api.Test;

class PhaseTwoConfigDefaultsTest {
    @Test
    void automationRecoveryAndNetworkLimitsHaveConservativeDefaults() {
        ServerConfig config = ServerConfig.defaults();

        assertFalse(config.enableAutomaticPickup());
        assertEquals(PickupMode.DISABLED, config.defaultAutomaticPickupMode());
        assertFalse(config.enableHotbarRefill());
        assertTrue(config.enableBackups());
        assertEquals(5, config.backupRetentionCount());
        assertEquals(256, config.maximumOperationIdsRetained());
        assertEquals(300_000L, config.operationIdExpirationMillis());
        assertEquals(64, config.batchCraftLimit());
    }
}
