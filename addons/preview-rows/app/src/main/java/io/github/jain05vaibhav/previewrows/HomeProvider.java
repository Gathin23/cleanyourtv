package io.github.jain05vaibhav.previewrows;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import io.github.jain05vaibhav.previewrows.PreviewModels.CardItem;
import io.github.jain05vaibhav.previewrows.PreviewModels.ChannelRow;
import io.github.jain05vaibhav.previewrows.PreviewModels.PosterSource;

/** Read-only, opt-in view of visible publishers for the matching launcher. */
public final class HomeProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] args, String order) {
        Context context = getContext();
        String caller = getCallingPackage();
        if (context == null || !"com.gathin.tvhome".equals(caller)
                || context.getPackageManager().checkSignatures(caller, context.getPackageName())
                != PackageManager.SIGNATURE_MATCH) throw new SecurityException();
        MatrixCursor result = new MatrixCursor(new String[]{"publisher", "title", "link", "art", "first", "id"});
        SharedPreferences prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("home", false)
                || context.checkSelfPermission(TvPreviewRepository.PERMISSION_READ_TV_LISTINGS)
                != PackageManager.PERMISSION_GRANTED) return result;
        Set<String> first = prefs.getStringSet("first", Collections.emptySet());
        List<ChannelRow> rows = PublisherRows.group(TvPreviewRepository.load(context).rows,
                prefs.getStringSet("hidden", Collections.emptySet()), first);
        for (ChannelRow row : PreviewLogic.capRows(rows, 12)) {
            if (row.packageName.isEmpty()) continue;
            for (CardItem item : row.items) {
                if (!row.packageName.equals(item.packageName)) continue;
                String art = item.poster.kind == PosterSource.Kind.LOCAL_URI ? item.poster.uri : "";
                result.addRow(new Object[]{row.packageName, item.title, item.launch.uri, art,
                        first.contains(row.packageName) ? 1 : 0, item.id});
                if (result.getCount() >= 240) return result;
            }
        }
        return result;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) {
        throw new UnsupportedOperationException();
    }
}
