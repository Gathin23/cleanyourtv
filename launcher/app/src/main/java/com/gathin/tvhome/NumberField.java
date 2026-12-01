package com.gathin.tvhome;

import java.util.Random;

/**
 * A grid of characters that counts and calculates with the music: numbers filling the grid with the primes, multiples
 * or palindromes among them marked, times tables, binary counters, diagonals through random digits, the
 * sieve of Eratosthenes, the prime spiral, cellular automata, Collatz sequences and the spectrum in digits. What is cleared
 * decays through symbols first, and beats break a few patches into symbols for a moment. No GL in here.
 */
final class NumberField {
    static final int COLS = 96;
    static final int ROWS = 34;
    static final int CELLS = COLS * ROWS;
    /** Index in here is the glyph's place in the atlas. */
    static final String GLYPHS = " 0123456789+-=#@%&*<>{}[]:;.,/";
    static final int COUNT = 0;
    static final int TABLE = 1;
    static final int BINARY = 2;
    static final int DIAGONAL = 3;
    static final int SIEVE = 4;
    static final int SPIRAL = 5;
    static final int AUTOMATON = 6;
    static final int COLLATZ = 7;
    static final int SPECTRUM = 8;
    static final int MODES = 9;
    static final int RULES = 6;
    private static final int WIDTH = 6;
    private static final int PER_ROW = COLS / WIDTH;
    private static final int PER_PAGE = PER_ROW * ROWS;
    private static final byte DOT = (byte) GLYPHS.indexOf('.');
    private static final int FIRST_SYMBOL = 11;
    private static final float DECAY_S = 0.35f;
    private static final float PAGE_HOLD_S = 1.2f;

    /** Glyph, light and mark of every cell, 0 to 255, a spare byte after them, row by row from the top. */
    final byte[] cells = new byte[CELLS * 4];
    private final Random random;
    private final byte[] goal = new byte[CELLS];
    private final boolean[] marked = new boolean[CELLS];
    /** How much longer a cell shows symbols, negative while it waits to begin. */
    private final float[] decay = new float[CELLS];
    private final float[] flash = new float[CELLS];
    private final float[] mark = new float[CELLS];
    private final byte[] digits = new byte[CELLS];
    private final float[] spectrum = new float[COLS];
    private int mode;
    private int rule;
    private int factor;
    private long base;
    private float filled;
    private float hold;
    private float steps;
    private int step;
    boolean hurry;
    private float modeAge;
    private float modeFor;
    private int beats;
    /** SIEVE: 0 untouched, 1 struck out, by number from the page's first. */
    private final boolean[] struck = new boolean[PER_PAGE];
    private int sieveBy;
    private float sieveAt;
    private static final int[] RULE_NUMBERS = {30, 90, 110, 150, 73, 45};
    private final boolean[] row = new boolean[COLS];
    private final boolean[] nextRow = new boolean[COLS];
    private final long[] collatz = new long[ROWS];
    private final float[] level = new float[COLS];
    private final float[] top = new float[COLS];

    NumberField(Random random) {
        this.random = random;
        next();
    }

    int mode() {
        return mode;
    }

    /** Another kind of grid, the old one decaying into it. */
    void next() {
        show((mode + 1 + (hurry ? 0 : random.nextInt(MODES - 1))) % MODES);
    }

    void show(int mode) {
        this.mode = mode;
        modeAge = 0;
        modeFor = Scene.lasting(random, 13f);
        base = 1 + random.nextInt(4) * (long) PER_PAGE;
        steps = 0;
        step = random.nextInt(500);
        filled = 0;
        hold = 0;
        pickRule();
        for (int i = 0; i < CELLS; i++) digits[i] = (byte) random.nextInt(10);
        // Grids that fill up write over the old one; the others take its place in a sweep.
        if (mode != COUNT && mode != SPIRAL && mode != COLLATZ) sweep();
        begin();
        if (mode == TABLE || mode == BINARY || mode == DIAGONAL) compute();
    }

