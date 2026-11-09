package com.majnioui.tv.prayer;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class PrayerAlertActivity extends Activity {
    private static final String TAG = "PrayerAlertActivity";
    private static final int CARD_WIDTH_DP = 400;
    private static final int MARGIN_RIGHT_DP = 28;
    private static final int MARGIN_TOP_DP = 24;
    private static final int TIMEOUT_SECONDS_NOTIF = 12;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView timerView;
    private MediaPlayer mediaPlayer;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private boolean isAdhanMode = false;
    private int secondsRemaining = TIMEOUT_SECONDS_NOTIF;

    private final AudioManager.OnAudioFocusChangeListener focusChangeListener = focusChange -> {
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
            stopAdhanAndFinish();
        }
    };

    private final Runnable countdownRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdhanMode) {
                secondsRemaining--;
                if (secondsRemaining <= 0) {
                    stopAdhanAndFinish();
                } else {
                    if (timerView != null) {
                        timerView.setText(secondsRemaining + "s");
                    }
                    handler.postDelayed(this, 1000);
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        SharedPreferences prefs = getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE);
        boolean playAdhanConfig = getResources().getBoolean(R.bool.play_adhan);
        isAdhanMode = prefs.getBoolean("play_adhan", playAdhanConfig);

        String rawName = getIntent().getStringExtra(PrayerScheduler.EXTRA_PRAYER_NAME);
        String time = getIntent().getStringExtra(PrayerScheduler.EXTRA_PRAYER_TIME);
        String place = getIntent().getStringExtra(PrayerScheduler.EXTRA_PLACE);
        if (rawName == null) rawName = "Fajr";
        if (time == null) time = "";
        if (place == null) place = getString(R.string.place);

        int idx = PrayerScheduler.getPrayerIndex(rawName);
        String displayName = idx >= 0 ? getString(PrayerScheduler.NAME_RES[idx]) : rawName;
        int iconRes = idx >= 0 ? PrayerScheduler.ICONS[idx] : R.drawable.icon;
        String arabicText = idx >= 0 ? PrayerScheduler.ARABIC[idx] : "";

        Typeface font = getResources().getFont(R.font.thmanyah);
        int accent = getColor(R.color.accent);

        // Card Container
        LinearLayout card = new LinearLayout(this);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF012171E); // 94% dark acrylic
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1.2f), isAdhanMode ? 0x662BB673 : 0x33FFFFFF);
        card.setBackground(bg);

        // Icon Box
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        int boxSize = dp(46);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(boxSize, boxSize);
        blp.setMarginEnd(dp(14));
        iconBox.setLayoutParams(blp);
        GradientDrawable iconBoxBg = new GradientDrawable();
        iconBoxBg.setColor(isAdhanMode ? 0x332BB673 : 0x22FFFFFF);
        iconBoxBg.setCornerRadius(dp(12));
        iconBox.setBackground(iconBoxBg);

        ImageView iconView = new ImageView(this);
        iconView.setImageResource(iconRes);
        iconView.setImageTintList(ColorStateList.valueOf(isAdhanMode ? 0xFF4ADE80 : accent));
        iconBox.addView(iconView, new LinearLayout.LayoutParams(dp(26), dp(26)));
        card.addView(iconBox);

        // Text Column
        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        infoCol.setLayoutParams(clp);

        // Title row
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView arabicView = new TextView(this);
        arabicView.setText(arabicText.isEmpty() ? displayName : "حان الآن موعد صلاة " + arabicText);
        arabicView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        arabicView.setTextColor(Color.WHITE);
        arabicView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 700, false) : font);
        titleRow.addView(arabicView);
        infoCol.addView(titleRow);

        // Subtitle row (Makkah Adhan note or Place · Time)
        TextView subView = new TextView(this);
        if (isAdhanMode) {
            subView.setText("أذان الحرم المكي الشريف · اضغط EXIT للإلغاء");
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            subView.setTextColor(0xFF4ADE80);
        } else {
            subView.setText(time + " · " + place);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            subView.setTextColor(0xCCFFFFFF);
        }
        subView.setPadding(0, dp(2), 0, 0);
        infoCol.addView(subView);
        card.addView(infoCol);

        // Countdown or Exit badge
        timerView = new TextView(this);
        if (isAdhanMode) {
            timerView.setText("EXIT");
            timerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            timerView.setTextColor(0xAAFFFFFF);
            timerView.setBackground(new GradientDrawable() {{
                setColor(0x28FFFFFF);
                setCornerRadius(dp(6));
            }});
            timerView.setPadding(dp(7), dp(3), dp(7), dp(3));
        } else {
            timerView.setText(secondsRemaining + "s");
            timerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            timerView.setTextColor(0x80FFFFFF);
            timerView.setPadding(dp(6), 0, 0, 0);
        }
        card.addView(timerView);

        ViewGroup.LayoutParams vlp = new ViewGroup.LayoutParams(dp(CARD_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT);
        setContentView(card, vlp);

        applyWindowPosition();

        if (isAdhanMode) {
            startAdhanWithAudioFocus();
        } else {
            handler.postDelayed(countdownRunnable, 1000);
        }
    }

    private void startAdhanWithAudioFocus() {
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            AudioAttributes playbackAttributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                        .setAudioAttributes(playbackAttributes)
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener(focusChangeListener)
                        .build();
                audioManager.requestAudioFocus(focusRequest);
            } else {
                audioManager.requestAudioFocus(focusChangeListener, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE);
            }

            try {
                mediaPlayer = MediaPlayer.create(this, R.raw.adhan_makkah);
                if (mediaPlayer != null) {
                    mediaPlayer.setAudioAttributes(playbackAttributes);
                    mediaPlayer.setOnCompletionListener(mp -> stopAdhanAndFinish());
                    mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                        stopAdhanAndFinish();
                        return true;
                    });
                    mediaPlayer.start();
                } else {
                    Log.w(TAG, "Failed to initialize adhan MediaPlayer");
                }
            } catch (Exception e) {
                Log.e(TAG, "Adhan playback error", e);
            }
        }
    }

    private void stopAdhanAndFinish() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
                mediaPlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
        }

        if (audioManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                    audioManager.abandonAudioFocusRequest(focusRequest);
                } else {
                    audioManager.abandonAudioFocus(focusChangeListener);
                }
            } catch (Exception ignored) {
            }
            audioManager = null;
        }

        handler.removeCallbacks(countdownRunnable);
        finish();
    }

    private void applyWindowPosition() {
        Window window = getWindow();
        if (window != null) {
            window.setGravity(Gravity.TOP | Gravity.RIGHT);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = dp(CARD_WIDTH_DP);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.x = dp(MARGIN_RIGHT_DP);
            lp.y = dp(MARGIN_TOP_DP);
            window.setAttributes(lp);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Any remote press (EXIT, BACK, OK, DPAD) immediately terminates the Adhan and dismisses
        stopAdhanAndFinish();
        return true;
    }

    @Override
    protected void onDestroy() {
        stopAdhanAndFinish();
        super.onDestroy();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
