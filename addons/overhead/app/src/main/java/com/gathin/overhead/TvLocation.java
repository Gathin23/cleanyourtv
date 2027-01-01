package com.gathin.overhead;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** One foreground lookup per visible map. A null result keeps the configured centre. */
final class TvLocation implements LocationListener {
    // Android 9 can throttle successive coarse fixes to one every ten minutes.
    private static final long MAX_AGE_NS = TimeUnit.MINUTES.toNanos(10);
    private final LocationManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> finish(null);
    private Consumer<double[]> result;

    TvLocation(Context context, Consumer<double[]> result) {
        manager = context.getSystemService(LocationManager.class);
        this.result = result;
    }

    static boolean permitted(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("deprecation") // One cancellable listener also works on Android 8 and 9.
    void start() {
        try {
            if (manager != null) {
                String provider = Build.VERSION.SDK_INT >= 31 && manager.isProviderEnabled(LocationManager.FUSED_PROVIDER)
                        ? LocationManager.FUSED_PROVIDER : LocationManager.NETWORK_PROVIDER;
                if (manager.isProviderEnabled(provider)) {
                    double[] cached = centre(manager.getLastKnownLocation(provider));
                    if (cached != null) {
                        finish(cached);
                        return;
                    }
                    main.postDelayed(timeout, 5000);
                    manager.requestSingleUpdate(provider, this, Looper.getMainLooper());
                    return;
                }
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
            // Permission or provider changed while the view was opening.
        }
        finish(null);
    }

    void cancel() {
        result = null;
        main.removeCallbacks(timeout);
        if (manager != null) manager.removeUpdates(this);
    }

    private void finish(double[] centre) {
        Consumer<double[]> callback = result;
        if (callback == null) return;
        cancel();
        callback.accept(centre);
    }

    @Override public void onLocationChanged(Location fix) {
        finish(centre(fix));
    }

    private static double[] centre(Location fix) {
        return fix == null ? null : centre(fix.getLatitude(), fix.getLongitude(),
                SystemClock.elapsedRealtimeNanos() - fix.getElapsedRealtimeNanos());
    }

    static double[] centre(double lat, double lon, long ageNanos) {
        if (ageNanos < 0 || ageNanos > MAX_AGE_NS
                || !Double.isFinite(lat) || Math.abs(lat) > Config.MAX_LAT
                || !Double.isFinite(lon) || Math.abs(lon) > 180) return null;
        return new double[] {Math.round(lat * 100) / 100.0, Math.round(lon * 100) / 100.0};
    }

    @Override public void onProviderDisabled(String provider) { finish(null); }
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
}
