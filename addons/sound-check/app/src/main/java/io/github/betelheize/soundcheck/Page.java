package io.github.betelheize.soundcheck;

/**
 * The words on the screen, and the light that goes with a result. Places are in 1080ths of the screen's height, x
 * from the middle and y from the top; the horizon is at 454 and drops land at 731, 458 to each side for the outer two.
 */
final class Page {

    /** The strings of the app, by their resource. */
    interface Say {
        String it(int string, Object... args);
    }

    static final int MOST = 12;
    static final int WIDEST = 1690;                    // 5% of the picture stays free on each side
    static final float SIDE = 458;
    static final long CYCLE = 3200 * AudioClock.MS;

    final String[] text = new String[MOST];
    final float[] x = new float[MOST], y = new float[MOST], size = new float[MOST], ink = new float[MOST];
    final float[] widest = new float[MOST];
    int lines;
    /** The line that has the focus, which is underlined with light, or -1. */
    int marked;
    /** How much of the words the water shows. */
    float mirror;

    private final Say say;

    Page(Say say) {
        this.say = say;
    }

    void blank() {
        lines = 0;
        marked = -1;
        mirror = 0;
    }

    private void line(int string, float x, float y, float size, float ink) {
        line(say.it(string), x, y, size, ink);
    }

    private void line(String words, float x, float y, float size, float ink) {
        for (String part : words.split("\n")) {
            if (lines == MOST) return;
            this.text[lines] = part;
            this.x[lines] = x;
            this.y[lines] = y;
            this.size[lines] = size;
            this.ink[lines] = ink;
            widest[lines++] = x == 0 ? WIDEST : Math.min(2 * Math.abs(x) - 40, WIDEST - 2 * Math.abs(x));
            y += size * 1.25f;
        }
    }

