"""Draw the light marble with gold veins in wallpaper.jpg (1280x720). Needs numpy and Pillow.

Usage: python make_wallpaper.py wallpaper.jpg
"""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H, S = 1280, 720, 2
w, h = W * S, H * S
rng = np.random.default_rng(2212)

def noise(cells, seed_rng):
    a = seed_rng.random((max(2, round(cells * h / w)) + 1, cells + 1)).astype(np.float32)
    return np.asarray(Image.fromarray(a).resize((w, h), Image.BICUBIC))

def fbm(start, octaves, seed_rng, gain=0.55):
    out, amp, tot = np.zeros((h, w), np.float32), 1.0, 0.0
    for i in range(octaves):
        out += amp * noise(start * 2 ** i, seed_rng); tot += amp; amp *= gain
    return out / tot

def norm(a):
    return (a - a.min()) / (a.max() - a.min())

yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
# Stone relief: raking light over a height map
height = fbm(5, 7, rng)
gy, gx = np.gradient(height)
relief = np.clip((-gx * 0.8 - gy) * 95, -1, 1)
cloud = norm(fbm(3, 5, rng))
warp = fbm(2, 3, rng) - 0.5
# Soft grey marble veins
grey = 1 - np.abs(np.sin((xx * 0.75 + yy * 1.1) / w * 9 + warp * 8))
grey = np.clip(grey, 0, 1) ** 9 * norm(fbm(4, 3, rng))

base = np.array([246, 242, 235], np.float32)
shade = np.array([222, 214, 204], np.float32)
img = base + (shade - base) * (cloud ** 1.6)[..., None]
img -= grey[..., None] * np.array([34, 34, 33], np.float32)
img += relief[..., None] * 9

# Gold veins: broken paths of varying width
def vein(p0, p1, rough, thick, r):
    pts = [np.array(p0, float), np.array(p1, float)]
    disp = rough
    for _ in range(8):
        new = [pts[0]]
        for a, b in zip(pts, pts[1:]):
            d = b - a; n = np.array([-d[1], d[0]]) / (np.hypot(*d) + 1e-6)
            new += [(a + b) / 2 + n * r.normal(0, disp), b]
        pts, disp = new, disp * 0.56
    t = np.linspace(0, 1, len(pts))
    k = np.convolve(np.pad(r.random(len(pts)), 12, mode='edge'), np.ones(25) / 25, 'valid')
    k = (k - k.min()) / (k.max() - k.min() + 1e-6)
    return pts, thick * (0.18 + 1.1 * k ** 2) * (0.35 + 0.65 * np.sin(np.pi * np.clip(t * 0.9 + 0.05, 0, 1)))

mask = Image.new('L', (w, h), 0); dr = ImageDraw.Draw(mask)
def draw(pts, wd):
    for (a, b, t) in zip(pts, pts[1:], wd):
        t = max(1.4, t)
        dr.line([tuple(a), tuple(b)], fill=255, width=max(1, round(t)))
        dr.ellipse([b[0]-t/2, b[1]-t/2, b[0]+t/2, b[1]+t/2], fill=255)
main = [((0.60, -0.04), (0.43, 1.04), 62, 21), ((0.985, -0.04), (0.80, 1.04), 56, 15), ((-0.03, 0.30), (0.20, 1.04), 50, 13)]
for a, b, rough, th in main:
    pts, wd = vein((a[0]*w, a[1]*h), (b[0]*w, b[1]*h), rough, th, rng); draw(pts, wd)
    for _ in range(3):
        i = int(rng.integers(40, len(pts) - 60)); o = pts[i]
        ang = rng.choice([-1, 1]) * rng.uniform(0.5, 1.1) + np.pi / 2
        L = rng.uniform(0.10, 0.22) * w
        bp, bw = vein(o, o + np.array([np.cos(ang), np.sin(ang)]) * L, 22, 4.5, rng)
        # no small veins behind the focused app name
        if not any(80*S < q[0] < 370*S and 340*S < q[1] < 445*S for q in bp): draw(bp, bw)
m = np.asarray(mask.filter(ImageFilter.GaussianBlur(1.1)), np.float32) / 255
# Slightly uneven edges, like gold leaf
edge = norm(fbm(90, 3, rng)); m = np.clip(m * 1.35 - edge * 0.35, 0, 1)

grain = norm(fbm(160, 3, rng)); sheen = norm(fbm(9, 4, rng))
dark, mid, light = (np.array(c, np.float32) for c in ([134, 94, 28], [198, 152, 62], [244, 214, 138]))
g = np.clip(0.62 * sheen + 0.38 * grain, 0, 1)[..., None]
gold = np.where(g < .5, dark + (mid - dark) * g * 2, mid + (light - mid) * (g - .5) * 2)
# Engraved look: shadow on one side, light on the other
soft = np.asarray(Image.fromarray((m * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(5)), np.float32) / 255
img -= np.roll(soft, (4, 4), (0, 1))[..., None] * np.array([30, 34, 40], np.float32)
img += np.roll(soft, (-5, -5), (0, 1))[..., None] * 9
img = img * (1 - m[..., None]) + gold * m[..., None]

out = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
a = np.asarray(out, np.float32) + rng.normal(0, 1.1, (H, W, 1))
Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(sys.argv[1], quality=93, subsampling=0)
