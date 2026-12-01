package com.gathin.tvhome;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * visualizer_machine: flying through a {@link Machine}, in large pixels and a handful of colours with a pattern of dots for
 * the shades between them, as an old computer would show it. The pattern stands still, so it does not flicker. Drawn into
 * a small buffer, so it is light for all its parts.
 */
final class MachineScene extends Scene implements Machine.Parts {
    private static final int ROWS = 360;
    private static final int LITE_ROWS = 240;
    private static final int DOTS = 8;
    private static final float FOV = 1.15f;

    private static final String VS =
            "attribute vec3 aPos; attribute vec3 aNormal; uniform mat4 uModel; uniform vec2 uBend; uniform vec2 uEye; uniform vec2 uRoll;"
            + "uniform vec2 uLens; uniform float uFog; uniform float uOpen; uniform vec3 uLook; uniform vec2 uYaw; uniform vec2 uPitch; uniform vec3 uStrange; uniform vec4 uOwner; uniform float uWay; uniform float uTime; uniform vec3 uPulse; uniform vec3 uPulseLight; varying vec2 vLight;"
            + "void main() {"
            + "  vec3 p = (uModel * vec4(aPos, 1.0)).xyz; vec3 n = normalize((uModel * vec4(aNormal, 0.0)).xyz);"
            // Away from the light behind it is a dim one from the side.
            + "  float light = 0.1 + 0.72 * max(0.0, dot(n, vec3(0.24, 0.55, -0.8))) + 0.3 * max(0.0, dot(n, vec3(-0.85, -0.2, -0.45)));"
            + "  vec3 d = (vec3(p.z) - uPulse) / 1.6; float run = dot(uPulseLight, exp(-d * d));"
            // The lamp is close by and to one side, so every face goes from light to dark.
            + "  vec3 to = p - vec3(0.5, 0.7, 2.0); float near = 1.0 / (1.0 + 0.16 * dot(to.xy, to.xy) + 0.004 * to.z * to.z); near = mix(near, 0.7, uOpen * smoothstep(3.0, 9.0, length(p.xy) + 0.25 * p.z));"
            + "  light = (0.06 + light) * (0.45 + 0.85 * near) * (0.86 + 0.14 * sin(p.x * 1.7 + p.y * 2.3) * sin(p.z * 0.9 - p.y));"
            + "  float lit = uLook.x * light * (1.0 + 1.6 * run) + uLook.y;"
            + "  float far = exp(-max(0.0, p.z) * 0.048);"
            + "  vLight = vec2(mix(uFog, min(lit, 1.0), far), uLook.z * step(0.4, uLook.y) * far);"
            // Whatever is strange just now: its parts come loose, it sags and ripples, it goes round as it goes away.
            + "  vec3 c = mix(uModel[3].xyz, uOwner.xyz, uOwner.w) + vec3(0.0, 0.0, uWay); float own = dot(c, vec3(1.3, 2.1, 0.7));"
            + "  p += uStrange.x * (1.0 - 0.6 * uOwner.w) * vec3(sin(own * 1.9 + uTime * 0.7), sin(own * 2.7 + 2.0 - uTime * 0.6), sin(own * 1.3 + 4.0)) * (0.35 + 0.03 * mix(p.z, uOwner.z, uOwner.w));"
            + "  float melt = uStrange.y * (1.0 - 0.45 * uOwner.w); float wave = sin(p.z * 0.7 + uWay * 0.7 + uTime * 1.6); p.x += melt * 0.45 * sin(p.y * 1.7 + uTime * 1.9 + wave);"
            + "  p.y += melt * (0.4 * sin(p.x * 1.4 - uTime * 1.3 + wave) - 0.25 * max(0.0, p.y + 1.5) * (1.0 + sin(own * 2.0)));"
            + "  float round = uStrange.z * p.z; p.xy = vec2(p.x * cos(round) - p.y * sin(round), p.x * sin(round) + p.y * cos(round));"
            + "  p.xy += uBend * p.z * p.z - uEye;"
            + "  p.xz = vec2(p.x * uYaw.x - p.z * uYaw.y, p.x * uYaw.y + p.z * uYaw.x);"
            + "  p.yz = vec2(p.y * uPitch.x - p.z * uPitch.y, p.y * uPitch.y + p.z * uPitch.x);"
            + "  p.xy = vec2(p.x * uRoll.x - p.y * uRoll.y, p.x * uRoll.y + p.y * uRoll.x);"
            + "  gl_Position = vec4(p.xy * uLens, p.z * 1.0025 - 0.2, p.z);"
            + "}";
    private static final String FS = "precision mediump float; varying vec2 vLight;"
            + "void main() { gl_FragColor = vec4(vLight, 0.0, 1.0); }";
    /** Lighter towards the horizon, with a sun in stripes that the bass makes wider. */
    private static final String SKY_FS =
            "precision highp float; varying highp vec2 vUv; uniform vec2 uLens; uniform vec2 uRoll; uniform vec2 uAway; uniform float uFog; uniform float uOpen;"
            + "uniform float uBass; uniform float uTime;"
            + "void main() {"
            + "  vec2 p = (vUv * 2.0 - 1.0) / uLens; p = vec2(p.x * uRoll.x + p.y * uRoll.y, -p.x * uRoll.y + p.y * uRoll.x) - uAway;"
            + "  float far = uFog + uOpen * (0.3 - uFog * 0.3) * exp(-abs(p.y) * 3.2);"
            + "  vec2 s = p - vec2(0.1, 0.2); float r = length(s); float size = 0.3 + 0.04 * uBass;"
            + "  float stripe = smoothstep(0.0, 0.02, sin(s.y * 60.0 - uTime * 1.2) + 1.25 + s.y * 5.0);"
            + "  float sun = smoothstep(size + 0.01, size - 0.01, r) * stripe * step(0.0, p.y) * (0.85 + 0.4 * s.y / size);"
            + "  far = mix(far, uFog > 0.4 ? 1.0 - 0.75 * sun : max(far, 0.95 * sun), uOpen * sun);"
            + "  gl_FragColor = vec4(min(far, 1.0), 0.0, 0.0, 1.0);"
            + "}";
    private static final String DOT_VS = "attribute vec2 aPos; varying highp vec2 vUv;"
            + "void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }";
    private static final String DOT_FS =
            "precision highp float; varying highp vec2 vUv; uniform sampler2D uTex; uniform sampler2D uDots; uniform vec2 uGrid;"
            + "uniform vec3 uShade[" + DotColors.SHADES + "]; uniform vec3 uApart; uniform float uMirror; uniform float uFolds; uniform float uSpin;"
            + "void main() {"
            + "  float t = texture2D(uDots, floor(vUv * uGrid) / " + DOTS + ".0 + 0.0625).r; vec2 uv = vUv;"
            // Mirrored, in as many parts round the middle, and over to that dot by dot.
            + "  if (t < uMirror) {"
            + "    vec2 m = (vUv - 0.5) * vec2(uGrid.x / uGrid.y, 1.0);"
            + "    if (uFolds < 1.5) m.x = abs(m.x);"
            + "    else { float w = 3.14159265 / uFolds; float a = abs(mod(atan(m.y, m.x) + uSpin, 2.0 * w) - w); m = length(m) * vec2(cos(a + 0.35), sin(a + 0.35)); }"
            + "    uv = abs(mod(m * vec2(uGrid.y / uGrid.x, 1.0) + 0.5 + 1.0, 2.0) - 1.0);"
            + "  }"
            + "  vec2 at = texture2D(uTex, uv).rg;"
            + "  float v = clamp(at.r, 0.0, 0.9999) * 3.0; float k = floor(v) + step(t, fract(v));"
            + "  vec3 c = k < 0.5 ? uShade[0] : k < 1.5 ? uShade[1] : k < 2.5 ? uShade[2] : uShade[3];"
            + "  gl_FragColor = vec4(mix(c, uApart, step(t, at.g) * step(0.5, k)), 1.0);"
            + "}";
    /** What there was, a little larger and dimmer, where it is brighter than what there is. */
    private static final String ECHO_FS =
            "precision highp float; varying highp vec2 vUv; uniform sampler2D uTex; uniform sampler2D uLast; uniform vec2 uTurn; uniform float uKeep; uniform float uFog;"
            + "void main() {"
            + "  vec2 now = texture2D(uTex, vUv).rg; vec2 p = vUv - 0.5; p = vec2(p.x * uTurn.x - p.y * uTurn.y, p.x * uTurn.y + p.y * uTurn.x) + 0.5;"
            + "  vec2 last = texture2D(uLast, p).rg; last.r = uFog + (last.r - uFog) * uKeep; last.g *= uKeep;"
            // In the bright ones it is the dark that stays.
            + "  gl_FragColor = vec4(uFog > 0.4 ? min(now.r, last.r) : max(now.r, last.r), max(now.g, last.g), 0.0, 1.0);"
            + "}";
    private static final String[] ECHO_UNIFORMS = {"uTex", "uLast", "uTurn", "uKeep", "uFog"};
    private static final String[] UNIFORMS = {"uModel", "uBend", "uEye", "uRoll", "uLens", "uFog", "uLook", "uPulse", "uPulseLight", "uOpen", "uYaw", "uPitch", "uStrange", "uWay", "uTime", "uOwner"};
    private static final String[] SKY_UNIFORMS = {"uLens", "uRoll", "uAway", "uFog", "uOpen", "uBass", "uTime"};
    private static final String[] DOT_UNIFORMS = {"uTex", "uDots", "uGrid", "uShade", "uApart", "uMirror", "uFolds", "uSpin"};

