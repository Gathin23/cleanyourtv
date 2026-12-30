package io.github.betelheize.soundcheck;

import android.content.Context;
import android.opengl.EGL14;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Draws the water. Every frame is told when it will be shown: it is drawn for that moment and handed over with that
 * time on it, so the screen shows it then and not sooner. The water is drawn smaller than the screen and scaled up,
 * and smaller still on a TV that cannot keep up; the words are always at full size. {@link Pace} judges that.
 */
final class WaterView extends GLSurfaceView implements GLSurfaceView.Renderer {

    private static final long BLEND = 180 * AudioClock.MS;
    private static final String[] WATER = {"uAspect", "uPixel", "uPhase", "uNight", "uDrop", "uRing", "uTint", "uCrown",
            "uFlash", "uArrow", "uPool", "uWords", "uMirror"};
    private static final String[] TOP = {"uWater", "uWords", "uBefore", "uBlend"};

    private final Light light;
    private final Page page;
    private final Pace pace = new Pace();
    private final Object ink = new Object();
    private final int[] waterAt = new int[WATER.length], topAt = new int[TOP.length];
    private final int[] texture = new int[3], frame = new int[1];      // the water, then two pages of words
    private Words words;
    private EGLDisplay display;
    private EGLSurface surface;
    private boolean turned;
    private int waterProgram, topProgram, width, height, sizeMade, newest = 1;
    private float mirrorNow, mirrorBefore;
    private long turnedAt;
    private volatile long period, deadline;
    private volatile boolean pending;
    private volatile Strike awaited;

    WaterView(Context context, Light light, Page page) {
        super(context);
        this.light = light;
        this.page = page;
        setEGLContextClientVersion(2);
        setEGLConfigChooser(8, 8, 8, 0, 0, 0);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setFocusable(true);
    }

    /** Writes the page anew. */
    void turn(Runnable write) {
        synchronized (ink) {
            write.run();
            if (words != null) words.draw(page);
            turned = true;
        }
        setContentDescription(page.spoken());
    }

    /** The time between two frames, and how long before its moment a finished picture has to be handed over. */
    void screen(long framePeriod, long handOver) {
        period = framePeriod;
        deadline = Math.max(0, Math.min(framePeriod * 3 / 2, handOver));
    }

    /** Draws the light as it is now, to be shown at the moment it is at. */
    void show() {
        pace.asked(pending, period);
        pending = true;
        requestRender();
    }

    /** This strike is to be told when the first picture of its landing is shown. */
    void await(Strike strike) {
        awaited = strike;
    }

    int ahead() {
        return pace.ahead();
    }

