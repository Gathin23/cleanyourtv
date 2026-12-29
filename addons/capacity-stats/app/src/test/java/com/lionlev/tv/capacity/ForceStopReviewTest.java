package com.lionlev.tv.capacity;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class ForceStopReviewTest {
    @Test public void forceStopReviewRequiresEligibilityAndRespectsExceptions() {
        java.util.Set<String> excluded = Collections.singleton("example.excluded");
        assertFalse(CleanupPolicy.reviewable("example.excluded", true, excluded));
        assertFalse(CleanupPolicy.reviewable("example.protected", false, excluded));
        assertTrue(CleanupPolicy.reviewable("example.available", true, excluded));
    }
}
