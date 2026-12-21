package dev.pdwerx.smuggscam;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Shows the resort's mountain webcams, which smuggs.com serves as YouTube livestream embeds.
 *
 * The card and the app tile both open here. The camera picker starts visible so the D-pad can
 * choose a camera; after a pick it hides and the stream fills the screen. Back brings the picker
 * back, and Back on the picker leaves the app.
 */
public class CamActivity extends Activity {

    /** The YouTube channel IDs the resort's webcam page embeds, one per camera. */
    private static final String[] CHANNELS = {
            "UCrAloHbA_PX8bZsMDPfqawA",   // Smugglers' Notch (the mountain cam)
            "UCwH2utPZMAkEyLqVgFZJc6Q",   // Smugglers' Notch Village
    };

    private WebView webView;
    private LinearLayout picker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        // The embed would otherwise wait for a tap before playing, which a remote cannot give it.
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.loadUrl(embed(0));

        picker = buildPicker();
        picker.setVisibility(View.VISIBLE);

        FrameLayout root = new FrameLayout(this);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(picker, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    /** The livestream embed URL for one channel: autoplay, since the remote presses OK already. */
    private String embed(int camera) {
        return "https://www.youtube.com/embed/live_stream?channel=" + CHANNELS[camera] + "&autoplay=1";
    }

    /** The picker bar: one button per camera, over the stream, hidden once a camera is chosen. */
    private LinearLayout buildPicker() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xCC10263E);
        bar.setPadding(24, 16, 24, 16);

        int[] names = {R.string.cam_mountain, R.string.cam_village};
        for (int i = 0; i < CHANNELS.length; i++) {
            final int camera = i;
            Button button = new Button(this);
            button.setText(names[i]);
            button.setOnClickListener(v -> {
                webView.loadUrl(embed(camera));
                picker.setVisibility(View.GONE);
                webView.requestFocus();
            });
            bar.addView(button);
        }
        return bar;
    }

    @Override
    public void onBackPressed() {
        if (picker.getVisibility() == View.GONE) {
            picker.setVisibility(View.VISIBLE);
            picker.getChildAt(0).requestFocus();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        // A 1 GB TV has no memory to spare for a hidden player.
        webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }
}
