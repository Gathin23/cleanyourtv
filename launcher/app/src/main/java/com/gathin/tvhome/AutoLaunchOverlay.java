package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Objects;

/**
 * Non-focusable top-right glass countdown banner rendered via {@code TYPE_ACCESSIBILITY_OVERLAY}
 * before daily auto-launch switches away from a foreground app.
 */
final class AutoLaunchOverlay {

    static final int COUNTDOWN_SECONDS = 5;
    static final long TICK_INTERVAL_MS = 1_000L;

    private static final int CARD_COLOR = 0xEB131A26;
    private static final int CARD_BORDER_COLOR = 0x38FFFFFF;
    private static final int ACCENT_COLOR = 0xFF6EC1FF;

    private final Context context;
    private final WindowManager windowManager;
    private final CountdownState state = new CountdownState();
    private Handler mainHandler;
    private View overlayView;
    private TextView messageView;
    private String activeTimeLabel = "";
    private String activeAppLabel = "";
    private Runnable onLaunchNow;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isShowing()) return;
            if (state.tick()) {
                Runnable launch = onLaunchNow;
                onLaunchNow = null;
                removeOverlayView();
                if (launch != null) launch.run();
                return;
            }
            updateMessage();
            mainHandler().postDelayed(this, TICK_INTERVAL_MS);
        }
    };

    AutoLaunchOverlay(Context context) {
        this.context = context;
        this.windowManager = context != null ? context.getSystemService(WindowManager.class) : null;
    }

    /** Pure countdown state machine, independent of Android views and loopers for unit testing. */
    static final class CountdownState {
        private boolean showing;
        private int remainingSeconds;
        private String targetPkg = "";
        private String dateKey = "";

        void start(String targetPkg, String dateKey) {
            this.showing = true;
            this.remainingSeconds = COUNTDOWN_SECONDS;
            this.targetPkg = targetPkg == null ? "" : targetPkg;
            this.dateKey = dateKey == null ? "" : dateKey;
        }

        boolean tick() {
            if (!showing) return false;
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                clear();
                return true;
            }
            return false;
        }

        boolean cancelByUser() {
            if (!showing) return false;
            clear();
            return true;
        }

        private void clear() {
            showing = false;
            remainingSeconds = 0;
            targetPkg = "";
            dateKey = "";
        }

        boolean isShowing() {
            return showing;
        }

        boolean isShowingFor(String targetPkg, String dateKey) {
            return showing
                    && Objects.equals(this.targetPkg, targetPkg == null ? "" : targetPkg)
                    && Objects.equals(this.dateKey, dateKey == null ? "" : dateKey);
        }

        int remainingSeconds() {
            return remainingSeconds;
        }

        String targetPkg() {
            return targetPkg;
        }

        String dateKey() {
            return dateKey;
        }
    }

    private Handler mainHandler() {
        if (mainHandler == null) mainHandler = new Handler(Looper.getMainLooper());
        return mainHandler;
    }

    boolean isShowing() {
        return state.isShowing() && overlayView != null;
    }

    boolean isShowingFor(String targetPkg, String dateKey) {
        return isShowing() && state.isShowingFor(targetPkg, dateKey);
    }

    String activeDateKey() {
        return state.dateKey();
    }

    void show(String targetPkg, int targetMin, String dateKey, Runnable onLaunchNow) {
        if (windowManager == null || context == null || targetPkg == null || targetPkg.trim().isEmpty()) {
            return;
        }
        if (isShowingFor(targetPkg, dateKey)) {
            this.onLaunchNow = onLaunchNow;
            return;
        }
        hide();

        activeTimeLabel = PinLockOverlay.formatMinuteOfDay(targetMin);
        activeAppLabel = PinLockOverlay.resolveAppLabel(context, targetPkg);
        state.start(targetPkg, dateKey);
        this.onLaunchNow = onLaunchNow;

        float density = context.getResources().getDisplayMetrics().density;
        BannerViews views = buildBannerView(context, density);
        WindowManager.LayoutParams lp = createOverlayParams(density);
        try {
            windowManager.addView(views.root, lp);
        } catch (RuntimeException ignored) {
            state.cancelByUser();
            this.onLaunchNow = null;
            return;
        }
        overlayView = views.root;
        messageView = views.messageView;
        updateMessage();
        mainHandler().postDelayed(tickRunnable, TICK_INTERVAL_MS);
    }

    boolean cancelByUser() {
        if (!isShowing()) return false;
        if (mainHandler != null) mainHandler.removeCallbacks(tickRunnable);
        state.cancelByUser();
        onLaunchNow = null;
        removeOverlayView();
        return true;
    }

    void hide() {
        if (mainHandler != null) mainHandler.removeCallbacks(tickRunnable);
        state.cancelByUser();
        onLaunchNow = null;
        removeOverlayView();
    }

    private void updateMessage() {
        if (messageView == null || context == null || !state.isShowing()) return;
        messageView.setText(context.getString(
                R.string.auto_launch_countdown,
                activeTimeLabel,
                activeAppLabel,
                state.remainingSeconds()));
    }

    private void removeOverlayView() {
        View view = overlayView;
        overlayView = null;
        messageView = null;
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

    private static WindowManager.LayoutParams createOverlayParams(float density) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(density, 28);
        lp.y = dp(density, 24);
        return lp;
    }

    private static BannerViews buildBannerView(Context ctx, float density) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int padH = dp(density, 18);
        int padV = dp(density, 12);
        card.setPadding(padH, padV, padH, padV);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(CARD_COLOR);
        cardBg.setCornerRadius(dp(density, 16));
        cardBg.setStroke(dp(density, 1), CARD_BORDER_COLOR);
        card.setBackground(cardBg);
        card.setElevation(dp(density, 10));

        View dot = new View(ctx);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(ACCENT_COLOR);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(density, 8), dp(density, 8));
        dotLp.setMarginEnd(dp(density, 10));
        card.addView(dot, dotLp);

        TextView text = new TextView(ctx);
        text.setTextColor(Color.WHITE);
        text.setTextSize(15f);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setSingleLine(true);
        card.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return new BannerViews(card, text);
    }

    private static int dp(float density, int value) {
        return Math.round(value * density);
    }

    private static final class BannerViews {
        final View root;
        final TextView messageView;

        BannerViews(View root, TextView messageView) {
            this.root = root;
            this.messageView = messageView;
        }
    }
}
