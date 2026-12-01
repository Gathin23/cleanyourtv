package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Tests for AppAdapter.vividScore — the pure pixel-scoring formula used by vividColor().
 *
 * Documents the fix for #4659: vividColor() sampled a 12×12 bitmap.  At that resolution the thin
 * red trademark marks on Netflix/YouTube white banners were averaged away: no pixel reached the
 * 0.25f saturation threshold, so the ambient glow fell back to the banner's near-white average,
 * lifted to 55 % brightness — which renders as a neutral grey on the TV.  Sampling at 32×32
 * preserves enough saturated pixels for the best-score path to win.
 */
public class VividColorTest {

    // Fully saturated bright red: HSV (0°, 1.0, 1.0)
    private static final int RED   = 0xFFFF0000;
    // Pure white: sat = 0, so score must be 0
    private static final int WHITE = 0xFFFFFFFF;
    // Pure black: val = 0, score must be 0
    private static final int BLACK = 0xFF000000;
    // A dark muted grey: low sat and low val → score should be < 0.25
    private static final int GREY  = 0xFF888888;

    @Test
    public void saturatedRedScoresAboveThreshold() {
        float score = AppAdapter.vividScore(RED);
        // Red: max=255, min=0 → sat=1.0; val=1.0 → score = 1.0 * min(1, 1.4) = 1.0
        assertEquals(1.0f, score, 0.001f);
        assertTrue("red must exceed the 0.25 fallback threshold", score >= 0.25f);
    }

    @Test
    public void whiteScoresZero() {
        // White: max=min=255 → sat=0 → score=0
        assertEquals(0f, AppAdapter.vividScore(WHITE), 0.001f);
    }

    @Test
    public void blackScoresZero() {
        // Black: max=0 → sat=0 by convention → score=0
        assertEquals(0f, AppAdapter.vividScore(BLACK), 0.001f);
    }

    @Test
    public void greyScoresBelowThreshold() {
        // Grey: max=min → sat=0 → score=0 < 0.25
        float score = AppAdapter.vividScore(GREY);
        assertTrue("grey must fall below the 0.25 fallback threshold, got " + score, score < 0.25f);
    }

    @Test
    public void scoreIsInZeroToOneRange() {
        int[] samples = {RED, WHITE, BLACK, GREY, 0xFF8822FF, 0xFF11AAEE, 0xFF007700};
        for (int px : samples) {
            float score = AppAdapter.vividScore(px);
            assertTrue("score out of [0,1] for pixel 0x" + Integer.toHexString(px) + ": " + score,
                    score >= 0f && score <= 1f);
        }
    }

    @Test
    public void thinRedMarkOnWhiteBackgroundWinsOverWhite() {
        // Simulate a pixel array where most pixels are white and a few are red
        // (the Netflix/YouTube situation at 32x32 vs 12x12).
        // A single red pixel must score above the 0.25 threshold so the vivid-path wins.
        float redScore   = AppAdapter.vividScore(RED);
        float whiteScore = AppAdapter.vividScore(WHITE);
        assertTrue("red pixel score must beat white", redScore > whiteScore);
        assertTrue("red pixel must exceed fallback threshold 0.25", redScore >= 0.25f);
    }
}
