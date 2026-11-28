package com.gathin.tvhome;

import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.opengl.GLES20;
import android.os.SystemClock;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * Feedback trails in the style of the old Windows Media Player visualizations, on the GPU: every frame redraws
 * the last one zoomed, turned, warped and faded around a moving origin (one shader pass between two textures),
 * then draws the music on top as one curve per kaleidoscope copy. A preset fixes the curve's shape, its path
 * across the screen, the symmetry, motion and colours. Every shape is the same number of points, so a new preset
 * morphs out of the old one point by point instead of cutting over. All motion scales with the music's energy
 * (spectral flux), so a slow song drifts and a loud one spins. Runs on the GL thread of an {@link AmbienceView}.
 */
final class AmbienceRenderer {
    private static final int SHAPES = 15;
    private static final int[] SYMMETRIES = {1, 2, 3, 4, 6};
    private static final int MAX_COPIES = 6;
    private static final int POINTS = 192;
    /** Plotting the wave against itself a few samples later gives loops; a quarter-buffer lag gives noise. */
    private static final int LISSAJOUS_LAG = 5;
    private static final long MIN_PRESET_MS = 15_000;
    private static final long MAX_PRESET_MS = 30_000;
    private static final long BEAT_SWITCH_AFTER_MS = 10_000;
    private static final float MORPH_PER_FRAME = 1f / 180f;
    private static final float[][] FADES = {
            scale(0.965f, 0.965f, 0.965f),
            scale(0.985f, 0.95f, 0.92f),
            scale(0.92f, 0.96f, 0.985f),
            hueShift(2f, 0.975f),
            hueShift(-3f, 0.97f),
    };

    private static final String QUAD_VS =
            "attribute vec2 aPos; varying vec2 vUv;"
            + "void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }";
    private static final String FEEDBACK_FS =
            "precision mediump float; varying vec2 vUv; uniform sampler2D uTex;"
            + "uniform float uCos; uniform float uSin; uniform float uZoom; uniform float uWarp;"
            + "uniform float uTime; uniform float uAspect; uniform vec2 uOrigin; uniform mat3 uFade;"
            + "void main() {"
            + "  vec2 p = vUv - uOrigin; p.x *= uAspect;"
            + "  p = vec2(uCos * p.x + uSin * p.y, -uSin * p.x + uCos * p.y) / uZoom;"
            + "  p += uWarp * vec2(sin(p.y * 14.0 + uTime * 2.1), cos(p.x * 9.0 + uTime * 1.7));"
            + "  p.x /= uAspect; vec2 uv = p + uOrigin;"
            + "  vec3 c = uFade * texture2D(uTex, uv).rgb - 0.006;"
            + "  float inside = step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y) * step(uv.y, 1.0);"
            + "  gl_FragColor = vec4(max(c, 0.0) * inside, 1.0);"
            + "}";
    private static final String SHAPE_VS =
            "attribute vec2 aPos; uniform float uPointSize;"
            + "void main() { gl_Position = vec4(aPos, 0.0, 1.0); gl_PointSize = uPointSize; }";
    private static final String SHAPE_FS =
            "precision mediump float; uniform vec4 uColor; uniform float uRound;"
            + "void main() {"
            + "  if (uRound > 0.5) { vec2 d = gl_PointCoord - 0.5; if (dot(d, d) > 0.25) discard; }"
            + "  gl_FragColor = uColor;"
            + "}";
    /** Alpha follows brightness, so the black between the trails stays see-through over Home's wallpaper. */
    private static final String SHOW_FS =
            "precision mediump float; varying vec2 vUv; uniform sampler2D uTex; uniform float uAlpha;"
            + "uniform float uOpaque;"
            + "void main() {"
            + "  vec3 c = texture2D(uTex, vUv).rgb;"
            + "  float a = mix(clamp(max(c.r, max(c.g, c.b)) * 1.6, 0.0, 1.0) * uAlpha, 1.0, uOpaque);"
            + "  gl_FragColor = vec4(c * uAlpha, a);"
            + "}";

