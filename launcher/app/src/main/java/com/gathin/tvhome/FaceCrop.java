package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.PointF;
import android.media.FaceDetector;

/**
 * Finds the centre of the faces in a photo, as a normalised point (0..1 of width/height), using Android's
 * built-in {@link FaceDetector} — on-device, no network, light enough for a 1 GB TV. Returns null when no face
 * is found, so callers fall back to a centred crop. Detection runs on a small RGB_565 copy for speed.
 */
final class FaceCrop {
    private FaceCrop() {
    }

    private static final int MAX_FACES = 4;
    private static final int TARGET_W = 384;

    static float[] center(Bitmap src) {
        if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) return null;
        Bitmap small = null, rgb = null;
        try {
            float s = Math.min(1f, (float) TARGET_W / src.getWidth());
            int w = Math.max(2, ((int) (src.getWidth() * s)) & ~1);   // FaceDetector needs an even width
            int h = Math.max(2, (int) (src.getHeight() * s));
            small = Bitmap.createScaledBitmap(src, w, h, true);
            rgb = small.getConfig() == Bitmap.Config.RGB_565 ? small : small.copy(Bitmap.Config.RGB_565, false);
            if (rgb == null) return null;
            FaceDetector detector = new FaceDetector(rgb.getWidth(), rgb.getHeight(), MAX_FACES);
            FaceDetector.Face[] faces = new FaceDetector.Face[MAX_FACES];
            int n = detector.findFaces(rgb, faces);
            if (n <= 0) return null;
            float sx = 0f, sy = 0f;
            int c = 0;
            PointF p = new PointF();
            for (int i = 0; i < n && i < MAX_FACES; i++) {
                if (faces[i] == null) continue;
                faces[i].getMidPoint(p);
                sx += p.x;
                sy += p.y;
                c++;
            }
            if (c == 0) return null;
            return new float[]{(sx / c) / rgb.getWidth(), (sy / c) / rgb.getHeight()};
        } catch (Throwable t) {
            return null;
        } finally {
            // Never recycle src: createScaledBitmap returns src itself when the target equals the source size
            // (a photo already <= TARGET_W, even width), and small.copy can alias it too. Recycling it would kill
            // the very bitmap the caller is about to display -> "Canvas: trying to use a recycled bitmap".
            if (rgb != null && rgb != small && rgb != src) rgb.recycle();
            if (small != null && small != src) small.recycle();
        }
    }
}
