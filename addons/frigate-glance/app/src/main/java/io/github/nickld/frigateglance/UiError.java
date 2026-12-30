package io.github.nickld.frigateglance;

import java.io.IOException;

/** An error the screen shows: its message (for the log) is English, its text comes from the resources. */
final class UiError extends IOException {
    private final int textId;
    private final transient Object[] args;

    UiError(int textId, String message, Object... args) {
        super(message);
        this.textId = textId;
        this.args = args;
    }

    /** What to show for an error: ours translated, any other (Android's own) as it came; "" without a message. */
    static String text(Words w, Exception e) {
        if (e instanceof UiError) return w.get(((UiError) e).textId, ((UiError) e).args);
        return e.getMessage() == null ? "" : e.getMessage();
    }
}
