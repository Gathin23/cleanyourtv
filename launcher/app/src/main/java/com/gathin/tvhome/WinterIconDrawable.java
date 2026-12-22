package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The Settings pill's icon for the winter skins: a Christmas tree (three tiers, a trunk, a gold star and a few
 * baubles) that sways on its trunk when focused, or for New Year a gold star that turns a fifth of a turn and
 * sparkles. Drawn in a 24 x 24 unit box with dark outlines, so it reads on the frosted and on the white (focused)
 * pill. The motion plays once per {@link #nudge()}; reduced motion leaves it still.
 */
public final class WinterIconDrawable extends Drawable {

    static final int TREE = 0, STAR = 1;

    private static final float BOX = 24f;
    private static final long TREE_MS = 900, STAR_MS = 650;
    private static final int GOLD = 0xFFFFC53D, OUTLINE = 0xFF1C1F24;
    /** Bauble x/y pairs and colours on the tree. */
    private static final float[] BAUBLES = {9.6f, 9.6f, 14.2f, 12.6f, 8.4f, 15.6f, 12.6f, 17.2f, 16.2f, 17.4f};
    private static final int[] BAUBLE_COLORS = {0xFFFF4040, 0xFF4DA3FF, 0xFFFFC53D, 0xFFFF4040, 0xFFE8EEF7};

    private final int kind;
    private final float density;
    private final Path tree = new Path(), star = new Path(), bigStar = new Path();
    private final Paint treePaint, trunkPaint, starPaint, edgePaint, baublePaint, sparklePaint;
    private final Paint[] paints;
    private final ValueAnimator animator;
    private float t = -1f;
    private boolean reduced;
    private int alpha = 255;

    public WinterIconDrawable(float density, int kind) {
        this.kind = kind;
        this.density = density;
        // three tiers, each a triangle with a slightly curved hem, overlapping into one outline
        tierInto(tree, 12f, 3.6f, 4.2f, 10.2f);
        tierInto(tree, 12f, 6.4f, 5.8f, 14.6f);
        tierInto(tree, 12f, 9.6f, 7.6f, 19.4f);
        starInto(star, 12f, 3.4f, 2.6f, 1.1f);
        starInto(bigStar, 12f, 12.4f, 9.6f, 4.0f);

        treePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        treePaint.setShader(new LinearGradient(4f, 0f, 20f, 0f,
                new int[]{0xFF3FAE5A, 0xFF23853F, 0xFF16602C}, null, Shader.TileMode.CLAMP));
        trunkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trunkPaint.setColor(0xFF7A4A26);
        starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        starPaint.setShader(new LinearGradient(0f, 2f, 0f, 22f,
                new int[]{0xFFFFE28A, GOLD, 0xFFE89A12}, null, Shader.TileMode.CLAMP));
        edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(0.7f);
        edgePaint.setStrokeJoin(Paint.Join.ROUND);
        edgePaint.setColor(OUTLINE);
        baublePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sparklePaint.setStyle(Paint.Style.STROKE);
        sparklePaint.setStrokeCap(Paint.Cap.ROUND);
        sparklePaint.setStrokeWidth(0.8f);
        sparklePaint.setColor(0xFFFFF4C8);
        paints = new Paint[]{treePaint, trunkPaint, starPaint, edgePaint, baublePaint, sparklePaint};

        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(kind == TREE ? TREE_MS : STAR_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            t = (float) a.getAnimatedValue();
            invalidateSelf();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                t = -1f;
                invalidateSelf();
            }
        });
    }

    /** The focus motion: the tree sways on its trunk and settles; the star turns and sparkles. */
    public void nudge() {
        if (reduced) return;
        animator.cancel();
        animator.start();
    }

    /** With reduced motion {@link #nudge()} does nothing and a motion in progress stops at rest. */
    public void setReducedMotion(boolean reducedMotion) {
        reduced = reducedMotion;
        if (reduced && animator.isRunning()) animator.cancel();
    }

    @Override
    public void draw(@NonNull Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        int save = c.save();
        c.translate(b.left, b.top);
        c.scale(b.width() / BOX, b.height() / BOX);
        for (Paint p : paints) p.setAlpha(alpha);
        if (kind == TREE) drawTree(c); else drawStar(c);
        c.restoreToCount(save);
    }

    private void drawTree(Canvas c) {
        float sway = 0f, glow = 0f;
        if (t >= 0f) {
            // a damped sway of about 7 degrees about the foot of the trunk; the star brightens and fades
            sway = 7f * (float) (Math.sin(t * 2 * Math.PI * 2) * Math.exp(-3.2 * t));
            glow = (float) Math.sin(t * Math.PI);
        }
        c.drawRect(10.6f, 19f, 13.4f, 22.4f, trunkPaint);
        c.drawRect(10.6f, 19f, 13.4f, 22.4f, edgePaint);
        c.save();
        c.rotate(sway, 12f, 22.4f);
        c.drawPath(tree, treePaint);
        c.drawPath(tree, edgePaint);
        for (int i = 0; i < BAUBLE_COLORS.length; i++) {
            baublePaint.setColor(BAUBLE_COLORS[i]);
            baublePaint.setAlpha(alpha);
            c.drawCircle(BAUBLES[2 * i], BAUBLES[2 * i + 1], 0.95f, baublePaint);
        }
        if (glow > 0f) drawSparkle(c, 12f, 3.4f, 3.4f + 1.6f * glow, glow);
        c.drawPath(star, starPaint);
        c.drawPath(star, edgePaint);
        c.restore();
    }

    private void drawStar(Canvas c) {
        float turn = 0f, glow = 0f;
        if (t >= 0f) {
            float e = 1f - (1f - t) * (1f - t) * (1f - t);   // ease out
            turn = 72f * e;
            glow = (float) Math.sin(t * Math.PI);
        }
        if (glow > 0f) drawSparkle(c, 12f, 12.4f, 10.4f + 1.2f * glow, glow);
        c.save();
        c.rotate(turn, 12f, 12.4f);
        c.drawPath(bigStar, starPaint);
        c.drawPath(bigStar, edgePaint);
        c.restore();
    }

    /** Four short rays around a point, between the star's points. */
    private void drawSparkle(Canvas c, float cx, float cy, float r, float strength) {
        sparklePaint.setAlpha((int) (alpha * strength));
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            c.drawLine(cx + dx * r * 0.7f, cy + dy * r * 0.7f, cx + dx * r, cy + dy * r, sparklePaint);
        }
    }

    /** A tier: apex at (cx, top), hem at y {@code bottom}, half width {@code half}, the hem bowing down a little. */
    private static void tierInto(Path p, float cx, float top, float half, float bottom) {
        Path tier = new Path();
        tier.moveTo(cx, top);
        tier.lineTo(cx + half, bottom);
        tier.quadTo(cx, bottom + 1.2f, cx - half, bottom);
        tier.close();
        p.op(tier, Path.Op.UNION);
    }

    /** A five-point star centred on (cx, cy), one point up. */
    private static void starInto(Path p, float cx, float cy, float outer, float inner) {
        for (int k = 0; k < 10; k++) {
            double a = -Math.PI / 2 + k * Math.PI / 5;
            float r = (k % 2 == 0) ? outer : inner;
            float x = cx + r * (float) Math.cos(a), y = cy + r * (float) Math.sin(a);
            if (k == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round(BOX * density);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(BOX * density);
    }

    @Override
    public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        for (Paint p : paints) p.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
