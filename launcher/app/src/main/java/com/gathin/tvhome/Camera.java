package com.gathin.tvhome;

import java.util.Random;

/**
 * Someone with a camera, who goes round the thing in one way after another: in a circle, with a sweep, up over it, in on
 * its main part and out again, past it, along it. Every move goes over into the next. No GL in here.
 */
final class Camera {
    static final int ORBIT = 0;
    static final int SWEEP = 1;
    static final int CRANE = 2;
    static final int PUSH = 3;
    static final int TOP = 4;
    static final int TILT = 5;
    static final int FLYBY = 6;
    static final int PULL = 7;
    static final int CLOSE = 8;
    static final int RIDE = 9;
    static final int COUNT = 10;
    private static final float[] WEIGHTS = {4f, 2f, 3f, 3f, 1.5f, 2f, 3f, 2f, 2f, 0.8f};
    private static final float[] SECONDS = {10f, 5f, 9f, 11f, 8f, 9f, 8f, 9f, 10f, 10f};
    private static final float SMOOTH_S = 1.1f;

    /** Round it, over it (up is positive), and how far it leans, in radians. */
    float yaw;
    float pitch;
    float roll;
    /** How far from it, as a part of what is usual, and to the side of it. */
    float distance = 1f;
    float side;
    /** How much of the look goes to the main part rather than the middle, and how much is along it, 0 to 1. */
    float focus;
    float along;

    private final Random random;
    private final boolean rides;
    private float speed;
    private float bump;
    private int move = ORBIT;
    private float left = 6f;
    private float length = 6f;
    private float way = 1f;
    private boolean fresh = true;

    /** rides: there is something to go along. */
    Camera(Random random, boolean rides) {
        this.random = random;
        this.rides = rides;
        yaw = random.nextFloat() * 6.2832f;
    }

    int move() {
        return move;
    }

    void show(int move) {
        this.move = move;
        length = left = SECONDS[move] * (0.75f + 0.5f * random.nextFloat());
        way = random.nextBoolean() ? 1f : -1f;
        fresh = true;
    }

    /** True once after another move began, for whoever picks what the main part is. */
    boolean began() {
        boolean b = fresh;
        fresh = false;
        return b;
    }

    void update(Scene.Music m, float dt) {
        left -= m.hurry ? dt * 1.8f : dt;
        if (left <= 0f) {
            float total = 0f;
            for (int k = 0; k < COUNT; k++) if (may(k)) total += WEIGHTS[k];
            float pick = random.nextFloat() * total;
            int next = ORBIT;
            for (int k = 0; k < COUNT; k++) {
                if (!may(k)) continue;
                next = k;
                pick -= WEIGHTS[k];
                if (pick < 0f) break;
            }
            show(next);
        }
        float u = Math.max(0f, Math.min(1f, 1f - left / length));
        // Out and back over the length of it.
        float arc = (float) Math.sin(u * 3.1416f);
        float turn = 0.14f;
        float up = 0.28f * (float) Math.sin(yaw * 0.6f);
        float far = 1f;
        float lean = 0f;
        float aside = 0f;
        float to = 0f;
        float go = 0f;
        switch (move) {
            case SWEEP:
                turn = 0.15f + 0.95f * arc;
                up = 0.2f;
                far = 0.92f;
                break;
            case CRANE:
                turn = 0.12f;
                up = way * Scene.mix(-0.5f, 0.95f, Scene.ease(u));
                break;
            case PUSH:
                turn = 0.12f;
                far = 1.05f - 0.5f * arc;
                to = Scene.ease(u * 2.5f) * Scene.ease((1f - u) * 3f);
                break;
            case TOP:
                turn = 0.32f;
                up = 1.25f;
                far = 1.05f;
                break;
            case TILT:
                turn = 0.22f;
                lean = way * 0.5f * arc;
                far = 0.9f;
                break;
            case FLYBY:
                turn = 0.05f;
                aside = way * Scene.mix(-0.9f, 0.9f, Scene.ease(u)) * Scene.ease(u * 4f) * Scene.ease((1f - u) * 4f);
                far = 0.78f;
                to = 0.4f;
                lean = -way * 0.12f * arc;
                break;
            case PULL:
                turn = 0.2f;
                far = 1f + 0.5f * arc;
                up = 0.35f;
                break;
            case CLOSE:
                turn = 0.4f;
                far = 0.62f;
                to = 1f;
                up = 0.15f + 0.3f * arc;
                break;
            case RIDE:
                go = 1f;
                turn = 0.1f;
                break;
            default:
                break;
        }
        float by = Scene.rate(dt, SMOOTH_S);
        speed += (way * turn * (0.6f + 0.9f * m.energy) - speed) * by;
        yaw += speed * dt;
        pitch += (Math.max(-1.35f, Math.min(1.35f, up)) - pitch) * by;
        roll += (lean - roll) * by;
        // A little nearer with a beat, and back.
        if (m.beat) bump = Math.max(bump, 0.05f * m.strength);
        bump *= (float) Math.exp(-dt / 0.25f);
        distance += (far - bump - distance) * by;
        side += (aside - side) * by;
        focus += (to - focus) * by;
        along += (go - along) * by;
    }

    private boolean may(int k) {
        return k != move && (rides || k != RIDE);
    }
}