    private void begin() {
        if (mode == SIEVE) {
            base = 1;
            java.util.Arrays.fill(struck, false);
            struck[0] = true;
            sieveBy = 0;
            sieveAt = 0;
            for (int k = 0; k < PER_PAGE; k++) number(k, k + 1, false, 0f);
            modeFor = Scene.lasting(random, 22f);
        } else if (mode == SPIRAL) {
            base = 1 + (random.nextInt(3) == 0 ? 40 : 0);
            modeFor = Scene.lasting(random, 20f);
        } else if (mode == AUTOMATON) {
            java.util.Arrays.fill(row, false);
            if (random.nextBoolean()) row[COLS / 2] = true;
            else for (int c = 0; c < COLS; c++) row[c] = random.nextInt(4) == 0;
            for (int r = 0; r < ROWS; r++) evolve();
            modeFor = Scene.lasting(random, 16f);
        } else if (mode == COLLATZ) {
            for (int r = 0; r < ROWS; r++) collatz[r] = 0;
            steps = 0;
            base = 20 + random.nextInt(800);
            modeFor = Scene.lasting(random, 18f);
        }
    }

    /** bands as AudioCapture gives them. */
    void update(float dt, float[] bands, float energy, float bass, boolean beat, float strength) {
        modeAge += hurry ? dt * Scene.HURRY : dt;
        if (beat) {
            beats++;
            glitch(strength);
            if (modeAge > modeFor) next();
            else if (beats % 8 == 0) {
                if (mode == TABLE || mode == BINARY || mode == DIAGONAL) {
                    pickRule();
                    compute();
                } else if (mode == AUTOMATON) {
                    pickRule();
                }
            }
        } else if (modeAge > modeFor + 10f) {
            next();
        }
        if (mode == COUNT) {
            count(dt, energy);
        } else if (mode == SIEVE) {
            sieve(dt, energy);
        } else if (mode == SPIRAL) {
            spiral(dt, energy);
        } else if (mode == SPECTRUM) {
            plot(dt, bands, energy);
        } else if (mode == AUTOMATON || mode == COLLATZ) {
            steps += dt * (mode == AUTOMATON ? 4f + 18f * energy : 2f + 7f * energy);
            while (steps >= 1f) {
                steps -= 1f;
                if (mode == AUTOMATON) evolve();
                else collatz();
            }
        } else {
            steps += dt * (1.5f + 11f * energy);
            if (steps >= 1f) {
                step += (int) steps;
                steps -= (int) steps;
                compute();
            }
        }
        for (int c = 0; c < COLS; c++) {
            int band = Math.min(bands.length - 1, Math.abs(c * 2 + 1 - COLS) * bands.length / COLS);
            float v = bands[band] * bands[band];
            spectrum[c] += (v - spectrum[c]) * (1f - (float) Math.exp(-dt / (v > spectrum[c] ? 0.04f : 0.25f)));
        }
        float fade = (float) Math.exp(-dt / 0.35f);
        float towards = 1f - (float) Math.exp(-dt / 0.12f);
        for (int i = 0; i < CELLS; i++) {
            int glyph = goal[i];
            flash[i] *= fade;
            // A cell still waiting for the sweep keeps its colour with its character.
            if (decay[i] >= 0f) mark[i] += ((marked[i] ? 1f : 0f) - mark[i]) * towards;
            if (decay[i] != 0f) {
                if (decay[i] < 0f) {
                    decay[i] = Math.min(0f, decay[i] + dt);
                    if (decay[i] == 0f) decay[i] = DECAY_S;
                    glyph = cells[i * 4];
                } else {
                    decay[i] = Math.max(0f, decay[i] - dt);
                    // Symbols get sparser as they go: brackets and signs first, then dots.
                    glyph = decay[i] > DECAY_S * 0.4f ? FIRST_SYMBOL + random.nextInt(GLYPHS.length() - FIRST_SYMBOL - 5)
                            : GLYPHS.length() - 5 + random.nextInt(4);
                    if (random.nextInt(3) != 0 && cells[i * 4] >= FIRST_SYMBOL) glyph = cells[i * 4];
                }
            }
            float light = 0.3f + 0.5f * spectrum[i % COLS];
            light = Math.min(1f, light * (1f - mark[i]) + (0.85f + 0.15f * bass) * mark[i] + 0.6f * flash[i]);
            cells[i * 4] = (byte) glyph;
            cells[i * 4 + 1] = (byte) Math.round(light * 255);
            cells[i * 4 + 2] = (byte) Math.round(mark[i] * 255);
        }
    }

