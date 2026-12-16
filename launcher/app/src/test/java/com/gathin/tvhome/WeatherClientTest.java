package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WeatherClientTest {

    @Test
    public void parseCoordinatesValidatesRangeAndNumbers() {
        double[] hcm = WeatherClient.parseCoordinates("10.8231", "106.6297");
        assertNotNull(hcm);
        assertEquals(10.8231, hcm[0], 1e-6);
        assertEquals(106.6297, hcm[1], 1e-6);

        assertNull(WeatherClient.parseCoordinates("", "106.6"));
        assertNull(WeatherClient.parseCoordinates("abc", "106.6"));
        assertNull(WeatherClient.parseCoordinates("91.0", "106.6"));
        assertNull(WeatherClient.parseCoordinates("10.0", "181.0"));
        assertNull(WeatherClient.parseCoordinates("NaN", "10.0"));
    }

    @Test
    public void unitConversionsAndDaysClampCorrectly() {
        assertEquals(30, WeatherClient.degrees(29.6, false));
        assertEquals(86, WeatherClient.degrees(30.0, true));
        assertEquals(32, WeatherClient.degrees(0.0, true));
        assertEquals(12, WeatherClient.mph(20));
        assertEquals(WeatherClient.MIN_DAYS, WeatherClient.clampDays(1));
        assertEquals(WeatherClient.MAX_DAYS, WeatherClient.clampDays(14));
        assertEquals(5, WeatherClient.clampDays(5));
    }

    @Test
    public void wetBulbConvertsNearFreezingRainToSnowOnlyWhenCold() {
        assertEquals(71, WeatherClient.snowIfCold(61, 1.0, 40.0));
        assertEquals(61, WeatherClient.snowIfCold(61, 5.0, 80.0));
        assertEquals(63, WeatherClient.snowIfCold(63, 28.0, 75.0));
    }

    @Test
    public void aqiBandsMatchUsEpaThresholds() {
        assertEquals(0, WeatherClient.aqiBand(25));
        assertEquals(1, WeatherClient.aqiBand(75));
        assertEquals(2, WeatherClient.aqiBand(125));
        assertEquals(3, WeatherClient.aqiBand(175));
        assertEquals(4, WeatherClient.aqiBand(250));
        assertEquals(5, WeatherClient.aqiBand(400));
    }

    @Test
    public void iconsAndLabelsDistinguishDayNightAndRain() {
        assertEquals(R.drawable.ic_weather_sun, WeatherClient.iconRes(0, true));
        assertEquals(R.drawable.ic_weather_moon, WeatherClient.iconRes(0, false));
        assertEquals(R.drawable.ic_weather_rain, WeatherClient.iconRes(61, true));
        assertEquals(R.drawable.ic_weather_storm, WeatherClient.iconRes(95, false));
        assertEquals(R.string.weather_sky_sunny, WeatherClient.skyRes(0, true));
        assertEquals(R.string.weather_sky_clear, WeatherClient.skyRes(0, false));
    }

    @Test
    public void compactTempAndQuickHeaderSummaryFormatCleanly() {
        assertEquals("29°C", WeatherClient.compactTempText(29.4, false));
        assertEquals("86°F", WeatherClient.compactTempText(30.0, true));
        assertEquals("29°C · Ít mây",
                WeatherClient.formatQuickHeaderSummary(29, false, "Ít mây", "TP. Hồ Chí Minh"));
        assertEquals("29°C · TP. Hồ Chí Minh",
                WeatherClient.formatQuickHeaderSummary(29, false, "", "TP. Hồ Chí Minh"));
        assertEquals("TP. Hồ Chí Minh",
                WeatherClient.formatQuickHeaderSummary(null, false, "", "TP. Hồ Chí Minh"));
        assertEquals("", WeatherClient.formatQuickHeaderSummary(null, false, null, null));
    }

    @Test
    public void topPillDisplayAndQuickWeatherEnabledPolicy() {
        assertEquals("31°C",
                WeatherClient.formatTopPillText(true, 31.2, false, "31°C · Nhiều mây"));
        assertEquals("88°F",
                WeatherClient.formatTopPillText(true, 31.0, true, "88°F · Cloudy"));
        assertEquals("31°C · Nhiều mây",
                WeatherClient.formatTopPillText(false, 31.2, false, "31°C · Nhiều mây"));
        assertFalse(QuickSettingsActivity.shouldBindQuickWeather(false));
        assertTrue(QuickSettingsActivity.shouldBindQuickWeather(true));
    }
}
