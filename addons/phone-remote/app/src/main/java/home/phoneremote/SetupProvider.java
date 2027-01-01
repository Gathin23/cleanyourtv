package home.phoneremote;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/** install.sh's side door, guarded by a permission only the adb shell holds. It never returns a secret. */
public final class SetupProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        // call() skips the manifest's read and write permissions on some Android versions: check here as well.
        getContext().enforceCallingPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS, "setup");
        Bundle out = new Bundle();
        try {
            switch (method) {
                case "pubkey":
                    out.putString("pubkey", Tls.publicKey(getContext()));
                    break;
                case "cert":
                    Tls.setCertificate(getContext(), arg);
                    RemoteService.restart(getContext());
                    out.putString("result", "ok");
                    break;
                case "start":
                    App.self.startRemote();
                    out.putString("result", "ok");
                    break;
                case "status":
                    out.putString("status", RemoteService.status());
                    break;
                default:
                    out.putString("result", "unknown");
            }
        } catch (Exception e) {
            out.putString("result", "error: " + e);
        }
        return out;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
