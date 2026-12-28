package io.github.betelheize.soundcheck;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Bundle;
import android.view.Choreographer;
import android.view.Display;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.Random;

/** The one screen: the opening, the two tests and their results, all on the same water. */
public final class SoundCheckActivity extends Activity implements Choreographer.FrameCallback, Sound.Ended {

    private enum Place { OPENING, TOGETHER, SIDES, RESULT }

    private static final long MS = AudioClock.MS;
    private static final long CYCLE = 2400 * MS, OPENING_CYCLE = 3600 * MS, REPEAT = 3400 * MS, REVEAL = 1800 * MS;
    private static final long IDLE = 120_000 * MS;
    /** An OK so soon after a page came up was meant for the one before. */
    private static final long DEAF = 500 * MS, DEAF_RESULT = 1500 * MS;

    private final Random random = new Random();
    private final Light light = new Light();
    private Page page;
    private WaterView water;
    private Sound sound;
    private Place place = Place.OPENING;
    private Rounds rounds;
    private Sides sides;
    private Strike last;
    private boolean lastTestWasSides, waiting, asked, silent, resumed;
    private int focus, strikes, hint;
    private long due, period, offset, next, pressed, firstRing, revealUntil, deafUntil, volumeAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = new Page(this::getString);
        water = new WaterView(this, light, page);
        setContentView(water);
        water.requestFocus();
    }

    @SuppressWarnings("deprecation")                                      // WindowInsetsController needs API 30
    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) {
            water.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        water.onResume();
        measure();
        synchronized (light) {
            light.calm(!ValueAnimator.areAnimatorsEnabled());
        }
        due = System.nanoTime();
        if (place == Place.RESULT) next = due + 1300 * MS;                // still there after a look at the settings
        else open(0);
        Choreographer.getInstance().postFrameCallback(this);
        resumed = true;
    }

    @Override
    protected void onPause() {
        resumed = false;
        hush();
        Choreographer.getInstance().removeFrameCallback(this);
        water.onPause();
        super.onPause();
    }

    @SuppressWarnings("deprecation")                                      // getDisplay() needs API 30
    private void measure() {
        Display display = getWindowManager().getDefaultDisplay();
        period = Math.round(1e9 / Math.max(20, display.getRefreshRate()));
        offset = display.getAppVsyncOffsetNanos();
        water.screen(period, display.getPresentationDeadlineNanos());
        synchronized (light) {
            light.frames(period);
        }
    }

    @Override
    public void doFrame(long vsync) {
        Choreographer.getInstance().postFrameCallback(this);
        due = vsync - offset + water.ahead() * period;
        synchronized (light) {
            step();
            light.at(due);
        }
        water.show();
    }

    /** Whatever has to be planned by now. Everything is planned ahead and by time, never by counting frames. */
    private void step() {
        switch (place) {
            case OPENING:
                if (due < next - Light.FALL) return;
                light.fall(next, focus == 0 ? -Light.SIDE : Light.SIDE);
                next += OPENING_CYCLE;
                return;
            case RESULT:
                if (deafUntil != 0 && System.nanoTime() >= deafUntil) {
                    deafUntil = 0;
                    showResult();
                }
                if (due < next - 1000 * MS) return;
                if (lastTestWasSides) Page.glow(sides.verdict(), light, next);
                else Page.glow(rounds, light, next);
                next += Page.CYCLE;
                return;
            default:
                test();
        }
    }

    private void test() {
        long now = System.nanoTime();
        if (now - pressed > IDLE) {
            open(0);
            return;
        }
        if (place == Place.SIDES && revealUntil != 0) {
            if (now < revealUntil) return;
            revealUntil = firstRing = 0;
            last = null;
            if (sides.over()) {
                finishTest();
                return;
            }
            light.night(.1f);
            water.turn(() -> page.sides(sides.count() + 1, sides.size()));
        }
        if (place == Place.TOGETHER && !waiting) hint(now);
        if (!sound.ready()) {
            if (waiting && page.lines == 0 && now - pressed > 1200 * MS) water.turn(page::waiting);
            return;
        }
        if (waiting) {
            waiting = false;
            if (place == Place.TOGETHER) {
                light.arrows(.8f, .8f, 0, 0);
                hint(now);
            } else {
                light.arrows(.6f, .6f, .6f, .6f);
                water.turn(() -> page.sides(1, sides.size()));
            }
        }
        long wanted = last == null ? 0 : last.picture + (place == Place.SIDES ? REPEAT : CYCLE);
        if (wanted - now > Strike.LEAD + 50 * MS) return;
        float loud = Math.min(1, .4f + .3f * strikes);                    // it starts softly
        Strike strike;
        if (place == Place.TOGETHER) {
            strike = sound.strike(wanted, rounds.shift(), due, period, false, loud, loud);
        } else {
            int where = sides.played(sides.count());
            float both = loud * .71f;                                     // as loud from two speakers as from one
            strike = sound.strike(wanted, 0, due, period, true, where == Sides.LEFT ? loud : where == Sides.MIDDLE ? both : 0,
                    where == Sides.RIGHT ? loud : where == Sides.MIDDLE ? both : 0);
        }
        if (strike == null) return;
        last = strike;
        strikes++;
        sound.latePictures(water.late());
        if (place == Place.TOGETHER) {
            water.await(strike);
            rounds.planned(strike);
            light.fall(strike.picture, 0);
        } else if (firstRing == 0) {
            firstRing = strike.audio;
        }
    }

    private void hush() {
        if (sound != null) sound.stop();
        sound = null;
        water.await(null);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Back to the opening, with a word about why if there is one. */
    private void open(int notice) {
        hush();
        place = Place.OPENING;
        focus = lastTestWasSides ? 1 : 0;
        next = due + 1300 * MS;
        deafUntil = System.nanoTime() + DEAF;
        light.clear();
        light.night(1);
        light.arrows(0, 0, 0, 0);
        light.pool(focus == 0 ? -Light.SIDE : Light.SIDE, 1);
        water.turn(() -> page.opening(focus, notice));
    }

    private void begin(boolean leftAndRight) {
        hush();
        measure();
        lastTestWasSides = leftAndRight;
        sound = new Sound(this, this);
        if (!sound.start()) {
            open(R.string.no_sound);
            return;
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        rounds = new Rounds(random);
        sides = new Sides(random);
        last = null;
        asked = false;
        strikes = hint = 0;
        volumeAt = 0;
        revealUntil = firstRing = 0;
        waiting = true;
        place = leftAndRight ? Place.SIDES : Place.TOGETHER;
        light.clear();
        light.pool(light.pool[0], 0);
        light.arrows(0, 0, 0, 0);
        light.night(leftAndRight ? .1f : 1);
        water.turn(page::blank);
    }

    private void finishTest() {
        hush();
        place = Place.RESULT;
        boolean unsure = lastTestWasSides ? sides.verdict() == Sides.Verdict.UNCLEAR
                : !rounds.sure() && rounds.trust() != Timing.Trust.GUESSED;
        focus = unsure ? 0 : 1;
        next = due + 1300 * MS;
        deafUntil = System.nanoTime() + DEAF_RESULT;
        light.clear();
        light.arrows(0, 0, 0, 0);
        light.night(lastTestWasSides ? .75f : 1);
        showResult();
    }

    private void showResult() {
        int choice = deafUntil == 0 ? focus : -1;                         // the choices come once they can be taken
        water.turn(() -> {
            if (lastTestWasSides) page.sides(sides.verdict(), choice);
            else page.together(rounds, choice);
        });
    }

    /** The line that says what to do next, written anew only when it changes. */
    private void hint(long now) {
        if (now - volumeAt > 500 * MS) {
            volumeAt = now;
            silent = sound.silent();
        }
        int line = silent ? R.string.together_silent
                : asked ? canAccept(now) ? R.string.together_now : R.string.together_listen
                : rounds.round() == 0 ? R.string.together_first : R.string.together_again;
        if (line == hint) return;
        hint = line;
        water.turn(() -> page.together(line));
    }

    private boolean canAccept(long now) {
        return rounds.canAccept(now) && sound.good(rounds.heard(now));
    }

    @Override
    public void ended(boolean outputChanged) {
        synchronized (light) {
            if (place == Place.TOGETHER || place == Place.SIDES) open(outputChanged ? R.string.output_moved : R.string.no_sound);
        }
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        int way;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                way = 0;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                way = 1;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                way = 2;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                way = 3;
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                way = -1;
                break;
            default:
                return super.onKeyDown(key, event);
        }
        if (!resumed) return true;                                        // sent before the pause, and the sound is gone
        pressed = System.nanoTime();
        int repeat = event.getRepeatCount();
        synchronized (light) {
            if (place == Place.TOGETHER) together(way, repeat);
            else if (repeat > 0) return true;
            else if (place == Place.SIDES) side(way);
            else choose(way);
        }
        return true;
    }

    private void choose(int way) {
        boolean opening = place == Place.OPENING;
        if (deafUntil != 0 && (!opening || way == -1) && pressed < deafUntil) return;
        if (way == -1) {
            if (opening) begin(focus == 1);
            else if (focus == 0) begin(lastTestWasSides);
            else open(0);
        } else if (way < 2 && focus != way) {
            focus = way;
            if (opening) {
                next = due + Light.FALL + 2 * period;                     // the next drop falls over the choice
                light.pool(focus == 0 ? -Light.SIDE : Light.SIDE, 1);
                water.turn(() -> page.opening(focus, 0));
            } else {
                showResult();
            }
        }
    }

    private void together(int way, int repeat) {
        if (waiting || way > 1) return;
        if (way >= 0) {
            int before = rounds.shift();
            rounds.nudge(way == 0 ? -1 : 1, repeat);
            if (rounds.shift() == before) return;
            light.glint(way, due);
            moveBell();                                                   // the drop on its way can still take it
            return;
        }
        if (repeat > 0) return;
        long now = System.nanoTime();
        if (!canAccept(now)) {                                            // seen to be taken, on both sides alike
            asked = true;
            light.glint(0, due);
            light.glint(1, due);
            return;
        }
        rounds.accept(rounds.heard(now).trust);
        asked = false;
        if (rounds.over()) finishTest();
        else if (!moveBell() && sound.forget()) light.forget();           // no drop of the next round lands as this one did
    }

    /** Gives the drop that is on its way the shift of now, if its bell can still be moved. */
    private boolean moveBell() {
        Strike moved = last == null ? null : sound.move(last, rounds.shift());
        if (moved == null) return false;
        last = moved;
        rounds.moved(moved);
        water.await(moved);
        return true;
    }

    private void side(int way) {
        long now = System.nanoTime();
        if (way < 0 || waiting || revealUntil != 0) return;
        if (firstRing == 0 || now < firstRing) return;                    // it has not rung yet
        sound.forget();
        light.glint(way, due);
        light.night(.5f);
        int where = sides.played(sides.count());
        light.ring(due, where == Sides.LEFT ? -Light.SIDE : where == Sides.RIGHT ? Light.SIDE : 0, 1.2f, Light.GOLD);
        sides.answer(way == 0 ? Sides.LEFT : way == 1 ? Sides.RIGHT : way == 2 ? Sides.MIDDLE : Sides.NOTHING);
        revealUntil = now + REVEAL;
    }

    @SuppressWarnings("deprecation")                                      // the callback that replaces it needs API 33
    @Override
    public void onBackPressed() {
        if (place == Place.OPENING) {
            super.onBackPressed();
            return;
        }
        synchronized (light) {
            open(0);
        }
    }
}
