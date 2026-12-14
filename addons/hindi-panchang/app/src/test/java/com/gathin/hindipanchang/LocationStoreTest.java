package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.ZoneId;
import java.util.List;

public class LocationStoreTest {

    @Test
    public void invalidTimezoneFallsBackSafelyToSystemZone() {
        LocationStore.Place bad = new LocationStore.Place("Custom", "Nowhere", 10.0, 20.0, "Invalid/Zone_Name");
        ZoneId resolved = bad.zoneId();
        assertNotNull(resolved);
        assertEquals(ZoneId.systemDefault(), resolved);
    }

    @Test
    public void emptyOrNullTimezoneFallsBackSafely() {
        LocationStore.Place empty = new LocationStore.Place("Custom", "Nowhere", 10.0, 20.0, "");
        assertEquals(ZoneId.systemDefault(), empty.zoneId());
        LocationStore.Place nul = new LocationStore.Place("Custom", "Nowhere", 10.0, 20.0, null);
        assertEquals(ZoneId.systemDefault(), nul.zoneId());
    }

    @Test
    public void worldwideTimezoneRegionsAndSearchCoverAllContinents() {
        List<String> regions = LocationStore.timezoneRegions();
        assertTrue(regions.contains("Asia"));
        assertTrue(regions.contains("America"));
        assertTrue(regions.contains("Europe"));
        assertTrue(regions.contains("Africa"));
        assertTrue(regions.contains("Australia"));
        assertTrue(regions.contains("Pacific"));
        assertTrue(regions.contains("UTC"));

        List<String> asia = LocationStore.timezonesInRegion("Asia");
        assertTrue(asia.contains("Asia/Kolkata"));
        assertTrue(asia.contains("Asia/Tokyo"));

        List<String> search = LocationStore.searchTimezones("kolkata");
        assertTrue(search.contains("Asia/Kolkata"));
        assertTrue(LocationStore.searchTimezones("").isEmpty());
    }

    @Test
    public void offlineCitySearchMatchesNameAndRegion() {
        assertFalse(LocationStore.searchOffline("Varanasi").isEmpty());
        assertFalse(LocationStore.searchOffline("Texas").isEmpty());
        assertTrue(LocationStore.searchOffline("   ").isEmpty());
    }
}