    int late() {
        return pace.late();
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        waterProgram = program(R.raw.water, WATER, waterAt);
        topProgram = program(R.raw.words, TOP, topAt);
        GLES20.glGenTextures(3, texture, 0);
        GLES20.glGenFramebuffers(1, frame, 0);
        for (int t : texture) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        }
        FloatBuffer corners = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer();
        corners.put(new float[] {-1, -1, 3, -1, -1, 3}).position(0);
        // In the chip's own memory: GLES20 keeps no hold on a Java buffer, and once it is collected the screen is black.
        int[] kept = new int[1];
        GLES20.glGenBuffers(1, kept, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, kept[0]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 24, corners, GLES20.GL_STATIC_DRAW);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0);
        sizeMade = 0;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        display = EGL14.eglGetCurrentDisplay();                           // asked for once: each answer is a new object
        surface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW);
        width = w;
        height = h;
        sizeMade = 0;
        synchronized (ink) {
            words = new Words(w, h);
            words.draw(page);
            upload(1);
            upload(2);
            mirrorNow = mirrorBefore = page.mirror;
            turned = false;
        }
    }

    private void upload(int which) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[which]);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, words.ink, 0);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long when, begun = System.nanoTime();
        pending = false;                                                  // begun: a newer one may be asked for
        synchronized (ink) {
            if (turned) {
                newest = 3 - newest;
                upload(newest);
                mirrorBefore = mirrorNow;
                mirrorNow = page.mirror;
                turnedAt = 0;                                             // from the moment this picture is shown
                turned = false;
            }
        }
        int high = Math.min(height, pace.height()), wide = Math.round(high * (width / (float) height));
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frame[0]);
        if (sizeMade != high) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0]);
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, wide, high, 0, GLES20.GL_RGBA,
                    GLES20.GL_UNSIGNED_BYTE, null);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D,
                    texture[0], 0);
            sizeMade = high;
        }
        GLES20.glViewport(0, 0, wide, high);
        GLES20.glUseProgram(waterProgram);
        bind(0, texture[newest], waterAt[11]);
        GLES20.glUniform1f(waterAt[0], width / (float) height);
        GLES20.glUniform1f(waterAt[1], 1f / high);
        synchronized (light) {                                            // the light and its moment, of one frame
            when = light.now();
            GLES20.glUniform1fv(waterAt[2], Light.SWELLS, light.phase, 0);
            GLES20.glUniform1f(waterAt[3], light.night);
            GLES20.glUniform4fv(waterAt[4], 1, light.drop, 0);
            GLES20.glUniform4fv(waterAt[5], Light.RINGS, light.ring, 0);
            GLES20.glUniform3fv(waterAt[6], Light.RINGS, light.tint, 0);
            GLES20.glUniform4fv(waterAt[7], Light.THREADS, light.crown, 0);
            GLES20.glUniform4fv(waterAt[8], 1, light.flash, 0);
            GLES20.glUniform4fv(waterAt[9], 1, light.arrow, 0);
            GLES20.glUniform3fv(waterAt[10], 1, light.pool, 0);
        }
        if (turnedAt == 0) turnedAt = when;
        float blend = Math.max(0, Math.min(1, (when - turnedAt) / (float) BLEND));
        GLES20.glUniform1f(waterAt[12], mirrorBefore + (mirrorNow - mirrorBefore) * blend);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        GLES20.glFinish();                                                // waits for the chip: only it knows if it kept up
        long took = System.nanoTime() - begun;

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(0, 0, width, height);
        GLES20.glUseProgram(topProgram);
        bind(0, texture[0], topAt[0]);
        bind(1, texture[newest], topAt[1]);
        bind(2, texture[3 - newest], topAt[2]);
        GLES20.glUniform1f(topAt[3], blend);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        if (when == 0) return;                                            // the surface came before the first frame
        // Half a frame before the moment itself, so that rounding cannot push it to the next one.
        EGLExt.eglPresentationTimeANDROID(display, surface, when - period / 2);
        GLES20.glFinish();
        int late = pace.drawn(took, System.nanoTime(), when - deadline, period);
        Strike strike = awaited;
        if (strike != null && strike.shown == 0 && when >= strike.picture - period / 2) strike.shown = when + late * period;
    }

    private static void bind(int unit, int texture, int uniform) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
        GLES20.glUniform1i(uniform, unit);
    }

    private int program(int fragment, String[] names, int[] places) {
        int program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, R.raw.whole));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fragment));
        GLES20.glBindAttribLocation(program, 0, "aAt");
        GLES20.glLinkProgram(program);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("SoundCheck", "link: " + GLES20.glGetProgramInfoLog(program));
        for (int i = 0; i < names.length; i++) places[i] = GLES20.glGetUniformLocation(program, names[i]);
        return program;
    }

    private int shader(int type, int source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, read(source));
        GLES20.glCompileShader(shader);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("SoundCheck", "shader: " + GLES20.glGetShaderInfoLog(shader));
        return shader;
    }

    private String read(int raw) {
        try (InputStream in = getResources().openRawResource(raw)) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[4096];
            for (int n = in.read(part); n > 0; n = in.read(part)) all.write(part, 0, n);
            return all.toString("UTF-8");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
