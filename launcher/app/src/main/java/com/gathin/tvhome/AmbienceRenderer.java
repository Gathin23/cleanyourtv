package com.gathin.tvhome;

import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.opengl.GLES20;
import android.os.SystemClock;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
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
    private static final int SHAPES = 21;
    /** Shapes from this index on are 3D curves, turned and drawn in perspective. */
    private static final int FIRST_3D = 15;
    private static final float[] CHANCE_3D = {0f, 0.45f, 0.75f, 1f, 0.2f};
    private static final float[] CHANCE_WIRES = {0f, 0.125f, 0.5f, 0.05f, 1f};
    private static final float[] CHANCE_SOLID = {0f, 0.077f, 0.333f, 0.167f, 1f};
    private static final int[] SHAPE_WEIGHTS = {0, 1, 3, 8, 8};
    /** From when a beat may change a shape, and at the least and the most how long it stays, by PACE, in milliseconds. */
    private static final long[][] STAYS = {{5_000, 6_000, 10_000}, {10_000, 15_000, 30_000}, {30_000, 40_000, 60_000}, {60_000, 70_000, 90_000}};
    /** Copies 1 to 5 of a 3D shape: each is as many times rarer than the one before as its own count. */
    private static final int[] COPIES_3D_WEIGHTS = {120, 60, 20, 5, 1};
    private static final float[] CUBE_PATH = path(new float[][] {
            {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}, {-1, -1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1},
            {-1, 1, 1}, {-1, -1, 1}, {1, -1, 1}, {1, -1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}, {-1, 1, -1}}, 0.62f);
    private static final float[] OCTAHEDRON_PATH = path(new float[][] {
            {1, 0, 0}, {0, 1, 0}, {-1, 0, 0}, {0, -1, 0}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 0, -1}, {1, 0, 0},
            {0, 0, 1}, {0, 1, 0}, {0, 0, -1}, {0, -1, 0}, {0, 0, 1}}, 1f);
    private static final int[] SYMMETRIES = {1, 2, 3, 4, 6};
    private static final int MAX_COPIES = 6;
    /** By how often the pipes come up, one preset in this many has them. */
    private static final int[] PIPES_EVERY = {0, 10, 4, 2, 1};
    /** Of the presets with pipes, one in this many keeps its curve and wireframes too. */
    private static final int PIPES_MIXED_EVERY = 12;
    private static final int PIPE_COLORS = 2;
    private static final int OBJECT_SLOTS = 3;
    /** Of the presets that carry wireframes: one 75%, two 20%, three 5%. */
    private static final int[] OBJECT_COUNT_WEIGHTS = {15, 4, 1};
    private static final int POINTS = 192;
    /** Plotting the wave against itself a few samples later gives loops; a quarter-buffer lag gives noise. */
    /** Pieces drawn between two points when smooth; the shapes made of spikes keep their straight lines. */
    private static final int SMOOTH_STEPS = 4;
    private static final int LISSAJOUS_LAG = 5;
    private static final float[] PIPE_FADES = {1f, 2.5f, 18f};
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
    /** Where each place comes from is worked out at the corners of what is drawn: a grid with the warp, else the one square. */
    private static final String FEEDBACK_VS =
            "attribute vec2 aPos; varying highp vec2 vFrom;"
            + "uniform float uCos; uniform float uSin; uniform float uZoom; uniform float uWarp;"
            + "uniform float uTime; uniform float uAspect; uniform vec2 uOrigin;"
            + "void main() {"
            + "  vec2 p = aPos * 0.5 + 0.5 - uOrigin; p.x *= uAspect;"
            + "  p = vec2(uCos * p.x + uSin * p.y, -uSin * p.x + uCos * p.y) / uZoom;"
            + "  p += uWarp * vec2(sin(p.y * 14.0 + uTime * 2.1), cos(p.x * 9.0 + uTime * 1.7));"
            + "  p.x /= uAspect; vFrom = p + uOrigin;"
            + "  gl_Position = vec4(aPos, 0.0, 1.0);"
            + "}";
    private static final String FEEDBACK_FS =
            "precision mediump float; varying highp vec2 vFrom; uniform sampler2D uTex; uniform mat3 uFade;"
            + "void main() {"
            + "  vec3 c = uFade * texture2D(uTex, vFrom).rgb - 0.006;"
            + "  vec2 inside = step(0.0, vFrom) * step(vFrom, vec2(1.0));"
            + "  gl_FragColor = vec4(max(c, 0.0) * inside.x * inside.y, 1.0);"
            + "}";
    private static final String SHAPE_VS =
            "attribute vec2 aPos; uniform float uPointSize;"
            + "void main() { gl_Position = vec4(aPos, 0.0, 1.0); gl_PointSize = uPointSize; }";
    private static final String SHAPE_FS =
            "precision mediump float; uniform vec4 uColor; uniform float uRound; uniform float uSoft;"
            + "void main() {"
            + "  float a = 1.0;"
            + "  if (uRound > 0.5) {"
            + "    vec2 d = gl_PointCoord - 0.5; if (dot(d, d) > 0.25) discard;"
            + "    if (uSoft > 0.0) a = clamp((0.5 - length(d)) / uSoft, 0.0, 1.0);"
            + "  }"
            + "  gl_FragColor = vec4(uColor.rgb, uColor.a * a);"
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

    /** The picture over a scene, or a scene shining through it, in one go. */
    private static final String BOTH_FS =
            "precision mediump float; varying vec2 vUv; uniform sampler2D uTex; uniform sampler2D uScene; uniform float uAlpha;"
            + "uniform float uSceneAlpha; uniform float uOver;"
            + "vec4 lit(vec3 c, float by) { return vec4(c * by, clamp(max(c.r, max(c.g, c.b)) * 1.6, 0.0, 1.0) * by); }"
            + "void main() {"
            + "  vec4 p = lit(texture2D(uTex, vUv).rgb, uAlpha); vec4 s = lit(texture2D(uScene, vUv).rgb, uSceneAlpha);"
            + "  gl_FragColor = mix(p + s * (1.0 - p.a), s + p * (1.0 - s), uOver);"
            + "}";
    private static final String WIPE_FS = "precision mediump float; varying vec2 vUv; uniform float uBy;"
            + "void main() { gl_FragColor = vec4(0.0, 0.0, 0.0, uBy); }";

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
        /** Per slot, a wireframe from {@link WireObjects}, or -1 for none. */
        final int[] object = {-1, -1, -1};
        /** The rare shaded solid drawn into the trails, or null. */
        CgiRenderer.Look cgi;
        /** The pipes instead of a curve, or with it. */
        boolean pipes;
        boolean curve = true;
        /** Turn rates of a 3D shape around x and y. */
        float turnX;
        float turnY;
        final float[] objectSize = new float[OBJECT_SLOTS];
        final float[] spinX = new float[OBJECT_SLOTS];
        final float[] spinY = new float[OBJECT_SLOTS];
        final float[] spinZ = new float[OBJECT_SLOTS];
    }

    private final Random random = new Random();
    private final CgiRenderer cgi = new CgiRenderer();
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
    /** How far towards the eye each point is, for visualizer_depth. */
    private final float[] depthFrom = new float[POINTS];
    private final float[] depthTo = new float[POINTS];
    private final float[] blended = new float[POINTS * 2];
    private final float[] nearness = new float[POINTS * 2];
    private final float[] fineNear = new float[((POINTS - 1) * SMOOTH_STEPS + 1) * 2];
    private final float[] points = new float[POINTS * 2];
    private final boolean smoothLines;
    /** visualizer_reaction "strong", or null for the classic thresholds. */
    private final MusicReaction reaction;
    private long reactedAt;
    private final boolean tight;
    private int beatsHeard;
    private final ColorNegative negative;
    /** visualizer_pipes, or null when off. */
    private final PipeRenderer pipes;
    private volatile VisualizerOptions options;
    private volatile int preview = MusicVisual.PREVIEW_OFF;
    private volatile boolean skip;
    private int sceneNow;
    private float sceneStrength;
    private float scenePicture = 1f;
    private static final float SCENE_SWITCH_S = 0.9f;
    /** The last few shapes, so they do not come straight back. */
    private final int[] recent = {-1, -1, -1, -1};
    private int recentAt;
    /** By SceneShow's number, or null where it is off. */
    private final Scene[] scenes = new Scene[SceneShow.COUNT];
    /** When they come and go, or null with none. */
    private final SceneShow show;
    private final Scene.Music music = new Scene.Music();
    private final MusicFeel musicFeel = new MusicFeel();
    private int bothProgram;
    private int bothTex;
    private int bothScene;
    private int bothAlpha;
    private int bothSceneAlpha;
    private int bothOver;
    private int bothPos;
    /** A scene covered the picture in the last frame. */
    private boolean covered;
    private int wipeProgram;
    private int wipePos;
    private int wipeBy;
    private final int[] sceneTexture = new int[2];
    private final int[] sceneBuffer = new int[2];
    /** Which of the two the scene has; the one that leaves has the other. */
    private int layer;
    private int leaving = SceneShow.NONE;
    private float leavingStrength;
    /** It is to start over with the next frame of it that shows. */
    private boolean starting;
    private final float[] pipeColors = new float[PIPE_COLORS * 3];
    private final SmoothLine line;
    private final float[] fine;
    /** The wave at each curve point, smoothed over neighbours and over time so a click does not make it jump. */
    private final float[] shaped = new float[POINTS];
    private final float[] shapedLag = new float[POINTS];
    /** The wave for the straight line, which shows every jump: blurred wider and slower. */
    private final float[] calm = new float[POINTS];
    private final FloatBuffer quad = floats(new float[] {-1, -1, 1, -1, -1, 1, 1, 1});
    private final FloatBuffer shapeBuffer = floats(points);
    private final float[] objectPoints = new float[WireObjects.SEGMENTS * 4];
    private final FloatBuffer objectBuffer = floats(objectPoints);

    private final Grid warpGrid = new Grid(96, 54);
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
    private int shapeSoft;
    private int shapePos;
    private int showAlpha;
    private int showOpaque;
    private int showPos;
    private final int[] textures = new int[2];
    private final int[] framebuffers = new int[2];
    private int current;
    /** What is drawn at, and what it shows at. */
    private int w;
    private int h;
    private int fullW;
    private int fullH;
    private float lineWidthMax = 1f;
    /** Widths and sizes were tuned on a 480-pixel-wide buffer. */
    private float pxScale = 1f;
    private boolean lite;
    private int changes;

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
    private final float[] objX = {0.5f, 0.3f, 0.7f};
    private final float[] objY = {0.5f, 0.65f, 0.35f};
    private final float[] objVX = {0.0011f, -0.0009f, 0.0007f};
    private final float[] objVY = {0.0008f, 0.0010f, -0.0012f};
    private final float[] rotX = new float[OBJECT_SLOTS];
    private final float[] rotY = new float[OBJECT_SLOTS];
    private final float[] rotZ = new float[OBJECT_SLOTS];
    private float spin3X;
    private float spin3Y;
    private final float[] spin3Cos = new float[2];
    private final float[] spin3Sin = new float[2];

    /** Opaque for a surface with nothing of ours behind it; otherwise black between the trails is see-through. */
    AmbienceRenderer(VisualizerOptions options, float maxAlpha, boolean opaque) {
        this.options = options;
        themeColor = options.color;
        themeColor2 = options.color2;
        this.maxAlpha = maxAlpha;
        this.opaque = opaque;
        smoothLines = options.is(VisualizerOptions.LINES);
        reaction = options.is(VisualizerOptions.REACTION) ? new MusicReaction() : null;
        tight = options.get(VisualizerOptions.REACTION) == VisualizerOptions.TIGHT;
        negative = new ColorNegative(options.is(VisualizerOptions.NEGATIVE), random);
        int[] often = new int[SceneShow.COUNT];
        boolean any = false;
        for (int k = 1; k < SceneShow.COUNT; k++) {
            often[k] = options.get(SceneShow.OPTION[k]);
            if (often[k] == 0) continue;
            scenes[k] = scene(k);
            any = true;
        }
        show = any ? new SceneShow(often, options.get(VisualizerOptions.TOGETHER), options.get(VisualizerOptions.FADE),
                options.is(VisualizerOptions.ORDER), options.get(VisualizerOptions.STAY), random) : null;
        pipes = options.is(VisualizerOptions.PIPES) ? new PipeRenderer(random) : null;
        int pieces = (POINTS - 1) * SMOOTH_STEPS;
        line = smoothLines ? new SmoothLine(pieces) : null;
        fine = smoothLines ? new float[(pieces + 1) * 2] : null;
        now = randomPreset();
        previous = now;
        scheduleNext();
    }

    private Scene scene(int k) {
        switch (k) {
            case SceneShow.NUMBERS: return new NumberRenderer(random);
            case SceneShow.FRACTALS: return new FractalRenderer(random);
            case SceneShow.WORMHOLE: return new WormholeScene(random);
            case SceneShow.WAVES: return new WavesScene(random);
            case SceneShow.GALAXY: return new GalaxyScene(random);
            case SceneShow.LASERS: return new LaserScene(random);
            case SceneShow.INK: return new InkScene(random);
            case SceneShow.LAVA: return new LavaScene(random);
            case SceneShow.MACHINE: return new MachineScene(random);
            default: return new NetworkScene(random);
        }
    }

    /** On the GL thread, with the context current, at the window surface's size. */
    void init(int width, int height) {
        w = fullW = width;
        h = fullH = height;
        pxScale = w / 480f;
        feedbackProgram = program(FEEDBACK_VS, FEEDBACK_FS);
        shapeProgram = program(SHAPE_VS, SHAPE_FS);
        showProgram = program(QUAD_VS, SHOW_FS);
        bothProgram = program(QUAD_VS, BOTH_FS);
        bothTex = GLES20.glGetUniformLocation(bothProgram, "uTex");
        bothScene = GLES20.glGetUniformLocation(bothProgram, "uScene");
        bothAlpha = GLES20.glGetUniformLocation(bothProgram, "uAlpha");
        bothSceneAlpha = GLES20.glGetUniformLocation(bothProgram, "uSceneAlpha");
        bothOver = GLES20.glGetUniformLocation(bothProgram, "uOver");
        bothPos = GLES20.glGetAttribLocation(bothProgram, "aPos");
        covered = false;
        cgi.init();
        if (smoothLines) line.init();
        if (pipes != null) pipes.init();
        for (Scene scene : scenes) if (scene != null) scene.init(w, h);
        if (show != null) {
            wipeProgram = program(QUAD_VS, WIPE_FS);
            wipePos = GLES20.glGetAttribLocation(wipeProgram, "aPos");
            wipeBy = GLES20.glGetUniformLocation(wipeProgram, "uBy");
        }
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
        shapeSoft = GLES20.glGetUniformLocation(shapeProgram, "uSoft");
        shapePos = GLES20.glGetAttribLocation(shapeProgram, "aPos");
        showAlpha = GLES20.glGetUniformLocation(showProgram, "uAlpha");
        showOpaque = GLES20.glGetUniformLocation(showProgram, "uOpaque");
        showPos = GLES20.glGetAttribLocation(showProgram, "aPos");
        float[] range = new float[2];
        GLES20.glGetFloatv(GLES20.GL_ALIASED_LINE_WIDTH_RANGE, range, 0);
        lineWidthMax = Math.max(1f, range[1]);
        layers();
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    /** The trails' and the scene's buffers, black, at the size that is drawn at. */
    private void layers() {
        GLES20.glGenTextures(2, textures, 0);
        GLES20.glGenFramebuffers(2, framebuffers, 0);
        if (show != null) {
            GLES20.glGenTextures(2, sceneTexture, 0);
            GLES20.glGenFramebuffers(2, sceneBuffer, 0);
        }
        for (int i = 0; i < (show != null ? 4 : 2); i++) {
            int texture = i < 2 ? textures[i] : sceneTexture[i - 2];
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA,
                    GLES20.GL_UNSIGNED_BYTE, null);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, i < 2 ? framebuffers[i] : sceneBuffer[i - 2]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_2D, texture, 0);
            GLES20.glClearColor(0, 0, 0, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    /** Draws at a part of the size it shows at from here on; what there is goes along. */
    void scale(float part) {
        int nw = Math.max(2, Math.round(fullW * part / 2f) * 2);
        int nh = Math.max(2, Math.round(fullH * part / 2f) * 2);
        if (part >= 1f) {
            nw = fullW;
            nh = fullH;
        }
        if (nw == w && nh == h) return;
        int[] old = {textures[0], textures[1], sceneTexture[0], sceneTexture[1]};
        int[] oldBuffers = {framebuffers[0], framebuffers[1], sceneBuffer[0], sceneBuffer[1]};
        int was = current;
        w = nw;
        h = nh;
        pxScale = w / 480f;
        layers();
        current = 0;
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glUseProgram(showProgram);
        GLES20.glUniform1f(showOpaque, 1f);
        GLES20.glUniform1f(showAlpha, 1f);
        for (int k = 0; k < (show != null ? 3 : 1); k++) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, k == 0 ? framebuffers[0] : sceneBuffer[k - 1]);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, k == 0 ? old[was] : old[1 + k]);
            drawQuad(showPos);
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glDeleteFramebuffers(show != null ? 4 : 2, oldBuffers, 0);
        GLES20.glDeleteTextures(show != null ? 4 : 2, old, 0);
    }

    /** How small it may be drawn, as a part of the size it shows at. */
    float smallest() {
        switch (options.get(VisualizerOptions.ADAPT)) {
            case 1: return 0.7f;
            case 2: return 0.5f;
            default: return 1f;
        }
    }

    /** All that shows is a scene that has a buffer of its own, whatever size the others are. */
    boolean ownSize() {
        return covered && sceneNow != SceneShow.NONE && scenes[sceneNow].texture() != 0;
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
        float dt = Math.max(1L, Math.min(100L, clock - reactedAt)) / 1000f;
        reactedAt = clock;
        boolean beat;
        if (reaction != null) {
            if (tight) {
                int heard = capture.beats;
                reaction.updateTight(capture.bands, capturing, dt, heard != beatsHeard, capture.detector.strength);
                beatsHeard = heard;
                capture.detector.strictness = options.scale(VisualizerOptions.SENSITIVITY, 1.5f, 0.7f);
            } else {
                reaction.update(capture.bands, capturing, dt);
            }
            energy = reaction.energy;
            bass = tight ? reaction.tightBass : reaction.bass;
            beat = reaction.beat;
            float how = reaction.strength;
            if (tight && reaction.growing()) punch = Math.max(punch, 0.15f + 0.85f * how);
            else if (beat) punch = 0.5f + 0.5f * how;
        } else {
            trackEnergy(capture.bands);
            beat = bass > 0.3f && bass > bassAverage * 1.5f && energy > 0.25f;
            bassAverage += (bass - bassAverage) * 0.03f;
            if (beat) punch = energy;
        }
        punch *= 0.88f;
        musicFeel.update(beat, reaction != null ? reaction.strength : energy, energy, dt);
        int feeling = options.get(VisualizerOptions.FEEL);
        float feel = feeling == VisualizerOptions.AUTOMATIC ? musicFeel.feel() : (feeling - VisualizerOptions.CALM) / 2f;
        float hard = options.scale(VisualizerOptions.PUNCH, 0.5f, 1.5f) * MusicFeel.factor(feel, 0.55f, 1.25f);
        if (reaction != null) bass *= hard;
        float ownPunch = punch;
        punch *= hard;
        long held = clock - presetAt;
        boolean skipping = skip;
        if (skipping || morph >= 1f && (held > presetMs || (beat && held > STAYS[options.get(VisualizerOptions.PACE)][0] && random.nextInt(reaction != null ? 12 : 3) == 0))) {
            skip = false;
            previous = now;
            now = randomPreset();
            morph = 0f;
            changes++;
            if (skipping && sceneStrength > 0.5f) {
                scenes[sceneNow].restart();
            }
            scheduleNext();
        }
        negative.update(dt);
        boolean morphing = morph < 1f;
        // To and from the pipes by the fade that is set, between shapes as ever.
        float quicker = previous.pipes == now.pipes ? 1f : PIPE_FADES[options.get(VisualizerOptions.FADE)];
        if (morphing) morph = Math.min(1f, morph + MORPH_PER_FRAME * quicker);
        float t = smooth(morph);

        float fast = options.scale(VisualizerOptions.SPEED, 0.5f, 1.8f) * MusicFeel.factor(feel, 0.65f, 1.25f);
        float motion = (0.15f + 0.85f * energy) * fast;
        // Turns and fades go by the clock, whatever the speed.
        float real = dt;
        dt *= fast;
        float zoom = lerp(previous.zoom, now.zoom, t);
        float turn = lerp(previous.turn, now.turn, t);
        float warp = lerp(previous.warp, now.warp, t) * options.scale(VisualizerOptions.DISTORT, 0f, 1.8f);
        float follow = lerp(previous.follow, now.follow, t);
        time += 0.016f * motion;
        phaseX += 0.016f * lerp(previous.orbitSpeedX, now.orbitSpeedX, t) * motion;
        phaseY += 0.016f * lerp(previous.orbitSpeedY, now.orbitSpeedY, t) * motion;
        spin3X += 0.016f * lerp(previous.turnX, now.turnX, t) * motion;
        spin3Y += 0.016f * lerp(previous.turnY, now.turnY, t) * motion;
        spin3Cos[0] = (float) Math.cos(spin3X);
        spin3Sin[0] = (float) Math.sin(spin3X);
        spin3Cos[1] = (float) Math.cos(spin3Y);
        spin3Sin[1] = (float) Math.sin(spin3Y);
        spin = (spin + turn * 0.3f * motion) % 360f;
        hue = (hue + 0.1f + 0.6f * energy) % 360f;

        float ox = lerp(previous.orbitX, now.orbitX, t);
        float oy = lerp(previous.orbitY, now.orbitY, t);
        float cx = w * (0.5f + ox * (float) Math.sin(phaseX));
        float cy = h * (0.5f + oy * (float) Math.sin(phaseY));

        int next = 1 - current;
        // Under a scene that covers it there is nothing to see of it, and it goes on from there after.
        if (covered) {
            next = current;
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[next]);
            GLES20.glViewport(0, 0, w, h);
            GLES20.glDisable(GLES20.GL_BLEND);
            // All of it is drawn over, so what was there need not be fetched.
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            float warped = lite ? 0f : warp * motion / 480f;
            GLES20.glUseProgram(feedbackProgram);
            double angle = Math.toRadians(turn * 0.5f * motion);
            GLES20.glUniform1f(fbCos, (float) Math.cos(angle));
            GLES20.glUniform1f(fbSin, (float) Math.sin(angle));
            GLES20.glUniform1f(fbZoom, 1f + (zoom - 1f) * 0.5f * motion + punch * 0.02f);
            GLES20.glUniform1f(fbWarp, warped);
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
            float keep = options.scale(VisualizerOptions.TRAILS, 0.95f, 1.012f) * (always() && show != null ? 0.955f : 1f);
            for (int i = 0; i < 9; i++) fadeMix[i] = fade[i] * keep;
            GLES20.glUniformMatrix3fv(fbFade, 1, false, fadeMix, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[current]);
            if (warped == 0f) drawQuad(fbPos);
            else warpGrid.draw(fbPos);

            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glUseProgram(shapeProgram);
            drawCurves(capture, cx, cy, t);
            drawPipes(capture, dt, beat, t);
            GLES20.glUseProgram(shapeProgram);
            drawSolid(cx, cy, t, motion);
            drawObjects(t, motion);
        }

        boolean behind = show != null && drawScene(capture, dt, real, beat, t);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, fullW, fullH);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glClearColor(0, 0, 0, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        boolean over = behind && always();
        float picture = over ? 1f - 0.45f * sceneStrength : behind ? scenePicture : 1f;
        boolean crossing = behind && leaving != SceneShow.NONE && !always();
        // With both at once the scene shines through a dimmer picture, where otherwise it would be buried.
        if (behind && (picture > 0f || crossing)) {
            GLES20.glUseProgram(bothProgram);
            GLES20.glUniform1i(bothTex, 0);
            GLES20.glUniform1i(bothScene, 1);
            GLES20.glUniform1f(bothAlpha, level * maxAlpha * (crossing ? leavingStrength : picture));
            GLES20.glUniform1f(bothSceneAlpha, level * maxAlpha * sceneStrength);
            GLES20.glUniform1f(bothOver, over || crossing ? 1f : 0f);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneLayer());
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, crossing ? layerOf(leaving, 1 - layer) : textures[next]);
            drawQuad(bothPos);
        } else {
            GLES20.glUseProgram(showProgram);
            GLES20.glUniform1f(showOpaque, opaque && !behind ? 1f : 0f);
            GLES20.glUniform1f(showAlpha, level * maxAlpha * (behind ? sceneStrength : show != null ? scenePicture : 1f));
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, behind ? sceneLayer() : textures[next]);
            drawQuad(showPos);
        }
        covered = behind && picture <= 0f;
        current = next;
        punch = ownPunch;
        return true;
    }

    void options(VisualizerOptions options) {
        // Other colours come with another shape: the next one, then, at once.
        if (options.get(VisualizerOptions.COLORS) != this.options.get(VisualizerOptions.COLORS)) skip = true;
        this.options = options;
    }

    /** One of MusicVisual's previews; the picture goes over to it at once. */
    void preview(int effect) {
        preview = effect;
        skip = true;
    }

    void skip() {
        skip = true;
    }

    /** Makes a picture that can be cheaper so; returns false when there is none, or none any more. */
    boolean easeScene() {
        return sceneStrength > 0f && sceneNow != SceneShow.NONE && scenes[sceneNow].smaller();
    }

    /** Goes up whenever what is drawn turns into something else. */
    int changes() {
        return changes;
    }

    void release() {
        GLES20.glDeleteFramebuffers(2, framebuffers, 0);
        GLES20.glDeleteTextures(2, textures, 0);
        GLES20.glDeleteProgram(feedbackProgram);
        GLES20.glDeleteProgram(bothProgram);
        GLES20.glDeleteProgram(shapeProgram);
        GLES20.glDeleteProgram(showProgram);
        cgi.release();
        if (smoothLines) line.release();
        if (pipes != null) pipes.release();
        for (Scene scene : scenes) if (scene != null) scene.release();
        if (show != null) {
            GLES20.glDeleteProgram(wipeProgram);
            GLES20.glDeleteFramebuffers(2, sceneBuffer, 0);
            GLES20.glDeleteTextures(2, sceneTexture, 0);
        }
    }

    private void clearAll() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, fullW, fullH);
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

    /** The scene whose time it is, if it is one's, into a buffer beside the trails. Returns whether it is. */
    private boolean drawScene(AudioCapture capture, float dt, float real, boolean beat, float t) {
        int scene;
        float strength;
        float picture;
        int goes = SceneShow.NONE;
        if (preview == MusicVisual.PREVIEW_OFF) {
            if (show.update(real) && show.scene() == sceneNow) starting = true;
            scene = show.showing() ? show.scene() : SceneShow.NONE;
            strength = show.strength();
            picture = show.picture();
            goes = show.leaving();
        } else {
            // The settings': theirs alone, whatever the show would be doing.
            int asked = preview - MusicVisual.PREVIEW_SCENE;
            scene = asked > 0 && asked < scenes.length && scenes[asked] != null ? asked : SceneShow.NONE;
            strength = scene == SceneShow.NONE ? 0f : 1f;
            picture = always() ? 1f : 1f - strength;
            // From one preview to the next without the shapes in between.
            if (scene != sceneNow && scene != SceneShow.NONE && !always()) goes = sceneNow;
        }
        if (scene != sceneNow) {
            if (sceneStrength > 0f && goes == sceneNow && goes != SceneShow.NONE && picture <= 0f && scenePicture <= 0f) {
                // The one there goes as the other comes, each in a buffer of its own.
                boolean back = scene == leaving;
                float was = back ? leavingStrength : 0f;
                leaving = sceneNow;
                leavingStrength = sceneStrength;
                layer = 1 - layer;
                sceneNow = scene;
                sceneStrength = was;
                changes++;
                starting = !back;
            } else if (sceneStrength <= 0f) {
                sceneNow = scene;
                changes++;
                starting = true;
            } else {
                // The one there goes first.
                strength = 0f;
                if (preview != MusicVisual.PREVIEW_OFF) picture = scene != SceneShow.NONE && !always() ? 0f : 1f;
            }
        }
        // The show moves more slowly than this; it is for when a preview comes or goes.
        float most = real / (preview == MusicVisual.PREVIEW_OFF && options.get(VisualizerOptions.FADE) == 2 ? 0.1f : SCENE_SWITCH_S);
        sceneStrength += Math.max(-most, Math.min(most, strength - sceneStrength));
        scenePicture += Math.max(-most, Math.min(most, picture - scenePicture));
        if (leaving != SceneShow.NONE) {
            float gone = preview == MusicVisual.PREVIEW_OFF && show.leaving() == leaving ? show.leavingStrength() : 0f;
            leavingStrength += Math.max(-most, Math.min(most, gone - leavingStrength));
            // Nor with the shapes, there is no room for a third.
            if (leavingStrength <= 0f || scenePicture > 0f) leaving = SceneShow.NONE;
        }
        boolean comes = sceneStrength > 0f && sceneNow != SceneShow.NONE;
        if (!comes && leaving == SceneShow.NONE) return false;
        music.bands = capture.bands;
        music.wave = capture.wave;
        music.energy = energy;
        music.bass = Math.min(1.2f, bass);
        music.punch = punch;
        music.hurry = preview != MusicVisual.PREVIEW_OFF;
        music.beat = beat;
        music.speed = dt / real;
        music.strength = reaction != null ? reaction.strength : energy;
        sceneColors(t);
        if (leaving != SceneShow.NONE) drawScene(scenes[leaving], 1 - layer, dt, false);
        if (comes) {
            if (starting) scenes[sceneNow].restart();
            drawScene(scenes[sceneNow], layer, dt, starting);
            starting = false;
        }
        return true;
    }

    private void drawScene(Scene scene, int into, float dt, boolean starts) {
        scene.update(music, dt);
        if (scene.texture() == 0) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneBuffer[into]);
            GLES20.glViewport(0, 0, w, h);
            float by = starts ? 1f : scene.wipe();
            if (by > 0f) {
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
                GLES20.glUseProgram(wipeProgram);
                GLES20.glUniform1f(wipeBy, by);
                drawQuad(wipePos);
            }
        }
        scene.draw(music, w, h, lite);
    }

    /** The palette's first two colours for a scene: vivid, and apart from each other. */
    private void sceneColors(float t) {
        float lend = lerp(ColorSchemes.is(previous.palette) ? 0f : 1f, ColorSchemes.is(now.palette) ? 0f : 1f, t);
        for (int k = 0; k < 2; k++) {
            float[] out = k == 0 ? music.color : music.color2;
            // Of a ready-made one the colour across from it, so the two stand out.
            colorFor(previous, ColorSchemes.is(previous.palette) ? 2 * k : k);
            System.arraycopy(rgba, 0, fromRgb, 0, 3);
            colorFor(now, ColorSchemes.is(now.palette) ? 2 * k : k);
            for (int c = 0; c < 3; c++) out[c] = lerp(fromRgb[c], rgba[c], t);
            // A pale palette lends the hue of the moment, but a ready-made one is as it is meant.
            float most = Math.max(out[0], Math.max(out[1], out[2]));
            float least = Math.min(out[0], Math.min(out[1], out[2]));
            vivid(out, hue + 150f * k, lend * Math.max(0f, Math.min(1f, 1.6f - 2f * (most - least))));
        }
        float apart = 0f;
        for (int c = 0; c < 3; c++) apart += Math.abs(music.color[c] - music.color2[c]);
        vivid(music.color2, hue + 150f, lend * Math.max(0f, Math.min(1f, 1.6f - 2f * apart)));
        negative.apply(music.color, 0);
        negative.apply(music.color2, 0);
    }

    private void vivid(float[] rgb, float degrees, float by) {
        if (by <= 0f) return;
        hsv[0] = degrees % 360f;
        int c = Color.HSVToColor(hsv);
        rgb[0] = lerp(rgb[0], Color.red(c) / 255f, by);
        rgb[1] = lerp(rgb[1], Color.green(c) / 255f, by);
        rgb[2] = lerp(rgb[2], Color.blue(c) / 255f, by);
    }

    private int sceneLayer() {
        return layerOf(sceneNow, layer);
    }

    private int layerOf(int scene, int in) {
        return scenes[scene].texture() != 0 ? scenes[scene].texture() : sceneTexture[in];
    }

    private boolean always() {
        return options.get(VisualizerOptions.TOGETHER) == VisualizerOptions.ALWAYS;
    }

    /** How much there is of something while one preset turns into the next: apart, one is gone before the other comes. */
    private float comingOrGoing(boolean before, boolean after) {
        if (before == after) return after ? 1f : 0f;
        if (options.is(VisualizerOptions.TOGETHER)) return after ? smooth(morph) : 1f - smooth(morph);
        return after ? smooth(Math.max(0f, morph * 2f - 1f)) : 1f - smooth(Math.min(1f, morph * 2f));
    }

    private void drawPipes(AudioCapture capture, float dt, boolean beat, float t) {
        if (pipes == null) return;
        float presence = comingOrGoing(previous.pipes, now.pipes);
        if (presence <= 0.01f) return;
        pipes.update(dt, capture.bands, energy, beat, reaction != null ? reaction.strength : energy);
        for (int k = 0; k < PIPE_COLORS; k++) {
            colorFor(previous, k);
            System.arraycopy(rgba, 0, fromRgb, 0, 3);
            colorFor(now, k);
            for (int c = 0; c < 3; c++) pipeColors[k * 3 + c] = lerp(fromRgb[c], rgba[c], t);
            negative.apply(pipeColors, k * 3);
        }
        pipes.draw(w, h, presence * level, bass, pipeColors);
    }

    /**
     * The old and new presets' curves, blended point by point, drawn once per kaleidoscope copy. The copy count
     * morphs too: copies only one preset has fade in or out while the angles between them slide.
     */
    private void drawCurves(AudioCapture capture, float cx, float cy, float t) {
        float curvePresence = comingOrGoing(previous.curve, now.curve);
        float base = Math.min(w, h);
        shapeWave(capture.wave);
        curve(previous, capture, base * previous.size, curveFrom, depthFrom);
        curve(now, capture, base * now.size, curveTo, depthTo);
        for (int i = 0; i < blended.length; i++) blended[i] = lerp(curveFrom[i], curveTo[i], t);
        int relief = options.get(VisualizerOptions.RELIEF);
        if (relief != 0) tilt(t, base, relief == 1 ? 0.65f : 1.15f);
        float radiusBoost = reaction != null ? 1f + bass * 0.25f + punch * 0.25f
                : 1f + bass * 0.25f * energy + punch * 0.15f;

        float symmetry = lerp(previous.symmetry, now.symmetry, t);
        int copies = Math.min(MAX_COPIES, Math.max(previous.symmetry, now.symmetry));
        if (always() && show != null && !lite) {
            // Room for the other.
            symmetry = Math.min(3f, symmetry);
            copies = Math.min(3, copies);
        }
        if (lite) {
            symmetry = Math.min(2f, symmetry);
            copies = Math.min(2, copies);
        }
        float dots = lerp(previous.dots, now.dots, t);
        float stroke = lerp(previous.strokeBase, now.strokeBase, t) * options.scale(VisualizerOptions.STROKE, 0.55f, 1.8f);
        GLES20.glLineWidth(Math.min(lineWidthMax, (stroke + bass * 2f * energy) * pxScale));
        float lineWidth = (stroke + bass * 2f * energy) * pxScale;
        float dotSize = (stroke * 1.6f + bass * 6f * energy) * pxScale;
        GLES20.glUniform1f(shapePointSize, dotSize);
        GLES20.glUniform1f(shapeSoft, smoothLines ? 1f / Math.max(2f, dotSize) : 0f);
        if (smoothLines && dots < 0.99f) {
            float round = lerp(spiky(previous.shape) ? 0f : 1f, spiky(now.shape) ? 0f : 1f, t);
            int steps = lite ? 1 : SMOOTH_STEPS;
            int pieces = SmoothLine.subdivide(blended, POINTS, round, steps, fine);
            if (relief != 0) SmoothLine.subdivide(nearness, POINTS, 0f, steps, fineNear);
            pieces = SmoothLine.simplify(fine, relief != 0 ? fineNear : null, pieces, 0.2f);
            line.strip(fine, pieces, relief != 0 ? fineNear : null);
        }
        int pos = shapePos;
        int color = shapeColor;
        int round = shapeRound;

        for (int k = 0; k < copies; k++) {
            float presence = Math.min(1f, Math.max(0f, symmetry - k)) * curvePresence;
            if (presence <= 0.01f) continue;
            double turn = Math.toRadians(spin + 360f * k / Math.max(1f, symmetry));
            float cos = (float) Math.cos(turn) * radiusBoost;
            float sin = (float) Math.sin(turn) * radiusBoost;
            for (int i = 0; i < POINTS; i++) {
                float x = blended[i * 2];
                float y = blended[i * 2 + 1];
                points[i * 2] = (cx + x * cos - y * sin) / w * 2f - 1f;
                points[i * 2 + 1] = (cy + x * sin + y * cos) / h * 2f - 1f;
            }
            colorFor(previous, k);
            fromRgb[0] = rgba[0];
            fromRgb[1] = rgba[1];
            fromRgb[2] = rgba[2];
            colorFor(now, k);
            for (int c = 0; c < 3; c++) rgba[c] = lerp(fromRgb[c], rgba[c], t);
            negative.apply(rgba, 0);

            if (dots < 0.99f && smoothLines) {
                // Copies fade by getting thinner: the pieces overlap at their joints, which shows when see-through.
                rgba[3] = 1f;
                line.begin(w, h);
                line.draw(cx, cy, cos, sin, lineWidth * presence * (1f - dots), rgba);
                line.end();
                GLES20.glUseProgram(shapeProgram);
            }
            shapeBuffer.position(0);
            shapeBuffer.put(points).position(0);
            GLES20.glEnableVertexAttribArray(pos);
            GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 0, shapeBuffer);
            if (dots < 0.99f && !smoothLines) {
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

    /** Every second point jumps out: rounding these would turn the spikes into waves. */
    private static boolean spiky(int shape) {
        return shape == 2 || shape == 11 || shape == 12;
    }

    private void drawSolid(float cx, float cy, float t, float motion) {
        CgiRenderer.Look from = previous.cgi != null ? previous.cgi : now.cgi;
        CgiRenderer.Look to = now.cgi != null ? now.cgi : previous.cgi;
        if (from == null) return;
        float presence = lerp(previous.cgi != null ? 1f : 0f, now.cgi != null ? 1f : 0f, t);
        if (presence <= 0.01f) return;
        colorFor(previous, 0);
        fromRgb[0] = rgba[0];
        fromRgb[1] = rgba[1];
        fromRgb[2] = rgba[2];
        colorFor(now, 0);
        for (int c = 0; c < 3; c++) rgba[c] = lerp(fromRgb[c], rgba[c], t);
        cgi.draw(from, to, t, presence * level, cx / w * 2f - 1f, cy / h * 2f - 1f, w / (float) h, rgba,
                bass, energy, motion);
    }

    /**
     * The presets' wireframes, slot by slot: where both presets fill a slot the two solids morph segment by
     * segment, and one only one preset has fades with the morph. Each drifts and bounces off the edges on its own,
     * turns in 3D and pulses with the bass, thin and half transparent so it stays behind the curves.
     */
    private void drawObjects(float t, float motion) {
        for (int k = 0; k < OBJECT_SLOTS; k++) drawObject(k, t, motion);
    }

    private void drawObject(int k, float t, float motion) {
        int from = previous.object[k];
        int to = now.object[k];
        if (from < 0 && to < 0) return;
        float presence = lerp(from >= 0 ? 1f : 0f, to >= 0 ? 1f : 0f, t);
        if (presence <= 0.01f) return;
        Preset a = from >= 0 ? previous : now;
        Preset b = to >= 0 ? now : previous;
        float[] shapeA = WireObjects.ALL[from >= 0 ? from : to];
        float[] shapeB = WireObjects.ALL[to >= 0 ? to : from];
        float size = Math.min(w, h) * lerp(a.objectSize[k], b.objectSize[k], t)
                * (1f + bass * 0.2f * energy + punch * 0.1f);

        rotX[k] += 0.016f * motion * lerp(a.spinX[k], b.spinX[k], t);
        rotY[k] += 0.016f * motion * lerp(a.spinY[k], b.spinY[k], t);
        rotZ[k] += 0.016f * motion * lerp(a.spinZ[k], b.spinZ[k], t);
        float margin = size / Math.min(w, h) + 0.05f;
        objX[k] += objVX[k] * motion;
        objY[k] += objVY[k] * motion * w / h;
        if (objX[k] < margin || objX[k] > 1 - margin) objVX[k] = -objVX[k];
        if (objY[k] < margin || objY[k] > 1 - margin) objVY[k] = -objVY[k];
        objX[k] = Math.max(margin, Math.min(1 - margin, objX[k]));
        objY[k] = Math.max(margin, Math.min(1 - margin, objY[k]));

        float cxr = (float) Math.cos(rotX[k]);
        float sxr = (float) Math.sin(rotX[k]);
        float cyr = (float) Math.cos(rotY[k]);
        float syr = (float) Math.sin(rotY[k]);
        float czr = (float) Math.cos(rotZ[k]);
        float szr = (float) Math.sin(rotZ[k]);
        float ox = objX[k] * w;
        float oy = objY[k] * h;
        for (int v = 0; v < WireObjects.SEGMENTS * 2; v++) {
            float x = lerp(shapeA[v * 3], shapeB[v * 3], t);
            float y = lerp(shapeA[v * 3 + 1], shapeB[v * 3 + 1], t);
            float z = lerp(shapeA[v * 3 + 2], shapeB[v * 3 + 2], t);
            float y1 = y * cxr - z * sxr;
            float z1 = y * sxr + z * cxr;
            float x2 = x * cyr + z1 * syr;
            float z2 = -x * syr + z1 * cyr;
            float x3 = x2 * czr - y1 * szr;
            float y3 = x2 * szr + y1 * czr;
            float perspective = 3f / (3f + z2);
            objectPoints[v * 2] = (ox + x3 * size * perspective) / w * 2f - 1f;
            objectPoints[v * 2 + 1] = (oy + y3 * size * perspective) / h * 2f - 1f;
        }
        hsv[0] = (hue + 150f + 40f * k) % 360f;
        int c = Color.HSVToColor(hsv);
        rgba[0] = Color.red(c) / 255f;
        rgba[1] = Color.green(c) / 255f;
        rgba[2] = Color.blue(c) / 255f;
        float ready = lerp(ColorSchemes.is(previous.palette) ? 1f : 0f, ColorSchemes.is(now.palette) ? 1f : 0f, t);
        if (ready > 0f) {
            System.arraycopy(rgba, 0, fromRgb, 0, 3);
            colorFor(ColorSchemes.is(now.palette) ? now : previous, 2 + k);
            for (int i = 0; i < 3; i++) rgba[i] = lerp(fromRgb[i], rgba[i], ready);
        }
        rgba[3] = presence * 0.5f;
        if (smoothLines) {
            for (int i = 0; i < objectPoints.length; i += 2) {
                objectPoints[i] = (objectPoints[i] + 1f) * 0.5f * w;
                objectPoints[i + 1] = (objectPoints[i + 1] + 1f) * 0.5f * h;
            }
            line.pairs(objectPoints, WireObjects.SEGMENTS);
            line.begin(w, h);
            line.draw(0, 0, 1, 0, 1.2f * pxScale, rgba);
            line.end();
            GLES20.glUseProgram(shapeProgram);
            return;
        }
        GLES20.glUniform4fv(shapeColor, 1, rgba, 0);
        GLES20.glUniform1f(shapeRound, 0f);
        GLES20.glLineWidth(Math.min(lineWidthMax, 1.2f * pxScale));
        objectBuffer.position(0);
        objectBuffer.put(objectPoints).position(0);
        GLES20.glEnableVertexAttribArray(shapePos);
        GLES20.glVertexAttribPointer(shapePos, 2, GLES20.GL_FLOAT, false, 0, objectBuffer);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, WireObjects.SEGMENTS * 2);
    }

    /** POINTS points of a preset's shape around (0, 0), unrotated, in pixels. */
    /** Turns the curve in space and looks at it in perspective: what comes nearer gets larger, and in nearness thicker. */
    private void tilt(float t, float base, float strong) {
        float across = strong * 0.75f * (float) Math.sin(time * 0.41f);
        float along = strong * 0.8f * (float) Math.sin(time * 0.31f + 1.3f);
        float ca = (float) Math.cos(across);
        float sa = (float) Math.sin(across);
        float cb = (float) Math.cos(along);
        float sb = (float) Math.sin(along);
        float eye = base * 1.15f;
        for (int i = 0; i < POINTS; i++) {
            float x = blended[i * 2];
            float y = blended[i * 2 + 1];
            float z = lerp(depthFrom[i], depthTo[i], t) * strong;
            float y1 = y * ca - z * sa;
            float z1 = y * sa + z * ca;
            float x1 = x * cb + z1 * sb;
            float z2 = -x * sb + z1 * cb;
            float near = eye / (eye - Math.max(-eye * 1.5f, Math.min(eye * 0.6f, z2)));
            blended[i * 2] = x1 * near;
            blended[i * 2 + 1] = y1 * near;
            nearness[i * 2] = Math.max(0.12f, Math.min(3.2f, (float) Math.pow(near, 1.5f + strong)));
        }
    }

    private void curve(Preset p, AudioCapture capture, float radius, float[] out, float[] depth) {
        float[] bands = capture.bands;
        float amp = reaction != null ? level * (0.45f + 0.6f * energy + 0.35f * bass)
                : level * (0.35f + 0.65f * energy);
        for (int i = 0; i < POINTS; i++) {
            float u = i / (float) (POINTS - 1);
            double a = 2 * Math.PI * u;
            float s = shaped[i];
            float x;
            float y;
            float z = 0f;
            switch (p.shape) {
                case 0: {
                    float r = radius * (1f + s * 0.9f * amp);
                    x = (float) Math.cos(a) * r;
                    y = (float) Math.sin(a) * r;
                    break;
                }
                case 1:
                    x = (u - 0.5f) * w * 1.1f;
                    y = reaction != null ? calm[i] * radius * 0.8f * amp : s * radius * 1.4f * amp;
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
                    y = (i % 2 == 0 ? 1 : -1) * bands[b] * bands[b] * radius * (reaction != null ? 0.75f : 1.6f) * amp;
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
                case 15: {
                    double lat = Math.PI * (u - 0.5);
                    double lon = 2 * Math.PI * 8 * u;
                    float d = 1f + s * 0.3f * amp;
                    x = (float) (Math.cos(lat) * Math.cos(lon)) * d;
                    y = (float) Math.sin(lat) * d;
                    z = (float) (Math.cos(lat) * Math.sin(lon)) * d;
                    break;
                }
                case 16: {
                    int knotP = 2 + p.petals % 2;
                    int knotQ = knotP + 1 + p.petals % 3;
                    float r = (0.7f + 0.3f * (float) Math.cos(knotQ * a)) * (1f + s * 0.3f * amp);
                    x = r * (float) Math.cos(knotP * a);
                    y = 0.3f * (float) Math.sin(knotQ * a) * (1f + s * 0.3f * amp);
                    z = r * (float) Math.sin(knotP * a);
                    break;
                }
                case 17:
                case 18: {
                    float[] path = p.shape == 17 ? CUBE_PATH : OCTAHEDRON_PATH;
                    float d = 1f + s * 0.35f * amp;
                    x = path[i * 3] * d;
                    y = path[i * 3 + 1] * d;
                    z = path[i * 3 + 2] * d;
                    break;
                }
                case 19: {
                    double turn = 2 * Math.PI * 5 * u;
                    float d = 0.6f * (1f + s * 0.4f * amp);
                    x = (float) Math.cos(turn) * d;
                    y = (u - 0.5f) * 2f;
                    z = (float) Math.sin(turn) * d;
                    break;
                }
                case 20: {
                    float d = 1f + s * 0.3f * amp;
                    x = (float) Math.sin(3 * a) * d;
                    y = (float) Math.sin(4 * a + 0.7) * d;
                    z = (float) Math.sin(5 * a + 1.3) * d;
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
            if (p.shape >= FIRST_3D) {
                float y1 = y * spin3Cos[0] - z * spin3Sin[0];
                float z1 = y * spin3Sin[0] + z * spin3Cos[0];
                float x2 = x * spin3Cos[1] + z1 * spin3Sin[1];
                float z2 = -x * spin3Sin[1] + z1 * spin3Cos[1];
                float perspective = 3f / (3f + z2);
                x = x2 * radius * 1.25f * perspective;
                y = y1 * radius * 1.25f * perspective;
                depth[i] = -z2 * radius * 1.25f;
            } else {
                // A flat shape stands up with the sound, and a little in waves of its own.
                depth[i] = radius * (0.9f * s * amp + 0.35f * (float) Math.sin(3 * a + time * 0.9f + p.seed));
            }
            float bent = options.scale(VisualizerOptions.DISTORT, 0f, 1.7f);
            if (p.wobble > 0) {
                float m = 1f + bent * p.wobble * (float) Math.sin(p.wobbleWaves * a + time * 1.3f + p.seed);
                x *= m;
                y *= m;
            }
            if (p.stretch != 0) {
                float k = 1f + Math.min(1f, bent) * p.stretch * (float) Math.sin(time * 0.21f + p.seed);
                x *= k;
                y /= k;
            }
            if (p.twist != 0) {
                float r = (float) Math.sqrt(x * x + y * y) / radius;
                double turn = bent * p.twist * r * Math.sin(time * 0.17f + p.seed * 2);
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
        float follow = reaction != null ? 0.5f : 0.3f;
        for (int i = 0; i < POINTS; i++) {
            int j = i * step;
            float near = (wave[Math.max(0, j - 2)] + wave[j] * 2 + wave[Math.min(wave.length - 1, j + 2)]) / 4f;
            int k = (j + LISSAJOUS_LAG) % wave.length;
            float lag = (wave[Math.max(0, k - 2)] + wave[k] * 2 + wave[Math.min(wave.length - 1, k + 2)]) / 4f;
            shaped[i] += (near - shaped[i]) * follow;
            shapedLag[i] += (lag - shapedLag[i]) * follow;
        }
        for (int i = 0; i < POINTS; i++) {
            float sum = 0;
            for (int d = -3; d <= 3; d++) sum += shaped[Math.max(0, Math.min(POINTS - 1, i + d))];
            calm[i] += (sum / 7f - calm[i]) * 0.15f;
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
                if (ColorSchemes.is(p.palette)) {
                    c = ColorSchemes.at(p.palette, time * 0.3f + copy);
                    break;
                }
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
        p.shape = randomShape();
        p.symmetry = SYMMETRIES[random.nextInt(SYMMETRIES.length)];
        if ((p.shape == 1 || p.shape == 3 || p.shape == 12) && p.symmetry > 3) p.symmetry = 1 + random.nextInt(3);
        // Three lines through the middle make a six-armed cross, too restless with the strong reaction.
        if (reaction != null && (p.shape == 1 || p.shape == 12)) p.symmetry = 1 + random.nextInt(2);
        if (p.shape >= FIRST_3D) p.symmetry = copies3d();
        p.dots = random.nextInt(4) == 0 ? 1f : 0f;
        p.size = 0.22f + random.nextFloat() * 0.2f;
        p.zoom = 1.01f + random.nextFloat() * 0.04f;
        p.turn = (random.nextBoolean() ? 1 : -1) * (0.2f + random.nextFloat() * 2.2f);
        p.warp = random.nextBoolean() ? 0f : 0.8f + random.nextFloat() * 2.5f;
        p.palette = ColorSchemes.palette(options.get(VisualizerOptions.COLORS), random);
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
        p.turnX = (random.nextBoolean() ? 1 : -1) * (0.15f + random.nextFloat() * 0.45f);
        p.turnY = (random.nextBoolean() ? 1 : -1) * (0.2f + random.nextFloat() * 0.6f);
        int solids = options.get(VisualizerOptions.SOLIDS);
        if (random.nextFloat() < CHANCE_SOLID[solids]) p.cgi = CgiRenderer.Look.random(random);
        int wires = options.get(VisualizerOptions.WIRES);
        if (random.nextFloat() < CHANCE_WIRES[wires]) {
            int count = weighted(OBJECT_COUNT_WEIGHTS);
            for (int k = 0; k < count; k++) {
                p.object[k] = random.nextInt(WireObjects.ALL.length);
                p.objectSize[k] = (0.16f + random.nextFloat() * 0.1f) * (count > 1 ? 0.8f : 1f);
                p.spinX[k] = (random.nextBoolean() ? 1 : -1) * (0.15f + random.nextFloat() * 0.4f);
                p.spinY[k] = (random.nextBoolean() ? 1 : -1) * (0.2f + random.nextFloat() * 0.5f);
                p.spinZ[k] = (random.nextBoolean() ? 1 : -1) * random.nextFloat() * 0.2f;
            }
        }
        boolean piped = preview == MusicVisual.PREVIEW_OFF
                ? random.nextInt(Math.max(1, PIPES_EVERY[options.get(VisualizerOptions.PIPES)])) == 0
                : preview == MusicVisual.PREVIEW_PIPES;
        if (pipes != null && piped) {
            p.pipes = true;
            p.curve = always() || preview == MusicVisual.PREVIEW_OFF && options.is(VisualizerOptions.TOGETHER) && random.nextInt(PIPES_MIXED_EVERY) == 0;
            if (!p.curve) {
                p.cgi = null;
                Arrays.fill(p.object, -1);
            }
            p.symmetry = Math.max(2, p.symmetry);
            p.zoom = 1.006f + random.nextFloat() * 0.02f;
            p.turn *= 0.5f;
            p.warp *= 0.5f;
        }
        return p;
    }

    /** One of the shapes that are on, 3D as often as asked, and not one of the last few when there are enough others. */
    private int randomShape() {
        if (preview >= MusicVisual.PREVIEW_SHAPE) return preview - MusicVisual.PREVIEW_SHAPE;
        int on = 0;
        int only = 0;
        for (int k = 0; k < SHAPES; k++) {
            int often = options.shape(k);
            if (often != VisualizerOptions.OFF) on |= 1 << k;
            if (often == VisualizerOptions.ONLY) only |= 1 << k;
        }
        int flat = on & ((1 << FIRST_3D) - 1);
        int deep = on & -(1 << FIRST_3D);
        boolean wantDeep = random.nextFloat() < CHANCE_3D[options.get(VisualizerOptions.DEPTH)];
        int from = only != 0 ? only : wantDeep ? deep : flat;
        if (from == 0) from = on;
        int fresh = from;
        int keep = Math.min(recent.length, Integer.bitCount(from) / 2);
        for (int k = 1; k <= keep; k++) {
            int shape = recent[Math.floorMod(recentAt - k, recent.length)];
            if (shape >= 0) fresh &= ~(1 << shape);
        }
        if (fresh == 0) fresh = from;
        int total = 0;
        for (int k = 0; k < SHAPES; k++) if ((fresh >> k & 1) != 0) total += SHAPE_WEIGHTS[options.shape(k)];
        int pick = random.nextInt(total);
        int shape = -1;
        while (pick >= 0) if ((fresh >> ++shape & 1) != 0) pick -= SHAPE_WEIGHTS[options.shape(shape)];
        recent[recentAt] = shape;
        recentAt = (recentAt + 1) % recent.length;
        return shape;
    }

    private int copies3d() {
        return weighted(COPIES_3D_WEIGHTS);
    }

    /** 1 to weights.length, each as likely as its weight. */
    private int weighted(int[] weights) {
        int total = 0;
        for (int weight : weights) total += weight;
        int pick = random.nextInt(total);
        for (int k = 0; k < weights.length; k++) {
            pick -= weights[k];
            if (pick < 0) return k + 1;
        }
        return 1;
    }

    private void scheduleNext() {
        presetAt = SystemClock.uptimeMillis();
        long[] stay = STAYS[options.get(VisualizerOptions.PACE)];
        presetMs = stay[1] + (long) (random.nextFloat() * (stay[2] - stay[1]));
    }

    static int program(String vertex, String fragment) {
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

    /** POINTS points spread evenly along a closed-or-open polyline of equal-length edges, scaled. */
    private static float[] path(float[][] corners, float scale) {
        float[] out = new float[POINTS * 3];
        int edges = corners.length - 1;
        for (int i = 0; i < POINTS; i++) {
            float along = i / (float) (POINTS - 1) * edges;
            int e = Math.min(edges - 1, (int) along);
            float f = along - e;
            for (int k = 0; k < 3; k++) out[i * 3 + k] = (corners[e][k] + (corners[e + 1][k] - corners[e][k]) * f) * scale;
        }
        return out;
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
