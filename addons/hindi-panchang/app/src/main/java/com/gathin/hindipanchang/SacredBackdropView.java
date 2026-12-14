package com.gathin.hindipanchang;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.LruCache;
import android.view.View;

/**
 * Renders the full-screen seasonal/festival artwork for each of the
 * 12 Hindu Lunar Months (bg_month_0 .. bg_month_11) or the aged sacred Bhojpatra
 * parchment artwork for सुविचार (bg_suvichar), paired with a calibrated center
 * vignette scrim so the center calendar and typography always remain crisp
 * while the surrounding festival artwork stays vivid.
 */
final class SacredBackdropView extends View {

    private static final int[] MONTH_DRAWABLES = {
        R.drawable.bg_month_0,  // 0: Chaitra (Marigold & Mango Leaf Toran)
        R.drawable.bg_month_1,  // 1: Vaishakha (Akshaya Tritiya Golden Kalash)
        R.drawable.bg_month_2,  // 2: Jyeshtha (Ganga Dussehra River Ghat Sunset)
        R.drawable.bg_month_3,  // 3: Ashadha (Monsoon Paddy Fields & Rain)
        R.drawable.bg_month_4,  // 4: Shravana (Lord Shiva Meditating at Sunset)
        R.drawable.bg_month_5,  // 5: Bhadrapada (Janmashtami Bansuri, Morpankh & Matki)
        R.drawable.bg_month_6,  // 6: Ashwin (Sharad Navratri / Durga Puja & Dhakis)
        R.drawable.bg_month_7,  // 7: Kartik (Floating Diya & Flower Puja Thali)
        R.drawable.bg_month_8,  // 8: Margashirsha (Gita Jayanti Krishna & Arjuna Shankh)
        R.drawable.bg_month_9,  // 9: Pausha (Makar Sankranti Kites over Heritage Rooftops)
        R.drawable.bg_month_10, // 10: Magha (Basant Panchami Goddess Saraswati & Swan)
        R.drawable.bg_month_11  // 11: Phalguna (Holi Festival of Colors)
    };

    // Months with bright/light backgrounds where the central calendar needs a slightly deeper center scrim
    private static final boolean[] IS_BRIGHT_MONTH = {
        true,  // 0: Chaitra (bright yellow-orange marigold wall)
        false, // 1: Vaishakha (deep peacock teal)
        false, // 2: Jyeshtha (warm sunset ghats)
        false, // 3: Ashadha (monsoon green)
        false, // 4: Shravana (warm sunset orange)
        true,  // 5: Bhadrapada (light cream Janmashtami backdrop)
        true,  // 6: Ashwin (bright saffron Durga Puja backdrop)
        false, // 7: Kartik (river sunset)
        true,  // 8: Margashirsha (radiant golden sky)
        true,  // 9: Pausha (bright cyan kite sky)
        true,  // 10: Magha (pale pastel yellow Saraswati backdrop)
        true   // 11: Phalguna (bright Holi sky)
    };

    // Paul Tol 12-color discrete palette, dark-adapted to moderate saturation & low luminance
    // so text stays WCAG AAA (>7:1), cheap TV panels don't bleed, and CVD/night-vision users see clear contrast.
    private static final int[][] PUNCHY_GRADIENTS = {
        {0xFF544B2A, 0xFF14120B}, // 0: Chaitra (Tol Sand #DDCC77)
        {0xFF1D4D45, 0xFF081412}, // 1: Vaishakha (Tol Teal #44AA99)
        {0xFF542B33, 0xFF150B0D}, // 2: Jyeshtha (Tol Rose #CC6677)
        {0xFF144225, 0xFF07130B}, // 3: Ashadha (Tol Pine #117733)
        {0xFF4B2144, 0xFF130912}, // 4: Shravana (Tol Purple #AA4499)
        {0xFF231B52, 0xFF0A0817}, // 5: Bhadrapada (Tol Indigo #332288)
        {0xFF4F2218, 0xFF140A08}, // 6: Ashwin (Tol Rust #661100)
        {0xFF4D2131, 0xFF13090D}, // 7: Kartik (Tol Wine #AA4466)
        {0xFF44441B, 0xFF121208}, // 8: Margashirsha (Tol Olive #999933)
        {0xFF284859, 0xFF0A1217}, // 9: Pausha (Tol Cyan #88CCEE)
        {0xFF263E57, 0xFF0A1017}, // 10: Magha (Tol Steel #6699CC)
        {0xFF4B1832, 0xFF14080E}  // 11: Phalguna (Tol Plum #882255)
    };

    private static final LruCache<Integer, Bitmap> CACHE = new LruCache<>(4);

    private final boolean isSuvicharMode;
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint scrimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topHeaderScrim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint punchyBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mandalaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();

    private int hindiMonthIndex = 7;
    private int backdropStyle = LocationStore.BACKDROP_SACRED;
    private int lastW = -1;
    private int lastH = -1;
    private int lastMonth = -1;
    private int lastStyle = -1;
    private boolean lastSuvichar;