    private void pickRule() {
        rule = random.nextInt(RULES);
        factor = 3 + random.nextInt(7);
    }

    /** Every cell goes over to what it shows next through symbols, from one side to the other. */
    private void sweep() {
        boolean left = random.nextBoolean();
        for (int i = 0; i < CELLS; i++) {
            float across = i % COLS / (float) COLS;
            decay[i] = -0.05f - 1.6f * (left ? across : 1f - across) - 0.5f * random.nextFloat();
        }
    }

    private void count(float dt, float energy) {
        if (filled >= PER_PAGE) {
            hold -= dt;
            if (hold > 0) return;
            base += PER_PAGE;
            filled = 0;
            pickRule();
            return;
        }
        int from = (int) filled;
        filled = Math.min(PER_PAGE, filled + dt * (90f + 620f * energy * energy));
        for (int k = from; k < (int) filled; k++) {
            long n = base + k;
            boolean m = matches(rule, factor, n);
            number(k, n, m, 1f);
            int at = k / PER_ROW * COLS + (k % PER_ROW) * WIDTH;
            for (int d = 0; d < WIDTH; d++) decay[at + d] = 0f;
        }
        if (filled >= PER_PAGE) hold = PAGE_HOLD_S;
    }

    /** Puts a number in the page's k-th place. */
    private void number(int k, long n, boolean m, float light) {
        int at = k / PER_ROW * COLS + (k % PER_ROW) * WIDTH;
        goal[at + WIDTH - 1] = 0;
        marked[at + WIDTH - 1] = false;
        for (int d = WIDTH - 2; d >= 0; d--) {
            goal[at + d] = (byte) (n > 0 ? 1 + n % 10 : 0);
            marked[at + d] = m && n > 0;
            if (n > 0) flash[at + d] = Math.max(flash[at + d], light);
            n /= 10;
        }
    }

    /** Runs along the multiples of one prime after another and strikes them out, until the primes are left. */
    private void sieve(float dt, float energy) {
        if (sieveBy == 0 || sieveAt >= PER_PAGE) {
            int p = sieveBy + 1;
            while (p <= PER_PAGE && struck[p - 1]) p++;
            if (p * p > PER_PAGE) {
                // Done: every number still standing is a prime.
                if (hold <= 0f) {
                    hold = 4f;
                    for (int k = 0; k < PER_PAGE; k++) if (!struck[k]) number(k, k + 1, true, 1f);
                }
                hold -= dt;
                if (hold <= 0f) next();
                return;
            }
            sieveBy = p;
            sieveAt = p - 1;
            number(p - 1, p, true, 1f);
        }
        float to = Math.min(PER_PAGE, sieveAt + dt * (150f + 500f * energy));
        for (int k = (int) sieveAt; k < (int) to; k++) {
            int v = k + 1;
            if (v <= sieveBy || v % sieveBy != 0 || struck[k]) continue;
            struck[k] = true;
            number(k, v, false, 1f);
            int at = k / PER_ROW * COLS + (k % PER_ROW) * WIDTH;
            for (int d = 0; d < WIDTH - 1; d++) {
                if (goal[at + d] == 0) continue;
                decay[at + d] = DECAY_S;
                // What was struck out stays as a faint dot.
                goal[at + d] = DOT;
            }
        }
        sieveAt = to;
    }

