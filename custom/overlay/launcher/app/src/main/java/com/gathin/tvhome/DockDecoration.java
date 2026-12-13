package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws the tvOS style lighter band behind the first (dock) row and adds a gap below it. */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final RectF blurSrc = new RectF();
    private final RectF blurDst = new RectF();
    private final Matrix blurMatrix = new Matrix();
    private final int[] parentWindow = new int[2];
    private Bitmap blur;
    private BitmapShader blurShader;
    private int blurX, blurY, blurW, blurH;

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private final float namesRoom;
    /** Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades downwards. */
    private final boolean lightGlass;
    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private final boolean evenPadding;
    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    /** Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the wallpaper. */
    private final boolean bandVisible;
    /** single_row: the tiles after the dock share its row, so they take the same offsets to stay level with it. */
    private final boolean singleRow;
    /** dock_band_all: in a single row, the band runs behind every app instead of the dock apps only. */
    private final boolean bandAll;
    /** With bandAll, the pill size is fixed from the first home frame so scrolling right cannot swell it. */
    private final boolean lockBandSize;
    private int lockParentW;
    private float lockL, lockT, lockR, lockB, lockRad;
    private boolean lockReady;

    /**
     * @param translucent the cinematic shelf's band: the artwork and the glow show through it.
     * @param names       the dock tiles show their names, so the band reaches down over them.
     * @param opacity     the plain band's opacity in percent (dock_opacity), so a wallpaper can show through it.
     * @param lightGlass  a light frosted band like the pills, for a sky or wallpaper behind it.
     * @param evenPadding the band's padding is the gap between the tiles on all four sides (dock_even_padding).
     * @param bandVisible false skips the band and its edge, so the tiles float on the wallpaper (dock_band).
     * @param singleRow   every app sits in the dock's row (single_row); the band covers the dock apps only, unless bandAll.
     * @param bandAll     with singleRow, the band runs behind every app in the row (dock_band_all).
     */
    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.lockBandSize = this.bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        band.setColor(translucent ? 0x8C121014 : (Math.round(opacity * 2.55f) << 24) | 0x141416);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(density);
        edge.setColor(lightGlass ? 0x38FFFFFF : translucent ? 0x26FFFFFF : 0x1FFFFFFF);
    }

    /** A softened copy of the whole window, drawn under the frosted tint. Same pill shape as the band. */
    void setBlur(Bitmap frame, int windowX, int windowY, int windowW, int windowH) {
        if (!lightGlass || frame == null) {
            if (frame != null) frame.recycle();
            return;
        }
        Bitmap previous = blur;
        blur = frame;
        blurX = windowX;
        blurY = windowY;
        blurW = windowW;
        blurH = windowH;
        blurShader = new BitmapShader(frame, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        blurPaint.setShader(blurShader);
        if (previous != null && previous != frame) previous.recycle();
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    /**
     * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a cell minus its tile, as
     * AppAdapter.tileWidthPx lays them out), capped by the room the grid leaves at its edges.
     */
    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (6 * density);
            outRect.bottom = (int) (12 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        // A scrolling row only shows some tiles: keep the pill the same width as on the home screen.
        if (singleRow && bandAll) {
            rect.left = parent.getPaddingLeft();
            rect.right = parent.getWidth() - parent.getPaddingRight();
        }
        float pad = 14 * density;
        // The band can only draw inside the grid, and the first and last dock tiles sit 12dp in from its
        // edges: a full 14dp at the sides sliced the rounded ends flat (#454). Keep the sides, with the
        // 1dp edge line, inside the grid; the top and bottom have room.
        // 22dp at the sides (the grid's 10dp padding makes room): a focused first or last tile grows about 7dp
        // outwards and still keeps about the band's top margin from its rounded end.
        float sidePad = 22 * density;
        float side = Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (evenPadding) {
            // The same padding on all four sides, so the band's corners are concentric with the tiles' everywhere.
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            // A single row's tiles can run off the screen, so only its top limits the padding; its ends are clamped below.
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(radius, even);
        } else {
            // dock_even_padding off: the band as before, with its fixed 26 dp corners.
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 26 * density;
        }
        if (singleRow) {
            // Tiles past the screen's edge: the band stops at the grid's edge with its rounded end instead of being
            // sliced square there. The pill keeps the same padding after the row scrolls.
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;
        if (lockBandSize) {
            if (parent.getWidth() != lockParentW) {
                lockParentW = parent.getWidth();
                lockReady = false;
            }
            if (!lockReady) {
                lockL = rect.left;
                lockT = rect.top;
                lockR = rect.right;
                lockB = rect.bottom;
                lockRad = radius;
                lockReady = true;
            }
            if (lockReady) {
                rect.set(lockL, lockT, lockR, lockB);
                radius = lockRad;
            }
        }
        if (lightGlass && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            // Frosted like a Mac window: light gray at the top, a little darker below, wallpaper still showing.
            band.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x66F5F5F7, 0x3AD1D1D6,
                    Shader.TileMode.CLAMP));
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
            edge.setStrokeWidth(1.5f * density);
            edge.setColor(0xD9FFFFFF);
        }
        if (lightGlass && blurShader != null && blurW > 0 && blurH > 0 && !blur.isRecycled()) {
            parent.getLocationInWindow(parentWindow);
            blurSrc.set(0, 0, blur.getWidth(), blur.getHeight());
            blurDst.set(blurX - parentWindow[0], blurY - parentWindow[1],
                    blurX - parentWindow[0] + blurW, blurY - parentWindow[1] + blurH);
            // The shader matrix maps the pill's canvas position back onto the wallpaper bitmap.
            blurMatrix.setRectToRect(blurDst, blurSrc, Matrix.ScaleToFit.FILL);
            blurShader.setLocalMatrix(blurMatrix);
            c.drawRoundRect(rect, radius, radius, blurPaint);
        }
        c.drawRoundRect(rect, radius, radius, band);
        c.drawRoundRect(rect, radius, radius, edge);
    }

    /** A short box blur. The source is already small, so a radius of a few pixels reads as a light frost. */
    static Bitmap soften(Bitmap src, int radius) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] a = new int[w * h];
        src.getPixels(a, 0, w, 0, 0, w, h);
        blurPixels(a, w, h, radius);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(a, 0, w, 0, 0, w, h);
        return out;
    }

    /** Two-pass box blur of packed ARGB pixels, in place. Radius 0 leaves them unchanged. */
    static void blurPixels(int[] pixels, int w, int h, int radius) {
        if (pixels == null || w < 1 || h < 1 || pixels.length < w * h || radius < 1) return;
        int[] tmp = new int[w * h];
        box(pixels, tmp, w, h, radius, true);
        box(tmp, pixels, w, h, radius, false);
    }

    private static void box(int[] src, int[] dst, int w, int h, int radius, boolean horizontal) {
        int inner = horizontal ? w : h;
        int outer = horizontal ? h : w;
        int stride = horizontal ? 1 : w;
        int div = radius * 2 + 1;
        for (int o = 0; o < outer; o++) {
            int base = horizontal ? o * w : o;
            int accA = 0, accR = 0, accG = 0, accB = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = src[base + stride * clamp(i, inner)];
                accA += (p >>> 24) & 0xFF;
                accR += (p >> 16) & 0xFF;
                accG += (p >> 8) & 0xFF;
                accB += p & 0xFF;
            }
            for (int i = 0; i < inner; i++) {
                dst[base + stride * i] = (accA / div << 24) | (accR / div << 16) | (accG / div << 8) | (accB / div);
                int lose = src[base + stride * clamp(i - radius, inner)];
                int gain = src[base + stride * clamp(i + radius + 1, inner)];
                accA += ((gain >>> 24) & 0xFF) - ((lose >>> 24) & 0xFF);
                accR += ((gain >> 16) & 0xFF) - ((lose >> 16) & 0xFF);
                accG += ((gain >> 8) & 0xFF) - ((lose >> 8) & 0xFF);
                accB += (gain & 0xFF) - (lose & 0xFF);
            }
        }
    }

    private static int clamp(int value, int limit) {
        if (value < 0) return 0;
        if (value >= limit) return limit - 1;
        return value;
    }
}
