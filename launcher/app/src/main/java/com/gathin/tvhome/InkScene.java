package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * visualizer_ink: coloured ink in a fluid. The ink is carried along by whirls, see {@link Vortices}, and a slow drift
 * that has no sources or sinks, so it folds into ever finer swirls; kicks shoot jets into it. It comes in many ways, one
 * after another: wandering drops, jets from the edges, long strokes, a fountain, a downpour and two arms that stir.
 * Lit as if it had a surface.
 */
final class InkScene extends Scene {
    private static final int EMITTERS = 4;
    private static final int STROKES = 5;
    private static final int SPLATS = EMITTERS + STROKES;
    private static final int STYLES = 6;
    static final int WANDER = 0;
    static final int EDGES = 1;
    static final int BRUSH = 2;
    static final int FOUNTAIN = 3;
    static final int RAIN = 4;
    static final int STIR = 5;
    private static final float LEAST = 0.3f;

    private static final String VS = "attribute vec2 aPos; varying highp vec2 vUv;"
            + "void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }";
    /** The fluid moves nearly alike from one pixel to the next, so where the ink comes from is worked out on a grid. */
    private static final String CARRY_VS =
            "attribute vec2 aPos; varying highp vec2 vFrom; varying highp vec2 vPlace; uniform float uAspect; uniform float uDt;"
            + "uniform float uTime; uniform float uDrift; uniform vec4 uWhirl[" + Vortices.MAX + "];"
            + "vec2 flow(vec2 p) {"
            + "  vec2 v = vec2(0.0);"
            + "  for (int i = 0; i < " + Vortices.MAX + "; i++) {"
            + "    vec2 d = p - uWhirl[i].xy; float f = uWhirl[i].z / (dot(d, d) + uWhirl[i].w); v += vec2(-d.y, d.x) * f;"
            + "  }"
            // The turned slope of a sum of waves: a drift that nowhere piles up.
            + "  vec2 q = p; float a = uDrift; float t = uTime;"
            + "  v += a * vec2(cos(q.y * 5.1 + t) * 1.0 + 0.5 * cos(q.y * 3.0 + q.x * 7.3 - t * 0.7), -cos(q.x * 4.3 - t * 0.8) * 1.0 - 1.2 * cos(q.y * 3.0 + q.x * 7.3 - t * 0.7));"
            + "  v += a * 0.55 * vec2(0.9 * cos(q.y * 11.7 - q.x * 4.1 + t * 1.3), 0.32 * cos(q.y * 11.7 - q.x * 4.1 + t * 1.3));"
            + "  v += a * 0.35 * vec2(cos(q.y * 19.0 + q.x * 13.0 - t * 1.9), -0.68 * cos(q.y * 19.0 + q.x * 13.0 - t * 1.9));"
            + "  float l = length(v); return l > 1.6 ? v * 1.6 / l : v;"
            + "}"
            + "void main() {"
            + "  vec2 uv = aPos * 0.5 + 0.5; vec2 p = vec2(uv.x * uAspect, uv.y); vec2 from = p - flow(p) * uDt;"
            + "  vPlace = p; vFrom = vec2(from.x / uAspect, from.y); gl_Position = vec4(aPos, 0.0, 1.0);"
            + "}";
    private static final String CARRY_FS =
            "precision highp float; varying highp vec2 vFrom; varying highp vec2 vPlace; uniform sampler2D uInk;"
            + "uniform float uKeep; uniform float uCount;"
            + "uniform vec4 uSplat[" + SPLATS + "]; uniform vec2 uSize[" + SPLATS + "]; uniform vec3 uTint[" + SPLATS + "];"
            + "void main() {"
            + "  vec2 p = vPlace; vec2 uv = vFrom;"
            + "  vec3 c = texture2D(uInk, uv).rgb;"
            + "  vec2 edge = smoothstep(vec2(0.0), vec2(0.01), uv) * smoothstep(vec2(0.0), vec2(0.01), 1.0 - uv);"
            + "  float most = max(c.r, max(c.g, c.b));"
            + "  c = max(c * (uKeep - 0.0035 * most) - 0.0007, 0.0) * edge.x * edge.y;"
            + "  for (int i = 0; i < " + SPLATS + "; i++) {"
            + "    if (float(i) >= uCount) break;"
            + "    vec2 a = uSplat[i].xy; vec2 b = uSplat[i].zw - a; vec2 q = p - a;"
            // Along the way from one end to the other, so something quick leaves a line and not dots.
            + "    vec2 d = q - b * clamp(dot(q, b) / max(dot(b, b), 0.000001), 0.0, 1.0);"
            + "    float far = dot(d, d) * uSize[i].x; if (far > 12.0) continue;"
            + "    float k = uSize[i].y * exp(-far); float full = max(c.r, max(c.g, c.b));"
            // Where there is plenty already it takes the place of what is there, instead of piling up to white.
            + "    c = mix(c + uTint[i] * k, mix(c, uTint[i], min(1.0, k * 1.5)), smoothstep(0.45, 0.9, full));"
            + "  }"
            + "  gl_FragColor = vec4(min(c, 1.0), 1.0);"
            + "}";
    private static final String LOOK_FS =
            "precision highp float; varying highp vec2 vUv; uniform sampler2D uInk; uniform vec2 uPixel; uniform float uPump;"
            + "float lum(vec2 uv) { return dot(texture2D(uInk, uv).rgb, vec3(0.4, 0.4, 0.4)); }"
            + "void main() {"
            + "  vec3 c = texture2D(uInk, vUv).rgb; vec2 o = uPixel * 1.6;"
            + "  vec2 slope = vec2(lum(vUv + vec2(o.x, 0.0)) - lum(vUv - vec2(o.x, 0.0)), lum(vUv + vec2(0.0, o.y)) - lum(vUv - vec2(0.0, o.y)));"
            + "  vec3 n = normalize(vec3(-slope * 3.2, 0.5)); vec3 l = normalize(vec3(-0.5, 0.7, 0.6));"
            + "  float diffuse = max(dot(n, l), 0.0); float spec = pow(max(dot(n, normalize(l + vec3(0.0, 0.0, 1.0))), 0.0), 22.0);"
            + "  float most = max(c.r, max(c.g, c.b));"
            + "  vec3 lit = c * (0.55 + 0.95 * diffuse) * (1.0 + 0.25 * uPump) + vec3(spec * 0.28 * smoothstep(0.05, 0.5, most) * length(slope) * 6.0);"
            + "  gl_FragColor = vec4(min(lit, 1.0), 1.0);"
            + "}";

