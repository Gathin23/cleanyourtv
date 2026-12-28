#!/usr/bin/env python3
"""Generate the static 1920x1080 PrismUI fallback wallpaper (CC0 / MIT)."""
import math
from pathlib import Path
from PIL import Image, ImageFilter

W, H = 1920, 1080
SW, SH = 320, 180

def screen_blend(base, add, alpha):
    return int(round(255 - (255 - base) * (255 - add * alpha) / 255.0))

img = Image.new("RGB", (SW, SH))
px = img.load()

orbs = [
    (0.28 * SW, 0.34 * SH, 0.44 * SW, (0, 212, 255), 0.34),     # Prism Cyan
    (0.70 * SW, 0.40 * SH, 0.48 * SW, (124, 58, 237), 0.36),    # Iridescent Violet
    (0.80 * SW, 0.72 * SH, 0.38 * SW, (236, 72, 153), 0.28),    # Soft Magenta
    (0.46 * SW, 0.82 * SH, 0.46 * SW, (37, 99, 235), 0.34),     # Sapphire behind dock
    (0.24 * SW, 0.78 * SH, 0.34 * SW, (45, 212, 191), 0.24),    # Teal caustic
]

for y in range(SH):
    fy = y / (SH - 1)
    # Deep obsidian-indigo vertical base
    br = int(4 + 5 * math.sin(fy * math.pi))
    bg = int(7 + 5 * math.sin(fy * math.pi))
    bb = int(16 + 13 * math.sin(fy * math.pi))
    # Subtle top/bottom vignette
    vig = 1.0
    if fy < 0.22:
        vig = 0.65 + 0.35 * (fy / 0.22)
    elif fy > 0.80:
        vig = 0.60 + 0.40 * ((1.0 - fy) / 0.20)
    for x in range(SW):
        r, g, b = br, bg, bb
        for cx, cy, rad, (cr, cg, cb), strength in orbs:
            d = math.hypot(x - cx, y - cy) / rad
            if d < 1.0:
                falloff = (1.0 - d * d) ** 2
                a = strength * falloff
                r = screen_blend(r, cr, a)
                g = screen_blend(g, cg, a)
                b = screen_blend(b, cb, a)
        px[x, y] = (
            max(0, min(255, int(r * vig))),
            max(0, min(255, int(g * vig))),
            max(0, min(255, int(b * vig))),
        )

out = img.resize((W, H), Image.Resampling.BICUBIC).filter(ImageFilter.GaussianBlur(radius=4))
target = Path(__file__).resolve().parent / "wallpaper.jpg"
out.save(target, "JPEG", quality=88, optimize=True, progressive=True)
print(f"Wrote {target} ({target.stat().st_size // 1024} KB)")