    private static final class Preset {
        int shape;
        int symmetry;
        int palette;
        int petals;
        int fade;
        float dots;
        float size;
        float zoom;
        float turn;
        float warp;
        float strokeBase;
        float orbitX;
        float orbitY;
        float orbitSpeedX;
        float orbitSpeedY;
        /** How far the trails' zoom origin follows the curve, 0 (screen centre) to 1. */
        float follow;
        int sides;
        float spiro;
        /** Modifiers on top of the shape, all 0 for none; they drift with time so a preset keeps changing. */
        float twist;
        float wobble;
        int wobbleWaves;
        float stretch;
        float seed;
    }

    private final Random random = new Random();
    private final int themeColor;
    private final int themeColor2;
    private final float maxAlpha;
    private final boolean opaque;
    private final float[] hsv = {0f, 1f, 1f};
    private final float[] rgba = new float[4];
    private final float[] fromRgb = new float[3];
    private final float[] fadeMix = new float[9];
    private final float[] lastBands = new float[AudioCapture.BANDS];
    private final float[] curveFrom = new float[POINTS * 2];
    private final float[] curveTo = new float[POINTS * 2];
    private final float[] points = new float[POINTS * 2];
    /** The wave at each curve point, smoothed over neighbours and over time so a click does not make it jump. */
    private final float[] shaped = new float[POINTS];
    private final float[] shapedLag = new float[POINTS];
    private final FloatBuffer quad = floats(new float[] {-1, -1, 1, -1, -1, 1, 1, 1});
    private final FloatBuffer shapeBuffer = floats(points);

    private int feedbackProgram;
    private int shapeProgram;
    private int showProgram;
    private int fbCos;
    private int fbSin;
    private int fbZoom;
    private int fbWarp;
    private int fbTime;
    private int fbAspect;
    private int fbOrigin;
    private int fbFade;
    private int fbPos;
    private int shapeColor;
    private int shapeRound;
    private int shapePointSize;
    private int shapePos;
    private int showAlpha;
    private int showOpaque;
    private int showPos;
    private final int[] textures = new int[2];
    private final int[] framebuffers = new int[2];
    private int current;
    private int w;
    private int h;
    private float lineWidthMax = 1f;
    /** Widths and sizes were tuned on a 480-pixel-wide buffer. */
    private float pxScale = 1f;
    private boolean lite;

    private Preset previous;
    private Preset now;
    private float morph = 1f;
    private long presetAt;
    private long presetMs;

    private float level;
    private float bass;
    private float hue;
    private float spin;
    private float time;
    private float phaseX;
    private float phaseY;
    private float energy;
    private float bassAverage;
    private float punch;

    /** Opaque for a surface with nothing of ours behind it; otherwise black between the trails is see-through. */
    AmbienceRenderer(int themeColor, int themeColor2, float maxAlpha, boolean opaque) {
        this.themeColor = themeColor;
        this.themeColor2 = themeColor2;
        this.maxAlpha = maxAlpha;
        this.opaque = opaque;
        now = randomPreset();
        previous = now;
        scheduleNext();
    }

