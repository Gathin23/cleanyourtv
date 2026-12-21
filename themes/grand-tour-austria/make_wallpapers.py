#!/usr/bin/env python3
"""Draws the wallpapers of grand-tour-austria from code alone (austria.py): travel posters of the nine Austrian
provinces, the Semmering viaduct and the Grossglockner, each at dawn, at dusk and at night.

    python3 make_wallpapers.py            # needs pycairo, Pillow and NumPy; writes wallpapers/
    python3 make_wallpapers.py tirol      # only the pictures whose name contains "tirol"

The titles are set in Outfit (SIL Open Font License); FONT=<file> names it if it is not beside this script."""
import os
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import cairo
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from austria import G, H, SCENES, W

HERE = Path(__file__).resolve().parent
OUT = HERE / "wallpapers"
FONT = os.environ.get("FONT", str(HERE / "outfit.ttf"))

MOODS = {
    "morning": dict(
        top="#173A56", low="#F0B79A", sun="#FFE7C0", moon=False, stars=False, lit=.12, cloud="#F3C6AE",
        far="#8E8CA3", mid="#5F7590", rock="#8F8DA0", rock2="#5A6484", snow="#FFEBDC", snow2="#A9B2CC",
        wall="#F2DCC0", wall2="#A98F92", ochre="#E9B565", ochre2="#A97755", rose="#D98A78", rose2="#96606A",
        sage="#9DB59A", sage2="#66807F", wood="#9A6248", wood2="#5F3F40", roof="#B5523E", roof2="#74383F",
        slate="#5E6E80", slate2="#3C4A60", copper="#6FA394", copper2="#43706F", gold="#F2C14E", gold2="#B0802F",
        steel="#7A3038", green="#5E8562", green2="#3C6158", pine="#2E5150", pine2="#213F44", ground="#1D343B",
        water="#2B5870", water2="#4A7A8D", glint="#F0B79A", pane="#4A5468", window="#FFD98A", accent="#C8402F",
        ink="#1B2634", face="#26364A", hole="#6D7C92", sail="#FFF1DE", reed="#B08A52", reed2="#7A6044", beak="#D8543A",
        title="#F7E3C8"),
    "evening": dict(
        top="#1E1838", low="#F58A4B", sun="#FFD27A", moon=False, stars=False, lit=.5, cloud="#E06D54",
        far="#8A4560", mid="#5A3258", rock="#8C4C62", rock2="#46284F", snow="#FFB98A", snow2="#925C80",
        wall="#F4B884", wall2="#824C5E", ochre="#EC9A4C", ochre2="#8A4A48", rose="#CC6257", rose2="#74384E",
        sage="#9A8A6A", sage2="#574A58", wood="#7E4238", wood2="#472736", roof="#9C3636", roof2="#562138",
        slate="#574160", slate2="#342646", copper="#5F7F78", copper2="#38475A", gold="#FFC24A", gold2="#B36A28",
        steel="#4E1C34", green="#5F4E4A", green2="#3C2E44", pine="#33233E", pine2="#251A32", ground="#1D142A",
        water="#3A2448", water2="#6A3A56", glint="#FF9A54", pane="#3A2A46", window="#FFE08A", accent="#D8372C",
        ink="#170F22", face="#2A1C38", hole="#5C3558", sail="#FFD9B0", reed="#A8683C", reed2="#5C3A3A", beak="#E8492E",
        title="#FFD3A0"),
    "night": dict(
        top="#050A1C", low="#24446E", sun="#F6EFD2", moon=True, stars=True, lit=.62, cloud="#1D3658",
        far="#1B3154", mid="#142644", rock="#31496F", rock2="#182A4A", snow="#A9BEDC", snow2="#4C658F",
        wall="#7388A8", wall2="#33456A", ochre="#6F7690", ochre2="#333E5E", rose="#5F5F84", rose2="#2D3256",
        sage="#4F6E84", sage2="#28405C", wood="#3A3F5C", wood2="#1E2440", roof="#3C3A60", roof2="#1E2142",
        slate="#2F4468", slate2="#192A48", copper="#3C6C7C", copper2="#20405A", gold="#E8B44C", gold2="#8C6A34",
        steel="#6A3A56", green="#1D3A4C", green2="#12283C", pine="#0D2034", pine2="#091829", ground="#081222",
        water="#0C1C36", water2="#1C3558", glint="#7F97B8", pane="#1A2848", window="#FFD070", accent="#B23A3A",
        ink="#050B18", face="#0E1930", hole="#16294A", sail="#B9C8DE", reed="#4C5468", reed2="#242F48", beak="#B8503E",
        title="#C9D6EA"),
}


def title(img, name, sub, colour):
    d = ImageDraw.Draw(img)
    big, small = ImageFont.truetype(FONT, 46), ImageFont.truetype(FONT, 25)
    for f, w in ((big, 500), (small, 400)):
        try:
            f.set_variation_by_axes([w])
        except OSError:
            pass
    x = 118
    for ch in name.upper():
        d.text((x, 1024), ch, font=big, fill=colour, anchor="ls")
        x += big.getlength(ch) + 10
    x, sub = 1802, sub.upper()
    x -= sum(small.getlength(c) + 4 for c in sub) - 4
    for ch in sub:
        d.text((x, 1022), ch, font=small, fill=colour, anchor="ls")
        x += small.getlength(ch) + 4


def make(job):
    key, i, mood = job
    _, draw, name, sub = SCENES[i]
    pal = dict(MOODS[mood])
    s = cairo.ImageSurface(cairo.FORMAT_RGB24, W * 2, H * 2)
    c = cairo.Context(s)
    c.scale(2, 2)
    draw(G(c, pal))
    a = np.frombuffer(s.get_data(), np.uint8).reshape(H * 2, W * 2, 4)[:, :, 2::-1]
    img = Image.fromarray(a.copy()).resize((W, H), Image.Resampling.BOX)
    # Darker where the launcher writes (the top) and behind the dock, and a trace of paper grain.
    y = np.linspace(0, 1, H)[:, None, None]
    shade = 1 - .34 * np.clip(1 - y / .30, 0, 1) - .30 * np.clip((y - .64) / .36, 0, 1)
    grain = np.random.default_rng(i).normal(0, 1.7, (H, W, 1))
    f = np.asarray(img, np.float32) * shade + grain
    img = Image.fromarray(np.clip(f, 0, 255).astype(np.uint8))
    title(img, name, sub, pal["title"])
    img.save(OUT / f"{key}.jpg", quality=84, optimize=True, progressive=False)
    return f"{key}.jpg"


def main():
    want = sys.argv[1] if len(sys.argv) > 1 else ""
    OUT.mkdir(exist_ok=True)
    jobs = [(f"{n}-{m}", i, m) for i, (n, *_) in enumerate(SCENES) for m in MOODS]
    with ProcessPoolExecutor() as ex:
        for name in ex.map(make, [j for j in jobs if want in j[0]]):
            print(name)
    (OUT / "captions.txt").write_text("".join(
        f"{n}-{m}.jpg\t{t} · {s}\n" for n, _, t, s in SCENES for m in MOODS), encoding="utf-8")


if __name__ == "__main__":
    main()