    SacredBackdropView(Context context, boolean isSuvicharMode) {
        super(context);
        this.isSuvicharMode = isSuvicharMode;
        if (!isSuvicharMode) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.68f);
            bmpPaint.setColorFilter(new ColorMatrixColorFilter(cm));
        }
        float d = context.getResources().getDisplayMetrics().density;
        mandalaPaint.setStyle(Paint.Style.STROKE);
        mandalaPaint.setStrokeWidth(1.2f * d);
        mandalaPaint.setColor(0x16FDE68A);
    }

    void setBackdropStyle(int style) {
        if (this.backdropStyle != style) {
            this.backdropStyle = style;
            invalidate();
        }
    }

    void setHindiMonth(int monthIndex) {
        int idx = ((monthIndex % 12) + 12) % 12;
        if (this.hindiMonthIndex != idx) {
            this.hindiMonthIndex = idx;
            invalidate();
        }
    }

    private Bitmap getBitmap(int resId) {
        Bitmap cached = CACHE.get(resId);
        if (cached != null && !cached.isRecycled()) return cached;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap decoded = BitmapFactory.decodeResource(getResources(), resId, opts);
            if (decoded != null) {
                CACHE.put(resId, decoded);
            }
            return decoded;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        boolean punchy = !isSuvicharMode && backdropStyle == LocationStore.BACKDROP_PUNCHY;
        boolean shadersStale = (w != lastW || h != lastH || hindiMonthIndex != lastMonth
                || backdropStyle != lastStyle || isSuvicharMode != lastSuvichar);
        if (shadersStale) {
            lastW = w;
            lastH = h;
            lastMonth = hindiMonthIndex;
            lastStyle = backdropStyle;
            lastSuvichar = isSuvicharMode;
            if (isSuvicharMode) {
                scrimPaint.setShader(new RadialGradient(
                        w * 0.5f, h * 0.5f, Math.max(w, h) * 0.42f,
                        new int[]{0x661C0E04, 0x40180B03, 0x00000000},
                        new float[]{0f, 0.65f, 1f},
                        Shader.TileMode.CLAMP
                ));
            } else if (punchy) {
                int[] cols = PUNCHY_GRADIENTS[hindiMonthIndex];
                punchyBgPaint.setShader(new RadialGradient(
                        w * 0.5f, h * 0.46f, Math.max(w, h) * 0.68f,
                        new int[]{cols[0], cols[1]},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP
                ));
            } else {
                boolean bright = IS_BRIGHT_MONTH[hindiMonthIndex];
                topHeaderScrim.setShader(new LinearGradient(
                        0, 0, 0, h * 0.24f,
                        bright ? 0x8808060A : 0x5508060A,
                        0x00000000,
                        Shader.TileMode.CLAMP
                ));
                scrimPaint.setShader(new RadialGradient(
                        w * 0.5f, h * 0.46f, Math.max(w, h) * 0.40f,
                        bright
                                ? new int[]{0x9E0A080E, 0x660A080E, 0x00000000}
                                : new int[]{0x70060508, 0x3C060508, 0x00000000},
                        new float[]{0f, 0.64f, 1f},
                        Shader.TileMode.CLAMP
                ));
            }
        }

        if (punchy) {
            canvas.drawRect(0, 0, w, h, punchyBgPaint);
            float cx = w * 0.5f;
            float cy = h * 0.48f;
            float baseR = Math.min(w, h) * 0.32f;
            canvas.drawCircle(cx, cy, baseR, mandalaPaint);
            canvas.drawCircle(cx, cy, baseR * 1.24f, mandalaPaint);
            canvas.drawCircle(cx, cy, baseR * 1.48f, mandalaPaint);
            for (int k = 0; k < 12; k++) {
                double a = Math.toRadians(k * 30.0);
                canvas.drawLine(
                        cx + (float) Math.cos(a) * (baseR * 1.02f),
                        cy + (float) Math.sin(a) * (baseR * 1.02f),
                        cx + (float) Math.cos(a) * (baseR * 1.48f),
                        cy + (float) Math.sin(a) * (baseR * 1.48f),
                        mandalaPaint);
            }
        } else {
            int resId = isSuvicharMode ? R.drawable.bg_suvichar : MONTH_DRAWABLES[hindiMonthIndex];
            Bitmap bmp = getBitmap(resId);
            if (bmp != null) {
                float scale = Math.max((float) w / bmp.getWidth(), (float) h / bmp.getHeight());
                float dx = (w - bmp.getWidth() * scale) * 0.5f;
                float dy = (h - bmp.getHeight() * scale) * 0.5f;
                matrix.reset();
                matrix.postScale(scale, scale);
                matrix.postTranslate(dx, dy);
                canvas.drawBitmap(bmp, matrix, bmpPaint);
            } else {
                canvas.drawColor(isSuvicharMode ? 0xFF1E140B : 0xFF0E0907);
            }

            if (isSuvicharMode) {
                canvas.drawRect(0, 0, w, h, scrimPaint);
            } else {
                canvas.drawColor(0x3D06050A);
                canvas.drawRect(0, 0, w, h * 0.24f, topHeaderScrim);
                canvas.drawRect(0, 0, w, h, scrimPaint);
            }
        }
    }
}
