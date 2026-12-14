package com.gathin.tvhome;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.UserManager;

/**
 * Home at the very start of boot. Some firmware (Hisense/VIDAA) starts the Home activity before the user is
 * unlocked, and then only a direct-boot-aware HOME activity can be chosen: the stock launcher is, this app's
 * MainActivity is not (it reads SharedPreferences in credential-encrypted storage), so the stock launcher came
 * up first at every power-on and this one only after it.
 *
 * This activity is direct-boot aware and touches no storage: it waits until the user is unlocked (usually
 * already the case by the time the process is up), opens MainActivity and closes. It is disabled in the
 * manifest; MainActivity enables it only while {@code boot_direct_home} is set, so other TVs never gain an
 * extra HOME candidate.
 */
public class BootHomeActivity extends Activity {
    private BroadcastReceiver unlocked;
    private boolean forwarded;

    /**
     * Package-manager state for this component: ENABLED when the switch is on, DEFAULT (manifest disabled)
     * when off. Visible for tests.
     */
    static int enabledSetting(boolean on) {
        return on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
    }

    /** Apply {@link #enabledSetting(boolean)} for this package; no-op when already in that state. */
    static void applyEnabled(Context ctx, boolean on) {
        ComponentName handler = new ComponentName(ctx, BootHomeActivity.class);
        PackageManager pm = ctx.getPackageManager();
        int want = enabledSetting(on);
        if (pm.getComponentEnabledSetting(handler) != want) {
            pm.setComponentEnabledSetting(handler, want, PackageManager.DONT_KILL_APP);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UserManager users = (UserManager) getSystemService(Context.USER_SERVICE);
        if (users == null || users.isUserUnlocked()) {
            forward();
            return;
        }
        unlocked = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                forward();
            }
        };
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        // Unlocked between the check and the registration: the broadcast is gone, so look again.
        if (users.isUserUnlocked()) forward();
    }

    private void forward() {
        if (forwarded) return;
        forwarded = true;
        Intent home = new Intent(getIntent());
        home.setComponent(new ComponentName(this, MainActivity.class));
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        if (unlocked != null) {
            try {
                unregisterReceiver(unlocked);
            } catch (IllegalArgumentException ignored) {
                // already gone
            }
            unlocked = null;
        }
        super.onDestroy();
    }
}
