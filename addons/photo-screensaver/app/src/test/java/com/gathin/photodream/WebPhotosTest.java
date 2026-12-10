package com.gathin.photodream;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Locale;

public class WebPhotosTest {

    private static final String UHD = "https://bing.com/th?id=OHR.SpringIceland_EN-US6846318257_UHD.jpg";

    @Test public void bingCreditPutsThePhotographerAfterThePlace() {
        assertEquals("Abraham Lake in Alberta, Canada" + WebPhotos.SEPARATOR + "© Guang Cao/Getty Images",
                WebPhotos.bingCredit("Abraham Lake in Alberta, Canada (© Guang Cao/Getty Images)"));
        assertEquals("No brackets", WebPhotos.bingCredit(" No brackets "));
        assertEquals("", WebPhotos.bingCredit(null));
    }

    @Test public void anArchiveDayBecomesANameAnAddressAndACredit() {
        assertArrayEquals(new String[]{"bing-d20260310.jpg", UHD,
                "Kirkjufell, Iceland" + WebPhotos.SEPARATOR + "© Someone/Getty Images"},
                WebPhotos.archiveEntry("2026-03-10", UHD, "Kirkjufell,\tIceland ", "© Someone/Getty Images"));
        assertEquals("© Someone", WebPhotos.archiveEntry("2026-03-10", UHD, null, "© Someone")[2]);
        assertEquals("Kirkjufell", WebPhotos.archiveEntry("2026-03-10", UHD, "Kirkjufell", null)[2]);
        String www = UHD.replace("https://bing.com", "https://www.bing.com");
        assertEquals(www, WebPhotos.archiveEntry("2026-03-10", www, "t", "c")[1]);
    }

    @Test public void onlyBingsOwn4kPicturesComeFromTheArchive() {
        assertNull(WebPhotos.archiveEntry("2015-04-21", null, "t", "c"));   // the days before 4K have no bing_url
        assertNull(WebPhotos.archiveEntry("2026-03-10", "https://bing.npanuhin.me/US/en/2026-03-10.jpg", "t", "c"));
        assertNull(WebPhotos.archiveEntry("2026-03-10", "http://bing.com/th?id=OHR.A_EN-US1_UHD.jpg", "t", "c"));
        assertNull(WebPhotos.archiveEntry("2026-03-10", "https://bing.com.example.org/th?id=OHR.A_UHD.jpg", "t", "c"));
        assertNull(WebPhotos.archiveEntry("2026-03-10", "https://bing.com/th?id=OHR.A_EN-US1_1920x1080.jpg", "t", "c"));
        assertNull(WebPhotos.archiveEntry("2026-03-10", "https://bing.com/th?id=OHR.A/../x_UHD.jpg", "t", "c"));
        assertNull(WebPhotos.archiveEntry("10 March 2026", UHD, "t", "c"));
        assertNull(WebPhotos.archiveEntry(null, UHD, "t", "c"));
    }

    @Test public void theKeptListReadsBackAndRefusesAnythingElse() {
        String[] entry = WebPhotos.archiveEntry("2026-03-10", UHD, "Kirkjufell", "© Someone");
        assertArrayEquals(entry, WebPhotos.fromLine(WebPhotos.toLine(entry)));
        assertNull(WebPhotos.fromLine(""));
        assertNull(WebPhotos.fromLine("notes.txt\t" + UHD + "\tcredit"));
        assertNull(WebPhotos.fromLine("bing-d20260310.jpg\thttps://example.org/a_UHD.jpg\tcredit"));
        assertNull(WebPhotos.fromLine("bing-d20260310.jpg\t" + UHD));
    }

    @Test public void a1080pPanelGetsBings1080pRendition() {
        assertEquals(UHD, WebPhotos.rendition(UHD, 3840, 2160));
        assertEquals("https://bing.com/th?id=OHR.SpringIceland_EN-US6846318257_1920x1080.jpg",
                WebPhotos.rendition(UHD, 1920, 1080));
    }

    @Test public void marketFollowsALocaleThatNamesACountry() {
        assertEquals("de-DE", WebPhotos.market(Locale.GERMANY));
        assertEquals("en-US", WebPhotos.market(Locale.ENGLISH));
        assertEquals("en-US", WebPhotos.market(new Locale("fil", "PH")));
    }
}
