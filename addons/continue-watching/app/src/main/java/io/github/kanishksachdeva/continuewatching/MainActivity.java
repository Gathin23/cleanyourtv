package io.github.kanishksachdeva.continuewatching;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final String READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS";
    private static final int ART_PADDING_DP = 12;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicInteger generation = new AtomicInteger();
    private final Map<String, Drawable> appArtCache = new HashMap<>();
    private ExecutorService executor;
    private WatchNextRepository repository;
    private LinearLayout rows;
    private TextView status;
    private long focusedRowId;
    private int focusedIndex = -1;
    private boolean hasFocusedRow;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        rows = findViewById(R.id.cw_rows);
        status = findViewById(R.id.cw_status);
        repository = new WatchNextRepository(this);
        showStatus(R.string.cw_loading);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        restoreFocus();
    }

    private void refresh() {
        if (isFinishing()) return;
        final int request = generation.incrementAndGet();
        ensureExecutor();
        showStatus(R.string.cw_loading);
        executor.execute(() -> {
            List<WatchNextItem> result = null;
            int message = 0;
            try {
                if (checkSelfPermission(READ_TV_LISTINGS)
                        != PackageManager.PERMISSION_GRANTED) {
                    message = R.string.cw_no_permission;
                } else {
                    result = repository.query();
                }
            } catch (SecurityException e) {
                message = R.string.cw_no_permission;
            } catch (RuntimeException e) {
                message = R.string.cw_error;
            }
            final List<WatchNextItem> items = result;
            final int finalMessage = message;
            main.post(() -> {
                if (request != generation.get() || isFinishing()) return;
                if (finalMessage != 0) {
                    clearRows();
                    showStatus(finalMessage);
                } else if (items == null || items.isEmpty()) {
                    clearRows();
                    showStatus(R.string.cw_empty);
                } else {
                    hideStatus();
                    populate(items);
                }
            });
        });
    }

    private void ensureExecutor() {
        if (executor == null || executor.isShutdown()) {
            executor = Executors.newSingleThreadExecutor();
        }
    }

    private void clearRows() {
        rememberFocus();
        rows.removeAllViews();
    }

    private void populate(List<WatchNextItem> items) {
        rememberFocus();
        rows.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        int artPadding = (int) (ART_PADDING_DP * getResources().getDisplayMetrics().density);
        for (int i = 0; i < items.size(); i++) {
            WatchNextItem item = items.get(i);
            View row = inflater.inflate(R.layout.cw_item_row, rows, false);
            ImageView art = row.findViewById(R.id.cw_app_art);
            TextView title = row.findViewById(R.id.cw_item_title);
            TextView app = row.findViewById(R.id.cw_item_app);
            title.setText(item.displayTitle(getString(R.string.cw_season_episode)));
            String appLabel = item.applicationLabel;
            app.setText(appLabel == null || appLabel.trim().isEmpty()
                    ? item.packageName : appLabel);
            // Art is always local: the app's banner when it has one, otherwise its icon.
            art.setImageResource(R.drawable.cw_placeholder);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            art.setPadding(artPadding, artPadding, artPadding, artPadding);
            Drawable appArt = loadAppArt(item.packageName);
            if (appArt != null) {
                art.setImageDrawable(appArt);
            }
            final WatchNextItem selected = item;
            row.setTag(item.rowId);
            row.setOnClickListener(v -> launch(selected));
            rows.addView(row);
        }
        restoreFocus();
    }

    private Drawable loadAppArt(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return null;
        if (appArtCache.containsKey(packageName)) {
            return appArtCache.get(packageName);
        }
        PackageManager packageManager = getPackageManager();
        Drawable art = null;
        try {
            art = packageManager.getApplicationBanner(packageName);
        } catch (PackageManager.NameNotFoundException ignored) {
            // Fall back to the icon below.
        }
        if (art == null) {
            try {
                art = packageManager.getApplicationIcon(packageName);
            } catch (PackageManager.NameNotFoundException ignored) {
                // Keep the placeholder when the source app is gone.
            }
        }
        appArtCache.put(packageName, art);
        return art;
    }

    private void launch(WatchNextItem item) {
        if (!WatchLaunch.validPackage(item.packageName)) {
            showOpenFailure();
            return;
        }
        Intent launchIntent = null;
        String raw = item.intentUri;
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                Intent parsed = Intent.parseUri(raw, Intent.URI_INTENT_SCHEME);
                Uri data = parsed.getData();
                if (data != null && WatchLaunch.allowedScheme(data.getScheme())) {
                    String action = parsed.getAction();
                    if (action == null || action.trim().isEmpty()) action = Intent.ACTION_VIEW;
                    // Keep the provider's own action/data/extras/categories for resuming, but strip
                    // anything that could redirect or grant outside the publishing package.
                    Intent candidate = new Intent(parsed);
                    candidate.setAction(action);
                    candidate.setData(data);
                    candidate.setComponent(null);
                    candidate.setSelector(null);
                    candidate.setSourceBounds(null);
                    candidate.setClipData(null);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        candidate.setIdentifier(null);
                    }
                    candidate.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    candidate.setPackage(item.packageName);
                    ResolveInfo resolved = getPackageManager().resolveActivity(candidate, 0);
                    ActivityInfo info = resolved == null ? null : resolved.activityInfo;
                    if (info != null && item.packageName.equals(info.packageName)) {
                        launchIntent = candidate;
                    }
                }
            } catch (java.net.URISyntaxException | RuntimeException ignored) {
                launchIntent = null;
            }
        }
        if (launchIntent == null) {
            launchIntent = getPackageManager().getLeanbackLaunchIntentForPackage(item.packageName);
        }
        if (launchIntent == null) {
            launchIntent = getPackageManager().getLaunchIntentForPackage(item.packageName);
        }
        if (launchIntent == null) {
            showOpenFailure();
            return;
        }
        try {
            startActivity(launchIntent);
        } catch (RuntimeException e) {
            showOpenFailure();
        }
    }


    private void showOpenFailure() {
        Toast.makeText(this, R.string.cw_open_failed, Toast.LENGTH_SHORT).show();
    }

    private void rememberFocus() {
        hasFocusedRow = false;
        focusedIndex = -1;
        for (int i = 0; i < rows.getChildCount(); i++) {
            View child = rows.getChildAt(i);
            if (child.hasFocus()) {
                Object tag = child.getTag();
                if (tag instanceof Long) {
                    focusedRowId = (Long) tag;
                    hasFocusedRow = true;
                }
                focusedIndex = i;
                return;
            }
        }
    }

    private void restoreFocus() {
        if (rows == null || rows.getChildCount() == 0) return;
        View target = null;
        if (hasFocusedRow) {
            for (int i = 0; i < rows.getChildCount(); i++) {
                View child = rows.getChildAt(i);
                if (child.getTag() instanceof Long && (Long) child.getTag() == focusedRowId) {
                    target = child;
                    break;
                }
            }
        }
        if (target == null) {
            int index = focusedIndex >= 0 ? Math.min(focusedIndex, rows.getChildCount() - 1) : 0;
            target = rows.getChildAt(index);
        }
        final View focusTarget = target;
        focusTarget.post(() -> focusTarget.requestFocus());
    }

    private void showStatus(int message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private void hideStatus() {
        status.setVisibility(View.GONE);
    }

    @Override
    protected void onPause() {
        generation.incrementAndGet();
        super.onPause();
    }

    @Override
    protected void onStop() {
        generation.incrementAndGet();
        appArtCache.clear();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        generation.incrementAndGet();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onDestroy();
    }
}