    /** Numbers wound outwards from the middle, the primes marked: they fall onto diagonals. */
    private void spiral(float dt, float energy) {
        int wide = COLS / 2;
        int most = wide * wide;
        float to = Math.min(most, filled + dt * (80f + 500f * energy * energy));
        for (int k = (int) filled; k < (int) to; k++) {
            int c = wide / 2 + spiralX(k);
            int r = ROWS / 2 + spiralY(k);
            if (c < 0 || c >= wide || r < 0 || r >= ROWS) continue;
            long v = base + k;
            boolean m = prime(v);
            int at = (r * wide + c) * 2;
            goal[at] = (byte) (1 + v / 10 % 10);
            goal[at + 1] = (byte) (1 + v % 10);
            for (int d = 0; d < 2; d++) {
                marked[at + d] = m;
                flash[at + d] = 1f;
                decay[at + d] = 0f;
            }
        }
        filled = to;
        if (filled >= most) {
            hold += dt;
            if (hold > 4f) next();
        }
    }

    static int spiralX(int k) {
        return spiralAt(k)[0];
    }

    static int spiralY(int k) {
        return spiralAt(k)[1];
    }

    private static int[] spiralAt(int k) {
        if (k == 0) return new int[] {0, 0};
        int ring = (int) Math.ceil((Math.sqrt(k + 1) - 1) / 2);
        int side = 2 * ring;
        int last = (side + 1) * (side + 1) - 1;
        int back = last - k;
        if (back < side) return new int[] {ring - back, ring};
        back -= side;
        if (back < side) return new int[] {-ring, ring - back};
        back -= side;
        if (back < side) return new int[] {-ring + back, -ring};
        back -= side;
        return new int[] {ring, -ring + back};
    }

    /** The grid moves up a row and the automaton's next one comes in below, its live cells marked. */
    private void evolve() {
        System.arraycopy(goal, COLS, goal, 0, CELLS - COLS);
        System.arraycopy(marked, COLS, marked, 0, CELLS - COLS);
        int number = RULE_NUMBERS[(rule + factor) % RULE_NUMBERS.length];
        int live = 0;
        for (int c = 0; c < COLS; c++) {
            int near = (row[(c + COLS - 1) % COLS] ? 4 : 0) + (row[c] ? 2 : 0) + (row[(c + 1) % COLS] ? 1 : 0);
            nextRow[c] = (number >> near & 1) != 0;
            if (row[c]) live++;
            int i = CELLS - COLS + c;
            // Only what is new against the row above is marked: the edges of the pattern rather than all of it.
            marked[i] = row[c] && (goal[i - COLS] == 0 || goal[i - COLS] == DOT);
            goal[i] = row[c] ? (byte) (2 + (step + c) % 9) : DOT;
            if (marked[i]) flash[i] = 0.8f;
        }
        step++;
        System.arraycopy(nextRow, 0, row, 0, COLS);
        // Some die out or fill up: a new seed keeps them going.
        if (live == 0 || live == COLS) row[random.nextInt(COLS)] ^= true;
    }

    /** Every row a number of its own, halved when even, tripled plus one when odd, until it is down to 1. */
    private void collatz() {
        int shown = step++ % PER_ROW;
        for (int r = 0; r < ROWS; r++) {
            if (collatz[r] <= 1) collatz[r] = shown == 0 || collatz[r] == 0 ? base + (r + step) % 900 : 1;
            else collatz[r] = collatz[r] % 2 == 0 ? collatz[r] / 2 : collatz[r] * 3 + 1;
            long v = collatz[r];
            // Too long for its column: the last digits are enough.
            number(r * PER_ROW + shown, v % 100_000, (v & (v - 1)) == 0, 1f);
        }
    }

