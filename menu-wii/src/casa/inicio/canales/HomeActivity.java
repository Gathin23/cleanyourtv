package casa.inicio.canales;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HomeActivity extends Activity {
    private HomeView view;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };
    private final BroadcastReceiver clock = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { view.invalidate(); }
    };
    private final ConnectivityManager.NetworkCallback network = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { view.post(() -> view.setNetwork(networkType())); }
        @Override public void onLost(Network n) { view.post(() -> view.setNetwork(networkType())); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(null);
        view = new HomeView(this);
        setContentView(view);
        view.requestFocus();
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
        reload();
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(clock, f);
        view.setNetwork(networkType());
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(network);
    }

    @Override protected void onStop() {
        super.onStop();
        unregisterReceiver(clock);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(network);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packages);
        loader.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.hasCategory(Intent.CATEGORY_HOME)) view.goHome();
    }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override public void onBackPressed() { }   // Es el inicio: no hay a dónde volver.

    private void reload() {
        if (loader.isShutdown()) return;
        int w = Math.round(HomeView.TILE_W * view.scale() * 1.1f), h = Math.round(HomeView.TILE_H * view.scale() * 1.1f);
        loader.execute(() -> {
            List<App> all = App.loadAll(this, w, h);
            runOnUiThread(() -> view.setApps(all));
        });
    }

    @SuppressWarnings("deprecation")
    private int networkType() {
        android.net.NetworkInfo n = getSystemService(ConnectivityManager.class).getActiveNetworkInfo();
        if (n == null || !n.isConnected()) return HomeView.NET_NONE;
        return n.getType() == ConnectivityManager.TYPE_ETHERNET ? HomeView.NET_CABLE : HomeView.NET_WIFI;
    }

    void open(App a) {
        start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.component)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    void info(App a) { start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg))); }

    void open(String action) { start(new Intent(action)); }

    /** La pantalla de inicio que traía la caja; sigue instalada. */
    void openOriginal() {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || pkg.contains("settings") || r.priority < 0) continue;
            start(new Intent(Intent.ACTION_MAIN).setClassName(pkg, r.activityInfo.name));
            return;
        }
        Toast.makeText(this, "No hay otro inicio", Toast.LENGTH_LONG).show();
    }

    /** Android pide confirmación; al quitarlo, el botón Inicio vuelve al original. */
    void uninstall() { start(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + getPackageName()))); }

    private void start(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Toast.makeText(this, "No se puede abrir", Toast.LENGTH_LONG).show();
        }
    }
}
