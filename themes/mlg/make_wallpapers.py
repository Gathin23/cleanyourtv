#!/usr/bin/env python3
"""Draws the mlg theme's pictures: wallpapers/mlg1.jpg to mlg4.jpg and the fx/ sprites, our own, released CC0 1.0.

Usage: python3 make_wallpapers.py   (needs Pillow and fontconfig's fc-match; writes next to this file)
"""
import math
import random
import subprocess
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
W, H = 1920, 1080
DEW = (110, 255, 30)


def font_file(pattern):
    return subprocess.check_output(["fc-match", "-f", "%{file}", pattern]).decode()


BOLD = font_file("DejaVu Sans:bold")
IMPACT = font_file("Impact:bold")


def hitmarker(size, color=(255, 255, 255), width=None):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c = size / 2
    inner, outer = size * 0.12, size * 0.42
    width = width or max(3, size // 22)
    k = 1 / math.sqrt(2)
    for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
        d.line((c + dx * inner * k, c + dy * inner * k, c + dx * outer * k, c + dy * outer * k),
               fill=color + (255,), width=width)
    shadow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    shadow.paste((0, 0, 0, 200), mask=img.split()[3].filter(ImageFilter.MaxFilter(5)))
    return Image.alpha_composite(shadow, img)


def crisp_hitmarker(size):
    big = size * 4
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c, k = big / 2, 1 / math.sqrt(2)
    inner, outer = big * 0.13, big * 0.40
    for color, width in (((20, 20, 20, 255), 60), ((255, 255, 255, 255), 36)):
        for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            d.line((c + dx * inner * k, c + dy * inner * k, c + dx * outer * k, c + dy * outer * k),
                   fill=color, width=width)
    return img.resize((size, size), Image.LANCZOS)


def stroked_text(text, size, fill, stroke=(0, 0, 0), path=IMPACT):
    f = ImageFont.truetype(path, size)
    sw = max(2, size // 14)
    box = ImageDraw.Draw(Image.new("RGBA", (1, 1))).textbbox((0, 0), text, font=f, stroke_width=sw)
    img = Image.new("RGBA", (box[2] - box[0] + 8, box[3] - box[1] + 8), (0, 0, 0, 0))
    ImageDraw.Draw(img).text((4 - box[0], 4 - box[1]), text, font=f, fill=fill, stroke_width=sw, stroke_fill=stroke)
    return img


def dew_can(h):
    w = int(h * 0.52)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for x in range(w):
        shade = 0.55 + 0.45 * math.sin(math.pi * x / w) ** 0.6
        hi = 1.35 if 0.22 < x / w < 0.3 else 1
        col = (int(30 * shade * hi), int(190 * shade * hi), int(40 * shade * hi), 255)
        for y in range(int(h * 0.06), int(h * 0.94)):
            px[x, y] = col
    d = ImageDraw.Draw(img)
    d.ellipse((0, 0, w, h * 0.12), fill=(200, 200, 210, 255), outline=(120, 120, 130, 255), width=3)
    d.ellipse((w * 0.3, h * 0.025, w * 0.7, h * 0.09), fill=(150, 150, 160, 255))
    d.ellipse((0, h * 0.88, w, h), fill=(170, 170, 180, 255))
    d.polygon([(0, h * 0.62), (w, h * 0.42), (w, h * 0.5), (0, h * 0.7)], fill=(220, 20, 30, 255))
    label = stroked_text("DEW", int(h * 0.2), (255, 255, 255), (10, 60, 10)).rotate(90, expand=True)
    img.alpha_composite(label, ((w - label.width) // 2, int(h * 0.2)))
    return img


def chip(rnd, size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    pts = [(size * 0.5, size * 0.05), (size * 0.95, size * 0.9), (size * 0.05, size * 0.9)]
    d.polygon(pts, fill=(245, 140, 30, 255))
    d.line(pts + [pts[0]], fill=(200, 90, 10, 255), width=max(3, size // 40), joint="curve")
    for _ in range(40):
        u, v = rnd.random(), rnd.random()
        if u + v > 1:
            u, v = 1 - u, 1 - v
        x = pts[0][0] + u * (pts[1][0] - pts[0][0]) + v * (pts[2][0] - pts[0][0])
        y = pts[0][1] + u * (pts[1][1] - pts[0][1]) + v * (pts[2][1] - pts[0][1])
        r = size * rnd.uniform(0.008, 0.02)
        d.ellipse((x - r, y - r, x + r, y + r), fill=(190, 60, 10, 255))
    return img.filter(ImageFilter.SMOOTH)


def illuminati(size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, cy = size / 2, size * 0.58
    for i in range(24):
        a = 2 * math.pi * i / 24
        d.line((cx, cy, cx + math.cos(a) * size, cy + math.sin(a) * size), fill=(255, 230, 120, 70), width=size // 30)
    pts = [(size * 0.5, size * 0.12), (size * 0.92, size * 0.85), (size * 0.08, size * 0.85)]
    d.polygon(pts, fill=(235, 190, 40, 255), outline=(120, 80, 0, 255))
    d.line(pts + [pts[0]], fill=(120, 80, 0, 255), width=size // 45)
    ew, eh = size * 0.3, size * 0.13
    d.ellipse((cx - ew / 2, cy - eh / 2, cx + ew / 2, cy + eh / 2), fill=(255, 255, 255, 255),
              outline=(0, 0, 0, 255), width=size // 90)
    r = eh * 0.42
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(20, 20, 20, 255))
    return img


def deal_with_it(width):
    rows = ["XXXXXXXXXXXXXXXXXXXXXXXX",
            "XXXXXXXXXXXXXXXXXXXXXXXX",
            "  XWWXXXXX  XWWXXXXX    ",
            "  XXWWXXXX  XXWWXXXX    ",
            "   XXXXXX    XXXXXX     "]
    cell = width // len(rows[0])
    img = Image.new("RGBA", (cell * len(rows[0]), cell * len(rows)), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != " ":
                col = (0, 0, 0, 255) if ch == "X" else (255, 255, 255, 255)
                d.rectangle((x * cell, y * cell, (x + 1) * cell - 1, (y + 1) * cell - 1), fill=col)
    return img


def airhorn(size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((size * 0.05, size * 0.4, size * 0.35, size * 0.85), radius=size // 12, fill=(220, 30, 30, 255))
    d.rectangle((size * 0.12, size * 0.33, size * 0.28, size * 0.42), fill=(40, 40, 40, 255))
    d.polygon([(size * 0.3, size * 0.5), (size * 0.95, size * 0.2), (size * 0.95, size * 0.95), (size * 0.3, size * 0.7)],
              fill=(235, 235, 240, 255), outline=(120, 120, 130, 255))
    d.ellipse((size * 0.88, size * 0.2, size * 1.0, size * 0.95), fill=(180, 180, 190, 255))
    return img


def flare(img, x, y, r, color):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((x - r, y - r, x + r, y + r), fill=color + (150,))
    d.line((x - r * 4, y, x + r * 4, y), fill=(255, 255, 255, 200), width=max(2, r // 8))
    img.alpha_composite(layer.filter(ImageFilter.GaussianBlur(r * 0.4)))
    ImageDraw.Draw(img).ellipse((x - r * 0.25, y - r * 0.25, x + r * 0.25, y + r * 0.25), fill=(255, 255, 255, 255))


def place(img, prop, x, y, angle=0):
    p = prop.rotate(angle, expand=True, resample=Image.BICUBIC)
    img.alpha_composite(p, (int(x - p.width / 2), int(y - p.height / 2)))


def background(top, bottom):
    img = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / H
        d.line((0, y, W, y), fill=tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,))
    return img


def safe_dim(img):
    """Darkens the clock corner and the dock band, where Home draws its own text and tiles."""
    shade = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(shade)
    d.rectangle((0, 0, 900, 230), fill=(0, 0, 0, 120))
    d.rectangle((0, 680, W, 960), fill=(0, 0, 0, 90))
    img.alpha_composite(shade.filter(ImageFilter.GaussianBlur(60)))


def mlg_one(rnd):
    img = background((60, 0, 90), (0, 70, 20))
    for _ in range(14):
        place(img, hitmarker(rnd.randint(60, 140)), rnd.randint(0, W), rnd.randint(0, H), rnd.randint(-20, 20))
    place(img, illuminati(440), 1500, 420, -8)
    place(img, dew_can(420), 1160, 470, 14)
    place(img, chip(rnd, 220), 1790, 760, 25)
    place(img, chip(rnd, 160), 980, 300, -30)
    place(img, airhorn(200), 800, 520, -15)
    place(img, deal_with_it(380), 1500, 470, -8)
    place(img, stroked_text("420 BLAZE IT", 110, DEW), 1330, 585, 6)
    place(img, stroked_text("NO SCOPE", 90, (255, 230, 0)), 470, 360, -10)
    flare(img, 1720, 260, 90, DEW)
    flare(img, 900, 520, 60, (255, 80, 220))
    safe_dim(img)
    return img


def mlg_two(rnd):
    img = background((255, 0, 150), (20, 0, 60))
    rays = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(rays)
    cx, cy = 1350, 470
    for i in range(36):
        a0, a1 = 2 * math.pi * i / 36, 2 * math.pi * (i + 0.5) / 36
        col = (120, 255, 30, 70) if i % 2 else (255, 230, 0, 60)
        d.polygon([(cx, cy), (cx + math.cos(a0) * 2500, cy + math.sin(a0) * 2500),
                   (cx + math.cos(a1) * 2500, cy + math.sin(a1) * 2500)], fill=col)
    img.alpha_composite(rays)
    place(img, illuminati(600), cx, cy - 20)
    for i, (x, y, a) in enumerate([(820, 380, -25), (1850, 360, 30), (1000, 640, 15), (1750, 640, -20)]):
        place(img, chip(rnd, 150 + 20 * (i % 2)), x, y, a)
    place(img, dew_can(330), 640, 470, -18)
    place(img, stroked_text("GET REKT", 130, (255, 255, 255)), 1350, 230, -4)
    place(img, stroked_text("OHHHHHH", 80, DEW), 760, 260, 12)
    for _ in range(10):
        place(img, hitmarker(rnd.randint(70, 150)), rnd.randint(500, W), rnd.randint(220, 680))
    flare(img, 1550, 300, 80, (255, 255, 255))
    safe_dim(img)
    return img


def mlg_three(rnd):
    img = background((0, 0, 0), (0, 50, 0))
    snipe = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(snipe)
    cx, cy, r = 1380, 450, 300
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=DEW + (255,), width=10)
    d.ellipse((cx - r * 0.55, cy - r * 0.55, cx + r * 0.55, cy + r * 0.55), outline=DEW + (160,), width=4)
    d.line((cx - r * 1.2, cy, cx + r * 1.2, cy), fill=DEW + (255,), width=5)
    d.line((cx, cy - r * 1.2, cx, cy + r * 1.2), fill=DEW + (255,), width=5)
    img.alpha_composite(snipe.filter(ImageFilter.GaussianBlur(6)))
    img.alpha_composite(snipe)
    place(img, hitmarker(260, (255, 40, 40), 14), cx, cy)
    place(img, deal_with_it(300), cx, cy - 25)
    place(img, stroked_text("360 NO SCOPE", 100, (255, 230, 0)), cx, 615, 0)
    place(img, chip(rnd, 170), 700, 380, 20)
    place(img, dew_can(300), 860, 500, -10)
    place(img, airhorn(200), 1820, 300, 20)
    place(img, airhorn(160), 1880, 620, -160)
    safe_dim(img)
    return img


def glow(center, radius, color, alpha):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cx, cy = center
    ImageDraw.Draw(layer).ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=color + (alpha,))
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.6))


def smoke(rnd):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x, y = 1660, 700
    for i in range(70):
        x += rnd.uniform(-25, 30) + math.sin(i / 6) * 18
        y -= rnd.uniform(8, 16)
        r = 30 + i * 2.2
        col = (190, 170, 230) if i % 3 else (150, 255, 120)
        d.ellipse((x - r, y - r * 0.6, x + r, y + r * 0.6), fill=col + (max(4, 26 - i // 3),))
    for _ in range(40):
        cx, cy, r = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(80, 260)
        d.ellipse((cx - r, cy - r * 0.5, cx + r, cy + r * 0.5), fill=(170, 120, 230, 10))
    return layer.filter(ImageFilter.GaussianBlur(28))


def leaflet(base, angle, length, width):
    left, right = [], []
    n = 60
    for i in range(n + 1):
        t = i / n
        w = width * math.sin(math.pi * t) ** 0.9 * (1 - 0.35 * t)
        if 0.1 < t < 0.95:
            w += (3 if i % 2 else -3) * width / 40
        left.append((-w, -length * t))
        right.append((w, -length * t))
    a = math.radians(angle)
    bx, by = base
    return [(bx + px * math.cos(a) - py * math.sin(a), by + px * math.sin(a) + py * math.cos(a))
            for px, py in left + right[::-1]]


def leaf(base, scale):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for angle, frac in [(-100, 0.35), (100, 0.35), (-62, 0.62), (62, 0.62), (-30, 0.85), (30, 0.85), (0, 1.0)]:
        d.polygon(leaflet(base, angle, 380 * scale * frac, 46 * scale * frac), fill=DEW + (255,))
    bx, by = base
    d.line((bx, by, bx + 6, by + 110 * scale), fill=DEW + (255,), width=int(10 * scale))
    for angle, frac in [(-62, 0.62), (62, 0.62), (-30, 0.85), (30, 0.85), (0, 1.0)]:
        a = math.radians(angle)
        length = 380 * scale * frac * 0.85
        d.line((bx, by, bx + length * math.sin(a), by - length * math.cos(a)), fill=(40, 120, 10, 255), width=3)
    return layer


def neon_text(text, pos, size, color):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(layer).text(pos, text, font=ImageFont.truetype(BOLD, size), fill=color + (255,))
    return layer


def leaf_420(rnd):
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        for x in range(W):
            t = min(1, max(0, (x / W) * 0.6 + (1 - y / H) * 0.6 - 0.1))
            px[x, y] = (int(8 + 52 * t), int(2 + 8 * t), int(14 + 80 * t))
    img = img.convert("RGBA")
    img = Image.alpha_composite(img, glow((1640, 460), 340, DEW, 70))
    img = Image.alpha_composite(img, glow((1200, 330), 300, (170, 60, 255), 90))
    img = Image.alpha_composite(img, smoke(rnd))
    lf = leaf((1660, 610), 0.85)
    for blur in (22, 6):
        img = Image.alpha_composite(img, lf.filter(ImageFilter.GaussianBlur(blur)))
    img = Image.alpha_composite(img, lf)
    txt = neon_text("420", (980, 250), 200, DEW)
    for blur in (26, 8):
        img = Image.alpha_composite(img, txt.filter(ImageFilter.GaussianBlur(blur)))
    img = Image.alpha_composite(img, neon_text("420", (980, 250), 200, (225, 255, 200)))
    sub = neon_text("STAY LIFTED", (1000, 475), 50, (200, 140, 255))
    img = Image.alpha_composite(img, sub.filter(ImageFilter.GaussianBlur(10)))
    return Image.alpha_composite(img, sub)


def main():
    (HERE / "wallpapers").mkdir(exist_ok=True)
    (HERE / "fx").mkdir(exist_ok=True)
    crisp_hitmarker(256).save(HERE / "fx" / "focus.png")
    select = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    select.alpha_composite(hitmarker(512, (255, 40, 40), 22))
    top = stroked_text("360", 150, (255, 230, 0))
    bottom = stroked_text("NO SCOPE", 90, DEW)
    select.alpha_composite(top, ((512 - top.width) // 2, 110))
    select.alpha_composite(bottom, ((512 - bottom.width) // 2, 290))
    select.save(HERE / "fx" / "select.png")
    for name, make, seed in (("mlg1", mlg_one, 1), ("mlg2", mlg_two, 2), ("mlg3", mlg_three, 3), ("mlg4", leaf_420, 420)):
        make(random.Random(seed)).convert("RGB").save(HERE / "wallpapers" / f"{name}.jpg", quality=90)


if __name__ == "__main__":
    main()
