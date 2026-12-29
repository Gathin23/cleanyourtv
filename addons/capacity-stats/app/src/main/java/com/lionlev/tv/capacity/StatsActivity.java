package com.lionlev.tv.capacity;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileReader;
import java.io.StringReader;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Local, visible-only memory monitor with explicit manual background-app requests. */
public final class StatsActivity extends Activity {
    private static final int GREEN = 0xFF7CE3A1, MUTED = 0xFF98A8B9, WHITE = 0xFFE6EDF3;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private HandlerThread worker;
    private volatile Handler background;
    private DiagnosticSource source;
    private LinearLayout root, rows;
    private TextView ram, disk, status;
    private ProgressBar ramBar, diskBar;
    private ScrollView scroll;
    private Button closeApps, exceptions, forceStop, assistant, back;
    private AppCleanup cleanup;
    private List<ProcessMemory.Entry> lastRows = Collections.emptyList();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(32), dp(20), dp(32), dp(20));
        root.setBackgroundColor(0xFF0B1117);
        setContentView(root);
        cleanup = new AppCleanup(this);
        LinearLayout title = horizontal();
        title.addView(text(getString(R.string.app_name), 25, GREEN), new LinearLayout.LayoutParams(0, -2, 1));
        title.addView(text(getString(R.string.monitor_title), 13, MUTED));
        root.addView(title);
        LinearLayout panels = horizontal();
        LinearLayout processor = panel(), memory = panel();
        processor.addView(text(getString(R.string.processor), 12, GREEN));
        String model = ProcessorInfo.model();
        TextView identity = text(model.isEmpty() ? "—" : model, 17, WHITE);
        identity.setMaxLines(2); processor.addView(identity);
        processor.addView(text(getString(R.string.processor_cores,
                Runtime.getRuntime().availableProcessors(), ProcessorInfo.coreModel()), 13, MUTED));
        processor.addView(text(getString(R.string.app_abi, android.os.Process.is64Bit() ? 64 : 32, ProcessorInfo.abi()), 12, MUTED));
        TextView limit = text(getString(R.string.cpu_restricted), 11, MUTED);
        limit.setMaxLines(2); processor.addView(limit);
        ram = text(getString(R.string.loading), 13, WHITE); memory.addView(ram);
        ramBar = bar(); memory.addView(ramBar, new LinearLayout.LayoutParams(-1, dp(8)));
        disk = text("", 12, WHITE); disk.setPadding(0, dp(9), 0, dp(2)); memory.addView(disk);
        diskBar = bar(); memory.addView(diskBar, new LinearLayout.LayoutParams(-1, dp(8)));
        memory.addView(text(getString(R.string.ram_note), 10, MUTED));
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, -1, 1);
        left.setMarginEnd(dp(12)); panels.addView(processor, left);
        panels.addView(memory, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(-1, dp(140));
        top.topMargin = dp(12); top.bottomMargin = dp(12); root.addView(panels, top);
        root.addView(text(getString(R.string.top_title), 14, GREEN));
        LinearLayout actions = horizontal();
        closeApps = new Button(this); closeApps.setText(R.string.close_apps);
        FocusUi.button(closeApps);
        closeApps.setOnClickListener(v -> cleanup.choose());
        closeApps.setOnLongClickListener(v -> {
            cleanup.forceStopPicker();
            return true;
        });
        forceStop = new Button(this);
        forceStop.setText(R.string.force_stop);
        FocusUi.button(forceStop);
        forceStop.setOnClickListener(v -> cleanup.forceStopPicker());
        exceptions = new Button(this); exceptions.setText(R.string.exceptions);
        FocusUi.button(exceptions);
        exceptions.setOnClickListener(v -> cleanup.exceptionsDialog());
        actions.addView(closeApps, new LinearLayout.LayoutParams(dp(230), dp(40)));
        actions.addView(exceptions, new LinearLayout.LayoutParams(dp(180), dp(40)));
        actions.addView(forceStop, new LinearLayout.LayoutParams(dp(180), dp(40)));
        assistant = new Button(this);
        assistant.setText(R.string.assist_title);
        FocusUi.button(assistant);
        assistant.setOnClickListener(v -> cleanup.configureAssistant());
        actions.addView(assistant, new LinearLayout.LayoutParams(dp(200), dp(40)));
        root.addView(actions);
        LinearLayout header = row();
        cell(header, "#", 24, MUTED); cell(header, "PID", 56, MUTED);
        cell(header, getString(R.string.pss), 90, MUTED); cell(header, "% RAM", 65, MUTED);
        cell(header, getString(R.string.sample_age), 74, MUTED); cell(header, getString(R.string.process), 0, MUTED);
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(26)));
        scroll = new ScrollView(this); scroll.setFillViewport(true);
        scroll.setFocusable(false); scroll.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        rows = new LinearLayout(this); rows.setOrientation(LinearLayout.VERTICAL); scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        rows.addView(text(getString(R.string.loading), 13, MUTED));
        LinearLayout footer = horizontal(); footer.setGravity(Gravity.CENTER_VERTICAL);
        back = new Button(this); back.setText(R.string.back); back.setOnClickListener(v -> finish());
        FocusUi.button(back);
        footer.addView(back, new LinearLayout.LayoutParams(dp(110), dp(42)));
        status = text(getString(R.string.monitor_note), 10, MUTED); status.setPadding(dp(15), 0, 0, 0);
        footer.addView(status, new LinearLayout.LayoutParams(0, -2, 1)); root.addView(footer);
        closeApps.requestFocus();
        String caller = getCallingPackage();
        if (state == null && "com.gathin.tvhome".equals(caller)
                && getPackageManager().checkSignatures(caller, getPackageName()) == PackageManager.SIGNATURE_MATCH) {
            String target = getIntent().getStringExtra("target");
            if (target != null) root.post(() -> cleanup.quickStop(target));
            else if (getIntent().getBooleanExtra("running", false)) cleanup.forceStopPicker();
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && !lastRows.isEmpty()) {
            View focus = getCurrentFocus();
            int key = event.getKeyCode();
            if ((focus == closeApps || focus == exceptions || focus == forceStop || focus == assistant) && key == KeyEvent.KEYCODE_DPAD_DOWN
                    || focus == back && key == KeyEvent.KEYCODE_DPAD_UP) {
                scroll.scrollTo(0, 0); rows.getChildAt(0).requestFocus(); return true;
            }
            if (focus == rows.getChildAt(0) && key == KeyEvent.KEYCODE_DPAD_UP) {
                closeApps.requestFocus(); return true;
            }
            if (focus == rows.getChildAt(rows.getChildCount() - 1) && key == KeyEvent.KEYCODE_DPAD_DOWN) {
                back.requestFocus(); return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == AppCleanup.DETAILS_REQUEST) cleanup.forceStopPicker();
    }

    @Override public void onResume() {
        super.onResume();
        worker = new HandlerThread("capacity-monitor"); worker.start();
        Handler current = new Handler(worker.getLooper()); background = current;
        DiagnosticSource diagnostic = new DiagnosticSource(); source = diagnostic;
        current.post(new Runnable() {
            @Override public void run() {
                if (background != current) return;
                long[] memory = new long[]{-1, -1};
                try (FileReader input = new FileReader("/proc/meminfo")) { memory = MemoryCapacity.readMb(input); }
                catch (java.io.IOException ignored) { }
                File data = Environment.getDataDirectory();
                long free = data.getUsableSpace(), total = data.getTotalSpace();
                List<ProcessMemory.Entry> processes = Collections.emptyList();
                boolean allowed = checkSelfPermission(android.Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED
                        && checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED;
                boolean read = false;
                if (allowed) {
                    try {
                        String dump = diagnostic.dump("activity", "processes");
                        if (dump.contains("ACTIVITY MANAGER RUNNING PROCESSES") && !dump.contains("Permission Denial")) {
                            processes = ProcessMemory.readAll(new StringReader(dump)); read = true;
                        }
                    } catch (Exception ignored) { }
                }
                long[] mem = memory; List<ProcessMemory.Entry> result = processes;
                boolean access = allowed, success = read;
                ui.post(() -> { if (background == current) show(mem, free, total, result, access, success); });
                if (background == current) current.postDelayed(this, 10000);
            }
        });
    }

    @Override public void onPause() {
        cleanup.pause();
        background = null;
        if (source != null) { source.close(); source = null; }
        if (worker != null) { worker.quitSafely(); worker = null; }
        ui.removeCallbacksAndMessages(null);
        super.onPause();
    }

    private void show(long[] memory, long free, long total, List<ProcessMemory.Entry> list, boolean allowed, boolean success) {
        long used = memory[0] < 0 || memory[1] <= 0 ? -1 : memory[1] - memory[0];
        ram.setText(used < 0 ? getString(R.string.unavailable) : getString(R.string.ram_summary, used, memory[1]));
        ramBar.setProgress(percent(used, memory[1]));
        disk.setText(getString(R.string.storage, StatsCapacity.storage(free, total)));
        diskBar.setProgress(percent(total - free, total));
        int focused = -1;
        for (int i = 0; i < rows.getChildCount(); i++) if (rows.getChildAt(i).isFocused()) focused = i;
        int focusedPid = focused >= 0 && focused < lastRows.size() ? lastRows.get(focused).pid : -1;
        boolean same = sameProcesses(lastRows, list);
        if (!same) {
            rows.removeAllViews();
            for (int i = 0; i < list.size(); i++) {
                LinearLayout line = row(); line.setFocusable(true); line.setBackgroundResource(R.drawable.monitor_row);
                rows.addView(line, new LinearLayout.LayoutParams(-1, dp(30)));
            }
        }
        for (int i = 0; i < list.size(); i++) {
            LinearLayout line = (LinearLayout) rows.getChildAt(i);
            line.removeAllViews(); addValues(line, i, list.get(i), memory[1]);
        }
        if (!same && focused >= 0 && !list.isEmpty()) {
            int target = Math.min(focused, list.size() - 1);
            for (int i = 0; i < list.size(); i++) if (list.get(i).pid == focusedPid) { target = i; break; }
            rows.getChildAt(target).requestFocus();
        }
        lastRows = list;
        if (list.isEmpty()) {
            rows.removeAllViews();
            rows.addView(text(getString(!allowed ? R.string.permission_needed : success ? R.string.no_samples : R.string.unavailable), 13, MUTED));
        }
        String updated = android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date());
        status.setText(getString(R.string.monitor_status, list.size(), updated));
    }

    private void addValues(LinearLayout line, int index, ProcessMemory.Entry entry, long totalMb) {
        cell(line, Integer.toString(index + 1), 24, MUTED); cell(line, Integer.toString(entry.pid), 56, WHITE);
        cell(line, entry.pssBytes > 0 ? String.format(Locale.getDefault(), "%.1f", entry.pssBytes / 1048576.0) : "—", 90, GREEN);
        cell(line, totalMb > 0 && entry.pssBytes > 0 ? String.format(Locale.getDefault(), "%.1f", entry.pssBytes / (totalMb * 1048576.0) * 100) : "—", 65, WHITE);
        cell(line, entry.pssBytes > 0 ? age(entry.ageMs) : "—", 74, entry.ageMs > 60000 ? 0xFFFFC66D : MUTED);
        cell(line, entry.name, 0, WHITE);
    }
    private boolean sameProcesses(List<ProcessMemory.Entry> a, List<ProcessMemory.Entry> b) {
        if (a.size() != b.size() || rows.getChildCount() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).pid != b.get(i).pid || !a.get(i).name.equals(b.get(i).name)) return false;
        return true;
    }
    private String age(long ms) {
        if (ms < 0) return "—";
        if (ms < 60000) return ms / 1000 + "s";
        if (ms < 3600000) return ms / 60000 + "m";
        if (ms < 86400000) return ms / 3600000 + "h";
        return ms / 86400000 + "d";
    }
    private int percent(long used, long total) { return total <= 0 || used < 0 ? 0 : (int) Math.max(0, Math.min(100, used * 100.0 / total)); }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private LinearLayout row() { LinearLayout l = horizontal(); l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE); t.setFontFeatureSettings("tnum"); return t;
    }
    private void cell(LinearLayout line, String value, int width, int color) {
        TextView t = text(value, 12, color); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setDuplicateParentStateEnabled(true);
        t.setTextColor(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF0B1117, color}));
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        line.addView(t, width == 0 ? new LinearLayout.LayoutParams(0, -2, 1) : new LinearLayout.LayoutParams(dp(width), -2));
    }
    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xFF141D27); bg.setCornerRadius(dp(8));
        panel.setBackground(bg); return panel;
    }
    private ProgressBar bar() {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF2A3644)); return bar;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