    /** The spectrum standing on the bottom edge, in digits that count, its falling peaks marked. */
    private void plot(float dt, float[] bands, float energy) {
        steps += dt * (6f + 14f * energy);
        step += (int) steps;
        steps -= (int) steps;
        for (int c = 0; c < COLS; c++) {
            float at = Math.abs(c * 2 + 1 - COLS) / (float) COLS * (bands.length - 1);
            int b = (int) at;
            float v = bands[b] + (bands[Math.min(bands.length - 1, b + 1)] - bands[b]) * (at - b);
            v = v * v * ROWS * 1.05f;
            level[c] += (v - level[c]) * (1f - (float) Math.exp(-dt / (v > level[c] ? 0.03f : 0.18f)));
            top[c] = Math.max(top[c] - dt * 9f, level[c]);
            int peakRow = ROWS - 1 - (int) Math.min(ROWS - 1, top[c]);
            for (int r = 0; r < ROWS; r++) {
                int i = r * COLS + c;
                boolean in = ROWS - r <= level[c];
                boolean was = goal[i] != 0;
                marked[i] = r == peakRow;
                goal[i] = (byte) (in || marked[i] ? 1 + (step + c * 7 + r * 3) % 10 : 0);
                if (was && goal[i] == 0 && random.nextInt(3) == 0) decay[i] = DECAY_S * 0.6f;
            }
        }
    }

    private void compute() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = r * COLS + c;
                int value;
                boolean m;
                if (mode == TABLE) {
                    // Around the middle, so the marks mirror into rosettes.
                    int x = Math.abs(c * 2 + 1 - COLS) / 2;
                    int y = Math.abs(r * 2 + 1 - ROWS) / 2;
                    int v = rule % 2 == 0 ? x * y + step : x * x + 3 * y * y + step;
                    value = v % 10;
                    m = v % (factor + 4) == 0;
                } else if (mode == BINARY) {
                    int group = c / 24;
                    int v = (step + r) * (group * 2 + 1);
                    value = v >> (23 - c % 24) & 1;
                    m = rule % 2 == 0 ? ((r + step) & (c % 32)) == 0 : value == 1 && Integer.bitCount(v) % 3 == 0;
                } else {
                    int d = Math.floorMod(c - r * (1 + rule % 3) + step, 12 + factor);
                    m = d == 0;
                    if (m) digits[i] = (byte) ((digits[i] + 1) % 10);
                    value = digits[i];
                }
                byte glyph = (byte) (1 + value);
                if (m && !marked[i]) flash[i] = Math.max(flash[i], 0.5f);
                goal[i] = glyph;
                marked[i] = m;
            }
        }
    }

    /** Breaks a few patches into symbols; never the whole grid, so a beat does not flash the screen. */
    private void glitch(float strength) {
        int patches = 1 + Math.round(strength * 4);
        for (int p = 0; p < patches; p++) {
            int wide = 4 + random.nextInt(14);
            int high = 1 + random.nextInt(3);
            int left = random.nextInt(COLS - wide);
            int top = random.nextInt(ROWS - high);
            for (int r = top; r < top + high; r++) {
                for (int c = left; c < left + wide; c++) {
                    int i = r * COLS + c;
                    if (goal[i] != 0) decay[i] = DECAY_S * (0.3f + 0.7f * random.nextFloat());
                }
            }
        }
    }

    static boolean matches(int rule, int factor, long n) {
        switch (rule) {
            case 0: return prime(n);
            case 1: return n % factor == 0;
            case 2: return palindrome(n);
            case 3: return has(n, factor);
            case 4: return square(n) || square(8 * n + 1);
            default: return digitSum(n) % factor == 0;
        }
    }

    private static boolean prime(long n) {
        if (n < 2) return false;
        for (long d = 2; d * d <= n; d++) if (n % d == 0) return false;
        return true;
    }

    private static boolean palindrome(long n) {
        long back = 0;
        for (long k = n; k > 0; k /= 10) back = back * 10 + k % 10;
        return n > 9 && back == n;
    }

    private static boolean has(long n, int digit) {
        for (; n > 0; n /= 10) if (n % 10 == digit) return true;
        return false;
    }

    private static boolean square(long n) {
        long r = Math.round(Math.sqrt(n));
        return r * r == n;
    }

    private static long digitSum(long n) {
        long s = 0;
        for (; n > 0; n /= 10) s += n % 10;
        return s;
    }
}
