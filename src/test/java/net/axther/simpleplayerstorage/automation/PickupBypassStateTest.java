package net.axther.simpleplayerstorage.automation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PickupBypassStateTest {
    @Test
    void acceptsOnlyNewerStateAndInvertsThePlayerMode() {
        UUID player = UUID.randomUUID();

        assertTrue(PickupBypassState.update(player, 1, true));
        assertFalse(PickupBypassState.update(player, 1, false));
        assertEquals(PickupMode.DISABLED,
                PickupBypassState.effectiveMode(player, PickupMode.ALL_ELIGIBLE_ITEMS));
        assertEquals(PickupMode.ALL_ELIGIBLE_ITEMS,
                PickupBypassState.effectiveMode(player, PickupMode.DISABLED));
        PickupBypassState.clear(player);
        assertEquals(PickupMode.EXISTING_VARIANTS_ONLY,
                PickupBypassState.effectiveMode(player, PickupMode.EXISTING_VARIANTS_ONLY));
    }
}
