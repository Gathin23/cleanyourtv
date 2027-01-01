package home.phoneremote;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * A keyboard with no keys: it types what the phone sends into the field selected on the TV. It is the TV's
 * keyboard only while the phone's typing sheet is open; the TV's own keyboard comes back afterwards. Nothing
 * that is typed is stored, logged or sent back.
 */
public final class Ime extends InputMethodService {
    private static final String ID = "home.phoneremote/.Ime";
    private static volatile Ime self;

    @Override public void onCreate() { super.onCreate(); self = this; }
    @Override public void onDestroy() { self = null; super.onDestroy(); }
    @Override public boolean onEvaluateInputViewShown() { super.onEvaluateInputViewShown(); return false; }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() { return null; }

    private static boolean onMain(Supplier<Boolean> job) {
        boolean[] ok = {false};
        CountDownLatch done = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            try { ok[0] = job.get(); } finally { done.countDown(); }
        });
        try {
            return done.await(3, TimeUnit.SECONDS) && ok[0];
        } catch (InterruptedException e) {
            return false;
        }
    }

    private InputConnection field() {
        EditorInfo e = getCurrentInputEditorInfo();
        return e == null || e.inputType == InputType.TYPE_NULL ? null : getCurrentInputConnection();
    }

    static boolean hasField() {
        return onMain(() -> self != null && self.field() != null);
    }

    static boolean type(int delete, String insert) {
        return onMain(() -> {
            InputConnection c = self == null ? null : self.field();
            if (c == null) return false;
            c.beginBatchEdit();
            if (delete > 0) c.deleteSurroundingTextInCodePoints(delete, 0);
            if (!insert.isEmpty()) c.commitText(insert, 1);
            return c.endBatchEdit() || true;
        });
    }

    /** What the field's own action button does: search, go, next or done. */
    static boolean enter() {
        return onMain(() -> {
            InputConnection c = self == null ? null : self.field();
            if (c == null) return false;
            EditorInfo e = self.getCurrentInputEditorInfo();
            int action = e.imeOptions & EditorInfo.IME_MASK_ACTION;
            boolean none = (e.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                    || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED;
            if (none) self.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_ENTER);
            else c.performEditorAction(action);
            return true;
        });
    }

    static synchronized boolean activate(Context c) {
        ContentResolver r = c.getContentResolver();
        SharedPreferences p = c.getSharedPreferences("ime", Context.MODE_PRIVATE);
        String now = Settings.Secure.getString(r, Settings.Secure.DEFAULT_INPUT_METHOD);
        if (ID.equals(now)) return true;
        try {
            p.edit().putString("before", now).commit();
            String on = Settings.Secure.getString(r, Settings.Secure.ENABLED_INPUT_METHODS);
            if (on == null || !(":" + on).contains(":" + ID)) {
                Settings.Secure.putString(r, Settings.Secure.ENABLED_INPUT_METHODS,
                        on == null || on.isEmpty() ? ID : on + ":" + ID);
            }
            return Settings.Secure.putString(r, Settings.Secure.DEFAULT_INPUT_METHOD, ID);
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Puts the TV's own keyboard back. Also runs at every start, in case the last session was cut off. */
    static synchronized void restore(Context c) {
        ContentResolver r = c.getContentResolver();
        if (!ID.equals(Settings.Secure.getString(r, Settings.Secure.DEFAULT_INPUT_METHOD))) return;
        String before = c.getSharedPreferences("ime", Context.MODE_PRIVATE).getString("before", null);
        if (before == null || before.isEmpty()) return;
        try {
            Settings.Secure.putString(r, Settings.Secure.DEFAULT_INPUT_METHOD, before);
        } catch (SecurityException ignored) {
        }
    }
}
