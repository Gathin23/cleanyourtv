package dev.pdwerx.smuggscam;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

/**
 * Opens the resort's mountain webcams in the installed YouTube app.
 *
 * The resort's webcam page serves the cameras as YouTube livestreams. YouTube refuses WebView
 * embeds of them on Android TV (player error 153, whatever user agent the WebView presents), so
 * the app hands the channel's live URL to the YouTube app, which plays it with the TV's own
 * player. The card and the app tile both open here; the screen shows one button per camera, and OK
 * opens that camera in YouTube.
 */
public class CamActivity extends Activity {

    /** The YouTube channel IDs the resort's webcam page embeds, one per camera. */
    private static final String[] CHANNELS = {
            "UCrAloHbA_PX8bZsMDPfqawA",   // Smugglers' Notch (the mountain cam)
            "UCwH2utPZMAkEyLqVgFZJc6Q",   // Smugglers' Notch Village
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int[] names = {R.string.cam_mountain, R.string.cam_village};
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(48, 48, 48, 48);

        for (int i = 0; i < CHANNELS.length; i++) {
            final int camera = i;
            Button button = new Button(this);
            button.setText(names[i]);
            // The channel's /live URL is the video the channel is streaming right now; the YouTube
            // app resolves it to its own player.
            button.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/channel/" + CHANNELS[camera] + "/live"))));
            column.addView(button);
        }
        setContentView(column);
    }
}
