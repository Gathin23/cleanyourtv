package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Random;

/**
 * visualizer_numbers: a {@link NumberField}, its marks in a colour of their own, with a short afterglow instead of the
 * ambience trails. The grid is one surface that leans, swells with the spectrum and ripples with the beats, and bends
 * into a tunnel, a globe or a corridor and back. On the GL thread.
 */
final class NumberRenderer extends Scene {
    private static final int GLYPH_W = 32;
    private static final int GLYPH_H = 48;
    private static final int ATLAS_COLS = 8;
    private static final int ATLAS_ROWS = 4;

    private static final int MESH_U = 64;
    private static final int MESH_V = 48;
    private static final int SPECTRUM = 24;

    /**
     * The grid as a surface, bent from one form into another vertex by vertex, the middle first: 0 a leaning plane, 1 a
     * tunnel around the eye, 2 a globe, 3 a corridor's ceiling and floor. The music pushes it along its normal.
     */
    private static final String VS =
            "attribute vec2 aPos; uniform float uAspect; uniform vec2 uLean; uniform vec2 uTurn; uniform float uScale;"
            + "uniform vec2 uRipple; uniform float uForm; uniform float uNext; uniform float uMix; uniform vec2 uShift;"
            + "uniform float uSpec[" + (SPECTRUM + 1) + "]; uniform float uPush;"
            + "varying highp vec2 vT; varying float vLight; varying float vRing;"
            + "const float EYE = 2.4;"
            + "void form(float f, vec2 g, float push, out vec3 p, out vec2 t, out float light) {"
            + "  vec2 c = g - 0.5;"
            + "  if (f < 0.5) {"
            + "    p = vec3(c.x * 2.0 * uAspect, -c.y * 2.0, 0.0) * uScale; p.z += push;"
            + "    p.xy = vec2(p.x * uTurn.x - p.y * uTurn.y, p.x * uTurn.y + p.y * uTurn.x);"
            + "    p.z += dot(p.xy, uLean) * 1.3; t = g; light = clamp(1.0 + p.z * 0.25, 0.5, 1.4);"
            + "  } else if (f < 1.5) {"
            + "    float a = c.x * 6.2831853; float deep = (1.0 - g.y) * 15.0; float r = 1.15 - push * 0.8;"
            + "    p = vec3(sin(a) * r, -cos(a) * r, EYE - 0.1 - deep);"
            + "    p.xy += uLean * deep * deep * 0.02; t = vec2(g.x, (g.y - 1.0) * 3.4);"
            + "    light = 1.4 * (1.0 - smoothstep(2.0, 12.0, deep));"
            + "  } else if (f < 2.5) {"
            + "    float lon = c.x * 6.2831853; float lat = -c.y * 3.14159265; float r = 0.77 + push * 0.35;"
            + "    vec3 q = vec3(cos(lat) * sin(lon), sin(lat), cos(lat) * cos(lon));"
            + "    float k = cos(uLean.y); float s = sin(uLean.y);"
            + "    q = vec3(q.x, q.y * k - q.z * s, q.y * s + q.z * k);"
            + "    p = q * r; t = g; light = q.z > 0.0 ? 0.35 + 1.1 * q.z : 0.1;"
            + "  } else {"
            + "    float deep = (1.0 - abs(c.y) * 2.0) * 12.0; float side = c.y < 0.0 ? 1.0 : -1.0;"
            + "    p = vec3(c.x * 26.0, side * (0.72 - push * 0.6), EYE - 0.6 - deep);"
            + "    p.xy = vec2(p.x * uTurn.x - p.y * uTurn.y, p.x * uTurn.y + p.y * uTurn.x);"
            + "    p.xy += uLean * deep * 0.12; t = vec2(c.x * 3.0 + 0.5, (g.y - 0.5) * 5.0 + 0.5);"
            + "    light = 1.5 * (1.0 - smoothstep(1.5, 10.5, deep));"
            + "  }"
            + "}"
            + "void main() {"
            + "  vec2 c = aPos - 0.5;"
            + "  float at = min(abs(c.x) * 2.0, 0.999) * " + (SPECTRUM - 1) + ".0; int k = int(at);"
            + "  float spec = mix(uSpec[k], uSpec[k + 1], fract(at));"
            + "  float d = length(vec2(c.x * uAspect, c.y)) * 2.0 * 0.72 / uScale;"
            + "  vRing = exp(-pow((d - uRipple.x) * 4.0, 2.0)) * uRipple.y;"
            + "  float push = uPush * spec * (0.55 + 0.45 * cos(c.y * 12.0 + c.x * 5.0)) + 0.16 * vRing;"
            + "  vec3 p; form(uForm, aPos, push, p, vT, vLight);"
            + "  if (uMix > 0.0) {"
            + "    vec3 q; vec2 t; float l; form(uNext, aPos, push, q, t, l);"
            + "    float m = clamp(uMix * 1.7 - 0.7 * min(1.0, length(c) * 1.4), 0.0, 1.0); m = m * m * (3.0 - 2.0 * m);"
            + "    p = mix(p, q, m); vT = mix(vT, t, m); vLight = mix(vLight, l, m);"
            + "  }"
            + "  vT += uShift;"
            + "  float w = EYE - p.z;"
            + "  gl_Position = vec4(p.x * EYE / uAspect, p.y * EYE, 0.0, w);"
            + "}";
    private static final String FS =
            "precision highp float; varying highp vec2 vT; varying float vLight; varying float vRing;"
            + "uniform sampler2D uCells; uniform sampler2D uGlyphs; uniform vec3 uColor; uniform vec3 uMark;"
            + "const vec2 GRID = vec2(" + NumberField.COLS + ".0, " + NumberField.ROWS + ".0);"
            + "void main() {"
            + "  vec2 at = fract(vT) * GRID;"
            + "  vec4 cell = texture2D(uCells, (floor(at) + 0.5) / GRID);"
            + "  float n = floor(cell.r * 255.0 + 0.5);"
            + "  if (n < 0.5) discard;"
            + "  vec2 slot = vec2(mod(n, " + ATLAS_COLS + ".0), floor(n / " + ATLAS_COLS + ".0));"
            + "  float ink = texture2D(uGlyphs, (slot + clamp(fract(at), 0.03, 0.97)) / vec2(" + ATLAS_COLS + ".0, " + ATLAS_ROWS + ".0)).a;"
            + "  vec3 c = mix(uColor, uMark, cell.b) * min(1.0, cell.g * vLight + 0.5 * vRing * cell.g);"
            + "  gl_FragColor = vec4(c * ink, ink);"
            + "}";
    private static final String WIPE_VS = "attribute vec2 aPos; void main() { gl_Position = vec4(aPos, 0.0, 1.0); }";
    private static final String WIPE_FS = "precision mediump float; void main() { gl_FragColor = vec4(0.0, 0.0, 0.0, 0.65); }";
    private static final int FORMS = 4;
    private static final float BEND_S = 5f;

