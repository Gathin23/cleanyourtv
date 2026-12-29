"""Draw the six neon-nights wallpapers (1920x1080): digital rain, synthwave, nebula, neon city, circuits, northern lights.

    python3 make_wallpapers.py [folder]      default: the wallpapers/ folder beside this script

Needs Pillow and NumPy. Every picture keeps the clock and the top bar readable and darkens towards the bottom rows.
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1920, 1080


def fbm(seed, octaves=6, base=4):
    """Fractal value noise in 0..1, shape (H, W)."""
    rng = np.random.default_rng(seed)
    out = np.zeros((H, W), np.float32)
    amp, total = 1.0, 0.0
    for o in range(octaves):
        n = base * 2 ** o
        grid = rng.random((n + 1, int(n * W / H) + 2)).astype(np.float32)
        layer = Image.fromarray((grid * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)
        out += amp * np.asarray(layer, np.float32) / 255
        total += amp
        amp *= 0.5
    return out / total


def readable(img, top=0.55, bottom=0.75):
    """Darken the top band (clock, buttons) and the bottom (dock) so the launcher stays legible."""
    y = np.linspace(0, 1, H)[:, None]
    shade = np.clip(1 - y / 0.26, 0, 1) * top + np.clip((y - 0.58) / 0.42, 0, 1) * bottom
    arr = np.asarray(img.convert("RGB"), np.float32) * (1 - np.clip(shade, 0, 0.92))[..., None]
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8))


def stars(draw, rng, count, ymax=H, big=0.02):
    for _ in range(count):
        x, y = rng.uniform(0, W), rng.uniform(0, ymax)
        b = int(rng.uniform(90, 255))
        if rng.random() < big:
            r = rng.uniform(1.4, 2.4)
            draw.ellipse([x - r, y - r, x + r, y + r], fill=(b, b, min(255, b + 20)))
        else:
            draw.point((x, y), fill=(b, b, min(255, b + 25)))


def synthwave():
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    horizon = int(H * 0.58)
    for y in range(horizon):
        t = y / horizon
        d.line([(0, y), (W, y)], fill=(int(10 + 70 * t ** 1.6), int(4 + 10 * t), int(30 + 60 * t)))
    for y in range(horizon, H):
        t = (y - horizon) / (H - horizon)
        d.line([(0, y), (W, y)], fill=(int(30 * (1 - t)), 0, int(40 * (1 - t) + 8)))
    stars(d, random.Random(80), 260, horizon - 120)
    # Sun: a striped gradient disc, cut by horizontal gaps that widen towards the horizon.
    cx, cy, r = W // 2, horizon - 90, 250
    sun = Image.new("RGB", (W, H))
    sd = ImageDraw.Draw(sun)
    for y in range(cy - r, horizon):
        t = (y - (cy - r)) / (2 * r)
        half = math.sqrt(max(0, r * r - (y - cy) ** 2))
        s0 = cy - int(r * 0.15)
        gap = y > s0 and (y - s0) % 30 < 3 + (y - s0) // 22
        if not gap:
            sd.line([(cx - half, y), (cx + half, y)], fill=(255, int(220 - 180 * t), int(90 + 80 * t)))
    glow = sun.filter(ImageFilter.GaussianBlur(60))
    img = Image.fromarray(np.clip(np.asarray(img, np.int32) + np.asarray(glow, np.int32) * 0.8
                                  + np.asarray(sun, np.int32), 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    # Mountains in silhouette with a neon rim.
    rng = random.Random(7)
    for depth, colour, rim in ((0.75, (22, 6, 40), (140, 40, 200)), (1.0, (12, 2, 24), (255, 60, 200))):
        pts, x = [(0, horizon)], 0
        while x < W:
            x += rng.randint(60, 160)
            far = abs(x - cx) / (W / 2)
            pts.append((x, horizon - rng.randint(10, 60) - int(160 * depth * far ** 1.4)))
        pts.append((W, horizon))
        d.polygon(pts, fill=colour)
        d.line(pts[1:-1], fill=rim, width=2)
    # Perspective grid.
    grid = Image.new("RGB", (W, H))
    gd = ImageDraw.Draw(grid)
    for i in range(-30, 31):
        gd.line([(cx + i * 18, horizon), (cx + i * 260, H)], fill=(255, 40, 200), width=2)
    for k in range(1, 22):
        y = horizon + (H - horizon) * (k / 21) ** 2.2
        gd.line([(0, y), (W, y)], fill=(255, 40, 200), width=2)
    grid = Image.fromarray(np.clip(np.asarray(grid, np.int32) + np.asarray(grid.filter(ImageFilter.GaussianBlur(5)),
                                                                           np.int32) * 2, 0, 255).astype(np.uint8))
    img = Image.fromarray(np.maximum(np.asarray(img), np.asarray(grid)))
    return readable(img, 0.45, 0.65)


def nebula():
    n1, n2, n3 = fbm(11), fbm(23), fbm(37, base=2)
    ridge = 1 - np.abs(n1 * 2 - 1)
    cloud = np.clip((ridge ** 3) * 1.6 * n3 - 0.12, 0, 1)
    blue = np.array([30, 90, 255], np.float32)
    magenta = np.array([200, 40, 200], np.float32)
    teal = np.array([20, 200, 190], np.float32)
    mix = n2[..., None]
    colour = blue * (1 - mix) + magenta * mix
    colour = colour * 0.8 + teal * np.clip(n3 - 0.55, 0, 1)[..., None] * 1.6
    arr = np.full((H, W, 3), (4, 3, 12), np.float32) + colour * cloud[..., None] * 0.9
    img = Image.fromarray(arr.clip(0, 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    rng = random.Random(3)
    stars(d, rng, 2600, big=0.0)
    flares = Image.new("RGB", (W, H))
    fd = ImageDraw.Draw(flares)
    for _ in range(7):
        x, y = rng.uniform(80, W - 80), rng.uniform(260, H * 0.7)
        r = rng.uniform(1.5, 3)
        fd.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255))
        fd.line([(x - 9 * r, y), (x + 9 * r, y)], fill=(70, 80, 120), width=1)
    flares = Image.fromarray(np.clip(np.asarray(flares, np.int32) + np.asarray(flares.filter(ImageFilter.GaussianBlur(4)),
                                                                               np.int32) * 3, 0, 255).astype(np.uint8))
    img = Image.fromarray(np.maximum(np.asarray(img), np.asarray(flares)))
    return readable(img, 0.4, 0.6)


def city():
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=(int(8 + 40 * t), int(6 + 12 * t), int(22 + 40 * t)))
    rng = random.Random(2049)
    neon = [(255, 40, 160), (0, 220, 255), (255, 170, 0), (180, 60, 255)]
    for layer, (dark, top_min, top_max, win) in enumerate(((22, 260, 520, 0.18), (14, 380, 700, 0.3),
                                                           (8, 560, 880, 0.42))):
        x = -40
        while x < W:
            bw = rng.randint(70, 190 - layer * 20)
            top = rng.randint(top_min, top_max)
            d.rectangle([x, top, x + bw, H], fill=(dark, dark // 2 + 2, dark + 10))
            for wy in range(top + 14, H, 18 - layer * 2):
                for wx in range(x + 8, x + bw - 8, 14 - layer * 2):
                    if rng.random() < win * 0.5:
                        c = rng.choice([(255, 200, 120), (120, 220, 255), (255, 120, 200)])
                        f = 0.35 + 0.25 * layer
                        d.rectangle([wx, wy, wx + 5, wy + 7], fill=tuple(int(v * f) for v in c))
            if rng.random() < 0.35 and layer > 0:
                c = rng.choice(neon)
                sx, sy = x + rng.randint(6, max(7, bw - 30)), top + rng.randint(20, 120)
                d.rectangle([sx, sy, sx + 10, sy + rng.randint(60, 160)], fill=c)
            x += bw + rng.randint(-10, 20)
    glow = img.filter(ImageFilter.GaussianBlur(14))
    img = Image.fromarray(np.clip(np.asarray(img, np.int32) + np.asarray(glow, np.int32) * 0.9, 0, 255).astype(np.uint8))
    rain = Image.new("L", (W, H))
    rd = ImageDraw.Draw(rain)
    for _ in range(1600):
        x, y, ln = rng.uniform(0, W), rng.uniform(0, H), rng.uniform(14, 40)
        rd.line([(x, y), (x - ln * 0.18, y + ln)], fill=int(rng.uniform(40, 110)), width=1)
    rain_arr = np.asarray(rain, np.float32)[..., None] * np.array([0.6, 0.75, 1.0])
    haze = fbm(5, octaves=4, base=2)[..., None] * np.array([40, 20, 60])
    arr = np.asarray(img, np.float32) + rain_arr + haze * np.linspace(0.2, 1, H)[:, None, None]
    return readable(Image.fromarray(arr.clip(0, 255).astype(np.uint8)), 0.5, 0.6)


def circuits():
    img = Image.new("RGB", (W, H), (2, 6, 10))
    lines = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(lines)
    rng = random.Random(1982)
    step = 24
    for _ in range(85):
        x, y = rng.randrange(0, W, step), rng.randrange(0, H, step)
        c = (0, 220, 255) if rng.random() < 0.8 else (255, 140, 0)
        bright = rng.uniform(0.25, 0.75)
        c = tuple(int(v * bright) for v in c)
        pts = [(x, y)]
        direction = rng.choice([(1, 0), (-1, 0), (0, 1), (0, -1)])
        for _ in range(rng.randint(3, 9)):
            n = rng.randint(2, 14)
            x += direction[0] * n * step
            y += direction[1] * n * step
            pts.append((x, y))
            direction = rng.choice([(0, 1), (0, -1)]) if direction[0] else rng.choice([(1, 0), (-1, 0)])
        d.line(pts, fill=c, width=2, joint="curve")
        ex, ey = pts[-1]
        d.ellipse([ex - 5, ey - 5, ex + 5, ey + 5], outline=c, width=2)
        sx, sy = pts[0]
        d.ellipse([sx - 3, sy - 3, sx + 3, sy + 3], fill=c)
    for _ in range(12):
        x, y = rng.randrange(100, W - 200, step), rng.randrange(260, H - 200, step)
        w, h = rng.randint(3, 8) * step, rng.randint(2, 5) * step
        d.rectangle([x, y, x + w, y + h], outline=(0, 160, 200), width=2)
        for px in range(x + 12, x + w - 6, 12):
            d.line([(px, y - 8), (px, y)], fill=(0, 120, 160), width=2)
            d.line([(px, y + h), (px, y + h + 8)], fill=(0, 120, 160), width=2)
    glow = lines.filter(ImageFilter.GaussianBlur(8))
    arr = np.asarray(img, np.int32) + np.asarray(lines, np.int32) + np.asarray(glow, np.int32) * 1.4
    vignette = 1 - np.clip(np.hypot(np.linspace(-1, 1, W)[None, :], np.linspace(-1, 1, H)[:, None]) - 0.4, 0, 1) * 0.7
    arr = arr * vignette[..., None]
    return readable(Image.fromarray(arr.clip(0, 255).astype(np.uint8)), 0.6, 0.65)


def aurora():
    y = np.linspace(0, 1, H)[:, None]
    x = np.linspace(0, 1, W)[None, :]
    sky = np.zeros((H, W, 3), np.float32) + np.array([3, 6, 16]) + y[..., None] * np.array([6, 14, 30])
    n = fbm(42, octaves=5, base=3)
    curtains = np.zeros((H, W), np.float32)
    for k, (base_y, amp, freq, ph) in enumerate(((0.30, 0.10, 3.1, 0.2), (0.42, 0.08, 4.3, 1.7), (0.24, 0.06, 5.2, 3.1))):
        centre = base_y + amp * np.sin(x * freq * math.pi + ph) + 0.05 * (n.mean(axis=0)[None, :] - 0.5)
        dist = y - centre
        band = np.exp(-np.clip(dist, 0, None) * 9) * np.exp(-np.clip(-dist, 0, None) * 40) * (dist > -0.2)
        rays = 0.6 + 0.4 * np.sin(x * 260 + k * 2 + n * 12)
        curtains += band * rays * (0.9 - 0.2 * k)
    green = np.array([40, 255, 150], np.float32)
    violet = np.array([170, 60, 255], np.float32)
    tint = np.clip((0.36 - y) / 0.2, 0, 1)[..., None]
    colour = green * (1 - tint) + violet * tint
    sky += colour * curtains[..., None] * 0.75
    img = Image.fromarray(sky.clip(0, 255).astype(np.uint8))
    d = ImageDraw.Draw(img)
    stars(d, random.Random(9), 900, int(H * 0.7))
    rng = random.Random(4)
    for depth, colour_m in ((0.62, (10, 16, 28)), (0.72, (4, 7, 14))):
        pts, xx = [(0, H)], 0
        while xx <= W:
            pts.append((xx, H * depth + rng.randint(-90, 60) * (1.2 - depth)))
            xx += rng.randint(50, 140)
        pts += [(W, H * depth), (W, H)]
        d.polygon(pts, fill=colour_m)
    # Lake reflection of the sky under the mountains.
    refl_top = int(H * 0.82)
    sky_img = Image.fromarray(sky.clip(0, 255).astype(np.uint8))
    refl = sky_img.crop((0, refl_top - (H - refl_top), W, refl_top)).transpose(Image.FLIP_TOP_BOTTOM)
    refl = Image.fromarray((np.asarray(refl, np.float32) * 0.35).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3))
    img.paste(refl, (0, refl_top))
    return readable(img, 0.35, 0.55)


def glyph(rng, size):
    """One invented character: three to five straight strokes on a 4x5 grid, so no font is involved."""
    big = size * 4
    img = Image.new("L", (big, big))
    d = ImageDraw.Draw(img)
    gx = [big * (0.18 + 0.21 * i) for i in range(4)]
    gy = [big * (0.10 + 0.20 * i) for i in range(5)]
    width = max(4, big // 11)
    x, y = rng.randrange(4), rng.randrange(5)
    for _ in range(rng.randint(3, 5)):
        kind = rng.choice("hhvvd")
        if kind == "h":
            y, a, b = rng.randrange(5), rng.randrange(2), rng.randrange(2, 4)
            d.line([(gx[a], gy[y]), (gx[b], gy[y])], fill=255, width=width)
            x = b
        elif kind == "v":
            a, b = rng.randrange(2), rng.randrange(3, 5)
            d.line([(gx[x], gy[a]), (gx[x], gy[b])], fill=255, width=width)
            y = b
        else:
            nx, ny = rng.randrange(4), rng.randrange(5)
            d.line([(gx[x], gy[y]), (gx[nx], gy[ny])], fill=255, width=width)
            x, y = nx, ny
    return img.resize((size, size), Image.LANCZOS)


def digital_rain():
    rng = random.Random(1999)

    def layer(size, every, brightness, blur, head_chance):
        glyphs = [glyph(rng, size) for _ in range(48)]
        out = np.zeros((H, W, 3), np.float32)
        step = int(size * 1.15)
        for x in range(0, W - size, int(size * every)):
            if rng.random() < 0.15:
                continue
            length = rng.randint(8, H // step)
            head = rng.randint(0, H // step + length // 3)
            for i in range(length):
                y = (head - i) * step
                if y < 0 or y > H - size or (y < 230 and (x < 860 or x > 900)):
                    continue
                g = 255 * brightness * (1 - i / length) ** 1.3
                bright = i == 0 and rng.random() < head_chance
                colour = (min(255, g + 150), 255, min(255, g + 170)) if bright else (g * 0.12, g, g * 0.42)
                mask = np.asarray(rng.choice(glyphs), np.float32)[..., None] / 255
                out[y:y + size, x:x + size] = np.maximum(out[y:y + size, x:x + size], mask * np.array(colour))
        img = Image.fromarray(out.clip(0, 255).astype(np.uint8))
        return img.filter(ImageFilter.GaussianBlur(blur)) if blur else img

    far, mid, near = layer(16, 1.4, 0.5, 0.6, 0), layer(26, 1.6, 0.95, 0, 0.6), layer(44, 3.2, 0.7, 2.4, 0.5)
    glow = mid.filter(ImageFilter.GaussianBlur(9))
    arr = np.full((H, W, 3), (0, 7, 3), np.float32)
    for img, k in ((far, 1), (glow, 1.5), (near, 0.8), (mid, 1)):
        arr += np.asarray(img, np.float32) * k
    return readable(Image.fromarray(arr.clip(0, 255).astype(np.uint8)), 0.3, 0.4)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "wallpapers")
    os.makedirs(out, exist_ok=True)
    for name, fn in (("01-digital-rain", digital_rain), ("02-synthwave", synthwave), ("03-nebula", nebula),
                     ("04-neon-city", city), ("05-circuits", circuits), ("06-northern-lights", aurora)):
        path = os.path.join(out, name + ".jpg")
        fn().save(path, "JPEG", quality=84, optimize=True, progressive=True)
        print(name, os.path.getsize(path))


if __name__ == "__main__":
    main()
