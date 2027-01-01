package home.phoneremote;

import android.content.Context;
import android.content.SharedPreferences;

/** Paired phones, kept in the app's private storage. Only hashes of their tokens are stored. */
final class PrefsStore implements Pairing.Store {
    private final SharedPreferences prefs;

    PrefsStore(Context c) { prefs = c.getSharedPreferences("phones", Context.MODE_PRIVATE); }

    @Override public String load() { return prefs.getString("list", ""); }
    @Override public void save(String s) { prefs.edit().putString("list", s).commit(); }
}
