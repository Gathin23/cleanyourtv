package com.gathin.villagesanctuary;

/** Mutable color palette populated in-place per frame (zero allocations during rendering). */
final class SanctuaryPalette {
    int skyTop;
    int skyMid;
    int skyHorizon;
    int cloudLit;
    int cloudShade;
    int celestial;
    int celestialHalo;
    int distantTrees;
    int midTreeLit;
    int midTreeDark;
    int meadowLit;
    int meadowMid;
    int meadowShade;
    int dirtLit;
    int dirtDark;
    int templeLit;
    int templeShade;
    int flagColor;
    int pondDeep;
    int pondSurface;
    int pondHighlight;
    int thatchLit;
    int thatchMid;
    int thatchShade;
    int mudLit;
    int mudShade;
    int mudSkirt;
    int woodDark;
    int barkLit;
    int barkMid;
    int barkDark;
    int leafLit;
    int leafMid;
    int leafDark;
    int bushLit;
    int bushDark;
    int potClay;
    int mistColor;

    void copyFrom(SanctuaryPalette s) {
        skyTop = s.skyTop;
        skyMid = s.skyMid;
        skyHorizon = s.skyHorizon;
        cloudLit = s.cloudLit;
        cloudShade = s.cloudShade;
        celestial = s.celestial;
        celestialHalo = s.celestialHalo;
        distantTrees = s.distantTrees;
        midTreeLit = s.midTreeLit;
        midTreeDark = s.midTreeDark;
        meadowLit = s.meadowLit;
        meadowMid = s.meadowMid;
        meadowShade = s.meadowShade;
        dirtLit = s.dirtLit;
        dirtDark = s.dirtDark;
        templeLit = s.templeLit;
        templeShade = s.templeShade;
        flagColor = s.flagColor;
        pondDeep = s.pondDeep;
        pondSurface = s.pondSurface;
        pondHighlight = s.pondHighlight;
        thatchLit = s.thatchLit;
        thatchMid = s.thatchMid;
        thatchShade = s.thatchShade;
        mudLit = s.mudLit;
        mudShade = s.mudShade;
        mudSkirt = s.mudSkirt;
        woodDark = s.woodDark;
        barkLit = s.barkLit;
        barkMid = s.barkMid;
        barkDark = s.barkDark;
        leafLit = s.leafLit;
        leafMid = s.leafMid;
        leafDark = s.leafDark;
        bushLit = s.bushLit;
        bushDark = s.bushDark;
        potClay = s.potClay;
        mistColor = s.mistColor;
    }

    void lerpFrom(SanctuaryPalette a, SanctuaryPalette b, float t) {
        if (t <= 0f) {
            copyFrom(a);
            return;
        }
        if (t >= 1f) {
            copyFrom(b);
            return;
        }
        skyTop = lerpColor(a.skyTop, b.skyTop, t);
        skyMid = lerpColor(a.skyMid, b.skyMid, t);
        skyHorizon = lerpColor(a.skyHorizon, b.skyHorizon, t);
        cloudLit = lerpColor(a.cloudLit, b.cloudLit, t);
        cloudShade = lerpColor(a.cloudShade, b.cloudShade, t);
        celestial = lerpColor(a.celestial, b.celestial, t);
        celestialHalo = lerpColor(a.celestialHalo, b.celestialHalo, t);
        distantTrees = lerpColor(a.distantTrees, b.distantTrees, t);
        midTreeLit = lerpColor(a.midTreeLit, b.midTreeLit, t);
        midTreeDark = lerpColor(a.midTreeDark, b.midTreeDark, t);
        meadowLit = lerpColor(a.meadowLit, b.meadowLit, t);
        meadowMid = lerpColor(a.meadowMid, b.meadowMid, t);
        meadowShade = lerpColor(a.meadowShade, b.meadowShade, t);
        dirtLit = lerpColor(a.dirtLit, b.dirtLit, t);
        dirtDark = lerpColor(a.dirtDark, b.dirtDark, t);
        templeLit = lerpColor(a.templeLit, b.templeLit, t);
        templeShade = lerpColor(a.templeShade, b.templeShade, t);
        flagColor = lerpColor(a.flagColor, b.flagColor, t);
        pondDeep = lerpColor(a.pondDeep, b.pondDeep, t);
        pondSurface = lerpColor(a.pondSurface, b.pondSurface, t);
        pondHighlight = lerpColor(a.pondHighlight, b.pondHighlight, t);
        thatchLit = lerpColor(a.thatchLit, b.thatchLit, t);
        thatchMid = lerpColor(a.thatchMid, b.thatchMid, t);
        thatchShade = lerpColor(a.thatchShade, b.thatchShade, t);
        mudLit = lerpColor(a.mudLit, b.mudLit, t);
        mudShade = lerpColor(a.mudShade, b.mudShade, t);
        mudSkirt = lerpColor(a.mudSkirt, b.mudSkirt, t);
        woodDark = lerpColor(a.woodDark, b.woodDark, t);
        barkLit = lerpColor(a.barkLit, b.barkLit, t);
        barkMid = lerpColor(a.barkMid, b.barkMid, t);
        barkDark = lerpColor(a.barkDark, b.barkDark, t);
        leafLit = lerpColor(a.leafLit, b.leafLit, t);
        leafMid = lerpColor(a.leafMid, b.leafMid, t);
        leafDark = lerpColor(a.leafDark, b.leafDark, t);
        bushLit = lerpColor(a.bushLit, b.bushLit, t);
        bushDark = lerpColor(a.bushDark, b.bushDark, t);
        potClay = lerpColor(a.potClay, b.potClay, t);
        mistColor = lerpColor(a.mistColor, b.mistColor, t);
    }

    static int lerpColor(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t + 0.5f);
        int g = (int) (ag + (bg - ag) * t + 0.5f);
        int bl = (int) (ab + (bb - ab) * t + 0.5f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int tintOvercast(int col, float dim, int overcastTarget, float amount) {
        int dimmed = lerpColor(col, 0xFF101822, dim);
        return lerpColor(dimmed, overcastTarget, amount);
    }
}
