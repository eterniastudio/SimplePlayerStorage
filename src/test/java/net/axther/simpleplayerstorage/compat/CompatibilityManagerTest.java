package net.axther.simpleplayerstorage.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class CompatibilityManagerTest {
    @Test
    void discoversKnownOptionalModsWithoutLoadingTheirClasses() {
        CompatibilityReport report = CompatibilityManager.detect(Set.of("emi", "modmenu")::contains);

        assertTrue(report.loaded("emi"));
        assertTrue(report.loaded("modmenu"));
        assertEquals(false, report.loaded("roughlyenoughitems"));
        assertEquals(5, report.integrations().size());
    }
}
