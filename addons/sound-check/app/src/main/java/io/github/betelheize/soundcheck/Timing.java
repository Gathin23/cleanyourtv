package io.github.betelheize.soundcheck;

/**
 * What is known about when the stream is heard, and how far it can be trusted. Two clocks run side by side: one on
 * what the TV reports, one on the play position, which leaves out the output's own delay and so makes every ring late.
 * The second is used only while the first has nothing to say, and the first takes over again as soon as it can.
 */
final class Timing {

    /** From best to worst. */
    enum Trust { STEADY, UNSTEADY, GUESSED }

    /** How long steady reports may be missing before rougher ones are used. */
    static final long PATIENCE = 3000 * AudioClock.MS;
    /** A ring presented further than this from its plan does not count as heard... */
    static final long OFF = 15 * AudioClock.MS;
    /** ...unless this many in a row were: then the TV will not do better. */
    private static final int HOPELESS = 3;

    private final AudioClock told, guessed;
    private long steadyAt;                             // when the reports last agreed, or the stream began; 0 before
    private int offInARow;

    Timing(int rate) {
        told = new AudioClock(rate);
        guessed = new AudioClock(rate);
    }

    /** The stream begins, or a gap moved every frame of it: all has to be learned anew. */
    synchronized void restart(long now) {
        told.restart(now);
        guessed.restart(now);
        steadyAt = now;
    }

    /** What the TV reported; false if it was of no use. */
    synchronized boolean report(long raw, long nanos, long written, long now) {
        boolean fresh = told.add(raw, nanos, written, now);
        if (told.steady(now)) steadyAt = now;
        return fresh;
    }

    synchronized void position(int raw, long written, long now) {
        guessed.add(raw, now, written, now);
    }

    /** How a strike planned now would be timed, or null to wait: a short wobble passes. */
    synchronized Trust trust(long now) {
        if (steadyAt == 0) return null;
        if (told.steady(now)) return offInARow < HOPELESS ? Trust.STEADY : Trust.UNSTEADY;
        if (now - steadyAt < PATIENCE) return null;
        return told.any(now) ? Trust.UNSTEADY : guessed.any(now) ? Trust.GUESSED : null;
    }

    synchronized Strike plan(Trust trust, long wanted, long now, int shift, long grid, long period, long firstFree) {
        Strike plan = Strike.plan(wanted, now, shift, grid, period, trust == Trust.GUESSED ? guessed : told, firstFree);
        plan.trust = trust;
        return plan;
    }

    /** Holds a strike to its plan once the TV has said when its ring was presented. */
    synchronized void judge(Strike strike, long reported) {
        if (strike.trust == Trust.GUESSED) return;     // its plan was never better than a guess
        // A landing shown late misleads as much as a bell rung late; shown is 0 or less when it is not known.
        strike.misplaced = Math.abs(reported - strike.audio) > OFF || strike.shown - strike.picture > OFF;
        offInARow = strike.misplaced ? offInARow + 1 : 0;
        if (strike.misplaced) strike.trust = Trust.UNSTEADY;
    }

    /** Whether an answer about this strike may count, or a better one is to be had. */
    synchronized boolean good(Strike strike, long now) {
        if (offInARow >= HOPELESS) return strike.trust != Trust.GUESSED;
        return !strike.misplaced && (strike.trust == Trust.STEADY || trust(now) != Trust.STEADY);
    }
}
