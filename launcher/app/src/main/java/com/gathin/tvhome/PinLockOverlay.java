package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Unbypassable dark-glass PIN lockscreen overlay rendered via {@code TYPE_ACCESSIBILITY_OVERLAY}
 * for {@link HomeKeyService}, plus a shared {@link Dialog} wrapper for {@link MainActivity}.
 */
final class PinLockOverlay {

    enum Mode {
        WINDOW_LOCK,
        APP_LOCK
    }

    enum KeyAction {
        PASS_POWER,
        PASS_DPAD,
        DIGIT,
        BACKSPACE,
        CANCEL,
        SWALLOW
    }

    private static final int BACKDROP_COLOR = 0xF2090D16;
    private static final int CARD_COLOR = 0xEE131A26;
    private static final int CARD_BORDER_COLOR = 0x33FFFFFF;
    private static final int ACCENT_COLOR = 0xFF6EC1FF;
    private static final int ERROR_COLOR = 0xFFFF6B6B;
    private static final int DOT_EMPTY_FILL = 0x26FFFFFF;
    private static final int DOT_EMPTY_BORDER = 0x55FFFFFF;
    private static final int KEY_FILL = 0x18FFFFFF;
    private static final int KEY_BORDER = 0x26FFFFFF;
    private static final int KEY_FOCUSED_FILL = 0x44FFFFFF;
    private static final int PIN_LENGTH = 4;

    private final Context context;
    private final WindowManager windowManager;
    private View overlayView;
    private PinSession activeSession;

    PinLockOverlay(Context context) {
        this.context = context;
        this.windowManager = context.getSystemService(WindowManager.class);
    }