    /** Everything on the page as one text, for a screen reader. */
    String spoken() {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < lines; i++) all.append(text[i]).append(". ");
        return all.toString();
    }

    private void choices(int first, int second, int focus, float y) {
        marked = lines + focus;
        line(first, -SIDE, y, 46, focus == 0 ? 1 : .55f);
        line(second, SIDE, y, 46, focus == 1 ? 1 : .55f);
    }

    /** @param notice a string to show in place of the line about the volume, or 0 */
    void opening(int focus, int notice) {
        blank();
        mirror = 1;
        line(R.string.app_name, 0, 408, 132, 1);
        choices(R.string.choose_together, R.string.choose_sides, focus, 868);
        line(notice == 0 ? R.string.volume : notice, 0, 1000, 36, .72f);
    }

    /** @param hint the string for the lower line: what to do next */
    void together(int hint) {
        blank();
        line(R.string.earlier, -718, 820, 40, .80f);
        line(R.string.later, 718, 820, 40, .80f);
        line(R.string.together_ask, 0, 944, 42, .95f);
        line(hint, 0, 1006, 38, .75f);
    }

    void waiting() {
        blank();
        line(R.string.wait, 0, 1000, 38, .75f);
    }

    void sides(int drop, int drops) {
        blank();
        line(R.string.sides_ask, 0, 300, 84, 1);
        line(say.it(R.string.sides_count, drop, drops), 0, 372, 38, .65f);
        line(R.string.left, -718, 820, 40, .85f);
        line(R.string.right, 718, 820, 40, .85f);
        line(R.string.middle, 0, 530, 40, .85f);
        line(R.string.nothing, 0, 1006, 40, .85f);
    }

    /** @param focus the choice that has it, or -1 while there is only something to read */
    private void result(String title, String advice, boolean scope, int focus) {
        blank();
        line(title, 0, scope ? 236 : 280, 74, 1);
        line(advice, 0, scope ? 310 : 356, 40, .85f);
        if (scope) line(R.string.scope, 0, 368, 34, .62f);
        if (focus >= 0) choices(R.string.again, R.string.done, focus, 1000);
    }

    /** How far from the picture's ring the sound's ring is shown, in 1080ths: apart enough to tell, on the late side
     * to the right as the Right key is, and farther for a longer gap. */
    static float gap(double lateness) {
        if (LipSync.fine(lateness)) return 0;
        return (float) (Math.signum(lateness) * (190 + Math.min(1, Math.abs(lateness) / Nudge.LIMIT) * 330));
    }

    void together(Rounds rounds, int focus) {
        double late = LipSync.lateness(rounds.meanShift());
        int ms = LipSync.shown(late);
        boolean edge = rounds.atEdge();
        if (rounds.trust() == Timing.Trust.GUESSED) {
            result(say.it(R.string.result_untimed), say.it(R.string.try_untimed), true, focus);
            return;
        }
        if (!rounds.sure()) {
            result(say.it(R.string.result_unsure, rounds.apart()),
                    say.it(rounds.untouched() ? R.string.try_untouched : R.string.try_unsure), true, focus);
            float a = gap(LipSync.lateness(rounds.answer(0))), b = gap(LipSync.lateness(rounds.answer(1)));
            name(a == 0 || b == 0 ? R.string.both : R.string.picture, 0);
            if (Math.abs(a - b) < 160) {                                  // two rings so close share their name
                name(R.string.sound, (a + b) / 2);
            } else {
                if (a != 0) name(R.string.sound, a);
                if (b != 0) name(R.string.sound, b);
            }
            return;
        }
        switch (LipSync.of(late)) {
            case TOGETHER:
                result(say.it(R.string.result_together), say.it(R.string.try_together), true, focus);
                break;
            case AS_USUAL:
                result(say.it(R.string.result_together), say.it(R.string.try_usual, ms), true, focus);
                break;
            case SLIGHTLY_LATE:
                result(say.it(R.string.result_late_slight, ms), say.it(R.string.try_late_slight), true, focus);
                break;
            case SLIGHTLY_EARLY:
                result(say.it(R.string.result_early_slight, ms), say.it(R.string.try_early_slight), true, focus);
                break;
            case LATE:
                result(say.it(edge ? R.string.result_late_edge : R.string.result_late, ms), say.it(R.string.try_late), true, focus);
                break;
            default:
                result(say.it(edge ? R.string.result_early_edge : R.string.result_early, ms), say.it(R.string.try_early), true, focus);
        }
        if (rounds.trust() != Timing.Trust.STEADY) line(R.string.rough, 0, 410, 34, .62f);
        if (gap(late) == 0) {
            name(R.string.both, 0);
        } else {
            name(R.string.picture, 0);
            name(R.string.sound, gap(late));
        }
    }

    /** What a ring stands for, in front of it: a ring is nearly dark by the time it runs that far. */
    private void name(int string, float x) {
        line(string, x, 896, 36, .8f);
    }

    /** The next rings of the result: gold where the picture lands, pale blue where the sound does, one if they meet. */
    static void glow(Rounds rounds, Light light, long at) {
        if (rounds.trust() == Timing.Trust.GUESSED) {
            light.ring(at, 0, .35f, Light.MOON);
            return;
        }
        light.fall(at, 0);
        if (!rounds.sure()) {
            for (int i = 0; i < 2; i++) sound(LipSync.lateness(rounds.answer(i)), .5f, light, at);
            return;
        }
        double late = LipSync.lateness(rounds.meanShift());
        if (gap(late) == 0) light.ring(at, 0, .8f, Light.PALE);
        else sound(late, 1, light, at);
    }

    private static void sound(double late, float strength, Light light, long at) {
        light.ring(at + (gap(late) == 0 ? 0 : Math.round(late * AudioClock.MS)), world(gap(late)), strength, Light.MOON);
    }

    /** From 1080ths of the screen's height to the water where the drops land. */
    static float world(float x) {
        return x / 1080 * Light.DEPTH / Light.FOCAL;
    }

    void sides(Sides.Verdict verdict, int focus) {
        switch (verdict) {
            case RIGHT_WAY:
                result(R.string.result_sides_right, R.string.try_together, focus);
                break;
            case SWAPPED:
                result(R.string.result_swapped, R.string.try_swapped, focus);
                name(R.string.right, -SIDE);
                name(R.string.left, SIDE);
                return;
            case SAME:
                result(R.string.result_same, R.string.try_same, focus);
                name(R.string.left_and_right, 0);
                return;
            case LEFT_SILENT:
                result(R.string.result_left_silent, R.string.try_side_silent, focus);
                break;
            case RIGHT_SILENT:
                result(R.string.result_right_silent, R.string.try_side_silent, focus);
                break;
            case MIDDLE_SILENT:
                result(R.string.result_middle_silent, R.string.try_middle_silent, focus);
                break;
            case ALL_SILENT:
                result(R.string.result_silent, R.string.try_silent, focus);
                return;
            default:
                result(R.string.result_unclear, R.string.try_unclear, focus);
                return;
        }
        name(R.string.left, -SIDE);
        name(R.string.right, SIDE);
    }

    private void result(int title, int advice, int focus) {
        result(say.it(title), say.it(advice), false, focus);
    }

    /** The next rings of a left and right result: light where sound was heard, dark water where it was not. */
    static void glow(Sides.Verdict verdict, Light light, long at) {
        boolean both = verdict == Sides.Verdict.RIGHT_WAY || verdict == Sides.Verdict.SWAPPED
                || verdict == Sides.Verdict.MIDDLE_SILENT;
        if (both || verdict == Sides.Verdict.RIGHT_SILENT) light.ring(at, -Light.SIDE, 1, Light.GOLD);
        if (both || verdict == Sides.Verdict.LEFT_SILENT) light.ring(at, Light.SIDE, 1, Light.GOLD);
        if (verdict == Sides.Verdict.SAME) light.ring(at, 0, 1, Light.GOLD);
        if (verdict == Sides.Verdict.UNCLEAR) light.ring(at, 0, .35f, Light.MOON);
    }
}
