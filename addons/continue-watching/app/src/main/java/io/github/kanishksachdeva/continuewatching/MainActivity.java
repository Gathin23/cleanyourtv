package io.github.kanishksachdeva.continuewatching;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final String READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicInteger generation = new AtomicInteger();
    private ExecutorService executor;
    private WatchNextRepository repository;
    private PosterLoader posterLoader;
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
        posterLoader = new PosterLoader(this);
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
        cancelPosters();
        rows.removeAllViews();
    }

    private void populate(List<WatchNextItem> items) {
        rememberFocus();
        cancelPosters();
        rows.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        PackageManager packageManager = getPackageManager();
        for (int i = 0; i < items.size(); i++) {
            WatchNextItem item = items.get(i);
            View row = inflater.inflate(R.layout.cw_item_row, rows, false);
            ImageView poster = row.findViewById(R.id.cw_poster);
            TextView title = row.findViewById(R.id.cw_item_title);
            TextView app = row.findViewById(R.id.cw_item_app);
            title.setText(item.displayTitle());
            String appLabel = item.applicationLabel;
            app.setText(appLabel == null || appLabel.trim().isEmpty()
                    ? item.packageName : appLabel);
            poster.setImageResource(R.drawable.cw_placeholder);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            poster.setPadding(0, 0, 0, 0);
            if (item.posterArtUri != null && !item.posterArtUri.trim().isEmpty()) {
                posterLoader.cancel(poster);
                posterLoader.load(item.posterArtUri, poster);
            } else {
                try {
                    posterLoader.cancel(poster);
                    poster.setImageDrawable(packageManager.getApplicationIcon(item.packageName));
                    poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int padding = (int) (12 * getResources().getDisplayMetrics().density);
                    poster.setPadding(padding, padding, padding, padding);
                } catch (PackageManager.NameNotFoundException ignored) {
                    // Keep the placeholder when the source app is gone.
                }
            }
            final WatchNextItem selected = item;
            row.setTag(item.rowId);
            row.setOnClickListener(v -> launch(selected));
            rows.addView(row);
        }
        restoreFocus();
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
                    candidate.setIdentifier(null);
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
        Toast.makeText(this, "Can't open this title", Toast.LENGTH_SHORT).show();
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

    private void cancelPosters() {
        if (rows == null || posterLoader == null) return;
        for (int i = 0; i < rows.getChildCount(); i++) {
            ImageView poster = rows.getChildAt(i).findViewById(R.id.cw_poster);
            posterLoader.cancel(poster);
        }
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
        cancelPosters();
        super.onPause();
    }

    @Override
    protected void onStop() {
        generation.incrementAndGet();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        generation.incrementAndGet();
        cancelPosters();
        if (posterLoader != null) {
            posterLoader.shutdown();
            posterLoader = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onDestroy();
    }
}
