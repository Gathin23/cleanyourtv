package com.gathin.hindipanchang;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class PanchangBlueprintUiHelpersTest {

    private static final LocationStore.Place CHICAGO =
            new LocationStore.Place("Chicago", "IL, USA", 41.8781, -87.6298, "America/Chicago");
    private static final LocationStore.Place DELHI =
            new LocationStore.Place("New Delhi", "Delhi, India", 28.6139, 77.2090, "Asia/Kolkata");
    private static final LocationStore.Place TROMSO =
            new LocationStore.Place("Tromso", "Norway", 69.6492, 18.9553, "Europe/Oslo");

    @Test
    public void locationChipDoesNotRepeatCityName() {
        String chip = PanchangPanel.formatLocationChipText(CHICAGO, LocalDate.of(2026, 12, 10), LocationStore.LANG_ENGLISH);
        assertFalse("Must not repeat Chicago · Chicago, got: " + chip, chip.contains("Chicago · Chicago"));
        assertTrue(chip.contains("Chicago · "));

        String delhiChip = PanchangPanel.formatLocationChipText(DELHI, LocalDate.of(2026, 12, 10), LocationStore.LANG_HINDI);
        assertTrue(delhiChip.contains("New Delhi · "));
    }

    @Test
    public void shortTithiLabelIsReadableInEnglishAndHindi() {
        LocalDate d = LocalDate.of(2026, 12, 10);
        PanchangEngine.DayPanchang dp = PanchangEngine.calculate(d, CHICAGO);
        String en = LunarDayCellView.shortTithiLabel(dp, LocationStore.LANG_ENGLISH);
        assertFalse("English label must not start with S2/K2 cryptic code: " + en, en.matches("^[SK]\\d+$"));
        assertTrue("Expected Sh/Kr/Full/New label, got: " + en,
                en.startsWith("Sh ") || en.startsWith("Kr ") || en.equals("Full") || en.equals("New"));

        String hi = LunarDayCellView.shortTithiLabel(dp, LocationStore.LANG_HINDI);
        assertEquals(dp.tithiShortHi, hi);

        // Full moon and New moon in December 2026
        PanchangEngine.DayPanchang purnima = PanchangEngine.calculate(LocalDate.of(2026, 12, 23), CHICAGO);
        if (purnima.tithiIndex == 14) {
            assertEquals("Full", LunarDayCellView.shortTithiLabel(purnima, LocationStore.LANG_ENGLISH));
            assertEquals("पूर्णिमा", LunarDayCellView.shortTithiLabel(purnima, LocationStore.LANG_HINDI));
        }
        PanchangEngine.DayPanchang amavasya = PanchangEngine.calculate(LocalDate.of(2026, 12, 8), CHICAGO);
        if (amavasya.tithiIndex == 29) {
            assertEquals("New", LunarDayCellView.shortTithiLabel(amavasya, LocationStore.LANG_ENGLISH));
            assertEquals("अमावस्या", LunarDayCellView.shortTithiLabel(amavasya, LocationStore.LANG_HINDI));
        }
    }

    @Test
    public void explainLimbCoversAllCardsAndConditions() {
        PanchangEngine.DayPanchang normal = PanchangEngine.calculate(LocalDate.of(2026, 12, 10), DELHI);
        for (int idx = 0; idx < 6; idx++) {
            String en = PanchangPanel.explainLimb(normal, idx, LocationStore.LANG_ENGLISH);
            String hi = PanchangPanel.explainLimb(normal, idx, LocationStore.LANG_HINDI);
            assertFalse("Empty EN guidance for index " + idx, en.trim().isEmpty());
            assertFalse("Empty HI guidance for index " + idx, hi.trim().isEmpty());
        }

        // Polar night notice on Shubh / Rahu card (index 5)
        PanchangEngine.DayPanchang polarNight = PanchangEngine.calculate(LocalDate.of(2026, 12, 21), TROMSO);
        assertTrue(PanchangPanel.explainLimb(polarNight, 5, LocationStore.LANG_ENGLISH).contains("unavailable"));
    }
}
