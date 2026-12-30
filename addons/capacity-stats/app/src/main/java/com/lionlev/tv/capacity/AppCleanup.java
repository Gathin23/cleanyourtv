package com.lionlev.tv.capacity;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.io.StringReader;
import java.util.function.Consumer;

/** Manual background-process requests only. Never force-stop, clear data or run shell commands. */
final class AppCleanup {
    private final Activity activity;
    private final SharedPreferences preferences;
    private AlertDialog dialog;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean busy;
    private volatile DiagnosticSource loadingSource;
    private int generation;
    AppCleanup(Activity activity) {
        this.activity = activity;
        preferences = activity.getSharedPreferences("cleanup", Activity.MODE_PRIVATE);
    }
    private static final class App {
        final String name, label;
        final boolean protectedApp, direct;
        App(String name, String label, boolean protectedApp, boolean direct) {
            this.name = name; this.label = label; this.protectedApp = protectedApp; this.direct = direct;
        }
    }
    private List<App> apps(Set<String> running) {
        PackageManager pm = activity.getPackageManager();
        Set<String> homes = new HashSet<>();
        List<ResolveInfo> activities = new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0));
        for (ResolveInfo info : activities)
            homes.add(info.activityInfo.packageName);
        activities.addAll(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0));
        List<App> result = new ArrayList<>(); Set<String> seen = new HashSet<>();
        for (ResolveInfo info : activities) {
            ApplicationInfo app = info.activityInfo.applicationInfo;
            boolean system = (app.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            if (app.enabled && (app.flags & ApplicationInfo.FLAG_STOPPED) == 0 && running.contains(app.packageName)
                    && seen.add(app.packageName)) result.add(new App(app.packageName, app.loadLabel(pm).toString(),
                    CleanupPolicy.protectedApp(app.packageName, activity.getPackageName(), homes),
                    CleanupPolicy.eligible(app.packageName, system, activity.getPackageName(), homes)));
        }
        result.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        return result;
    }
    private void load(Consumer<List<App>> ready) {
        int token = ++generation;
        DiagnosticSource diagnostic = new DiagnosticSource(); loadingSource = diagnostic;
        dialog = new AlertDialog.Builder(activity).setMessage(R.string.loading)
                .setNegativeButton(android.R.string.cancel, (d, w) -> { generation++; diagnostic.close(); }).create();
        dialog.setOnCancelListener(d -> { generation++; diagnostic.close(); });
        FocusUi.show(dialog);
        new Thread(() -> {
            List<App> result = null;
            try {
                String dump = diagnostic.dump("activity", "processes");
                if (dump.contains("ACTIVITY MANAGER RUNNING PROCESSES") && !dump.contains("Permission Denial"))
                    result = apps(ProcessMemory.runningPackages(new StringReader(dump)));
            } catch (Exception ignored) { }
            finally { diagnostic.close(); if (loadingSource == diagnostic) loadingSource = null; }
            List<App> found = result;
            ui.post(() -> {
                if (token != generation || activity.isFinishing()) return;
                dialog.dismiss();
                if (found == null) message(activity.getString(R.string.permission_needed)); else ready.accept(found);
            });
        }, "capacity-app-snapshot").start();
    }
    private Set<String> exceptions() { return new HashSet<>(preferences.getStringSet("exceptions", new HashSet<>())); }
    void exceptionsDialog() {
        load(this::exceptionsDialog);
    }
    private void exceptionsDialog(List<App> apps) {
        Set<String> saved = exceptions();
        String[] labels = new String[apps.size()]; boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = label(apps.get(i), saved); checked[i] = apps.get(i).protectedApp || saved.contains(apps.get(i).name);
        }
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.exceptions_title)
                .setMultiChoiceItems(labels, checked, (d, which, value) -> {
                    checked[which] = apps.get(which).protectedApp || value;
                    ((AlertDialog) d).getListView().setItemChecked(which, checked[which]);
                })
                .setPositiveButton(R.string.save, (d, w) -> {
                    for (int i = 0; i < apps.size(); i++) {
                        if (apps.get(i).protectedApp) continue;
                        if (checked[i]) saved.add(apps.get(i).name); else saved.remove(apps.get(i).name);
                    }
                    preferences.edit().putStringSet("exceptions", saved).apply();
                }).setNegativeButton(android.R.string.cancel, null)
                .setMessage(apps.isEmpty() ? activity.getString(R.string.no_candidates) : null).create();
        FocusUi.show(dialog);
    }
    static boolean safeTarget(android.content.Context context, String name) {
        PackageManager pm = context.getPackageManager();
        try {
            ApplicationInfo info = pm.getApplicationInfo(name, 0);
            AudioManager audio = context.getSystemService(AudioManager.class);
            if (!info.enabled || audio == null || audio.isMusicActive()
                    || pm.getLeanbackLaunchIntentForPackage(name) == null) return false;
            Set<String> homes = new HashSet<>();
            for (ResolveInfo home : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
                homes.add(home.activityInfo.packageName);
            }
            boolean system = (info.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            return CleanupPolicy.eligible(name, system, context.getPackageName(), homes)
                    && !context.getSharedPreferences("cleanup", Activity.MODE_PRIVATE)
                    .getStringSet("exceptions", new HashSet<>()).contains(name);
        } catch (PackageManager.NameNotFoundException | SecurityException missing) {
            return false;
        }
    }

    void configureAssistant() {
        boolean enabled = StopAssistant.ready(activity);
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.assist_title)
                .setMessage(R.string.stop_description)
                .setPositiveButton(enabled ? R.string.disable_assist : R.string.enable_assist, (d, w) -> {
                    preferences.edit().putBoolean("assist", !enabled).apply();
                    if (StopAssistant.active != null) StopAssistant.active.cancel();
                    if (enabled && StopAssistant.active != null) StopAssistant.active.disableSelf();
                    if (!enabled && StopAssistant.active == null) {
                        try {
                            activity.startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        } catch (RuntimeException missing) {
                            preferences.edit().putBoolean("assist", false).apply();
                            message(activity.getString(R.string.settings_missing));
                        }
                    }
                }).setNegativeButton(android.R.string.cancel, null).create();
        FocusUi.show(dialog);
    }

    void quickStop(String pkg) {
        if (!safeTarget(activity, pkg)) {
            message(activity.getString(R.string.stop_cancelled));
        } else if (StopAssistant.ready(activity)) {
            StopAssistant.active.start(activity, java.util.Collections.singletonList(pkg));
        } else {
            openDetails(pkg);
        }
    }

    private void confirmAll(List<App> apps) {
        List<String> names = new ArrayList<>();
        StringBuilder targets = new StringBuilder(activity.getString(R.string.stop_warning));
        for (App app : apps) {
            names.add(app.name);
            targets.append("\n").append(app.label).append(" (").append(app.name).append(")");
        }
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.stop_all).setMessage(targets)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.stop_all, (d, w) -> {
                    if (StopAssistant.ready(activity)) StopAssistant.active.start(activity, names);
                }).create();
        FocusUi.show(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    static final int DETAILS_REQUEST = 41;

    // Returning from Settings is not proof of closure. Read a fresh snapshot on every return.
    void forceStopPicker() {
        if (busy) return;
        if (playing()) { message(activity.getString(R.string.cleanup_playing)); return; }
        load(current -> {
            Set<String> excluded = exceptions();
            List<App> available = new ArrayList<>();
            for (App app : current) {
                if (CleanupPolicy.reviewable(app.name, app.direct, excluded)) available.add(app);
            }
            if (available.isEmpty()) {
                message(activity.getString(R.string.no_apps_to_close));
                return;
            }
            String[] labels = new String[available.size()];
            for (int i = 0; i < labels.length; i++) {
                App app = available.get(i);
                labels[i] = app.label + "  (" + app.name + ")";
            }
            boolean assisted = StopAssistant.ready(activity);
            AlertDialog.Builder picker = new AlertDialog.Builder(activity)
                    .setTitle(assisted ? R.string.force_stop : R.string.settings_title)
                    .setItems(labels, (d, which) -> quickStop(available.get(which).name))
                    .setNegativeButton(R.string.back, null);
            if (assisted) picker.setPositiveButton(R.string.stop_all, (d, w) -> confirmAll(available));
            dialog = picker.create();
            FocusUi.show(dialog);
        });
    }

    private void openDetails(String name) {
        if (playing()) { message(activity.getString(R.string.cleanup_playing)); return; }
        try {
            Intent details = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", name, null));
            activity.startActivityForResult(details, DETAILS_REQUEST);
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            message(activity.getString(R.string.settings_missing));
        }
    }

    void choose() {
        if (busy) return;
        if (playing()) { message(activity.getString(R.string.cleanup_playing)); return; }
        load(this::choose);
    }
    private String label(App app, Set<String> excluded) {
        String suffix = app.protectedApp ? activity.getString(R.string.app_protected)
                : excluded.contains(app.name) ? activity.getString(R.string.app_excepted)
                : !app.direct ? activity.getString(R.string.app_manual) : "";
        return suffix.isEmpty() ? app.label : app.label + " " + suffix;
    }
    private void choose(List<App> candidates) {
        Set<String> excluded = exceptions();
        if (candidates.isEmpty()) { message(activity.getString(R.string.no_candidates)); return; }
        List<App> available = new ArrayList<>();
        List<String> protectedLabels = new ArrayList<>();
        for (App app : candidates) {
            if (app.protectedApp || excluded.contains(app.name)) {
                protectedLabels.add(label(app, excluded));
            } else {
                available.add(app);
            }
        }
        showClosePicker(available, protectedLabels, new boolean[available.size()]);
    }
    private void showClosePicker(List<App> available, List<String> protectedLabels, boolean[] checked) {
        AlertDialog.Builder picker = new AlertDialog.Builder(activity).setTitle(R.string.choose_close)
                .setNegativeButton(android.R.string.cancel, null);
        if (available.isEmpty()) {
            picker.setMessage(R.string.no_apps_to_close);
        } else {
            String[] labels = new String[available.size()];
            for (int i = 0; i < available.size(); i++) {
                App app = available.get(i);
                labels[i] = app.direct && Build.VERSION.SDK_INT < 34
                        ? app.label : app.label + " " + activity.getString(R.string.app_manual);
            }
            picker.setMultiChoiceItems(labels, checked, (d, which, value) -> checked[which] = value)
                    .setPositiveButton(R.string.review, (d, which) -> {
                        List<App> selected = new ArrayList<>();
                        for (int i = 0; i < checked.length; i++) {
                            if (checked[i]) selected.add(available.get(i));
                        }
                        if (!selected.isEmpty()) confirm(selected);
                    });
        }
        if (!protectedLabels.isEmpty()) {
            picker.setNeutralButton(R.string.protected_apps, (d, which) -> {
                Runnable back = () -> showClosePicker(available, protectedLabels, checked);
                dialog = new AlertDialog.Builder(activity).setTitle(R.string.protected_apps)
                        .setMessage(String.join("\n", protectedLabels))
                        .setPositiveButton(android.R.string.ok, (list, button) -> back.run())
                        .setOnCancelListener(list -> back.run()).create();
                FocusUi.show(dialog);
            });
        }
        dialog = picker.create();
        FocusUi.show(dialog);
    }
    private void confirm(List<App> selected) {
        if (Build.VERSION.SDK_INT >= 34 || selected.stream().anyMatch(app -> !app.direct)) { settings(selected); return; }
        StringBuilder names = new StringBuilder();
        for (App app : selected) names.append("\n• ").append(app.label);
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.close_apps)
                .setMessage(activity.getString(R.string.cleanup_preview) + names)
                .setPositiveButton(R.string.close_apps, (d, w) -> close(selected))
                .setNeutralButton(R.string.app_settings, (d, w) -> settings(selected))
                .setNegativeButton(android.R.string.cancel, null).create();
        FocusUi.show(dialog);
    }
    private boolean playing() {
        AudioManager audio = activity.getSystemService(AudioManager.class);
        return audio != null && audio.isMusicActive();
    }
    private void close(List<App> selected) {
        if (playing()) { message(activity.getString(R.string.cleanup_playing)); return; }
        load(current -> close(selected, current));
    }
    private void close(List<App> selected, List<App> current) {
        if (playing()) { message(activity.getString(R.string.cleanup_playing)); return; }
        ActivityManager manager = activity.getSystemService(ActivityManager.class);
        if (manager == null) return;
        Set<String> allowed = new HashSet<>();
        for (App app : current) if (app.direct && !app.protectedApp) allowed.add(app.name);
        allowed.removeAll(exceptions()); // Recheck protection immediately before each batch.
        ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo(); manager.getMemoryInfo(before);
        int requested = 0, failed = 0;
        for (App app : selected) if (allowed.contains(app.name)) {
            try { manager.killBackgroundProcesses(app.name); requested++; }
            catch (SecurityException denied) { failed++; }
        }
        busy = true; int count = requested, errors = failed;
        ui.postDelayed(() -> {
            busy = false;
            ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo(); manager.getMemoryInfo(after);
            dialog = new AlertDialog.Builder(activity).setTitle(R.string.close_apps)
                    .setMessage(activity.getString(R.string.cleanup_result, count, errors, before.availMem / 1048576, after.availMem / 1048576))
                    .setPositiveButton(android.R.string.ok, null)
                    .setNeutralButton(R.string.app_settings, (d, w) -> settings(selected)).create();
            FocusUi.show(dialog);
        }, 1500);
    }
    private void settings(List<App> selected) {
        load(current -> {
            Set<String> excluded = exceptions();
            List<App> stillRunning = new ArrayList<>();
            for (App app : current) if (!app.protectedApp && !excluded.contains(app.name))
                for (App chosen : selected) if (chosen.name.equals(app.name)) { stillRunning.add(app); break; }
            if (stillRunning.isEmpty()) message(activity.getString(R.string.no_candidates)); else settingsCurrent(stillRunning);
        });
    }
    private void settingsCurrent(List<App> selected) {
        String[] labels = new String[selected.size()];
        for (int i = 0; i < selected.size(); i++) labels[i] = selected.get(i).label;
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.settings_title)
                .setItems(labels, (d, which) -> {
                    try {
                        activity.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + selected.get(which).name)));
                    } catch (android.content.ActivityNotFoundException missing) {
                        message(activity.getString(R.string.settings_missing));
                    }
                }).setNegativeButton(android.R.string.cancel, null).create();
        FocusUi.show(dialog);
    }
    private void message(String text) {
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.close_apps).setMessage(text)
                .setPositiveButton(android.R.string.ok, null).create(); FocusUi.show(dialog);
    }
    void pause() {
        generation++;
        DiagnosticSource diagnostic = loadingSource; if (diagnostic != null) diagnostic.close();
        ui.removeCallbacksAndMessages(null); busy = false; if (dialog != null) { dialog.dismiss(); dialog = null; }
    }
}