    private final Machine machine;
    private final DotColors colors;
    private final MachineMesh mesh = new MachineMesh();
    private final FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final int[] u = new int[UNIFORMS.length];
    private final int[] skyU = new int[SKY_UNIFORMS.length];
    private int skyProgram;
    private int skyPos;
    private final int[] dotU = new int[DOT_UNIFORMS.length];
    /** The light, what comes of it, the pattern, and two for the echo; the buffers without one for the pattern. */
    private final int[] textures = new int[5];
    private final int[] buffers = new int[4];
    private final int[] echoU = new int[ECHO_UNIFORMS.length];
    private int echoProgram;
    private int echoPos;
    private int echo;
    private boolean echoes;
    private final int[] depth = new int[1];
    private final int[] corners = new int[1];
    private int program;
    private int aPos;
    private int aNormal;
    private int dotProgram;
    private int dotPos;
    private int fullW;
    private int fullH;
    private int w;
    private int h;

    MachineScene(Random random) {
        machine = new Machine(random);
        colors = new DotColors(random);
        quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
    }

    @Override void init(int width, int height) {
        fullW = width;
        fullH = height;
        program = AmbienceRenderer.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        for (int i = 0; i < u.length; i++) u[i] = GLES20.glGetUniformLocation(program, UNIFORMS[i]);
        echoProgram = AmbienceRenderer.program(DOT_VS, ECHO_FS);
        echoPos = GLES20.glGetAttribLocation(echoProgram, "aPos");
        for (int i = 0; i < echoU.length; i++) echoU[i] = GLES20.glGetUniformLocation(echoProgram, ECHO_UNIFORMS[i]);
        skyProgram = AmbienceRenderer.program(DOT_VS, SKY_FS);
        skyPos = GLES20.glGetAttribLocation(skyProgram, "aPos");
        for (int i = 0; i < skyU.length; i++) skyU[i] = GLES20.glGetUniformLocation(skyProgram, SKY_UNIFORMS[i]);
        dotProgram = AmbienceRenderer.program(DOT_VS, DOT_FS);
        dotPos = GLES20.glGetAttribLocation(dotProgram, "aPos");
        for (int i = 0; i < dotU.length; i++) dotU[i] = GLES20.glGetUniformLocation(dotProgram, DOT_UNIFORMS[i]);
        FloatBuffer data = ByteBuffer.allocateDirect(mesh.data().length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        data.put(mesh.data()).position(0);
        GLES20.glGenBuffers(1, corners, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, corners[0]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, mesh.data().length * 4, data, GLES20.GL_STATIC_DRAW);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glGenTextures(5, textures, 0);
        GLES20.glGenFramebuffers(4, buffers, 0);
        GLES20.glGenRenderbuffers(1, depth, 0);
        ByteBuffer dots = ByteBuffer.allocateDirect(DOTS * DOTS * 4);
        for (int y = 0; y < DOTS; y++) {
            for (int x = 0; x < DOTS; x++) {
                byte v = (byte) dot(x, y);
                dots.put(v).put(v).put(v).put((byte) 255);
            }
        }
        dots.position(0);
        texture(2, DOTS, DOTS, dots, GLES20.GL_REPEAT);
        w = h = 0;
        size(ROWS);
    }

    /** The ordered pattern of eight by eight, 2 to 254. */
    static int dot(int x, int y) {
        int v = 0;
        for (int bit = 0; bit < 3; bit++) {
            int a = x >> bit & 1;
            int b = y >> bit & 1;
            v = v << 2 | (a ^ b) << 1 | b;
        }
        return v * 4 + 2;
    }

    private void texture(int k, int tw, int th, ByteBuffer pixels, int wrap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[k]);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, tw, th, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap);
    }

    /** So many rows, or as many as there are whole pixels for. */
    private void size(int rows) {
        int by = Math.max(1, Math.round(fullH / (float) rows));
        int nw = Math.max(1, Math.round(fullW / (float) by));
        int nh = Math.max(1, Math.round(fullH / (float) by));
        if (nw == w && nh == h) return;
        w = nw;
        h = nh;
        for (int k = 0; k < 4; k++) {
            int tex = k < 2 ? k : k + 1;
            texture(tex, w, h, null, GLES20.GL_CLAMP_TO_EDGE);
            if (k > 1) {
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[k]);
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textures[tex], 0);
        }
        echoes = false;
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depth[0]);
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, w, h);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[0]);
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depth[0]);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }

    @Override void release() {
        GLES20.glDeleteProgram(program);
        GLES20.glDeleteProgram(dotProgram);
        GLES20.glDeleteProgram(skyProgram);
        GLES20.glDeleteFramebuffers(4, buffers, 0);
        GLES20.glDeleteRenderbuffers(1, depth, 0);
        GLES20.glDeleteTextures(5, textures, 0);
        GLES20.glDeleteProgram(echoProgram);
        GLES20.glDeleteBuffers(1, corners, 0);
    }

    @Override void restart() {
        machine.restart();
        colors.restart();
    }

    @Override int texture() {
        return textures[1];
    }

    @Override void update(Music m, float dt) {
        machine.update(m, dt);
        colors.update(dt / m.speed, m.hurry);
    }

    @Override public void part(int part, float[] model, float base, float glow, float accent) {
        GLES20.glUniformMatrix4fv(u[0], 1, false, model, 0);
        GLES20.glUniform3f(u[6], base, glow, accent);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, mesh.first[part], mesh.first[part + 1] - mesh.first[part]);
    }

    @Override public void whole(boolean on, float x, float y, float z) {
        GLES20.glUniform4f(u[15], x, y, z, on ? 1f : 0f);
    }

    @Override void draw(Music m, int ofW, int ofH, boolean lite) {
        size(lite ? LITE_ROWS : ROWS);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[0]);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LESS);
        GLES20.glDepthMask(true);
        GLES20.glClearColor(colors.fog, 0, 0, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glClearColor(0, 0, 0, 0);
        if (machine.open > 0.01f) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glUseProgram(skyProgram);
            GLES20.glUniform2f(skyU[0], FOV * h / w, FOV);
            GLES20.glUniform2f(skyU[1], (float) Math.cos(machine.roll), (float) Math.sin(machine.roll));
            GLES20.glUniform2f(skyU[2], machine.bendX * 40f - (float) Math.tan(machine.yaw), machine.bendY * 40f - (float) Math.tan(machine.pitch));
            GLES20.glUniform1f(skyU[3], colors.fog);
            GLES20.glUniform1f(skyU[4], machine.open);
            GLES20.glUniform1f(skyU[5], Math.min(1f, m.bass));
            GLES20.glUniform1f(skyU[6], machine.time);
            GLES20.glEnableVertexAttribArray(skyPos);
            GLES20.glVertexAttribPointer(skyPos, 2, GLES20.GL_FLOAT, false, 0, quad);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            GLES20.glDisableVertexAttribArray(skyPos);
            GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        }
        GLES20.glUseProgram(program);
        GLES20.glUniform2f(u[1], machine.bendX, machine.bendY);
        GLES20.glUniform2f(u[2], machine.eyeX, machine.eyeY);
        GLES20.glUniform2f(u[3], (float) Math.cos(machine.roll), (float) Math.sin(machine.roll));
        GLES20.glUniform2f(u[4], FOV * h / w, FOV);
        // What is far off goes over into the light along the horizon.
        GLES20.glUniform1f(u[5], colors.fog + machine.open * (0.3f - colors.fog * 0.3f) * 0.8f);
        GLES20.glUniform1f(u[9], machine.open);
        GLES20.glUniform2f(u[10], (float) Math.cos(machine.yaw), (float) Math.sin(machine.yaw));
        GLES20.glUniform2f(u[11], (float) Math.cos(machine.pitch), (float) Math.sin(machine.pitch));
        float adrift = machine.spells.of(Spells.ADRIFT);
        GLES20.glUniform3f(u[12], adrift * (0.7f + 0.9f * machine.hit()), machine.spells.of(Spells.MELT), machine.twist);
        GLES20.glUniform1f(u[13], machine.way % 900f);
        GLES20.glUniform1f(u[14], machine.time);
        GLES20.glUniform3fv(u[7], 1, machine.pulse, 0);
        GLES20.glUniform3fv(u[8], 1, machine.pulseLight, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, corners[0]);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aNormal);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, 0);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, 12);
        whole(false, 0, 0, 0);
        machine.draw(this);
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aNormal);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);

        int light = textures[0];
        float much = machine.spells.of(Spells.ECHO);
        if (much > 0.01f) light = echo(m, much);
        else echoes = false;
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[1]);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(dotProgram);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[2]);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, light);
        GLES20.glUniform1f(dotU[5], machine.spells.of(Spells.MIRROR));
        GLES20.glUniform1f(dotU[6], machine.spells.folds);
        GLES20.glUniform1f(dotU[7], machine.time * 0.12f);
        GLES20.glUniform1i(dotU[0], 0);
        GLES20.glUniform1i(dotU[1], 1);
        GLES20.glUniform2f(dotU[2], w, h);
        GLES20.glUniform3fv(dotU[3], DotColors.SHADES, colors.shades, 0);
        GLES20.glUniform3fv(dotU[4], 1, colors.apart, 0);
        GLES20.glEnableVertexAttribArray(dotPos);
        GLES20.glVertexAttribPointer(dotPos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(dotPos);
    }

    /** The light with what is left of that before it; returns the texture it is in. */
    private int echo(Music m, float much) {
        int next = 1 - echo;
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, buffers[2 + next]);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glUseProgram(echoProgram);
        GLES20.glUniform1i(echoU[0], 0);
        GLES20.glUniform1i(echoU[1], 1);
        float by = 1f / (1.012f + 0.03f * Math.min(1f, m.bass));
        float turned = 0.02f * (float) Math.sin(machine.time * 0.4f);
        GLES20.glUniform2f(echoU[2], by * (float) Math.cos(turned), by * (float) Math.sin(turned));
        GLES20.glUniform1f(echoU[3], echoes ? 0.94f * much : 0f);
        GLES20.glUniform1f(echoU[4], colors.fog);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[3 + echo]);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0]);
        GLES20.glEnableVertexAttribArray(echoPos);
        GLES20.glVertexAttribPointer(echoPos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(echoPos);
        echo = next;
        echoes = true;
        return textures[3 + next];
    }
}