    private final Random random;
    private final Vortices vortices;
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final int[] textures = new int[3];
    private final int[] buffers = new int[3];
    private final int[] sizes = new int[6];
    private final float[] splats = new float[SPLATS * 4];
    private final float[] sizesOf = new float[SPLATS * 2];
    private final float[] tints = new float[SPLATS * 3];
    /** The same, only those that give any ink now. */
    private final float[] giving = new float[SPLATS * 4];
    private final float[] givingSizes = new float[SPLATS * 2];
    private final float[] givingTints = new float[SPLATS * 3];
    private final Grid grid = new Grid(128, 72);
    private final float[] level = new float[EMITTERS];
    /** Strokes: where they are and which way they go, how long still, how strong, how fast they bend. */
    private final float[] strokeX = new float[STROKES];
    private final float[] strokeY = new float[STROKES];
    private final float[] strokeVX = new float[STROKES];
    private final float[] strokeVY = new float[STROKES];
    private final float[] strokeLeft = new float[STROKES];
    private final float[] strokeLong = new float[STROKES];
    private final float[] strokeInk = new float[STROKES];
    private final float[] strokeBend = new float[STROKES];
    private final float[] strokeWide = new float[STROKES];
    private final float[] lastX = new float[EMITTERS];
    private final float[] lastY = new float[EMITTERS];
    private int style;
    private float loud = 0.4f;
    private float styleFor = 12f;
    private float spin;
    private int side;
    private final int[] carry = new int[11];
    private static final String[] CARRY = {"uAspect", "uDt", "uTime", "uDrift", "uKeep", "uWhirl", "uSplat", "uTint", "uInk", "uSize", "uCount"};
    private int carryProgram;
    private int carryPos;
    private int lookProgram;
    private int lookPos;
    private int lookPixel;
    private int lookPump;
    private int fullW;
    private int fullH;
    private float scale = 0.55f;
    private int front;
    private int nextStroke;
    private float time;
    private float drift;
    private float step;
    private float aspect = 16 / 9f;
    private boolean clean = true;

