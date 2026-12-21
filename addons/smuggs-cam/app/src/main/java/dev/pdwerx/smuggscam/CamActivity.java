package dev.pdwerx.smuggscam;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Opens the resort's mountain webcams in the installed YouTube app.
 *
 * The resort's webcam page serves the cameras as YouTube livestreams. YouTube refuses WebView
 * embeds of them on Android TV (player error 153, whatever user agent the WebView presents), so
 * the app hands the channel's live URL to the YouTube app, which plays it with the TV's own
 * player. The card and the app tile both open here; the screen shows the banner artwork and one
 * button per camera, and OK opens that camera in YouTube.
 */
public class CamActivity extends Activity {

    /** The YouTube channel IDs the resort's webcam page embeds, one per camera. */
    private static final String[] CHANNELS = {
            "UCrAloHbA_PX8bZsMDPfqawA",   // Smugglers' Notch (the mountain cam)
            "UCwH2utPZMAkEyLqVgFZJc6Q",   // Smugglers' Notch Village
    };

    /** The palette the banner artwork carries: the card's accent, and a night-mountain slate. */
    private static final int ACCENT = 0xFF3D7AB5;
    private static final int SLATE = 0xFF2C4A69;
    private static final int NIGHT_TOP = 0xFF102439;
    private static final int NIGHT_BOTTOM = 0xFF1B3A5C;
    private static final int SKY_TEXT = 0xFFB9CFE4;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int[] names = {R.string.cam_mountain, R.string.cam_village};

        GradientDrawable night = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{NIGHT_TOP, NIGHT_BOTTOM});
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        column.setBackground(night);
        column.setPadding(0, dp(24), 0, dp(24));

        ImageView banner = new ImageView(this);
        banner.setImageResource(R.drawable.banner);
        // The banner shares the buttons' corner radius so the screen speaks one shape.
        banner.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(14));
            }
        });
        banner.setClipToOutline(true);
        column.addView(banner, new LinearLayout.LayoutParams(dp(340), dp(191)));

        TextView caption = new TextView(this);
        caption.setText(R.string.picker_caption);
        caption.setTextColor(SKY_TEXT);
        caption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        caption.setLetterSpacing(0.12f);
        caption.setAllCaps(true);
        LinearLayout.LayoutParams captionLayout = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        captionLayout.topMargin = dp(24);
        caption.setLayoutParams(captionLayout);
        column.addView(caption);

        for (int i = 0; i < CHANNELS.length; i++) {
            final int camera = i;
            Button button = cameraButton(names[i]);
            // The channel's /live URL is the video the channel is streaming right now; the YouTube
            // app resolves it to its own player.
            button.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/channel/" + CHANNELS[camera] + "/live"))));
            column.addView(button);
            if (i == 0) {
                button.requestFocus();
            }
        }
        setContentView(column);
    }

    /**
     * One rounded camera button. Focus is the whole interaction on a TV, so the focused button
     * turns accent blue, gains a white ring, and lifts slightly; idle it rests in quiet slate.
     */
    private Button cameraButton(int name) {
        Button button = new Button(this);
        button.setText(name);
        button.setAllCaps(true);
        button.setTextColor(Color.WHITE);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        button.setLetterSpacing(0.1f);
        // The focus look below is fill plus scale; the default elevation shadow would muddy it.
        button.setStateListAnimator(null);
        button.setBackground(buttonLook());
        button.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(dp(420), dp(58));
        layout.topMargin = dp(24);
        button.setLayoutParams(layout);
        button.setOnFocusChangeListener((v, focused) -> v.animate().scaleX(focused ? 1.06f : 1f)
                .scaleY(focused ? 1.06f : 1f).setDuration(120).start());
        return button;
    }

    /** Idle: quiet slate; focused: the card's accent with a white ring, unmistakable at 10 feet. */
    private Drawable buttonLook() {
        GradientDrawable idle = rounded(SLATE);
        GradientDrawable focused = rounded(ACCENT);
        focused.setStroke(dp(2), Color.WHITE);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[0], idle);
        return states;
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(14));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