    private final NumberField field;
    private final ByteBuffer upload = ByteBuffer.allocateDirect(NumberField.CELLS * 4).order(ByteOrder.nativeOrder());
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final FloatBuffer mesh = ByteBuffer.allocateDirect((MESH_U + 1) * (MESH_V + 1) * 8)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final ShortBuffer meshIndices = ByteBuffer.allocateDirect(MESH_U * MESH_V * 12)
            .order(ByteOrder.nativeOrder()).asShortBuffer();
    private final float[] spectrum = new float[SPECTRUM + 1];
    private final int[] textures = new int[2];
    private int program;
    private int aPos;
    private int uCells;
    private int uGlyphs;
    private int uColor;
    private int uMark;
    private int uShift;
    private int uSpec;
    private int uPush;
    private int wipeProgram;
    private int wipePos;
    private int uForm;
    private int uNext;
    private int uMix;
    private int uAspect;
    private int uLean;
    private int uTurn;
    private int uScale;
    private int uRipple;
    private float sway;
    private float ripple = 9f;
    private float rippleStrength;
    private final Random random;
    private final float[] pale = new float[3];
    private int form;
    private int nextForm;
    private float formMix;
    private float formFor = 25f;
    private float travel;
    private float spin;

    NumberRenderer(Random random) {
        this.random = random;
        field = new NumberField(random);
        quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        for (int v = 0; v <= MESH_V; v++) {
            for (int u = 0; u <= MESH_U; u++) mesh.put(u / (float) MESH_U).put(v / (float) MESH_V);
        }
        mesh.position(0);
        int row = MESH_U + 1;
        for (int v = 0; v < MESH_V; v++) {
            for (int u = 0; u < MESH_U; u++) {
                int a = v * row + u;
                meshIndices.put((short) a).put((short) (a + row)).put((short) (a + 1));
                meshIndices.put((short) (a + 1)).put((short) (a + row)).put((short) (a + row + 1));
            }
        }
        meshIndices.position(0);
        sway = random.nextFloat() * 20f;
    }