    InkScene(Random random) {
        this.random = random;
        vortices = new Vortices(random);
        quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        time = random.nextFloat() * 100f;
    }

    @Override void init(int width, int height) {
        fullW = width;
        fullH = height;
        aspect = width / (float) height;
        carryProgram = AmbienceRenderer.program(CARRY_VS, CARRY_FS);
        carryPos = GLES20.glGetAttribLocation(carryProgram, "aPos");
        for (int i = 0; i < CARRY.length; i++) carry[i] = GLES20.glGetUniformLocation(carryProgram, CARRY[i]);
        lookProgram = AmbienceRenderer.program(VS, LOOK_FS);
        lookPos = GLES20.glGetAttribLocation(lookProgram, "aPos");
        lookPixel = GLES20.glGetUniformLocation(lookProgram, "uPixel");
        lookPump = GLES20.glGetUniformLocation(lookProgram, "uPump");
        GLES20.glGenTextures(3, textures, 0);
        GLES20.glGenFramebuffers(3, buffers, 0);
        java.util.Arrays.fill(sizes, 0);
        for (int i = 0; i < 3; i++) {
            size(i);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[i]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textures[i], 0);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        clean = true;
    }

    /** Gives a texture the size there should be, if it has another. */
    private void size(int i) {
        int w = Math.max(1, Math.round(fullW * scale));
        int h = Math.max(1, Math.round(fullH * scale));
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i]);
        if (sizes[i * 2] == w && sizes[i * 2 + 1] == h) return;
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        sizes[i * 2] = w;
        sizes[i * 2 + 1] = h;
    }

    @Override void release() {
        GLES20.glDeleteFramebuffers(3, buffers, 0);
        GLES20.glDeleteTextures(3, textures, 0);
        GLES20.glDeleteProgram(carryProgram);
        GLES20.glDeleteProgram(lookProgram);
    }

    @Override boolean smaller() {
        if (scale <= LEAST) return false;
        // Every buffer takes the size when it is next drawn into, from the larger one before it.
        scale = Math.max(LEAST, scale * 0.88f);
        return true;
    }

    @Override void restart() {
        style = random.nextInt(STYLES);
        styleFor = lasting(random, 12f);
    }

    @Override int texture() {
        return textures[2];
    }

    @Override void update(Music m, float dt) {
        step = Math.min(0.05f, dt);
        time += dt * (0.25f + 0.7f * m.energy);
        drift += (0.05f + 0.15f * m.energy - drift) * rate(dt, 0.5f);
        vortices.update(step, aspect);
        styleFor -= m.hurry ? dt * HURRY : dt;
        if (styleFor <= 0 && (m.beat || styleFor < -4f)) {
            style = (style + 1 + (m.hurry ? 0 : random.nextInt(STYLES - 1))) % STYLES;
            styleFor = lasting(random, 14f);
        }
        spin += dt * (0.5f + 1.6f * m.energy);
        for (int i = 0; i < EMITTERS; i++) emit(m, i, dt);
        if (m.beat) kick(m);
        for (int i = 0; i < STROKES; i++) stroke(i, dt);
    }

    /** The steady sources, each with a part of the spectrum. */
    private void emit(Music m, int i, float dt) {
        float v = m.at(0.03f + 0.24f * i);
        level[i] += (v - level[i]) * rate(dt, v > level[i] ? 0.04f : 0.2f);
        float a = time * (0.55f + 0.17f * i) + i * 2.1f;
        float x;
        float y;
        // How much it gives, and how wide.
        float much = 1f;
        float wide = 1f;
        switch (style) {
            case EDGES: {
                // Along the border, round and round.
                float round = (spin * 0.11f + i * 0.25f) % 1f;
                float u = round * 4f % 1f;
                int at = (int) (round * 4f) % 4;
                x = at == 0 ? u : at == 1 ? 1f : at == 2 ? 1f - u : 0f;
                y = at == 0 ? 0f : at == 1 ? u : at == 2 ? 1f : 1f - u;
                x = aspect * (0.03f + 0.94f * x);
                y = 0.04f + 0.92f * y;
                much = 0.7f;
                wide = 0.6f;
                break;
            }
            case BRUSH:
                x = aspect * (0.5f + 0.42f * (float) Math.sin(a * 2.2f));
                y = 0.5f + 0.4f * (float) Math.sin(a * 3.1f + i);
                much = 0.35f;
                wide = 0.25f;
                break;
            case FOUNTAIN:
                x = aspect / 2 + 0.06f * (float) Math.cos(spin * 1.5f + i * 1.5708f);
                y = 0.5f + 0.06f * (float) Math.sin(spin * 1.5f + i * 1.5708f);
                much = 0.45f;
                wide = 0.4f;
                break;
            case RAIN:
                x = aspect * (0.14f + 0.24f * i + 0.08f * (float) Math.sin(time * 0.9f + i * 1.7f));
                y = 0.97f;
                much = 0.9f;
                wide = 0.45f;
                break;
            case STIR: {
                float far = (i < 2 ? 0.16f : 0.36f) + 0.04f * (float) Math.sin(time + i);
                float turn = spin * (i < 2 ? 1.5f : -0.9f) + (i % 2) * 3.1416f;
                x = aspect / 2 + (float) Math.cos(turn) * far * 1.4f;
                y = 0.5f + (float) Math.sin(turn) * far;
                much = 1.1f;
                wide = 0.6f;
                break;
            }
            default:
                x = aspect * (0.5f + 0.36f * (float) Math.sin(a));
                y = 0.5f + 0.34f * (float) Math.sin(a * 1.37f + i);
                if (i == 3) much = 0f;
                break;
        }
        int o = i * 4;
        // A source that has just been put somewhere else starts there.
        boolean moved = Math.abs(x - lastX[i]) + Math.abs(y - lastY[i]) > 0.12f;
        splats[o] = moved ? x : lastX[i];
        splats[o + 1] = moved ? y : lastY[i];
        splats[o + 2] = x;
        splats[o + 3] = y;
        lastX[i] = x;
        lastY[i] = y;
        sizesOf[i * 2] = 1f / (wide * (0.0016f + 0.006f * level[i]));
        // Against how much is going on, so quiet music is not an empty picture.
        loud += (Math.max(0.12f, m.energy) - loud) * rate(dt, 4f);
        sizesOf[i * 2 + 1] = dt * much * (1.1f + 7f * Math.min(1f, level[i] * Math.min(2f, 0.55f / loud)));
        for (int c = 0; c < 3; c++) {
            tints[i * 3 + c] = i == 2 ? 0.5f * (m.color[c] + m.color2[c]) : i % 2 == 1 ? m.color2[c] : m.color[c];
        }
    }

    private void kick(Music m) {
        float hit = m.strength;
        switch (style) {
            case EDGES:
                // From both sides, or from above and below, fast into the middle.
                side = 1 - side;
                for (int k = 0; k < 2; k++) {
                    float x = side == 0 ? (k == 0 ? 0.02f : aspect - 0.02f) : aspect * (0.2f + 0.6f * random.nextFloat());
                    float y = side == 0 ? 0.15f + 0.7f * random.nextFloat() : k == 0 ? 0.02f : 0.98f;
                    float angle = (float) Math.atan2(0.5f - y, aspect / 2 - x) + (random.nextFloat() - 0.5f) * 0.35f;
                    vortices.jet(x, y, angle, 0.02f + 0.035f * hit);
                    start(m, x, y, angle, 1.0f + 1.6f * hit, 0.35f, 0.6f + 0.8f * hit, (random.nextFloat() - 0.5f) * 1.5f, 0.8f);
                }
                break;
            case BRUSH: {
                // One long blotch right across.
                float angle = random.nextFloat() * 6.2832f;
                float x = aspect / 2 - (float) Math.cos(angle) * 0.75f + (random.nextFloat() - 0.5f) * 0.5f;
                float y = 0.5f - (float) Math.sin(angle) * 0.4f + (random.nextFloat() - 0.5f) * 0.3f;
                start(m, x, y, angle, 1.3f + 1.2f * hit, 0.75f, 0.5f + 0.7f * hit, (random.nextFloat() - 0.5f) * 5f, 0.5f + 0.9f * random.nextFloat());
                if (random.nextInt(2) == 0) vortices.jet(x, y, angle, 0.012f + 0.02f * hit);
                break;
            }
            case FOUNTAIN:
                for (int k = 0; k < 3; k++) {
                    float angle = spin + k * 2.0944f;
                    float x = aspect / 2 + 0.05f * (float) Math.cos(angle);
                    float y = 0.5f + 0.05f * (float) Math.sin(angle);
                    if (k < 2) vortices.jet(x, y, angle, 0.013f + 0.022f * hit);
                    start(m, x, y, angle, 0.8f + 1.0f * hit, 0.4f, 0.5f + 0.6f * hit, 1.6f, 0.6f);
                }
                break;
            case RAIN: {
                float x = aspect * (0.08f + 0.84f * random.nextFloat());
                float angle = -1.5708f + (random.nextFloat() - 0.5f) * 0.3f;
                vortices.jet(x, 0.95f, angle, 0.016f + 0.026f * hit);
                start(m, x, 0.99f, angle, 0.8f + 0.9f * hit, 0.6f, 0.5f + 0.7f * hit, (random.nextFloat() - 0.5f), 0.5f);
                break;
            }
            case STIR: {
                float angle = random.nextFloat() * 6.2832f;
                vortices.whirl(aspect / 2 + 0.3f * (float) Math.cos(angle), 0.5f + 0.2f * (float) Math.sin(angle),
                        (random.nextBoolean() ? 1 : -1) * (0.02f + 0.03f * hit));
                start(m, aspect / 2 + 0.4f * (float) Math.cos(angle), 0.5f + 0.3f * (float) Math.sin(angle), angle + 1.5708f,
                        0.9f + 0.6f * hit, 0.6f, 0.4f + 0.6f * hit, 3.2f, 0.7f);
                break;
            }
            default: {
                float x = aspect * (0.2f + 0.6f * random.nextFloat());
                float y = 0.2f + 0.6f * random.nextFloat();
                // Mostly towards the far side of the picture.
                float angle = (float) Math.atan2(0.5f - y, aspect / 2 - x) + (random.nextFloat() - 0.5f) * 2f;
                vortices.jet(x, y, angle, 0.014f + 0.03f * hit);
                start(m, x, y, angle, 0.25f, 0.2f, 0.7f + 1.0f * hit, 0f, 1.2f);
                if (random.nextInt(3) == 0) {
                    vortices.whirl(aspect * random.nextFloat(), random.nextFloat(), (random.nextBoolean() ? 1 : -1) * (0.015f + 0.02f * hit));
                }
                break;
            }
        }
    }

    private void start(Music m, float x, float y, float angle, float speed, float seconds, float ink, float bend, float wide) {
        int i = nextStroke;
        nextStroke = (nextStroke + 1) % STROKES;
        strokeX[i] = x;
        strokeY[i] = y;
        strokeVX[i] = (float) Math.cos(angle) * speed;
        strokeVY[i] = (float) Math.sin(angle) * speed;
        strokeLeft[i] = strokeLong[i] = seconds;
        strokeInk[i] = ink;
        strokeBend[i] = bend;
        strokeWide[i] = wide;
        float[] tint = random.nextBoolean() ? m.color : m.color2;
        System.arraycopy(tint, 0, tints, (EMITTERS + i) * 3, 3);
    }

    private void stroke(int i, float dt) {
        int k = EMITTERS + i;
        int o = k * 4;
        splats[o] = strokeX[i];
        splats[o + 1] = strokeY[i];
        float going = Math.max(0f, strokeLeft[i] / Math.max(0.01f, strokeLong[i]));
        float turn = strokeBend[i] * dt;
        float c = (float) Math.cos(turn);
        float sn = (float) Math.sin(turn);
        float vx = strokeVX[i] * c - strokeVY[i] * sn;
        strokeVY[i] = strokeVX[i] * sn + strokeVY[i] * c;
        strokeVX[i] = vx;
        // Quick at first and then slower, as thrown into something thick.
        strokeX[i] += strokeVX[i] * dt * going;
        strokeY[i] += strokeVY[i] * dt * going;
        splats[o + 2] = strokeX[i];
        splats[o + 3] = strokeY[i];
        sizesOf[k * 2] = 1f / (strokeWide[i] * (0.0015f + 0.0045f * going));
        sizesOf[k * 2 + 1] = strokeLeft[i] > 0 ? strokeInk[i] * dt * 11f * (0.3f + 0.7f * going) : 0f;
        strokeLeft[i] -= dt;
    }

    @Override void draw(Music m, int w, int h, boolean lite) {
        int back = 1 - front;
        GLES20.glDisable(GLES20.GL_BLEND);
        if (clean) {
            for (int i = 0; i < 3; i++) {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[i]);
                GLES20.glClearColor(0, 0, 0, 1);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            }
            clean = false;
        }
        size(back);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[back]);
        GLES20.glViewport(0, 0, sizes[back * 2], sizes[back * 2 + 1]);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(carryProgram);
        GLES20.glUniform1f(carry[0], aspect);
        GLES20.glUniform1f(carry[1], step);
        GLES20.glUniform1f(carry[2], time);
        GLES20.glUniform1f(carry[3], drift);
        GLES20.glUniform1f(carry[4], (float) Math.exp(-step / 7f));
        GLES20.glUniform4fv(carry[5], Vortices.MAX, vortices.data, 0);
        int count = 0;
        for (int i = 0; i < SPLATS; i++) {
            if (sizesOf[i * 2 + 1] <= 0f) continue;
            System.arraycopy(splats, i * 4, giving, count * 4, 4);
            System.arraycopy(sizesOf, i * 2, givingSizes, count * 2, 2);
            System.arraycopy(tints, i * 3, givingTints, count * 3, 3);
            count++;
        }
        GLES20.glUniform4fv(carry[6], SPLATS, giving, 0);
        GLES20.glUniform3fv(carry[7], SPLATS, givingTints, 0);
        GLES20.glUniform1i(carry[8], 0);
        GLES20.glUniform2fv(carry[9], SPLATS, givingSizes, 0);
        GLES20.glUniform1f(carry[10], count);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[front]);
        grid.draw(carryPos);
        front = back;

        size(2);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[2]);
        GLES20.glViewport(0, 0, sizes[4], sizes[5]);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(lookProgram);
        GLES20.glUniform2f(lookPixel, 1f / sizes[front * 2], 1f / sizes[front * 2 + 1]);
        GLES20.glUniform1f(lookPump, m.bass);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[front]);
        cover(lookPos);
    }

    private void cover(int pos) {
        GLES20.glEnableVertexAttribArray(pos);
        GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(pos);
    }
}
