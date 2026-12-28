package com.lionlev.tv.capacity;

import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;

public class DiagnosticSourceTest {
    @Test public void completedServiceTimeoutIsRejectedEvenWithProcessHeader() throws Exception {
        String timeout = "*** SERVICE 'activity' DUMP TIMEOUT (3000ms) EXPIRED ***";
        for (String text : new String[]{timeout,
                "ACTIVITY MANAGER RUNNING PROCESSES\n" + timeout,
                "ACTIVITY MANAGER RUNNING PROCESSES\r\n" + timeout + "\r\n"}) {
            try {
                DiagnosticSource.completedOutput(text);
                fail("Service timeout accepted");
            } catch (IOException expected) {
                assertEquals("Diagnostic service timeout", expected.getMessage());
            }
        }
    }
    @Test public void completeAndUnrelatedOutputArePreserved() throws Exception {
        for (String text : new String[]{"ACTIVITY MANAGER RUNNING PROCESSES\ncomplete", "unrelated text", ""}) {
            assertEquals(text, DiagnosticSource.completedOutput(text));
        }
    }
}
