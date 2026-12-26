package com.gathin.tvhome.prayer;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pauses what is playing and later resumes only that. As a notification listener it does nothing with notifications. */
public class PlayingApps extends NotificationListenerService {
    static boolean allowed(Context ctx) {
        String on = android.provider.Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(ctx, PlayingApps.class).flattenToString());
    }

    /** The apps it asked to pause: those that were playing. */
    static List<MediaController> pause(Context ctx) {
        List<MediaController> paused = new ArrayList<>();
        for (MediaController c : sessions(ctx)) {
            PlaybackState s = c.getPlaybackState();
            if (s == null || c.getPackageName().equals(ctx.getPackageName())) continue;
            if (s.getState() != PlaybackState.STATE_PLAYING && s.getState() != PlaybackState.STATE_BUFFERING) continue;
            c.getTransportControls().pause();
            paused.add(c);
        }
        return paused;
    }

    /** Resumes one that is still paused; one the viewer closed, or that went on by itself, is left alone. */
    static void resume(List<MediaController> paused) {
        for (MediaController c : paused) if (isPaused(c)) c.getTransportControls().play();
    }

    /** Live TV and HDMI: still playing after being asked, and with no pause to offer. */
    static boolean cannotPause(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING
                && (s.getActions() & (PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE)) == 0;
    }

    static boolean isPaused(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PAUSED;
    }

    private static List<MediaController> sessions(Context ctx) {
        try {
            return ((MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE))
                    .getActiveSessions(new ComponentName(ctx, PlayingApps.class));
        } catch (SecurityException e) {
            Log.w("Prayer.PlayingApps", "not allowed to see the playing app");
            return Collections.emptyList();
        }
    }
}
