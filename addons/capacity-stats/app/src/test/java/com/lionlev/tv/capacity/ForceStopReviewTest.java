package com.lionlev.tv.capacity;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class ForceStopReviewTest {
    @Test public void confirmationRejectsOtherWindowsAndPartialDialogs() {
        assertTrue(StopConfirmation.matches(2, 2, true, true, true, true, false));
        assertFalse(StopConfirmation.matches(2, 3, true, true, true, true, false));
        assertFalse(StopConfirmation.matches(2, 2, true, false, true, true, false));
        assertFalse(StopConfirmation.matches(2, 2, true, true, true, false, false));
        assertFalse(StopConfirmation.matches(2, 2, true, true, true, true, true));
    }

    @Test public void forceStopReviewRequiresEligibilityAndRespectsExceptions() {
        java.util.Set<String> excluded = Collections.singleton("example.excluded");
        assertFalse(CleanupPolicy.reviewable("example.excluded", true, excluded));
        assertFalse(CleanupPolicy.reviewable("example.protected", false, excluded));
        assertTrue(CleanupPolicy.reviewable("example.available", true, excluded));
    }
}