    /** Maps remote number and numpad keycodes to {@code 0..9}, or {@code -1} otherwise. */
    static int digitForKeyCode(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return keyCode - KeyEvent.KEYCODE_0;
        }
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }
        return -1;
    }

    static boolean isPowerKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_POWER
                || keyCode == KeyEvent.KEYCODE_WAKEUP
                || keyCode == KeyEvent.KEYCODE_SLEEP;
    }

    static boolean isBackspaceKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DEL
                || keyCode == KeyEvent.KEYCODE_CLEAR
                || keyCode == KeyEvent.KEYCODE_FORWARD_DEL;
    }

    static boolean isDpadOrEnterKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    static boolean isAppLockCancelKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_BACK
                || keyCode == KeyEvent.KEYCODE_ESCAPE
                || keyCode == KeyEvent.KEYCODE_HOME
                || keyCode == KeyEvent.KEYCODE_ALL_APPS;
    }

    /** Classifies how a key event is handled while the PIN overlay or dialog is active. */
    static KeyAction classifyKey(Mode mode, int keyCode) {
        if (isPowerKeyCode(keyCode)) return KeyAction.PASS_POWER;
        if (isDpadOrEnterKeyCode(keyCode)) return KeyAction.PASS_DPAD;
        if (digitForKeyCode(keyCode) >= 0) return KeyAction.DIGIT;
        if (isBackspaceKeyCode(keyCode)) return KeyAction.BACKSPACE;
        if (mode == Mode.APP_LOCK && isAppLockCancelKeyCode(keyCode)) return KeyAction.CANCEL;
        return KeyAction.SWALLOW;
    }

    static String formatMinuteOfDay(int min) {
        int clamped = Math.max(ProPrefs.MIN_MINUTE, Math.min(ProPrefs.MAX_MINUTE, min));
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60);
    }

    static String formatWindowRange(int startMin, int endMin) {
        return formatMinuteOfDay(startMin) + " - " + formatMinuteOfDay(endMin);
    }

    static String resolveAppLabel(Context ctx, String pkg) {
        if (ctx == null || pkg == null) return "";
        try {
            PackageManager pm = ctx.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null && label.length() > 0) return label.toString();
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return pkg;
    }

    boolean isShowing() {
        return overlayView != null && activeSession != null;
    }

    boolean isWindowLockShowing() {
        return isShowing() && activeSession.mode == Mode.WINDOW_LOCK;
    }

    boolean isAppLockShowingFor(String pkg) {
        return isShowing()
                && activeSession.mode == Mode.APP_LOCK
                && pkg != null
                && pkg.equals(activeSession.targetPkg);
    }

    void showWindowLock(String expectedPin, String subtitle, Runnable onUnlock) {
        String title = context.getString(R.string.pin_lock_title);
        if (isWindowLockShowing()) {
            activeSession.update(Mode.WINDOW_LOCK, "", expectedPin, title, subtitle, onUnlock, null);
            ensureFocused();
            return;
        }
        showOverlay(Mode.WINDOW_LOCK, "", expectedPin, title, subtitle, onUnlock, null);
    }

    void showAppLock(
            String targetPkg,
            String expectedPin,
            String title,
            String subtitle,
            Runnable onUnlock,
            Runnable onCancel) {
        if (isWindowLockShowing()) return;
        if (isAppLockShowingFor(targetPkg)) {
            activeSession.update(Mode.APP_LOCK, targetPkg, expectedPin, title, subtitle, onUnlock, onCancel);
            ensureFocused();
            return;
        }
        showOverlay(Mode.APP_LOCK, targetPkg, expectedPin, title, subtitle, onUnlock, onCancel);
    }

    private void showOverlay(
            Mode mode,
            String targetPkg,
            String expectedPin,
            String title,
            String subtitle,
            Runnable onUnlock,
            Runnable onCancel) {
        if (windowManager == null) return;
        if (overlayView != null && activeSession != null) {
            activeSession.update(mode, targetPkg, expectedPin, title, subtitle, onUnlock, onCancel);
            ensureFocused();
            return;
        }
        PinSession session = new PinSession(mode, targetPkg, expectedPin, onUnlock, onCancel, this::hide);
        View view = buildKeypadView(context, session, title, subtitle);
        WindowManager.LayoutParams lp = createOverlayParams();
        try {
            windowManager.addView(view, lp);
        } catch (RuntimeException ignored) {
            return;
        }
        overlayView = view;
        activeSession = session;
        session.focusKeypad();
    }

    void ensureFocused() {
        if (overlayView == null || activeSession == null) return;
        if (!overlayView.hasFocus()) activeSession.focusKeypad();
    }

    void hide() {
        View view = overlayView;
        overlayView = null;
        activeSession = null;
        if (view != null && windowManager != null) {
            try {
                windowManager.removeViewImmediate(view);
            } catch (RuntimeException ignored) {
                try {
                    windowManager.removeView(view);
                } catch (RuntimeException ignoredToo) {
                }
            }
        }
    }

    boolean onKeyEvent(KeyEvent event) {
        return isShowing() && activeSession.handleKeyEvent(event);
    }

    @SuppressWarnings("deprecation")
    private static WindowManager.LayoutParams createOverlayParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.CENTER;
        return lp;
    }

    /**
     * Shows the identical dark-glass keypad inside a fullscreen {@link Dialog} for
     * {@link MainActivity} and {@link LauncherSettingsActivity} PIN verification.
     */
    static Dialog showDialogPrompt(
            Activity activity,
            Mode mode,
            String title,
            String subtitle,
            String expectedPin,
            Runnable onUnlock,
            Runnable onCancel) {
        return showDialogInternal(activity, mode, title, subtitle, expectedPin, onUnlock, null, onCancel);
    }

    /**
     * Prompts for a new 4-digit PIN using the same D-pad keypad and returns it to {@code onPinEntered}.
     */
    static Dialog showNewPinPrompt(
            Activity activity,
            String title,
            String subtitle,
            Consumer<String> onPinEntered,
            Runnable onCancel) {
        return showDialogInternal(
                activity, Mode.APP_LOCK, title, subtitle, null, null, onPinEntered, onCancel);
    }

    private static Dialog showDialogInternal(
            Activity activity,
            Mode mode,
            String title,
            String subtitle,
            String expectedPin,
            Runnable onUnlock,
            Consumer<String> onPinEntered,
            Runnable onCancel) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        PinSession session = new PinSession(
                mode, "", expectedPin, onUnlock, onPinEntered, onCancel, dialog::dismiss);
        View view = buildKeypadView(activity, session, title, subtitle);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(view);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        }
        dialog.setCancelable(mode == Mode.APP_LOCK);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnKeyListener((d, keyCode, event) -> session.handleKeyEvent(event));
        dialog.setOnCancelListener(d -> {
            if (mode == Mode.APP_LOCK) session.notifyCancelOnly();
        });
        dialog.show();
        session.focusKeypad();
        return dialog;
    }

    private static View buildKeypadView(Context ctx, PinSession session, String title, String subtitle) {
        float density = ctx.getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(BACKDROP_COLOR);
        root.setClickable(true);
        root.setFocusable(false);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int padH = dp(density, 28);
        int padV = dp(density, 24);
        card.setPadding(padH, padV, padH, padV);
        card.setMinimumWidth(dp(density, 320));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(CARD_COLOR);
        cardBg.setCornerRadius(dp(density, 20));
        cardBg.setStroke(dp(density, 1), CARD_BORDER_COLOR);
        card.setBackground(cardBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(22f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        card.addView(titleView);

        TextView subtitleView = new TextView(ctx);
        subtitleView.setText(subtitle);
        subtitleView.setTextColor(0xB8FFFFFF);
        subtitleView.setTextSize(14f);
        subtitleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(density, 6);
        card.addView(subtitleView, subLp);

        LinearLayout dotsRow = new LinearLayout(ctx);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dotsLp.topMargin = dp(density, 18);
        dotsLp.bottomMargin = dp(density, 8);
        View[] dots = new View[PIN_LENGTH];
        int dotSize = dp(density, 14);
        int dotMargin = dp(density, 8);
        for (int i = 0; i < PIN_LENGTH; i++) {
            View dot = new View(ctx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dotSize, dotSize);
            lp.setMargins(dotMargin, 0, dotMargin, 0);
            dotsRow.addView(dot, lp);
            dots[i] = dot;
        }
        card.addView(dotsRow, dotsLp);

        TextView errorView = new TextView(ctx);
        errorView.setText(R.string.pin_lock_wrong);
        errorView.setTextColor(ERROR_COLOR);
        errorView.setTextSize(13f);
        errorView.setGravity(Gravity.CENTER);
        errorView.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.bottomMargin = dp(density, 10);
        card.addView(errorView, errLp);

        LinearLayout keypad = new LinearLayout(ctx);
        keypad.setOrientation(LinearLayout.VERTICAL);
        keypad.setGravity(Gravity.CENTER);

        String[][] labels = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {ctx.getString(R.string.pin_key_clear), "0", ctx.getString(R.string.pin_key_ok)}
        };
        int[][] ids = new int[4][3];
        TextView[][] buttons = new TextView[4][3];
        int btnW = dp(density, 78);
        int btnH = dp(density, 46);
        int btnMargin = dp(density, 5);

        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            for (int c = 0; c < 3; c++) {
                int id = View.generateViewId();
                ids[r][c] = id;
                TextView key = createKeyButton(ctx, density, id, labels[r][c], r == 3 && c != 1);
                final int rowIdx = r;
                final int colIdx = c;
                key.setOnClickListener(v -> session.onKeyButtonClicked(rowIdx, colIdx));
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(btnW, btnH);
                klp.setMargins(btnMargin, btnMargin, btnMargin, btnMargin);
                row.addView(key, klp);
                buttons[r][c] = key;
            }
            keypad.addView(row);
        }

        // Wire explicit 2D D-pad focus so navigation never stalls or escapes the overlay.
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 3; c++) {
                TextView key = buttons[r][c];
                key.setNextFocusUpId(ids[Math.max(0, r - 1)][c]);
                key.setNextFocusDownId(ids[Math.min(3, r + 1)][c]);
                key.setNextFocusLeftId(ids[r][Math.max(0, c - 1)]);
                key.setNextFocusRightId(ids[r][Math.min(2, c + 1)]);
            }
        }

        card.addView(keypad);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cardLp);

        session.bindViews(density, titleView, subtitleView, errorView, dots, buttons[0][0]);
        return root;
    }

    private static TextView createKeyButton(
            Context ctx, float density, int id, String label, boolean actionKey) {
        TextView tv = new TextView(ctx);
        tv.setId(id);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(actionKey ? 14f : 18f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(true);
        tv.setClickable(true);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(KEY_FILL);
        normal.setCornerRadius(dp(density, 12));
        normal.setStroke(dp(density, 1), KEY_BORDER);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(KEY_FOCUSED_FILL);
        focused.setCornerRadius(dp(density, 12));
        focused.setStroke(dp(density, 2), Color.WHITE);

        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, focused);
        bg.addState(new int[]{android.R.attr.state_pressed}, focused);
        bg.addState(new int[]{}, normal);
        tv.setBackground(bg);

        tv.setOnFocusChangeListener((v, hasFocus) -> {
            float scale = hasFocus ? 1.06f : 1f;
            v.setScaleX(scale);
            v.setScaleY(scale);
        });
        return tv;
    }

    private static int dp(float density, int value) {
        return Math.round(value * density);
    }

    static final class PinSession {
        private Mode mode;
        private String targetPkg;
        private String expectedPin;
        private Runnable onUnlock;
        private final Consumer<String> onPinEntered;
        private Runnable onCancel;
        private final Runnable dismissAction;
        private final StringBuilder entered = new StringBuilder(PIN_LENGTH);
        private boolean finished;

        private float density;
        private TextView titleView;
        private TextView subtitleView;
        private TextView errorView;
        private View[] dots;
        private View firstFocusView;

        PinSession(
                Mode mode,
                String targetPkg,
                String expectedPin,
                Runnable onUnlock,
                Runnable onCancel,
                Runnable dismissAction) {
            this(mode, targetPkg, expectedPin, onUnlock, null, onCancel, dismissAction);
        }

        PinSession(
                Mode mode,
                String targetPkg,
                String expectedPin,
                Runnable onUnlock,
                Consumer<String> onPinEntered,
                Runnable onCancel,
                Runnable dismissAction) {
            this.mode = mode;
            this.targetPkg = targetPkg == null ? "" : targetPkg;
            this.expectedPin = expectedPin;
            this.onUnlock = onUnlock;
            this.onPinEntered = onPinEntered;
            this.onCancel = onCancel;
            this.dismissAction = dismissAction;
        }

        void bindViews(
                float density,
                TextView titleView,
                TextView subtitleView,
                TextView errorView,
                View[] dots,
                View firstFocusView) {
            this.density = density;
            this.titleView = titleView;
            this.subtitleView = subtitleView;
            this.errorView = errorView;
            this.dots = dots;
            this.firstFocusView = firstFocusView;
            refreshDots(false);
        }

        void update(
                Mode mode,
                String targetPkg,
                String expectedPin,
                String title,
                String subtitle,
                Runnable onUnlock,
                Runnable onCancel) {
            String newTargetPkg = targetPkg == null ? "" : targetPkg;
            boolean contextChanged = this.mode != mode || !this.targetPkg.equals(newTargetPkg);
            this.mode = mode;
            this.targetPkg = newTargetPkg;
            this.expectedPin = expectedPin;
            this.onUnlock = onUnlock;
            this.onCancel = onCancel;
            if (contextChanged) {
                entered.setLength(0);
                finished = false;
                if (errorView != null) errorView.setVisibility(View.INVISIBLE);
                refreshDots(false);
            }
            if (titleView != null) titleView.setText(title);
            if (subtitleView != null) subtitleView.setText(subtitle);
        }

        void focusKeypad() {
            if (firstFocusView != null) {
                firstFocusView.post(() -> {
                    if (firstFocusView != null) firstFocusView.requestFocus();
                });
            }
        }

        void onKeyButtonClicked(int row, int col) {
            if (row < 3) {
                appendDigit(row * 3 + col + 1);
            } else if (col == 0) {
                backspace();
            } else if (col == 1) {
                appendDigit(0);
            } else {
                submit();
            }
        }

        boolean handleKeyEvent(KeyEvent event) {
            KeyAction action = classifyKey(mode, event.getKeyCode());
            switch (action) {
                case PASS_POWER:
                case PASS_DPAD:
                    return false;
                case DIGIT:
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        appendDigit(digitForKeyCode(event.getKeyCode()));
                    }
                    return true;
                case BACKSPACE:
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        backspace();
                    }
                    return true;
                case CANCEL:
                    if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                        cancel();
                    }
                    return true;
                case SWALLOW:
                default:
                    return true;
            }
        }

        private void appendDigit(int digit) {
            if (finished || digit < 0 || digit > 9 || entered.length() >= PIN_LENGTH) return;
            if (errorView != null) errorView.setVisibility(View.INVISIBLE);
            entered.append((char) ('0' + digit));
            refreshDots(false);
            if (entered.length() == PIN_LENGTH) submit();
        }

        private void backspace() {
            if (finished) return;
            if (errorView != null) errorView.setVisibility(View.INVISIBLE);
            if (entered.length() > 0) {
                entered.deleteCharAt(entered.length() - 1);
            }
            refreshDots(false);
        }

        private void submit() {
            if (finished) return;
            String candidate = entered.toString();
            if (onPinEntered != null) {
                if (PinLockSchedule.isValidPin(candidate)) {
                    finished = true;
                    if (dismissAction != null) dismissAction.run();
                    onPinEntered.accept(candidate);
                    return;
                }
            } else if (entered.length() == PIN_LENGTH
                    && PinLockSchedule.verifyPin(expectedPin, candidate)) {
                finished = true;
                Runnable unlock = onUnlock;
                if (dismissAction != null) dismissAction.run();
                if (unlock != null) unlock.run();
                return;
            }
            entered.setLength(0);
            refreshDots(true);
            if (errorView != null) errorView.setVisibility(View.VISIBLE);
        }

        private void cancel() {
            if (finished || mode != Mode.APP_LOCK) return;
            finished = true;
            Runnable cancel = onCancel;
            if (dismissAction != null) dismissAction.run();
            if (cancel != null) cancel.run();
        }

        void notifyCancelOnly() {
            if (finished) return;
            finished = true;
            if (onCancel != null) onCancel.run();
        }

        int enteredLength() {
            return entered.length();
        }

        boolean isFinished() {
            return finished;
        }

        private void refreshDots(boolean error) {
            if (dots == null) return;
            int filled = entered.length();
            for (int i = 0; i < dots.length; i++) {
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.OVAL);
                if (error) {
                    bg.setColor(ERROR_COLOR);
                } else if (i < filled) {
                    bg.setColor(ACCENT_COLOR);
                } else {
                    bg.setColor(DOT_EMPTY_FILL);
                    bg.setStroke(dp(density, 1), DOT_EMPTY_BORDER);
                }
                dots[i].setBackground(bg);
            }
        }
    }
}
