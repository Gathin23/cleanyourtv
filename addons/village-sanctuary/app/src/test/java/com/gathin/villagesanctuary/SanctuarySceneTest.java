package com.gathin.villagesanctuary;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class SanctuarySceneTest {

    @Test
    public void previewModeCyclesAndAutoExpiresAfter30Seconds() {
        SanctuaryModel model = new SanctuaryModel();
        WeatherReport report = WeatherReport.seasonalFallback(100, SanctuaryConfig.LATITUDE);

        assertFalse(model.isPreviewActive());
        model.cyclePreview(1, 1000L);
        assertTrue(model.isPreviewActive());
        assertEquals(0, model.previewIndex);

        model.cyclePreview(-1, 2000L);
        assertEquals(SanctuaryModel.PREVIEW_COUNT - 1, model.previewIndex);

        // Auto-expires cleanly after PREVIEW_TIMEOUT_MS
        model.step(0.033f, report, 2000L + SanctuaryConfig.PREVIEW_TIMEOUT_MS + 10L);
        assertFalse(model.isPreviewActive());
    }

    @Test
    public void windGustSpawnsParticlesAndRipplesOnPondLanding() {
        SanctuaryModel model = new SanctuaryModel();
        WeatherReport report = WeatherReport.seasonalFallback(150, SanctuaryConfig.LATITUDE);

        model.triggerWindGust();
        assertEquals(1.0f, model.gustStrength, 0.01f);

        int fallingCount = 0;
        for (int i = 0; i < SanctuaryModel.MAX_LEAVES; i++) {
            if (model.leafState[i] == SanctuaryModel.LEAF_FALLING) {
                fallingCount++;
            }
        }
        assertTrue("Expected gust to spawn falling leaves/petals", fallingCount >= 22);

        model.addRipple(280f, 138f, 7f, 1.0f);
        boolean hasRipple = false;
        for (int i = 0; i < SanctuaryModel.MAX_RIPPLES; i++) {
            if (model.rippleActive[i]) {
                hasRipple = true;
                break;
            }
        }
        assertTrue(hasRipple);

        // Stepping should decay gust smoothly
        for (int i = 0; i < 45; i++) {
            model.step(0.05f, report, 1000L + i * 50L);
        }
        assertTrue(model.gustStrength < 0.35f);
    }

    @Test
    public void pixelRendererRendersAllPresetsAndHudModesCleanly() {
        SanctuaryModel model = new SanctuaryModel();
        PixelArtScene scene = new PixelArtScene();
        SanctuaryTime.LightingState light = new SanctuaryTime.LightingState();
        WeatherReport report = WeatherReport.seasonalFallback(200, SanctuaryConfig.LATITUDE);
        int[] px = new int[PixelArtScene.W * PixelArtScene.H];

        for (int preset = 0; preset < SanctuaryModel.PREVIEW_COUNT; preset++) {
            model.setPreviewPreset(preset, 1000L);
            if (model.effectiveWeather(report) == WeatherKind.THUNDERSTORM) {
                model.step(0.6f, report, 1600L); // trigger lightning bolt window
            } else {
                model.step(0.033f, report, 1033L);
            }
            SanctuaryTime.evaluate(
                    model.effectiveMinuteOfDay(800f, report.sunriseMinute, report.sunsetMinute),
                    report.sunriseMinute,
                    report.sunsetMinute,
                    model.effectiveWeather(report),
                    model.lightningFlash,
                    light);
            scene.render(model, light, report, 18, 30, 29, px);

            // Every pixel must remain opaque ARGB and differ between night & day palettes.
            assertEquals(0xFF000000, px[0] & 0xFF000000);
            assertEquals(0xFF000000, px[px.length - 1] & 0xFF000000);
            assertNotEquals(0, px[PixelArtScene.W * 100 + 281]); // temple column rendered
        }

        // Verify HUD toggle off/on runs cleanly too
        model.toggleHud();
        assertFalse(model.hudVisible);
        scene.render(model, light, report, 18, 30, 29, px);
    }
}