    /** On the GL thread, with the context current, at the window surface's size. */
    void init(int width, int height) {
        w = width;
        h = height;
        pxScale = w / 480f;
        feedbackProgram = program(QUAD_VS, FEEDBACK_FS);
        shapeProgram = program(SHAPE_VS, SHAPE_FS);
        showProgram = program(QUAD_VS, SHOW_FS);
        fbCos = GLES20.glGetUniformLocation(feedbackProgram, "uCos");
        fbSin = GLES20.glGetUniformLocation(feedbackProgram, "uSin");
        fbZoom = GLES20.glGetUniformLocation(feedbackProgram, "uZoom");
        fbWarp = GLES20.glGetUniformLocation(feedbackProgram, "uWarp");
        fbTime = GLES20.glGetUniformLocation(feedbackProgram, "uTime");
        fbAspect = GLES20.glGetUniformLocation(feedbackProgram, "uAspect");
        fbOrigin = GLES20.glGetUniformLocation(feedbackProgram, "uOrigin");
        fbFade = GLES20.glGetUniformLocation(feedbackProgram, "uFade");
        fbPos = GLES20.glGetAttribLocation(feedbackProgram, "aPos");
        shapeColor = GLES20.glGetUniformLocation(shapeProgram, "uColor");
        shapeRound = GLES20.glGetUniformLocation(shapeProgram, "uRound");
        shapePointSize = GLES20.glGetUniformLocation(shapeProgram, "uPointSize");
        shapePos = GLES20.glGetAttribLocation(shapeProgram, "aPos");
        showAlpha = GLES20.glGetUniformLocation(showProgram, "uAlpha");
        showOpaque = GLES20.glGetUniformLocation(showProgram, "uOpaque");
        showPos = GLES20.glGetAttribLocation(showProgram, "aPos");
        float[] range = new float[2];
        GLES20.glGetFloatv(GLES20.GL_ALIASED_LINE_WIDTH_RANGE, range, 0);
        lineWidthMax = Math.max(1f, range[1]);
        GLES20.glGenTextures(2, textures, 0);
        GLES20.glGenFramebuffers(2, framebuffers, 0);
        for (int i = 0; i < 2; i++) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i]);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA,
                    GLES20.GL_UNSIGNED_BYTE, null);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[i]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_2D, textures[i], 0);
            GLES20.glClearColor(0, 0, 0, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    /** No warp and at most two kaleidoscope copies, for a GPU that cannot hold 30 fps otherwise. */
    void setLite(boolean lite) {
        this.lite = lite;
    }

    /**
     * One frame into the bound window surface. Returns false once the music has stopped and the trails have faded
     * out; that frame is fully transparent, so the caller can stop swapping until music plays again.
     */
    boolean frame(AudioCapture capture, boolean capturing) {
        level += ((capturing ? 1f : 0f) - level) * 0.06f;
        float targetBass = capturing ? capture.bass() : 0f;
        bass += (targetBass - bass) * (targetBass > bass ? 0.5f : 0.1f);
        if (!capturing && level < 0.01f) {
            level = 0;
            clearAll();
            return false;
        }

        long clock = SystemClock.uptimeMillis();
        trackEnergy(capture.bands);
        boolean beat = bass > 0.3f && bass > bassAverage * 1.5f && energy > 0.25f;
        bassAverage += (bass - bassAverage) * 0.03f;
        if (beat) punch = energy;
        punch *= 0.88f;
        long held = clock - presetAt;
        if (morph >= 1f && (held > presetMs || (beat && held > BEAT_SWITCH_AFTER_MS && random.nextInt(3) == 0))) {
            previous = now;
            now = randomPreset();
            morph = 0f;
            scheduleNext();
        }
        boolean morphing = morph < 1f;
        if (morphing) morph = Math.min(1f, morph + MORPH_PER_FRAME);
        float t = smooth(morph);

        float motion = 0.15f + 0.85f * energy;
        float zoom = lerp(previous.zoom, now.zoom, t);
        float turn = lerp(previous.turn, now.turn, t);
        float warp = lerp(previous.warp, now.warp, t);
        float follow = lerp(previous.follow, now.follow, t);
        time += 0.016f * motion;
        phaseX += 0.016f * lerp(previous.orbitSpeedX, now.orbitSpeedX, t) * motion;
        phaseY += 0.016f * lerp(previous.orbitSpeedY, now.orbitSpeedY, t) * motion;
        spin = (spin + turn * 0.3f * motion) % 360f;
        hue = (hue + 0.1f + 0.6f * energy) % 360f;

        float ox = lerp(previous.orbitX, now.orbitX, t);
        float oy = lerp(previous.orbitY, now.orbitY, t);
        float cx = w * (0.5f + ox * (float) Math.sin(phaseX));
        float cy = h * (0.5f + oy * (float) Math.sin(phaseY));

        int next = 1 - current;
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[next]);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(feedbackProgram);
        double angle = Math.toRadians(turn * 0.5f * motion);
        GLES20.glUniform1f(fbCos, (float) Math.cos(angle));
        GLES20.glUniform1f(fbSin, (float) Math.sin(angle));
        GLES20.glUniform1f(fbZoom, 1f + (zoom - 1f) * 0.5f * motion + punch * 0.02f);
        GLES20.glUniform1f(fbWarp, lite ? 0f : warp * motion / 480f);
        GLES20.glUniform1f(fbTime, time);
        GLES20.glUniform1f(fbAspect, w / (float) h);
        GLES20.glUniform2f(fbOrigin,
                0.5f + (cx / w - 0.5f) * follow, 0.5f + (cy / h - 0.5f) * follow);
        float[] fade = FADES[now.fade];
        if (morphing) {
            float[] from = FADES[previous.fade];
            for (int i = 0; i < 9; i++) fadeMix[i] = lerp(from[i], fade[i], t);
            fade = fadeMix;
        }
        GLES20.glUniformMatrix3fv(fbFade, 1, false, fade, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[current]);
        drawQuad(fbPos);

        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(shapeProgram);
        drawCurves(capture, cx, cy, t);

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glClearColor(0, 0, 0, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(showProgram);
        GLES20.glUniform1f(showAlpha, level * maxAlpha);
        GLES20.glUniform1f(showOpaque, opaque ? 1f : 0f);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[next]);
        drawQuad(showPos);
        current = next;
        return true;
    }

    void release() {
        GLES20.glDeleteFramebuffers(2, framebuffers, 0);
        GLES20.glDeleteTextures(2, textures, 0);
        GLES20.glDeleteProgram(feedbackProgram);
        GLES20.glDeleteProgram(shapeProgram);
        GLES20.glDeleteProgram(showProgram);
    }

    private void clearAll() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glClearColor(0, 0, 0, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        for (int fb : framebuffers) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb);
            GLES20.glClearColor(0, 0, 0, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    /** Spectral flux, smoothed: how much the spectrum changes, which is how busy the music feels. */
    private void trackEnergy(float[] bands) {
        float flux = 0;
        for (int i = 0; i < bands.length; i++) {
            flux += Math.max(0f, bands[i] - lastBands[i]);
            lastBands[i] = bands[i];
        }
        float target = Math.min(1f, flux / (bands.length * 0.06f));
        energy += (target - energy) * (target > energy ? 0.05f : 0.01f);
    }

    /**
     * The old and new presets' curves, blended point by point, drawn once per kaleidoscope copy. The copy count
     * morphs too: copies only one preset has fade in or out while the angles between them slide.
     */
    private void drawCurves(AudioCapture capture, float cx, float cy, float t) {
        float base = Math.min(w, h);
        shapeWave(capture.wave);
        curve(previous, capture, base * previous.size, curveFrom);
        curve(now, capture, base * now.size, curveTo);
        float radiusBoost = 1f + bass * 0.25f * energy + punch * 0.15f;

        float symmetry = lerp(previous.symmetry, now.symmetry, t);
        int copies = Math.min(MAX_COPIES, Math.max(previous.symmetry, now.symmetry));
        if (lite) {
            symmetry = Math.min(2f, symmetry);
            copies = Math.min(2, copies);
        }
        float dots = lerp(previous.dots, now.dots, t);
        float stroke = lerp(previous.strokeBase, now.strokeBase, t);
        GLES20.glLineWidth(Math.min(lineWidthMax, (stroke + bass * 2f * energy) * pxScale));
        GLES20.glUniform1f(shapePointSize, (stroke * 1.6f + bass * 6f * energy) * pxScale);
        int pos = shapePos;
        int color = shapeColor;
        int round = shapeRound;

        for (int k = 0; k < copies; k++) {
            float presence = Math.min(1f, Math.max(0f, symmetry - k));
            if (presence <= 0.01f) continue;
            double turn = Math.toRadians(spin + 360f * k / Math.max(1f, symmetry));
            float cos = (float) Math.cos(turn) * radiusBoost;
            float sin = (float) Math.sin(turn) * radiusBoost;
            for (int i = 0; i < POINTS; i++) {
                float x = lerp(curveFrom[i * 2], curveTo[i * 2], t);
                float y = lerp(curveFrom[i * 2 + 1], curveTo[i * 2 + 1], t);
                points[i * 2] = (cx + x * cos - y * sin) / w * 2f - 1f;
                points[i * 2 + 1] = (cy + x * sin + y * cos) / h * 2f - 1f;
            }
            colorFor(previous, k);
            fromRgb[0] = rgba[0];
            fromRgb[1] = rgba[1];
            fromRgb[2] = rgba[2];
            colorFor(now, k);
            for (int c = 0; c < 3; c++) rgba[c] = lerp(fromRgb[c], rgba[c], t);

            shapeBuffer.position(0);
            shapeBuffer.put(points).position(0);
            GLES20.glEnableVertexAttribArray(pos);
            GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, shapeBuffer);
            if (dots < 0.99f) {
                rgba[3] = presence * (1f - dots);
                GLES20.glUniform4fv(color, 1, rgba, 0);
                GLES20.glUniform1f(round, 0f);
                GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, POINTS);
            }
            if (dots > 0.01f) {
                rgba[3] = presence * dots;
                GLES20.glUniform4fv(color, 1, rgba, 0);
                GLES20.glUniform1f(round, 1f);
                GLES20.glDrawArrays(GLES20.GL_POINTS, 0, POINTS);
            }
        }
    }

    /** POINTS points of a preset's shape around (0, 0), unrotated, in pixels. */
    private void curve(Preset p, AudioCapture capture, float radius, float[] out) {
        float[] bands = capture.bands;
        float amp = level * (0.35f + 0.65f * energy);
        for (int i = 0; i < POINTS; i++) {
            float u = i / (float) (POINTS - 1);
            double a = 2 * Math.PI * u;
            float s = shaped[i];
            float x;
            float y;
            switch (p.shape) {
                case 0: {
                    float r = radius * (1f + s * 0.9f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 1:
                    x = (u - 0.5f) * w * 1.1f;
                    y = s * radius * 1.4f * amp;
                    break;
                case 2: {
                    float band = bands[Math.min(bands.length - 1, (int) (Math.abs(u - 0.5f) * 2 * bands.length))];
                    float r = radius * (i % 2 == 0 ? 0.45f : 0.45f + 1.5f * band * band * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 3: {
                    float lag = shapedLag[i];
                    x = s * radius * 2.4f * amp;
                    y = lag * radius * 2.4f * amp;
                    break;
                }
                case 4: {
                    float petal = (float) Math.abs(Math.sin(p.petals * a / 2));
                    float r = radius * (0.5f + 0.8f * petal) * (1f + s * 0.5f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 5: {
                    float r = radius * (0.08f + 1.3f * u) * (1f + s * 0.4f * amp);
                    double turns = a * 3;
                    x = (float) Math.cos(turns) * r;
                    y = (float) Math.sin(turns) * r;
                    break;
                }
                case 6: {
                    float d = 1f + s * 0.5f * amp;
                    x = (float) Math.sin(a) * radius * 1.8f * d;
                    y = (float) Math.sin(2 * a) * radius * 0.8f * d;
                    break;
                }
                case 7: {
                    float r = radius * (1.1f + s * amp);
                    x = (float) Math.cos(a * 2) * r;
                    y = (float) Math.sin(a * 3) * r * 0.7f;
                    break;
                }
                case 8: {
                    double sector = 2 * Math.PI / p.sides;
                    double local = (a % sector) - sector / 2;
                    float r = radius * 1.15f * (float) (Math.cos(Math.PI / p.sides) / Math.cos(local))
                            * (1f + s * 0.6f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 9: {
                    float r = radius * 1.4f * (float) Math.cos(p.petals * a / 2) * (1f + s * 0.5f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 10: {
                    float r = radius * 0.75f * (1f - (float) Math.cos(a)) * (1f + s * 0.5f * amp);
                    x = (float) Math.sin(a) * r;
                    y = -(float) Math.cos(a) * r + radius * 0.6f;
                    break;
                }
                case 11: {
                    float r = radius * (i % 2 == 0 ? 0.8f : 1.25f) * (1f + s * 0.7f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 12: {
                    int b = Math.min(bands.length - 1, (int) (Math.abs(u - 0.5f) * 2 * bands.length));
                    x = (u - 0.5f) * w * 1.1f;
                    y = (i % 2 == 0 ? 1 : -1) * bands[b] * bands[b] * radius * 1.6f * amp;
                    break;
                }
                case 13: {
                    double t = a * 6;
                    float r = (float) (Math.exp(Math.sin(t)) - 2 * Math.cos(4 * t)) * radius * 0.35f
                            * (1f + s * 0.4f * amp);
                    x = (float) Math.sin(t) * r;
                    y = -(float) Math.cos(t) * r;
                    break;
                }
                default: {
                    double t = a * 7;
                    float k = p.spiro;
                    float d = 1f + s * 0.4f * amp;
                    x = (float) ((1 - k) * Math.cos(t) + 0.8 * k * Math.cos((1 - k) / k * t)) * radius * 1.3f * d;
                    y = (float) ((1 - k) * Math.sin(t) - 0.8 * k * Math.sin((1 - k) / k * t)) * radius * 1.3f * d;
                    break;
                }
            }
            if (p.wobble > 0) {
                float m = 1f + p.wobble * (float) Math.sin(p.wobbleWaves * a + time * 1.3f + p.seed);
                x *= m;
                y *= m;
            }
            if (p.stretch != 0) {
                float k = 1f + p.stretch * (float) Math.sin(time * 0.21f + p.seed);
                x *= k;
                y /= k;
            }
            if (p.twist != 0) {
                float r = (float) Math.sqrt(x * x + y * y) / radius;
                double turn = p.twist * r * Math.sin(time * 0.17f + p.seed * 2);
                float c = (float) Math.cos(turn);
                float sn = (float) Math.sin(turn);
                float tx = x * c - y * sn;
                y = x * sn + y * c;
                x = tx;
            }
            out[i * 2] = x;
            out[i * 2 + 1] = y;
        }
    }

    private void shapeWave(float[] wave) {
        int step = wave.length / POINTS;
        for (int i = 0; i < POINTS; i++) {
            int j = i * step;
            float near = (wave[Math.max(0, j - 2)] + wave[j] * 2 + wave[Math.min(wave.length - 1, j + 2)]) / 4f;
            int k = (j + LISSAJOUS_LAG) % wave.length;
            float lag = (wave[Math.max(0, k - 2)] + wave[k] * 2 + wave[Math.min(wave.length - 1, k + 2)]) / 4f;
            shaped[i] += (near - shaped[i]) * 0.3f;
            shapedLag[i] += (lag - shapedLag[i]) * 0.3f;
        }
    }

    private void colorFor(Preset p, int copy) {
        int c;
        switch (p.palette) {
            case 1: {
                float t = (float) (0.5 + 0.5 * Math.sin(time * 1.3 + copy));
                c = blendColor(themeColor, themeColor2, t);
                break;
            }
            case 2:
                hsv[0] = (hue + (copy % 2) * 180f) % 360f;
                c = Color.HSVToColor(hsv);
                break;
            default:
                hsv[0] = (hue + copy * 360f / Math.max(1, p.symmetry) * 0.25f) % 360f;
                c = Color.HSVToColor(hsv);
                break;
        }
        rgba[0] = Color.red(c) / 255f;
        rgba[1] = Color.green(c) / 255f;
        rgba[2] = Color.blue(c) / 255f;
    }

    private void drawQuad(int pos) {
        GLES20.glEnableVertexAttribArray(pos);
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private Preset randomPreset() {
        Preset p = new Preset();
        p.shape = random.nextInt(SHAPES);
        p.symmetry = SYMMETRIES[random.nextInt(SYMMETRIES.length)];
        if ((p.shape == 1 || p.shape == 3 || p.shape == 12) && p.symmetry > 3) p.symmetry = 1 + random.nextInt(3);
        p.dots = random.nextInt(4) == 0 ? 1f : 0f;
        p.size = 0.22f + random.nextFloat() * 0.2f;
        p.zoom = 1.01f + random.nextFloat() * 0.04f;
        p.turn = (random.nextBoolean() ? 1 : -1) * (0.2f + random.nextFloat() * 2.2f);
        p.warp = random.nextBoolean() ? 0f : 0.8f + random.nextFloat() * 2.5f;
        p.palette = random.nextInt(3);
        p.strokeBase = 0.8f + random.nextFloat() * 1.8f;
        p.fade = random.nextInt(FADES.length);
        p.petals = 3 + random.nextInt(6);
        p.orbitX = random.nextInt(4) == 0 ? 0f : 0.1f + random.nextFloat() * 0.25f;
        p.orbitY = random.nextInt(4) == 0 ? 0f : 0.08f + random.nextFloat() * 0.22f;
        p.orbitSpeedX = 0.3f + random.nextFloat() * 1.2f;
        p.orbitSpeedY = 0.3f + random.nextFloat() * 1.2f;
        p.follow = random.nextFloat();
        p.sides = 3 + random.nextInt(4);
        p.spiro = 0.2f + random.nextFloat() * 0.25f;
        p.twist = random.nextInt(3) == 0 ? 0f : (random.nextBoolean() ? 1 : -1) * (0.4f + random.nextFloat() * 1.6f);
        p.wobble = random.nextInt(3) == 0 ? 0f : 0.05f + random.nextFloat() * 0.2f;
        p.wobbleWaves = 2 + random.nextInt(7);
        p.stretch = random.nextInt(3) == 0 ? 0f : 0.1f + random.nextFloat() * 0.35f;
        p.seed = random.nextFloat() * 6.28f;
        return p;
    }

    private void scheduleNext() {
        presetAt = SystemClock.uptimeMillis();
        presetMs = MIN_PRESET_MS + (long) (random.nextFloat() * (MAX_PRESET_MS - MIN_PRESET_MS));
    }

    private static int program(String vertex, String fragment) {
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, vertex));
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, fragment));
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(p));
        return p;
    }

    private static int shader(int type, String source) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, source);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(GLES20.glGetShaderInfoLog(s));
        return s;
    }

    private static FloatBuffer floats(float[] values) {
        FloatBuffer b = ByteBuffer.allocateDirect(values.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(values).position(0);
        return b;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    private static int blendColor(int a, int b, float t) {
        return Color.rgb(
                (int) lerp(Color.red(a), Color.red(b), t),
                (int) lerp(Color.green(a), Color.green(b), t),
                (int) lerp(Color.blue(a), Color.blue(b), t));
    }

    /** Column-major mat3 for uFade. */
    private static float[] scale(float r, float g, float b) {
        return new float[] {r, 0, 0, 0, g, 0, 0, 0, b};
    }

    private static float[] hueShift(float degrees, float keep) {
        ColorMatrix m = new ColorMatrix();
        m.setRotate(2, degrees);
        float[] a = m.getArray();
        float[] out = new float[9];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) out[col * 3 + row] = a[row * 5 + col] * keep;
        }
        return out;
    }
}
