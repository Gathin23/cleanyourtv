package com.gathin.hindipanchang;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Realistic 3D Pearlescent Lunar Moon-Orb Cell:
 * - Spherical 3D earthshine base disc
 * - True astronomical illuminated crescent/gibbous/full moon with 3D spherical RadialGradient
 * - Subtle Lunar Maria (Sea of Tranquility / Serenity) surface texture inside the lit hemisphere
 * - Luminous sunlit limb arc + atmospheric Purnima corona or Amavasya eclipse ring
 * - High-contrast date number with deep shadow layer so it stays legible over any phase.
 */
final class LunarDayCellView extends View {

    private final Paint coronaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint darkSpherePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint litSpherePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mariaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunlitLimbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint focusRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path phasePath = new Path();
    private final RectF circleBounds = new RectF();

    private static final DateTimeFormatter SPOKEN_DATE_FMT =
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);

    private static final float[] CORONA_STOPS = {0.45f, 1.0f};
    private static final float[] AMAVASYA_CORONA_STOPS = {0.55f, 1.0f};
    private static final float[] LIT_STOPS = {0f, 0.62f, 1f};
    private static final int[] DARK_SPHERE_AMAVASYA = {0xFF141622, 0xFF07080E};
    private static final int[] DARK_SPHERE_NORMAL = {0xFF212636, 0xFF0E121B};
    private static final int[] LIT_COLS_PURNIMA = {0xB8FFFBEB, 0x92FDE68A, 0x64D97706};
    private static final int[] LIT_COLS_NORMAL = {0x9EFFFDF7, 0x76E2E8F0, 0x4894A3B8};

    private final int[] coronaColorsScratch = new int[2];

    private LocalDate date;
    private PanchangEngine.DayPanchang panchang;
    private boolean isToday;
    private boolean isSelected;
    private int langMode = LocationStore.LANG_BILINGUAL;

    private int cachedW = -1;
    private int cachedH = -1;
    private boolean cachedFocused;
    private boolean cachedPurnima;
    private boolean cachedAmavasya;
    private boolean cachedWaxing;
    private int cachedIllumBucket = -1;

    LunarDayCellView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;

        coronaPaint.setStyle(Paint.Style.FILL);
        darkSpherePaint.setStyle(Paint.Style.FILL);
        litSpherePaint.setStyle(Paint.Style.FILL);

        mariaPaint.setStyle(Paint.Style.FILL);

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(1.0f * d);

        sunlitLimbPaint.setStyle(Paint.Style.STROKE);
        sunlitLimbPaint.setStrokeWidth(1.6f * d);
        sunlitLimbPaint.setStrokeCap(Paint.Cap.ROUND);

        focusRingPaint.setStyle(Paint.Style.STROKE);
        focusRingPaint.setStrokeWidth(2.4f * d);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextSize(15.5f * d);
        textPaint.setShadowLayer(4.5f * d, 0f, 1.2f * d, 0xF0000000);

        dotPaint.setStyle(Paint.Style.FILL);
    }

    void bind(LocalDate d, PanchangEngine.DayPanchang dp, boolean today, boolean selected) {
        this.date = d;
        this.panchang = dp;
        this.isToday = today;
        this.isSelected = selected;
        boolean active = (d != null && dp != null);
        setFocusable(active);
        setFocusableInTouchMode(active);
        setClickable(active);
        updateContentDescription();
        invalidate();
    }

    void setLanguageMode(int langMode) {
        this.langMode = langMode;
        updateContentDescription();
    }

    LocalDate getDate() {
        return date;
    }

    PanchangEngine.DayPanchang getPanchang() {
        return panchang;
    }

    void setSelectedDay(boolean selected) {
        if (this.isSelected != selected) {
            this.isSelected = selected;
            updateContentDescription();
            invalidate();
        }
    }

    private void updateContentDescription() {
        if (date == null || panchang == null) {
            setContentDescription(null);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(SPOKEN_DATE_FMT.format(date));
        if (langMode == LocationStore.LANG_HINDI) {
            sb.append(", ").append(panchang.pakshaHi).append(' ').append(panchang.tithiHi);
            if (!panchang.festivalsHi.isEmpty()) {
                sb.append(", ").append(panchang.festivalsHi.get(0));
            }
            if (isToday) sb.append(", आज");
            if (isSelected) sb.append(", चयनित");
        } else {
            sb.append(", ").append(panchang.pakshaEn).append(' ').append(panchang.tithiEn);
            if (!panchang.festivalsEn.isEmpty()) {
                sb.append(", ").append(panchang.festivalsEn.get(0));
            }
            if (isToday) sb.append(", Today");
            if (isSelected) sb.append(", Selected");
        }
        setContentDescription(sb.toString());
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        float target = gainFocus ? 1.06f : 1.0f;
        animate().cancel();
        if (CircleIconButtonView.isReducedMotion(getContext())) {
            setScaleX(target);
            setScaleY(target);
        } else {
            animate().scaleX(target)
                    .scaleY(target)
                    .setDuration(140)
                    .start();
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (date == null || panchang == null) return;

        float d = getResources().getDisplayMetrics().density;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - 4.5f * d;
        circleBounds.set(cx - r, cy - r, cx + r, cy + r);

        boolean focused = isFocused();
        boolean isPurnima = (panchang.tithiIndex == 14);
        boolean isAmavasya = (panchang.tithiIndex == 29);
        boolean hasFest = !panchang.festivalsHi.isEmpty();
        float illum = panchang.moonIlluminationPercent / 100f;
        boolean waxing = panchang.moonPhaseAngle <= 180.0;
        int illumBucket = panchang.moonIlluminationPercent;

        boolean shadersStale = (w != cachedW || h != cachedH || focused != cachedFocused
                || isPurnima != cachedPurnima || isAmavasya != cachedAmavasya
                || waxing != cachedWaxing || illumBucket != cachedIllumBucket);
        if (shadersStale) {
            cachedW = w;
            cachedH = h;
            cachedFocused = focused;
            cachedPurnima = isPurnima;
            cachedAmavasya = isAmavasya;
            cachedWaxing = waxing;
            cachedIllumBucket = illumBucket;

            if (focused || isPurnima || illum > 0.25f) {
                float glowR = r + (focused ? 5.5f : (isPurnima ? 6.0f : (2.0f + illum * 3.5f))) * d;
                coronaColorsScratch[0] = isPurnima ? 0x44FDE68A
                        : (focused ? 0x44F59E0B : (((int) (illum * 40) << 24) | 0xE2E8F0));
                coronaColorsScratch[1] = 0x00000000;
                coronaPaint.setShader(new RadialGradient(
                        cx, cy, glowR, coronaColorsScratch, CORONA_STOPS, Shader.TileMode.CLAMP));
            } else if (isAmavasya) {
                float glowR = r + 5.5f * d;
                coronaColorsScratch[0] = 0x44818CF8;
                coronaColorsScratch[1] = 0x00000000;
                coronaPaint.setShader(new RadialGradient(
                        cx, cy, glowR, coronaColorsScratch, AMAVASYA_CORONA_STOPS, Shader.TileMode.CLAMP));
            } else {
                coronaPaint.setShader(null);
            }

            darkSpherePaint.setShader(new RadialGradient(
                    cx - r * 0.25f, cy - r * 0.25f, r * 1.35f,
                    isAmavasya ? DARK_SPHERE_AMAVASYA : DARK_SPHERE_NORMAL,
                    null, Shader.TileMode.CLAMP));

            if (!isAmavasya && illum > 0.02f) {
                float lightCx = cx + (waxing ? r * 0.35f : -r * 0.35f);
                float lightCy = cy - r * 0.18f;
                litSpherePaint.setShader(new RadialGradient(
                        lightCx, lightCy, r * 1.35f,
                        isPurnima ? LIT_COLS_PURNIMA : LIT_COLS_NORMAL,
                        LIT_STOPS, Shader.TileMode.CLAMP));
            } else {
                litSpherePaint.setShader(null);
            }
        }

        // 1. Subdued Atmospheric Lunar Halo / Corona
        if (focused || isPurnima || illum > 0.25f) {
            float glowR = r + (focused ? 5.5f : (isPurnima ? 6.0f : (2.0f + illum * 3.5f))) * d;
            canvas.drawCircle(cx, cy, glowR, coronaPaint);
        } else if (isAmavasya) {
            float glowR = r + 5.5f * d;
            canvas.drawCircle(cx, cy, glowR, coronaPaint);
        }

        // 2. 3D Earthshine Dark Lunar Sphere
        canvas.drawCircle(cx, cy, r, darkSpherePaint);

        // 3. 3D Pearlescent Illuminated Moon Phase + Lunar Maria Texture
        if (!isAmavasya && illum > 0.02f) {
            float cosPhase = (float) Math.cos(Math.toRadians(panchang.moonPhaseAngle));
            phasePath.reset();
            int steps = 32;
            for (int i = 0; i <= steps; i++) {
                double theta = -Math.PI / 2.0 + (Math.PI * i / steps);
                float y = cy + (float) Math.sin(theta) * r;
                float xlimb = (float) Math.cos(theta) * r;
                float x = cx + (waxing ? xlimb : -xlimb);
                if (i == 0) phasePath.moveTo(x, y);
                else phasePath.lineTo(x, y);
            }
            for (int i = steps; i >= 0; i--) {
                double theta = -Math.PI / 2.0 + (Math.PI * i / steps);
                float y = cy + (float) Math.sin(theta) * r;
                float xterm = (float) Math.cos(theta) * r * cosPhase;
                float x = cx + (waxing ? xterm : -xterm);
                phasePath.lineTo(x, y);
            }
            phasePath.close();

            canvas.save();
            canvas.clipPath(phasePath);
            canvas.drawCircle(cx, cy, r, litSpherePaint);

            // Subtle Lunar Maria (Crater Seas) on the lit surface for authentic moon realism
            mariaPaint.setColor(isPurnima ? 0x2692400E : 0x28334155);
            canvas.drawCircle(cx - r * 0.22f, cy - r * 0.18f, r * 0.28f, mariaPaint);
            canvas.drawCircle(cx + r * 0.24f, cy - r * 0.10f, r * 0.22f, mariaPaint);
            canvas.drawCircle(cx + r * 0.12f, cy + r * 0.26f, r * 0.18f, mariaPaint);
            canvas.drawCircle(cx - r * 0.30f, cy + r * 0.20f, r * 0.15f, mariaPaint);
            canvas.restore();

            // Luminous Sunlit Outer Limb Rim
            sunlitLimbPaint.setColor(isPurnima ? 0xEEFEF08A : 0xCCF8FAFC);
            if (isPurnima) {
                canvas.drawCircle(cx, cy, r, sunlitLimbPaint);
            } else {
                canvas.drawArc(circleBounds, waxing ? -86f : 94f, 172f, false, sunlitLimbPaint);
            }
        }

        // 4. Subtle Unlit Sphere Rim / Focus Ring (no thick white border on normal cells)
        if (focused) {
            focusRingPaint.setStrokeWidth(2.4f * d);
            focusRingPaint.setColor(0xFFF59E0B);
            canvas.drawCircle(cx, cy, r + 1.2f * d, focusRingPaint);
        } else if (isToday) {
            focusRingPaint.setStrokeWidth(1.8f * d);
            focusRingPaint.setColor(0xFFEA580C);
            canvas.drawCircle(cx, cy, r + 0.8f * d, focusRingPaint);
        } else if (isAmavasya) {
            rimPaint.setStrokeWidth(0.9f * d);
            rimPaint.setColor(0x88818CF8);
            canvas.drawCircle(cx, cy, r, rimPaint);
        } else {
            rimPaint.setStrokeWidth(0.8f * d);
            rimPaint.setColor(0x2894A3B8);
            canvas.drawCircle(cx, cy, r, rimPaint);
        }

        // 5. High-Contrast Centered Gregorian Date Only
        textPaint.setColor(focused ? 0xFFFFFBEB : Color.WHITE);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float dateY = cy - (fm.ascent + fm.descent) * 0.5f - (hasFest ? 1.5f * d : 0f);
        canvas.drawText(Integer.toString(date.getDayOfMonth()), cx, dateY, textPaint);

        // 6. Subtle Festival / Vrat Indicator Dot (no lamp glyph)
        if (hasFest) {
            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(panchang.isMajorFestival ? 0xFFF97316 : 0xFFFBBF24);
            canvas.drawCircle(cx, cy + r - 4.4f * d, 2.2f * d, dotPaint);
        }
    }

    /** Short tithi label: Hindi "शु.२" / "पूर्णिमा"; English "Sh 2" / "Kr 13" / "Full" / "New". */
    static String shortTithiLabel(PanchangEngine.DayPanchang p, int langMode) {
        if (langMode == LocationStore.LANG_ENGLISH) {
            if (p.tithiIndex == 14) return "Full";
            if (p.tithiIndex == 29) return "New";
            return (p.isShuklaPaksha ? "Sh " : "Kr ") + p.pakshaTithiNum;
        }
        return p.tithiShortHi;
    }
}
