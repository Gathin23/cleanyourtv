package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** glass_style from config.xml or a theme: rim, halo or material by name, glass for anything else. */
public class GlassStyleTest {

    @Test
    public void rimByNameAnyCase() {
        assertEquals(Config.GLASS_RIM, Config.glassStyle("rim"));
        assertEquals(Config.GLASS_RIM, Config.glassStyle(" Rim "));
    }

    @Test
    public void haloByNameAnyCase() {
        assertEquals(Config.GLASS_HALO, Config.glassStyle("halo"));
        assertEquals(Config.GLASS_HALO, Config.glassStyle("HALO "));
    }

    @Test
    public void materialByNameAnyCase() {
        assertEquals(Config.GLASS_MATERIAL, Config.glassStyle("material"));
        assertEquals(Config.GLASS_MATERIAL, Config.glassStyle(" Material "));
    }

    @Test
    public void anythingElseIsGlass() {
        assertEquals(Config.GLASS_DEFAULT, Config.glassStyle("glass"));
        assertEquals(Config.GLASS_DEFAULT, Config.glassStyle(""));
        assertEquals(Config.GLASS_DEFAULT, Config.glassStyle(null));
        assertEquals(Config.GLASS_DEFAULT, Config.glassStyle("frosted"));
    }

    @Test
    public void darkRingColoursAreLiftedBrightOnesKept() {
        assertEquals(0xE50914, GlassView.visibleRing(0xE50914));   // Netflix red stays red
        assertEquals(0xFFFFFF, GlassView.visibleRing(0xFFFFFF));
        assertEquals(0x004DBF, GlassView.visibleRing(0x00337F));   // ARD navy -> clear blue, same hue
        assertEquals(0xBFBFBF, GlassView.visibleRing(0x000000));
    }
}
