#!/usr/bin/env python3
"""Draws afterglow's wallpapers/01-mint.jpg, 02-tide.jpg and 03-dusk.jpg: light rising out of black in the
visualizer's colours, with faint wave lines; our own, released CC0 1.0.

Usage: python3 make_wallpapers.py   (needs Pillow; writes wallpapers/ next to this file)
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
W, H = 1920, 1080

LOOKS = {
    "01-mint": ((124, 255, 203), (138, 92, 255), 11),
    "02-tide": ((70, 200, 255), (60, 50, 200), 22),
    "03-dusk": ((255, 110, 170), (120, 60, 230), 33),
}


def bloom(size, center, radius, color, strength):
    layer = Image.new("RGB", size, (0, 0, 0))
    cx, cy = center
    rx, ry = radius
    ImageDraw.Draw(layer).ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=tuple(int(c * strength) for c in color))
    return layer.filter(ImageFilter.GaussianBlur(max(rx, ry) * 0.45))


def waves(rnd, color):
    layer = Image.new("RGB", (W, H), (0, 0, 0))
    d = ImageDraw.Draw(layer)
    for k in range(7):
        base = H * (0.58 + 0.05 * k)
        amp = 30 + 14 * k
        freq = 1.4 + rnd.random() * 1.2
        phase = rnd.random() * math.tau
        pts = [(x, base + amp * math.sin(freq * x / W * math.tau + phase) * math.sin(math.pi * x / W))
               for x in range(-20, W + 21, 12)]
        d.line(pts, fill=tuple(int(c * (0.10 - 0.01 * k)) for c in color), width=2)
    return layer.filter(ImageFilter.GaussianBlur(1.2))


def grain(rnd):
    """Fine noise, so the dark gradients do not band on a 16-bit wallpaper."""
    noise = Image.new("L", (W // 2, H // 2))
    noise.putdata([rnd.randint(0, 6) for _ in range((W // 2) * (H // 2))])
    return noise.resize((W, H)).convert("RGB")


def make(color, color2, seed):
    rnd = random.Random(seed)
    img = Image.new("RGB", (W, H), (2, 2, 6))
    img = ImageChops.add(img, bloom((W, H), (W * 0.72, H * 1.05), (W * 0.55, H * 0.45), color2, 0.55))
    img = ImageChops.add(img, bloom((W, H), (W * 0.35, H * 1.1), (W * 0.45, H * 0.35), color, 0.42))
    img = ImageChops.add(img, bloom((W, H), (W * (0.6 + 0.2 * rnd.random()), H * 0.15), (W * 0.3, H * 0.2), color2, 0.12))
    img = ImageChops.add(img, waves(rnd, color))
    return ImageChops.add(img, grain(rnd))


def main():
    out = HERE / "wallpapers"
    out.mkdir(exist_ok=True)
    for name, (color, color2, seed) in LOOKS.items():
        make(color, color2, seed).save(out / f"{name}.jpg", quality=92)


if __name__ == "__main__":
    main()
