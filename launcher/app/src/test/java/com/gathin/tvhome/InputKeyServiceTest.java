package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InputKeyServiceTest {
    @Test public void noConfiguredPanelOpensTheStockSwitcherWithoutTryingAPanel() {
        assertTrue(InputKeyService.needsInputsFallback("", () -> {
            throw new AssertionError("panel must not be tried");
        }));
    }

    @Test public void aPanelThatFailsToStartFallsBackToTheStockSwitcher() {
        assertTrue(InputKeyService.needsInputsFallback("com.tv/.Panel", () -> false));
    }

    @Test public void aPanelThatStartsLeavesTheStockSwitcherClosed() {
        assertFalse(InputKeyService.needsInputsFallback("com.tv/.Panel", () -> true));
    }
}
