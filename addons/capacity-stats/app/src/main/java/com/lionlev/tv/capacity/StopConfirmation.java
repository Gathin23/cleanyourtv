package com.lionlev.tv.capacity;

/** Reject partial matches and other Settings windows, even if they also offer an OK button. */
final class StopConfirmation {
    static boolean matches(int detailsWindow, int currentWindow, boolean forceStop, boolean targetLabel,
                           boolean cancel, boolean warning, boolean stillOnDetails) {
        return detailsWindow >= 0 && currentWindow == detailsWindow && forceStop && targetLabel
                && cancel && warning && !stillOnDetails;
    }
}
