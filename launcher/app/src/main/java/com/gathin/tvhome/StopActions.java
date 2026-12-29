package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.util.function.BiConsumer;

/** The companion owns eligibility, confirmation and optional accessibility support. */
final class StopActions {
    private static final String TOOL = "com.lionlev.tv.capacity";

    static void add(Activity host, String pkg, BiConsumer<Integer, Runnable> menu) {
        PackageManager pm = host.getPackageManager();
        if (pm.checkSignatures(host.getPackageName(), TOOL) != PackageManager.SIGNATURE_MATCH) return;
        try {
            ApplicationInfo tool = pm.getApplicationInfo(TOOL, PackageManager.GET_META_DATA);
            if (!tool.enabled || tool.metaData == null || !tool.metaData.getBoolean("stop_actions")) return;
            int flags = pm.getApplicationInfo(pkg, 0).flags;
            if (!TOOL.equals(pkg) && (flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0)
                menu.accept(R.string.quick_stop, () -> open(host, pkg));
            menu.accept(R.string.running_apps, () -> open(host, null));
        } catch (PackageManager.NameNotFoundException ignored) {
            // The tile or companion was removed.
        }
    }

    private static void open(Activity host, String pkg) {
        Intent intent = new Intent().setClassName(TOOL, TOOL + ".StatsActivity");
        if (pkg == null) intent.putExtra("running", true);
        else intent.putExtra("target", pkg);
        try {
            host.startActivityForResult(intent, 490);
        } catch (RuntimeException unavailable) {
            // The companion may have been removed while the menu was open.
        }
    }
}