    @Override void init(int width, int height) {
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        uCells = GLES20.glGetUniformLocation(program, "uCells");
        uGlyphs = GLES20.glGetUniformLocation(program, "uGlyphs");
        uColor = GLES20.glGetUniformLocation(program, "uColor");
        uMark = GLES20.glGetUniformLocation(program, "uMark");
        uShift = GLES20.glGetUniformLocation(program, "uShift");
        uSpec = GLES20.glGetUniformLocation(program, "uSpec");
        uPush = GLES20.glGetUniformLocation(program, "uPush");
        wipeProgram = AmbienceRenderer.program(WIPE_VS, WIPE_FS);
        wipePos = GLES20.glGetAttribLocation(wipeProgram, "aPos");
        uForm = GLES20.glGetUniformLocation(program, "uForm");
        uNext = GLES20.glGetUniformLocation(program, "uNext");
        uMix = GLES20.glGetUniformLocation(program, "uMix");
        uAspect = GLES20.glGetUniformLocation(program, "uAspect");
        uLean = GLES20.glGetUniformLocation(program, "uLean");
        uTurn = GLES20.glGetUniformLocation(program, "uTurn");
        uScale = GLES20.glGetUniformLocation(program, "uScale");
        uRipple = GLES20.glGetUniformLocation(program, "uRipple");
        GLES20.glGenTextures(2, textures, 0);
        texture(textures[0], GLES20.GL_NEAREST);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, NumberField.COLS, NumberField.ROWS, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        texture(textures[1], GLES20.GL_LINEAR);
        Bitmap atlas = atlas();
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, atlas, 0);
        atlas.recycle();
    }

    @Override void release() {
        GLES20.glDeleteTextures(2, textures, 0);
        GLES20.glDeleteProgram(program);
        GLES20.glDeleteProgram(wipeProgram);
    }

    /** A new kind of grid, flat to begin with, for when the numbers come up again. */
    @Override void restart() {
        field.next();
        form = nextForm = 0;
        formMix = 0f;
        formFor = 20f + random.nextFloat() * 10f;
    }

    /** How much the characters run towards the eye on a form. */
    private static float scrolls(int form) {
        return form == 1 || form == 3 ? 1f : 0f;
    }

    private static float spins(int form) {
        return form == 2 ? 1f : form == 1 ? 0.5f : 0f;
    }

    /** Moves an offset on, or, on a form where it belongs at rest, eases it to the nearest whole turn. */
    private static float drift(float offset, float by, float moving, float dt) {
        offset += by;
        offset += (Math.round(offset) - offset) * (1f - moving) * (1f - (float) Math.exp(-dt / 1.5f));
        return offset > 8f ? offset - 8f : offset;
    }

    private void changeForm(float dt, boolean hurry) {
        if (nextForm != form) {
            formMix += dt / BEND_S * (hurry ? HURRY_MORPH : 1f);
            if (formMix >= 1f) {
                form = nextForm;
                formMix = 0f;
            }
            return;
        }
        formFor -= hurry ? dt * HURRY : dt;
        if (formFor > 0) return;
        nextForm = (form + 1 + random.nextInt(FORMS - 1)) % FORMS;
        // The flat grid is the easiest to read, so it gets the most time.
        formFor = nextForm == 0 ? 22f + random.nextFloat() * 10f : 14f + random.nextFloat() * 8f;
    }

    /** It wipes as it draws. */
    @Override float wipe() {
        return 0f;
    }

    @Override void update(Music m, float dt) {
        float[] bands = m.bands;
        float energy = m.energy;
        float bass = m.bass;
        boolean beat = m.beat;
        float strength = m.strength;
        field.hurry = m.hurry;
        field.update(dt, bands, energy, bass, beat, strength);
        sway += dt * (0.15f + 0.5f * energy);
        changeForm(dt, m.hurry);
        float bend = formMix * formMix * (3f - 2f * formMix);
        float scrolls = scrolls(form) + (scrolls(nextForm) - scrolls(form)) * bend;
        float spins = spins(form) + (spins(nextForm) - spins(form)) * bend;
        travel = drift(travel, scrolls * dt * (0.06f + 0.4f * energy + 0.25f * bass), scrolls, dt);
        spin = drift(spin, spins * dt * (0.01f + 0.05f * energy), spins, dt);
        for (int k = 0; k < SPECTRUM; k++) {
            float v = bands[k * bands.length / SPECTRUM] * 0.5f + bands[Math.min(bands.length - 1, k * bands.length / SPECTRUM + 1)] * 0.5f;
            v *= v;
            spectrum[k] += (v - spectrum[k]) * (1f - (float) Math.exp(-dt / (v > spectrum[k] ? 0.05f : 0.3f)));
        }
        spectrum[SPECTRUM] = spectrum[SPECTRUM - 1];
        ripple += dt * 1.9f;
        rippleStrength *= (float) Math.exp(-dt / 0.9f);
        // Not on every beat: a ring gets to the edge before the next one starts.
        if (beat && ripple > 1.6f) {
            ripple = 0f;
            rippleStrength = 0.4f + 0.6f * strength;
        }
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        float bass = m.bass;
        float[] mark = m.color;
        // The rest is nearly grey, so the marks are the colour in the picture.
        float[] color = pale;
        for (int c = 0; c < 3; c++) color[c] = 0.62f + 0.12f * mark[c];
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        dim();
        GLES20.glUseProgram(program);
        upload.clear();
        upload.put(field.cells).position(0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[1]);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0]);
        GLES20.glTexSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, NumberField.COLS, NumberField.ROWS, GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE, upload);
        GLES20.glUniform1i(uCells, 0);
        GLES20.glUniform1i(uGlyphs, 1);
        GLES20.glUniform3fv(uColor, 1, color, 0);
        GLES20.glUniform3fv(uMark, 1, mark, 0);
        GLES20.glUniform2f(uShift, spin, -travel);
        GLES20.glUniform1fv(uSpec, SPECTRUM + 1, spectrum, 0);
        GLES20.glUniform1f(uPush, 0.34f + 0.2f * bass);
        GLES20.glUniform1f(uForm, form);
        GLES20.glUniform1f(uNext, nextForm);
        GLES20.glUniform1f(uMix, nextForm == form ? 0f : Math.max(0.0001f, formMix * formMix * (3f - 2f * formMix)));
        GLES20.glUniform1f(uAspect, w / (float) h);
        GLES20.glUniform2f(uLean, 0.2f * (float) Math.sin(sway * 0.7f), 0.28f * (float) Math.sin(sway * 0.43f + 1f));
        double turn = 0.07 * Math.sin(sway * 0.31f);
        GLES20.glUniform2f(uTurn, (float) Math.cos(turn), (float) Math.sin(turn));
        GLES20.glUniform1f(uScale, 1.36f + 0.1f * bass);
        GLES20.glUniform2f(uRipple, ripple, rippleStrength);
        GLES20.glEnableVertexAttribArray(aPos);
        // Characters add up where the surface covers itself, as on the globe's far side.
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, mesh);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, MESH_U * MESH_V * 6, GLES20.GL_UNSIGNED_SHORT, meshIndices);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glDisableVertexAttribArray(aPos);
    }

    /** What was there goes within a few frames: a short afterglow, no trails. */
    private void dim() {
        GLES20.glUseProgram(wipeProgram);
        GLES20.glEnableVertexAttribArray(wipePos);
        GLES20.glVertexAttribPointer(wipePos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(wipePos);
    }

    private static void texture(int id, int filter) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
    }

    private static Bitmap atlas() {
        Bitmap bitmap = Bitmap.createBitmap(GLYPH_W * ATLAS_COLS, GLYPH_H * ATLAS_ROWS, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(GLYPH_H * 0.78f);
        Paint.FontMetrics m = paint.getFontMetrics();
        float baseline = (GLYPH_H - m.ascent - m.descent) / 2f;
        for (int i = 0; i < NumberField.GLYPHS.length(); i++) {
            canvas.drawText(NumberField.GLYPHS, i, i + 1, (i % ATLAS_COLS + 0.5f) * GLYPH_W,
                    i / ATLAS_COLS * GLYPH_H + baseline, paint);
        }
        return bitmap;
    }
}
