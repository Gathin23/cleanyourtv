package com.gathin.tvhome;

import android.content.pm.ChangedPackages;
import android.os.Build;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;

/**
 * Calls that only exist from Android 8.0 (API 26). This class is only loaded once the caller has checked
 * Build.VERSION.SDK_INT >= Build.VERSION_CODES.O, so Android 7.0/7.1 never resolves these classes or fields.
 * Used by the API 24 backport.
 */
@android.annotation.TargetApi(Build.VERSION_CODES.O)
final class Api26 {
    private Api26() {}

    static boolean isHardware(Bitmap bitmap) {
        return bitmap.getConfig() == Bitmap.Config.HARDWARE;
    }

    /** A GPU-memory copy, or null when the copy could not be made. */
    static Bitmap hardwareCopy(Bitmap bitmap) {
        return bitmap.copy(Bitmap.Config.HARDWARE, false);
    }

    /** Decode straight into sRGB, so a colour-profiled photo is not converted on every frame. */
    static void preferSrgb(BitmapFactory.Options options) {
        options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
    }

    static boolean packagesChangedSince(PackageManager pm, int sequence) {
        ChangedPackages changed = pm.getChangedPackages(sequence);
        return changed != null && !changed.getPackageNames().isEmpty();
    }

    static int packageSequence(PackageManager pm, int since) {
        ChangedPackages changed = pm.getChangedPackages(since);
        return changed != null ? changed.getSequenceNumber() : since;
    }
}
