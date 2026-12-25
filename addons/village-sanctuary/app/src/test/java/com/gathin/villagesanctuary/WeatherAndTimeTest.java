package com.gathin.villagesanctuary;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WeatherAndTimeTest {

    @Test
    public void parseOpenMeteoJsonExtractsTempWindWeatherSun() throws Exception {
        String sample = "{"
                + "\"current\":{\"temperature_2m\":27.4,\"weather_code\":95,\"wind_speed_10m\":19.5},"
                + "\"daily\":{\"sunrise\":[\"2026-06-15T05:18\"],\"sunset\":[\"2026-06-15T19:02\"]}"
                + "}";
        WeatherReport report = WeatherReport.parseOpenMeteoJson(
                sample, 123456L, 166, SanctuaryConfig.LATITUDE);
        assertTrue(report.live);
        assertEquals(27.4f, report.tempC, 0.01f);
        assertEquals(19.5f, report.windKmh, 0.01f);
        assertEquals(WeatherKind.THUNDERSTORM, report.kind);
        assertEquals(5 * 60 + 18, report.sunriseMinute);
        assertEquals(19 * 60 + 2, report.sunsetMinute);
        assertEquals(123456L, report.fetchedAtMs);
    }

    @Test
    public void wmoCodeMappingCoversClearFogRainThunderstorm() {
        assertEquals(WeatherKind.CLEAR, WeatherKind.fromWmoCode(0));
        assertEquals(WeatherKind.PARTLY_CLOUDY, WeatherKind.fromWmoCode(2));
        assertEquals(WeatherKind.FOG, WeatherKind.fromWmoCode(45));
        assertEquals(WeatherKind.DRIZZLE, WeatherKind.fromWmoCode(53));
        assertEquals(WeatherKind.RAIN, WeatherKind.fromWmoCode(63));
        assertEquals(WeatherKind.THUNDERSTORM, WeatherKind.fromWmoCode(99));
    }

    @Test
    public void seasonalFallbackComputesPlausibleDaylightForNorthIndia() {
        WeatherReport summer = WeatherReport.seasonalFallback(170, SanctuaryConfig.LATITUDE);
        WeatherReport winter = WeatherReport.seasonalFallback(355, SanctuaryConfig.LATITUDE);
        assertFalse(summer.live);
        assertTrue("Summer day longer than winter", (summer.sunsetMinute - summer.sunriseMinute) > (winter.sunsetMinute - winter.sunriseMinute));
        assertTrue(summer.sunriseMinute >= 280 && summer.sunriseMinute <= 420);
        assertTrue(winter.sunsetMinute >= 960 && winter.sunsetMinute <= 1180);
    }

    @Test
    public void lightingTransitionsDiyasFirefliesStarsAndLightningCorrectly() {
        SanctuaryTime.LightingState night = new SanctuaryTime.LightingState();
        SanctuaryTime.LightingState midday = new SanctuaryTime.LightingState();
        SanctuaryTime.LightingState golden = new SanctuaryTime.LightingState();
        SanctuaryTime.LightingState stormFlash = new SanctuaryTime.LightingState();

        SanctuaryTime.evaluate(1380f, 375, 1085, WeatherKind.CLEAR, 0f, night);
        SanctuaryTime.evaluate(780f, 375, 1085, WeatherKind.CLEAR, 0f, midday);
        SanctuaryTime.evaluate(1058f, 375, 1085, WeatherKind.CLEAR, 0f, golden);
        SanctuaryTime.evaluate(1200f, 375, 1085, WeatherKind.THUNDERSTORM, 1.0f, stormFlash);

        assertEquals(1.0f, night.diyaGlow, 0.01f);
        assertEquals(1.0f, night.fireflies, 0.01f);
        assertTrue(night.stars > 0.8f);
        assertTrue(night.sunProgress < 0f);

        assertEquals(0.0f, midday.diyaGlow, 0.01f);
        assertEquals(0.0f, midday.fireflies, 0.01f);
        assertTrue(midday.sunProgress > 0.4f && midday.sunProgress < 0.7f);

        assertTrue(golden.sunbeams > 0.2f);
        assertTrue(golden.diyaGlow > 0.1f && golden.diyaGlow < 0.9f);

        // Lightning dramatically brightens sky & temple vs dark night
        assertTrue((stormFlash.palette.skyTop & 0xFF) > (night.palette.skyTop & 0xFF) + 100);
    }
}
