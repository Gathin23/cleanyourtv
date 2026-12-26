"""Austria in flat poster shapes: the nine provinces with their landmarks, the Semmering viaduct and the
Grossglockner. Every scene is drawn from code on a 1920x1080 canvas; a palette decides the light.
Used by make_wallpapers.py."""
import math
import random

W, H = 1920, 1080
BASE = 690          # the ground line: the dock covers what is below it


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


class G:
    """A small drawing helper around a cairo context. `fine` turns off details a coarse grid can't show."""

    def __init__(self, ctx, pal, fine=True):
        self.c, self.p, self.fine = ctx, {k: rgb(v) if isinstance(v, str) else v for k, v in pal.items()}, fine

    def col(self, c):
        self.c.set_source_rgb(*(self.p[c] if isinstance(c, str) else c))

    def poly(self, pts, c):
        self.c.move_to(*pts[0])
        for q in pts[1:]:
            self.c.line_to(*q)
        self.c.close_path()
        self.col(c)
        self.c.fill()

    def rect(self, x, y, w, h, c):
        self.c.rectangle(x, y, w, h)
        self.col(c)
        self.c.fill()

    def disc(self, x, y, r, c):
        self.c.new_sub_path()
        self.c.arc(x, y, r, 0, 2 * math.pi)
        self.col(c)
        self.c.fill()

    def ring(self, x, y, r, w, c):
        self.c.new_sub_path()
        self.c.arc(x, y, r, 0, 2 * math.pi)
        self.col(c)
        self.c.set_line_width(w)
        self.c.stroke()

    def line(self, pts, w, c, curve=False):
        self.c.move_to(*pts[0])
        for q in pts[1:]:
            self.c.line_to(*q)
        self.col(c)
        self.c.set_line_width(w)
        self.c.set_line_join(1)
        self.c.stroke()

    # --- building blocks -------------------------------------------------------------------------------
    def box(self, x, y, w, h, light="wall", dark="wall2", cut=.62):
        """A tower or house: x is the left edge, y the foot; the right part is in shade."""
        self.rect(x, y - h, w, h, light)
        self.rect(x + w * cut, y - h, w * (1 - cut), h, dark)

    def roof(self, x, y, w, h, light="roof", dark="roof2", cut=.62, over=6):
        """A pointed roof standing on y."""
        a = x + w / 2
        self.poly([(x - over, y), (a, y - h), (x + w + over, y)], light)
        self.poly([(x + w * cut, y), (a, y - h), (x + w + over, y)], dark)

    def ridge_roof(self, x, y, w, h, inset, light="roof", dark="roof2"):
        """A long roof seen from its side."""
        self.poly([(x - 6, y), (x + inset, y - h), (x + w - inset, y - h), (x + w + 6, y)], light)
        self.poly([(x + w - inset * 2.2, y), (x + w - inset, y - h), (x + w + 6, y)], dark)

    def windows(self, x, y, cols, rows, dx, dy, w=9, h=14, every=1.0, seed=1):
        if not self.fine:
            return
        r = random.Random(seed)
        for i in range(cols):
            for j in range(rows):
                lit = r.random() < self.p["lit"] * every
                self.rect(x + i * dx, y + j * dy, w, h, "window" if lit else "pane")

    def dome(self, x, y, r, tall=1.0, light="copper", dark="copper2"):
        """A dome with its centre foot at (x, y)."""
        for c, a, b in ((light, math.pi, 2 * math.pi), (dark, -math.pi / 2 + .35, 0)):
            self.c.save()
            self.c.translate(x, y)
            self.c.scale(1, tall)
            self.c.move_to(0, 0)
            self.c.arc(0, 0, r, a, b)
            self.c.close_path()
            self.c.restore()
            self.col(c)
            self.c.fill()

    def onion(self, x, y, r, h, light="copper", dark="copper2"):
        """An onion cap: foot centre (x, y), belly radius r, height h with its tip."""
        def shape(s0, s1):
            c = self.c
            c.move_to(x, y)
            if s0:
                c.line_to(x - r * .7, y)
                c.curve_to(x - r * 1.5, y - h * .28, x - r * .75, y - h * .5, x - r * .22, y - h * .62)
                c.line_to(x, y - h)
            else:
                c.line_to(x + r * .1, y)
                c.curve_to(x + r * .5, y - h * .3, x + r * .2, y - h * .5, x, y - h)
            if s1:
                c.line_to(x + r * .22, y - h * .62)
                c.curve_to(x + r * .75, y - h * .5, x + r * 1.5, y - h * .28, x + r * .7, y)
            c.close_path()
        shape(1, 1)
        self.col(light)
        self.c.fill()
        shape(0, 1)
        self.col(dark)
        self.c.fill()

    def house(self, x, y, w, h, rh, wall="wall", wall2="wall2", seed=1):
        """A gabled house, gable to the viewer."""
        self.box(x, y, w, h, wall, wall2)
        self.poly([(x, y - h), (x + w / 2, y - h - rh), (x + w, y - h)], wall)
        self.poly([(x - 8, y - h + 6), (x + w / 2, y - h - rh - 8), (x + w + 8, y - h + 6), (x + w + 8, y - h - 6),
                   (x + w / 2, y - h - rh - 24), (x - 8, y - h - 6)], "roof")
        self.poly([(x + w / 2, y - h - rh - 8), (x + w + 8, y - h + 6), (x + w + 8, y - h - 6),
                   (x + w / 2, y - h - rh - 24)], "roof2")
        n = max(1, int(w // 26))
        self.windows(x + w / 2 - (n - 1) * 11 - 4, y - h + 8, n, max(1, int(h // 30)), 22, 28, seed=seed)

    # --- landscape ---------------------------------------------------------------------------------------
    def sky(self, sx, sy, disc=46):
        """Hard-edged rings around the sun or moon, from the horizon's colour to the top's."""
        top, low = self.p["top"], self.p["low"]
        self.rect(0, 0, W, H, top)
        steps = 9 if self.fine else 3
        for i in range(steps):
            r = 1150 * (1 - i / steps) ** 1.25 + 90
            self.disc(sx, sy, r, mix(top, low, ((i + 1) / steps) ** 1.15) if self.fine else ("band%d" % i))
        if self.p["stars"] and self.fine:
            rr = random.Random(5)
            for _ in range(150):
                x, y, s = rr.uniform(0, W), rr.uniform(0, 520), rr.choice((1.2, 1.6, 2.3))
                if math.hypot(x - sx, y - sy) > 190:
                    self.disc(x, y, s, mix(top, (1, 1, 1), rr.uniform(.35, .8)))
        elif self.p["stars"]:
            rr = random.Random(5)
            for _ in range(46):
                self.rect(rr.randrange(80) * 24, rr.randrange(3, 40) * 14.4, 24, 14.4, "star")
        self.disc(sx, sy, disc, "sun")
        if self.p["moon"]:
            self.disc(sx + disc * .42, sy - disc * .2, disc * .86,
                      mix(top, low, .9) if self.fine else "band2")

    def ridge(self, y, amp, seed, c, step=48, x0=0, x1=W, foot=H):
        r = random.Random(seed)
        ph = [r.uniform(0, 6.28) for _ in range(5)]
        pts = [(x0, foot)]
        x = x0
        while x <= x1 + step:
            n = sum(math.sin(x / s + p) * k for s, p, k in zip((390, 210, 118, 67, 39), ph, (1, .6, .35, .2, .1)))
            pts.append((x, y - amp * (n / 2.2) + r.uniform(-.06, .06) * amp))
            x += step
        pts.append((x1 + step, foot))
        self.poly(pts, c)

    def peak(self, x, y, w, h, seed=1, snow=.42, rock="rock", rock2="rock2"):
        """A mountain: lit on its left, in shade on its right, with a snow cap."""
        r = random.Random(seed)
        top = (x, y - h)

        def edge(side, n=7):
            pts = []
            for i in range(1, n):
                t = i / n
                pts.append((x + side * w * (t ** 1.12) + r.uniform(-.03, .03) * w,
                            y - h * (1 - t) + r.uniform(-.025, .025) * h))
            return pts + [(x + side * w, y)]
        left, right = edge(-1), edge(1)
        spine = [(x + (.10 if i % 2 else -.05) * w * (i / 6) + w * .04 * i / 6, y - h * (1 - i / 6)) for i in range(1, 7)]
        self.poly([top] + left + right[::-1], rock)
        self.poly([top] + right + spine[::-1], rock2)
        if snow:
            def cut(pts):
                return [q for q in pts if q[1] < y - h * (1 - snow)]
            cl, cr, cs = cut(left), cut(right), cut(spine)
            zig = [(x - w * snow * .42, y - h * (1 - snow * .72)), (x - w * snow * .3, y - h * (1 - snow * 1.15)),
                   (x - w * snow * .12, y - h * (1 - snow * .8))]
            tip = cs[-1] if cs else (x, y - h * (1 - snow))
            self.poly([top] + cl + zig + [tip] + cs[::-1], "snow")
            zag = [(x + w * snow * .25, y - h * (1 - snow * .75)), (x + w * snow * .4, y - h * (1 - snow * 1.1))]
            self.poly([top] + cr + zag[::-1] + [tip] + cs[::-1], "snow2")

    def pine(self, x, y, h, c="pine", c2=None):
        w = h * .23
        if not self.fine:
            return self.poly([(x - w * 1.3, y), (x, y - h), (x + w * 1.3, y)], c)
        for i in range(4):
            t = i / 4
            ww = w * (1 - t * .72)
            yy = y - h * (.08 + t * .74)
            self.poly([(x - ww, yy), (x, yy - h * .36), (x + ww, yy)], c)
            if c2:
                self.poly([(x, yy), (x, yy - h * .36), (x + ww, yy)], c2)
        self.rect(x - h * .018, y - h * .1, h * .036, h * .1, c)

    def pines(self, x0, x1, y, h, n, seed, c="pine"):
        r = random.Random(seed)
        for _ in range(n):
            self.pine(r.uniform(x0, x1), y + r.uniform(0, 26), h * r.uniform(.6, 1.1), c)

    def water(self, y, seed=3, sx=None):
        self.rect(0, y, W, H - y, "water")
        r = random.Random(seed)
        for i in range(70 if self.fine else 16):
            yy = y + 6 + (985 - y) * r.random() ** 1.3
            ln = r.uniform(30, 150) * (.5 + (yy - y) / 260)
            x = (sx + r.gauss(0, 90)) if sx and r.random() < .5 else r.uniform(-40, W)
            hh = 3 if self.fine else 14.4
            self.rect(x - ln / 2, yy, ln, hh, "glint" if sx and abs(x - sx) < 130 else "water2")

    def cloud(self, x, y, s):
        if not self.fine:
            return
        for dx, dy, w in ((0, 0, 210), (40, -16, 130), (-52, 14, 170), (70, 14, 120)):
            self.c.new_sub_path()
            r = 8 * s
            X, Y, L = x + dx * s, y + dy * s, w * s
            self.c.arc(X - L / 2, Y, r, math.pi / 2, math.pi * 1.5)
            self.c.arc(X + L / 2, Y, r, -math.pi / 2, math.pi / 2)
            self.c.close_path()
            self.col("cloud")
            self.c.fill()

    def ground(self, y, c="ground", seed=4, amp=16):
        self.ridge(y, amp, seed, c, 60)

    def cross(self, x, y, s=16):
        if self.fine:
            self.rect(x - 1.5, y - s, 3, s, "gold")
            self.rect(x - s * .3, y - s * .75, s * .6, 3, "gold")


# --- the scenes ---------------------------------------------------------------------------------------------

def wien(g):
    g.sky(300, 440)
    g.cloud(860, 300, 1), g.cloud(1500, 470, .8)
    g.ridge(600, 34, 12, "far", 70)
    r = random.Random(8)
    x = -10
    while x < W:                                                   # the roofs of the Innere Stadt
        w, h = r.randrange(56, 110), r.randrange(50, 112)
        g.rect(x, BASE - h, w, h, "mid")
        if r.random() < .6:
            g.poly([(x - 3, BASE - h), (x + w * .2, BASE - h - 24), (x + w * .8, BASE - h - 24), (x + w + 3, BASE - h)], "mid")
        g.windows(x + 12, BASE - h + 14, int(w // 22), int(h // 34), 20, 30, 7, 11, .7, x)
        x += w
    # Stephansdom: the south tower, the steep patterned roof, the towers of the heathens
    X = 560
    g.box(X, BASE, 250, 118)
    g.poly([(X - 6, BASE - 118), (X + 26, BASE - 250), (X + 236, BASE - 250), (X + 258, BASE - 118)], "roof")
    if g.fine:
        g.c.save()
        for q in [(X - 6, BASE - 118), (X + 26, BASE - 250), (X + 236, BASE - 250), (X + 258, BASE - 118)]:
            g.c.line_to(*q)
        g.c.clip()
        for i in range(-2, 14):
            z = [(X - 20 + i * 24 + (12 if j % 2 else 0) + j * 0, BASE - 118 - j * 22) for j in range(7)]
            g.line(z, 7, "gold" if i % 2 else "copper")
        g.c.restore()
    for i in range(5):
        g.poly([(X + 18 + i * 46, BASE - 118), (X + 38 + i * 46, BASE - 162), (X + 58 + i * 46, BASE - 118)], "wall")
        if g.fine:
            g.rect(X + 33 + i * 46, BASE - 92, 11, 58, "window" if g.p["lit"] > .3 else "pane")
    for q in (X + 236, X + 276):
        g.box(q, BASE, 30, 214)
        g.roof(q, BASE - 214, 30, 62, "wall", "wall2", over=2)
    g.box(X - 74, BASE, 78, 190)
    g.box(X - 64, BASE - 190, 58, 66)
    g.poly([(X - 70, BASE - 250), (X - 35, BASE - 428), (X, BASE - 250)], "wall")
    g.poly([(X - 26, BASE - 250), (X - 35, BASE - 428), (X, BASE - 250)], "wall2")
    for i in range(4):
        for s in (-1, 1):
            q, yy = X - 35 + s * (38 - i * 7), BASE - 176 - i * 34
            g.poly([(q - 6, yy), (q, yy - 34), (q + 6, yy)], "wall" if s < 0 else "wall2")
    g.windows(X - 50, BASE - 232, 2, 1, 22, 1, 10, 30)
    g.windows(X - 50, BASE - 150, 2, 2, 22, 58, 10, 36)
    g.cross(X - 35, BASE - 426, 20)
    # Karlskirche between them
    K = 960
    g.box(K - 74, BASE, 148, 72)
    g.poly([(K - 40, BASE - 72), (K, BASE - 100), (K + 40, BASE - 72)], "wall")
    g.box(K - 38, BASE - 72, 76, 48)
    g.dome(K, BASE - 118, 46, 1.25)
    g.box(K - 9, BASE - 172, 18, 20)
    g.dome(K, BASE - 192, 10, 1.4)
    for q in (K - 66, K + 48):
        g.box(q, BASE, 18, 142)
        g.dome(q + 9, BASE - 142, 10, 1.3)
    # The Riesenrad
    cx, cy, R = 1240, BASE - 212, 186
    for i in range(30):
        a = i * math.pi / 15
        if g.fine:
            g.line([(cx, cy), (cx + R * math.cos(a), cy + R * math.sin(a))], 1.6, "steel")
    g.ring(cx, cy, R, 6 if g.fine else 20, "steel")
    if g.fine:
        g.ring(cx, cy, R - 16, 3, "steel")
    for s in (-1, 1):
        g.line([(cx, cy), (cx + s * 96, BASE)], 10 if g.fine else 24, "steel")
        g.line([(cx, cy), (cx + s * 40, BASE)], 6, "steel")
    g.disc(cx, cy, 15, "steel")
    for i in range(15):
        a = i * 2 * math.pi / 15 + .1
        x, y = cx + (R + 4) * math.cos(a), cy + (R + 4) * math.sin(a)
        if y < BASE - 6 and (g.fine or i % 2 == 0):
            g.rect(x - 15, y - 8, 30, 21, "accent")
            if g.fine:
                g.poly([(x - 17, y - 8), (x, y - 17), (x + 17, y - 8)], "roof2")
                g.rect(x - 11, y - 3, 22, 8, "window" if g.p["lit"] > .3 else "pane")
    g.ground(BASE + 6, "ground")
    for i in range(22):
        q = 40 + i * 92
        g.disc(q, BASE + 10, 30 + (i * 13) % 17, "pine")


def niederoesterreich(g):
    g.sky(520, 420)
    g.cloud(1180, 300, 1.1), g.cloud(320, 250, .8)
    g.ridge(560, 60, 21, "far")
    g.ridge(610, 50, 33, "mid")
    # terraced vineyards of the Wachau
    g.poly([(-10, 440), (130, 470), (300, 560), (470, 650), (520, 720), (-10, 720)], "green")
    g.poly([(130, 470), (300, 560), (470, 650), (520, 720), (330, 720), (240, 590)], "green2")
    if g.fine:
        for i in range(9):
            y = 490 + i * 25
            g.line([(-10, y), (60 + i * 50, y + 14 + i * 2)], 4, "pine")
    # Stift Melk on its rock
    x0 = 700
    g.poly([(600, 720), (650, 630), (690, 582), (1330, 572), (1392, 640), (1450, 720)], "rock")
    g.poly([(1100, 578), (1330, 572), (1392, 640), (1450, 720), (1180, 720), (1140, 640)], "rock2")
    g.box(x0 + 150, 588, 480, 100, "ochre", "ochre2", .7)
    g.ridge_roof(x0 + 150, 488, 480, 42, 24)
    g.windows(x0 + 168, 506, 18, 3, 25, 27, 9, 14, 1, 4)
    g.poly([(x0 + 600, 588), (x0 + 600, 470), (x0 + 640, 470), (x0 + 640, 588)], "ochre2")
    # church: two towers and the dome
    g.box(x0 + 26, 588, 130, 150, "ochre", "ochre2", .75)
    g.dome(x0 + 196, 452, 52, 1.2)
    g.box(x0 + 146, 488, 100, 36, "ochre", "ochre2")
    g.box(x0 + 186, 392, 20, 24, "wall", "wall2")
    g.onion(x0 + 196, 370, 12, 34)
    for q in (x0 + 18, x0 + 108):
        g.box(q, 588, 50, 208, "ochre", "ochre2")
        g.rect(q - 5, 418, 60, 7, "wall")
        g.rect(q - 5, 486, 60, 7, "wall")
        g.box(q + 6, 380, 38, 24, "wall", "wall2")
        g.onion(q + 25, 358, 25, 74)
        g.cross(q + 25, 286)
        g.windows(q + 18, 432, 1, 1, 1, 1, 15, 36)
        g.windows(q + 18, 508, 1, 1, 1, 1, 15, 44)
        if g.fine:
            g.disc(q + 25, 400, 9, "window")
    g.poly([(x0 + 62, 438), (x0 + 88, 412), (x0 + 114, 438)], "wall")
    # the terrace in front
    g.rect(x0 - 40, 566, 120, 24, "wall")
    g.disc(x0 - 38, 578, 1, "wall")
    g.pines(610, 700, 690, 60, 8, 3), g.pines(1290, 1470, 700, 80, 14, 4)
    g.water(700, 5, 520)
    g.poly([(300, 716), (430, 716), (412, 738), (322, 738)], "wall2")            # a Danube steamer
    g.rect(334, 698, 64, 18, "wall")
    g.rect(360, 676, 10, 24, "accent")


def semmering(g):
    g.sky(1240, 430)
    g.cloud(420, 330, 1.1), g.cloud(820, 250, .7)
    g.peak(420, 720, 520, 420, 4, .4)
    g.peak(900, 720, 470, 360, 9, .34)
    g.peak(1560, 720, 480, 330, 15, .3)
    g.ridge(600, 40, 6, "mid")
    g.pines(-20, 420, 640, 120, 24, 5, "pine"), g.pines(1420, 1940, 640, 130, 28, 6, "pine")
    # the Kalte Rinne viaduct: two storeys of arches
    x0, x1, deck, mid = 330, 1500, 456, 590
    g.rect(x0, deck, x1 - x0, 730 - deck, "wall")

    def arches(y0, y1, n, a, b):
        s = (b - a) / n
        for i in range(n):
            cx, r = a + s * (i + .5), s * .37
            for dx, c in ((0, "hole"),):
                g.c.new_sub_path()
                g.c.arc(cx + dx, y0 + r, r, math.pi, 0)
                g.c.line_to(cx + dx + r, y1)
                g.c.line_to(cx + dx - r, y1)
                g.c.close_path()
                g.col(c)
                g.c.fill()
            if g.fine:                                             # the lit thickness of each arch
                g.c.new_sub_path()
                g.c.arc(cx, y0 + r, r, math.pi, 0)
                g.c.line_to(cx + r, y1)
                g.c.line_to(cx + r - 13, y1)
                g.c.arc_negative(cx - 13, y0 + r, r, 0, -math.pi / 2)
                g.c.close_path()
                g.col("wall2")
                g.c.fill()
    arches(deck + 34, mid - 6, 13, x0 + 10, x1 - 10)
    arches(mid + 26, 730, 9, x0 + 110, x1 - 110)
    g.rect(x0 - 40, deck - 4, x1 - x0 + 80, 14, "wall2")
    g.rect(x0 - 40, mid, x1 - x0 + 80, 12, "wall2")
    g.poly([(x0 - 60, deck - 4), (x0 + 20, deck - 4), (x0 + 128, 730), (-40, 730), (-40, 560)], "green")
    g.poly([(x1 + 80, deck - 4), (x1 - 20, deck - 4), (x1 - 128, 730), (1960, 730), (1960, 540)], "green2")
    # the train, with steam
    ty = deck - 6
    for i, (dx, r) in enumerate(((0, 13), (-28, 19), (-66, 25), (-112, 30), (-168, 33))):
        if g.fine or i % 2 == 0:
            g.disc(1008 + dx, ty - 62 - i * 13, r, "cloud")
    for i in range(4):
        x = 590 + i * 92
        g.rect(x, ty - 36, 84, 28, "accent")
        g.rect(x - 2, ty - 41, 88, 7, "roof2")
        if g.fine:
            for j in range(5):
                g.rect(x + 7 + j * 15, ty - 30, 10, 10, "window")
            for q in (14, 28, 58, 72):
                g.disc(x + q, ty - 5, 5, "ink")
    g.rect(960, ty - 40, 26, 32, "ink"), g.rect(984, ty - 32, 62, 22, "ink")
    g.rect(1022, ty - 52, 11, 22, "ink")
    if g.fine:
        g.rect(956, ty - 45, 34, 6, "ink"), g.disc(1048, ty - 21, 5, "window")
        for q in (970, 992, 1010, 1028):
            g.disc(q, ty - 6, 8, "ink")
    g.pines(-20, 330, 740, 170, 14, 8, "pine2"), g.pines(1530, 1940, 740, 170, 16, 9, "pine2")
    g.ground(716, "ground", 8, 14)


def oberoesterreich(g):
    g.sky(1130, 390)
    g.cloud(650, 270, .9)
    g.peak(1560, 720, 620, 440, 22, .26)
    g.peak(860, 720, 460, 290, 25, .22)
    g.poly([(-10, 290), (110, 330), (240, 300), (390, 420), (520, 470), (640, 600), (760, 720), (-10, 720)], "green2")
    g.poly([(-10, 290), (110, 330), (170, 450), (260, 560), (330, 720), (-10, 720)], "green")
    g.pines(20, 520, 560, 90, 34, 7, "pine")
    g.pines(200, 640, 640, 80, 26, 17, "pine2")
    y = 694
    # the houses of Hallstatt climbing the slope, the parish church above
    for i, (x, dy, w, h, rh) in enumerate(((210, 90, 74, 62, 40), (300, 104, 82, 66, 44), (400, 84, 72, 70, 42),
                                            (500, 70, 78, 60, 44), (590, 52, 70, 62, 38), (690, 42, 74, 56, 40))):
        g.house(x, y - dy, w, h, rh, ("wall", "ochre", "wood")[i % 3], ("wall2", "ochre2", "wood2")[i % 3], i)
    for i in range(9):
        x = 170 + i * 82 + (i * 37) % 13
        k = (i * 2) % 3
        g.house(x, y + 4, 72 + (i * 11) % 14, 66 + (i * 29) % 32, 42, ("ochre", "wall", "wood")[k],
                ("ochre2", "wall2", "wood2")[k], i + 9)
    # the slim spire at the water
    sx = 936
    g.box(sx + 30, y + 2, 118, 74)
    g.ridge_roof(sx + 30, y - 72, 118, 54, 20, "slate", "slate2")
    g.windows(sx + 48, y - 54, 4, 1, 25, 1, 11, 32)
    g.box(sx, y + 2, 46, 168)
    g.poly([(sx - 5, y - 166), (sx + 23, y - 214), (sx + 51, y - 166)], "wall")
    g.poly([(sx - 6, y - 170), (sx + 14, y - 222), (sx + 23, y - 376), (sx + 32, y - 222), (sx + 52, y - 170)], "slate")
    g.poly([(sx + 26, y - 170), (sx + 23, y - 376), (sx + 32, y - 222), (sx + 52, y - 170)], "slate2")
    g.cross(sx + 23, y - 374, 18)
    if g.fine:
        g.disc(sx + 21, y - 138, 11, "window"), g.disc(sx + 21, y - 138, 8, "wall")
        g.line([(sx + 21, y - 138), (sx + 21, y - 145)], 2, "ink"), g.line([(sx + 21, y - 138), (sx + 26, y - 136)], 2, "ink")
    g.windows(sx + 15, y - 112, 1, 2, 1, 46, 13, 26)
    g.water(696, 9, 1130)
    if g.fine:                                                     # a Plätte, the flat Hallstatt boat
        g.poly([(1170, 676), (1190, 690), (1330, 690), (1362, 668), (1330, 698), (1186, 698)], "ink")
        g.disc(1300, 660, 7, "ink"), g.rect(1294, 666, 13, 24, "ink"), g.line([(1312, 640), (1330, 700)], 3, "ink")


def salzburg(g):
    g.sky(1290, 440)
    g.cloud(300, 300, 1)
    g.peak(1500, 720, 640, 400, 31, .3)
    g.peak(250, 720, 520, 300, 36, .3)
    g.ridge(610, 36, 14, "mid")
    # the Festungsberg
    g.poly([(330, 720), (420, 640), (520, 560), (600, 498), (1090, 486), (1180, 560), (1270, 640), (1370, 720)], "green")
    g.poly([(880, 490), (1090, 486), (1180, 560), (1270, 640), (1370, 720), (1010, 720), (930, 600)], "green2")
    if g.fine:
        g.poly([(600, 498), (1090, 486), (1130, 520), (1060, 540), (980, 522), (880, 548), (760, 524), (660, 546),
                (572, 520)], "rock")
    # Hohensalzburg
    g.box(596, 506, 500, 56, "wall", "wall2", .74)
    g.windows(616, 466, 18, 1, 26, 1, 7, 11, 1, 3)
    g.box(566, 512, 62, 92), g.ridge_roof(566, 420, 62, 22, 14, "slate", "slate2")
    g.box(690, 452, 290, 96, "wall", "wall2", .8)
    g.ridge_roof(690, 356, 290, 44, 26, "slate", "slate2")
    g.windows(708, 372, 11, 3, 24, 26, 9, 13, 1, 8)
    for q, h in ((676, 128), (764, 142), (858, 136), (962, 120)):
        g.box(q, 452, 40, h)
        g.roof(q, 452 - h, 40, 38, "slate", "slate2", over=4)
        g.windows(q + 14, 452 - h + 14, 1, 2, 1, 30, 9, 13, 1, q)
    g.box(1010, 456, 56, 60), g.roof(1010, 396, 56, 34, "slate", "slate2")
    g.box(1060, 508, 58, 84), g.ridge_roof(1060, 424, 58, 24, 14, "slate", "slate2")
    if g.fine:
        for i in range(30):
            g.rect(598 + i * 16.6, 444, 9, 8, "wall" if i < 22 else "wall2")
        g.line([(811, 310), (811, 270)], 3, "ink"), g.poly([(811, 270), (850, 278), (811, 288)], "accent")
    # the cathedral and the old town below
    r = random.Random(3)
    x = 60
    while x < 1700:
        w, h = r.randrange(56, 96), r.randrange(44, 78)
        k = r.randrange(3)
        g.box(x, 706, w, h, ("ochre", "wall", "rose")[k], ("ochre2", "wall2", "rose2")[k])
        g.ridge_roof(x, 706 - h, w, 16, 8, "slate", "slate2")
        g.windows(x + 9, 706 - h + 9, int(w // 20), 2, 19, 24, 8, 12, 1, x)
        x += w + 1
    D = 700
    g.box(D + 60, 706, 180, 112), g.ridge_roof(D + 60, 594, 180, 26, 12)
    g.box(D + 112, 580, 84, 40), g.dome(D + 154, 542, 46, 1.2), g.box(D + 146, 488, 16, 20), g.onion(D + 154, 470, 9, 30)
    for q in (D, D + 62):
        g.box(q, 706, 44, 158)
        g.box(q + 6, 548, 32, 22)
        g.onion(q + 22, 528, 20, 56)
        g.cross(q + 22, 474)
        g.windows(q + 16, 566, 1, 3, 1, 44, 12, 26, 1, q)
    g.water(708, 12, 1290)
    if g.fine:                                                     # the Salzach footbridge
        g.rect(0, 700, W, 8, "wall2")


def tirol(g):
    g.sky(700, 330)
    g.cloud(1130, 300, .8)
    g.peak(170, 740, 480, 420, 41, .5)
    g.peak(1010, 740, 520, 470, 47, .5)
    g.peak(560, 740, 430, 350, 44, .46)
    g.peak(1700, 740, 560, 400, 53, .46)
    g.ridge(590, 34, 16, "mid", 40)
    g.pines(-20, 1940, 600, 60, 70, 12, "pine")
    # the Stadtturm
    g.box(424, 700, 74, 232)
    g.rect(412, 464, 98, 10, "wall2"), g.box(428, 466, 66, 40)
    g.onion(461, 428, 46, 106)
    if g.fine:
        g.disc(456, 512, 20, "gold"), g.disc(456, 512, 16, "wall")
        g.line([(456, 512), (456, 500)], 3, "ink"), g.line([(456, 512), (465, 516)], 3, "ink")
        for q in (428, 484):
            g.onion(q + 5, 428, 7, 26)
    g.windows(452, 556, 1, 3, 1, 44, 14, 26)
    g.cross(461, 324)
    # the row of houses, and the Golden Roof
    cols = (("rose", "rose2"), ("ochre", "ochre2"), ("sage", "sage2"), ("wall", "wall2"), ("ochre", "ochre2"),
            ("rose", "rose2"), ("sage", "sage2"), ("wall", "wall2"))
    xs = (90, 200, 306, 506, 950, 1072, 1186, 1302)
    for i, x in enumerate(xs):
        h = 168 + (i * 47) % 54
        w = 108 if i != 3 else 120
        g.box(x, 706, w, h, *cols[i], cut=.8)
        g.rect(x - 2, 706 - h - 10, w + 4, 12, "roof2")
        g.ridge_roof(x, 706 - h - 8, w, 26, 16)
        g.windows(x + 15, 706 - h + 18, 4, 4, 22, 40, 12, 20, 1, i)
    g.box(626, 706, 324, 248, "wall", "wall2", .82)
    g.poly([(618, 460), (788, 356), (958, 460)], "roof"), g.poly([(870, 460), (788, 356), (958, 460)], "roof2")
    g.windows(650, 480, 3, 4, 26, 52, 14, 24, 1, 5), g.windows(866, 480, 3, 4, 26, 52, 14, 24, 1, 6)
    g.box(716, 706, 144, 176, "ochre", "ochre2", .8)
    g.poly([(700, 540), (730, 452), (846, 452), (876, 540)], "gold")
    g.poly([(832, 540), (822, 452), (846, 452), (876, 540)], "gold2")
    if g.fine:
        for j in range(5):
            for i in range(9 + j):
                x = 788 + (i - (8 + j) / 2) * 13.6
                g.rect(x - 5, 460 + j * 16, 9, 2.5, "gold2")
        for i in range(5):
            g.rect(724 + i * 26, 548, 20, 34, "pane"), g.rect(724 + i * 26, 598, 20, 28, "accent")
            g.rect(724 + i * 26, 548, 20, 34, "window" if g.p["lit"] > .3 else "pane")
    g.rect(712, 588, 152, 6, "wall"), g.rect(712, 632, 152, 8, "wall")
    for i in range(3):
        cx = 742 + i * 46
        g.c.new_sub_path()
        g.c.arc(cx, 668, 17, math.pi, 0)
        g.c.line_to(cx + 17, 706), g.c.line_to(cx - 17, 706), g.c.close_path()
        g.col("pane" if g.p["lit"] < .3 else "window"), g.c.fill()
    g.rect(0, 702, W, H, "ground")


def vorarlberg(g):
    g.sky(360, 520)
    g.cloud(900, 270, 1)
    g.peak(1240, 760, 600, 330, 61, .34)
    g.peak(1720, 760, 520, 400, 66, .4)
    g.ridge(640, 24, 24, "far")
    # the Pfänder with its cable car
    g.poly([(760, 720), (900, 640), (1060, 560), (1230, 500), (1420, 424), (1640, 408), (1960, 440), (1960, 720)], "green")
    g.poly([(1230, 500), (1420, 424), (1640, 408), (1960, 440), (1960, 720), (1340, 720), (1290, 600)], "green2")
    g.pines(1000, 1920, 690, 90, 46, 13, "pine")
    g.line([(770, 640), (1060, 500), (1480, 396)], 3 if g.fine else 10, "ink")
    g.box(1470, 424, 50, 34, "wood", "wood2"), g.roof(1470, 390, 50, 20)
    for x, y in ((1016, 519), (1290, 442)):
        g.line([(x, y), (x, y + 22)], 3, "ink")
        g.rect(x - 24, y + 20, 48, 32, "accent")
        if g.fine:
            g.rect(x - 19, y + 25, 38, 12, "window")
    # the Martinsturm and the upper town of Bregenz
    X = 700
    for i, x in enumerate((520, 596, 830, 912, 990, 1070)):
        k = i % 3
        g.house(x, 700, 80, 62 + (i * 17) % 30, 42, ("wall", "ochre", "rose")[k], ("wall2", "ochre2", "rose2")[k], i)
    g.box(X, 700, 104, 214)
    g.rect(X - 8, 482, 120, 10, "wood2")
    g.box(X - 2, 486, 108, 46, "wood", "wood2")
    if g.fine:
        for i in range(5):
            g.c.new_sub_path()
            g.c.arc(X + 14 + i * 19, 462, 7, math.pi, 0)
            g.c.line_to(X + 21 + i * 19, 480), g.c.line_to(X + 7 + i * 19, 480), g.c.close_path()
            g.col("window" if g.p["lit"] > .3 else "pane"), g.c.fill()
    g.onion(X + 52, 440, 66, 150, "slate", "slate2")
    g.box(X + 43, 346, 18, 18, "wall", "wall2")
    g.cross(X + 52, 294, 20)
    g.windows(X + 24, 520, 2, 3, 36, 54, 14, 28)
    g.water(698, 14, 360)
    for x, s in ((250, 1.25), (430, .8), (120, .6)):              # sails on Lake Constance
        y = 716 + s * 6
        g.poly([(x, y - 14 * s), (x, y - 150 * s), (x + 64 * s, y - 14 * s)], "sail")
        g.poly([(x - 8 * s, y - 14 * s), (x - 8 * s, y - 128 * s), (x - 46 * s, y - 14 * s)], "accent")
        g.poly([(x - 54 * s, y - 8 * s), (x + 70 * s, y - 8 * s), (x + 52 * s, y + 10 * s), (x - 40 * s, y + 10 * s)], "ink")


def kaernten(g):
    g.sky(430, 400)
    g.cloud(1180, 270, 1), g.cloud(230, 290, .7)
    g.peak(1530, 740, 560, 330, 71, .36)
    g.peak(300, 740, 480, 260, 77, .32)
    g.ridge(620, 40, 26, "mid")
    # Hochosterwitz: the rock, the way up through its fourteen gates, the castle
    g.poly([(410, 730), (500, 640), (590, 560), (650, 470), (720, 402), (800, 372), (930, 366), (1010, 400),
            (1080, 480), (1160, 560), (1270, 650), (1370, 730)], "green")
    g.poly([(930, 366), (1010, 400), (1080, 480), (1160, 560), (1270, 650), (1370, 730), (980, 730), (900, 560),
            (950, 460)], "green2")
    if g.fine:
        for pts, c in (([(700, 424), (760, 396), (800, 440), (770, 500), (712, 480)], "rock"),
                       ([(880, 420), (950, 400), (1010, 452), (980, 520), (910, 490)], "rock2"),
                       ([(620, 560), (690, 540), (720, 600), (650, 620)], "rock"),
                       ([(1040, 560), (1110, 572), (1140, 630), (1060, 620)], "rock2")):
            g.poly(pts, c)
    way = [(1230, 684), (980, 640), (640, 628), (560, 610), (680, 566), (1000, 560), (1110, 540), (1040, 494),
           (800, 498), (690, 478), (740, 436), (870, 424)]
    g.line(way, 15, "wall2"), g.line([(x, y - 5) for x, y in way], 9, "wall")
    for x, y in ((1230, 688), (980, 646), (780, 640), (600, 622), (690, 572), (860, 568), (1010, 566), (1104, 546),
                 (930, 504), (790, 504), (694, 484), (760, 440)):
        g.box(x - 13, y, 26, 34), g.roof(x - 13, y - 34, 26, 20)
        if g.fine:
            g.rect(x - 5, y - 15, 9, 15, "window" if g.p["lit"] > .3 else "pane")
    g.pines(440, 1330, 700, 74, 44, 15, "pine")
    g.box(716, 408, 286, 56, "wall", "wall2", .75)
    g.box(760, 366, 176, 64, "ochre", "ochre2", .8), g.ridge_roof(760, 304, 176, 40, 22)
    g.box(706, 412, 50, 96), g.roof(706, 316, 50, 46)
    g.box(936, 408, 58, 112), g.roof(936, 296, 58, 54)
    g.box(832, 330, 34, 78), g.roof(832, 254, 34, 48)
    g.windows(774, 318, 7, 2, 22, 26, 9, 13), g.windows(724, 330, 1, 2, 1, 32, 11, 16), g.windows(954, 314, 1, 3, 1, 30, 11, 16)
    if g.fine:
        g.line([(849, 206), (849, 176)], 3, "ink"), g.poly([(849, 176), (884, 184), (849, 193)], "accent")
    g.ground(712, "ground", 6, 12)
    r = random.Random(4)
    if g.fine:
        for _ in range(120):
            g.disc(r.uniform(0, W), r.uniform(716, 985), r.uniform(2, 4), "gold" if r.random() < .6 else "sail")


def steiermark(g):
    g.sky(1170, 420)
    g.cloud(330, 320, 1)
    g.ridge(560, 50, 27, "far")
    g.ridge(610, 40, 29, "mid")
    g.poly([(330, 720), (460, 640), (600, 588), (760, 560), (960, 566), (1120, 620), (1260, 720)], "green")
    g.poly([(900, 562), (960, 566), (1120, 620), (1260, 720), (960, 720)], "green2")
    for i in range(16):
        g.disc(420 + i * 54, 650 - 60 * math.sin(i / 15 * math.pi) + (i * 7) % 11, 34 + (i * 13) % 14, "pine" if i % 2 else "pine2")
    # the Grazer Uhrturm: big face, wooden gallery, tall hipped roof
    X, w = 700, 172
    g.poly([(X - 66, 622), (X - 40, 560), (X + w + 46, 560), (X + w + 74, 622)], "wall2")
    g.box(X, 600, w, 196)
    g.rect(X - 24, 402, w + 48, 8, "wood2")
    g.box(X - 20, 404, w + 40, 26, "wood", "wood2")
    if g.fine:
        for i in range(14):
            g.rect(X - 16 + i * 15.5, 382, 4, 20, "wood2")
    g.box(X + 4, 380, w - 8, 14, "wall", "wall2")
    g.poly([(X - 28, 368), (X + 40, 262), (X + w - 40, 262), (X + w + 28, 368)], "roof")
    g.poly([(X + w - 62, 368), (X + w - 52, 262), (X + w - 40, 262), (X + w + 28, 368)], "roof2")
    g.box(X + 66, 264, 40, 36, "wall", "wall2")
    g.roof(X + 66, 230, 40, 58)
    g.cross(X + 86, 174, 22)
    for q in (X - 6, X + w - 30):                                   # the corner bays
        g.box(q, 372, 36, 34, "wall", "wall2"), g.roof(q, 338, 36, 40)
        g.windows(q + 12, 346, 1, 1, 1, 1, 11, 15)
    cx, cy = X + 78, 480
    g.disc(cx, cy, 62, "gold"), g.disc(cx, cy, 55, "face")
    if g.fine:
        for i in range(12):
            a = i * math.pi / 6
            g.line([(cx + 44 * math.sin(a), cy - 44 * math.cos(a)), (cx + 52 * math.sin(a), cy - 52 * math.cos(a))], 4, "gold")
    # on this tower the long hand shows the hours
    g.line([(cx, cy), (cx + 40, cy - 26)], 6 if g.fine else 22, "gold")
    if g.fine:
        g.line([(cx, cy), (cx - 12, cy - 26)], 5, "gold"), g.disc(cx, cy, 6, "gold")
    g.windows(X + 24, 562, 3, 1, 50, 1, 14, 22)
    # the red roofs of Graz
    r = random.Random(9)
    for row, yy in ((0, 668), (1, 706)):
        x = -20 - row * 40
        while x < W:
            ww, h = r.randrange(74, 124), r.randrange(34, 58)
            if row or not 420 < x < 1150:
                k = r.randrange(3)
                g.box(x, yy + 20, ww, h + 20, ("ochre", "wall", "rose")[k], ("ochre2", "wall2", "rose2")[k])
                g.ridge_roof(x, yy - h, ww, 30, 14)
                g.windows(x + 12, yy - h + 10, int(ww // 24), 1, 23, 1, 9, 14, 1, int(x))
            x += ww + 2
    g.rect(0, 716, W, H, "ground")


def burgenland(g):
    g.sky(960, 560, 64)
    g.cloud(420, 330, 1.1), g.cloud(1200, 300, .8)
    g.ridge(640, 26, 81, "far", 80)
    # Burg Forchtenstein on its hill
    g.poly([(1010, 700), (1130, 610), (1260, 566), (1420, 560), (1560, 610), (1720, 700)], "mid")
    g.box(1240, 574, 210, 60), g.ridge_roof(1240, 514, 210, 26, 14)
    g.box(1300, 520, 48, 104), g.dome(1324, 416, 25, 1.1, "roof", "roof2")
    g.box(1420, 580, 44, 84), g.roof(1420, 496, 44, 36)
    g.windows(1254, 524, 8, 1, 24, 1, 8, 13)
    g.water(680, 15, 960)
    # reed-roofed houses on stilts in Lake Neusiedl
    for x, y, s in ((330, 690, 1.25), (640, 676, .9)):
        for i in range(5):
            g.rect(x + i * 40 * s, y - 26 * s, 6 * s, 54 * s, "ink")
        g.rect(x - 24 * s, y - 32 * s, 214 * s, 9 * s, "wood2")
        g.box(x, y - 30 * s, 166 * s, 62 * s, "wall", "wall2", .72)
        g.poly([(x - 26 * s, y - 84 * s), (x + 34 * s, y - 180 * s), (x + 132 * s, y - 180 * s), (x + 192 * s, y - 84 * s)], "reed")
        g.poly([(x + 128 * s, y - 84 * s), (x + 122 * s, y - 180 * s), (x + 132 * s, y - 180 * s), (x + 192 * s, y - 84 * s)], "reed2")
        if g.fine:
            for i in range(3):
                g.rect(x + (16 + i * 36) * s, y - 76 * s, 20 * s, 26 * s, "window" if g.p["lit"] > .3 else "pane")
            g.line([(x + 34 * s, y - 180 * s), (x + 132 * s, y - 180 * s)], 8 * s, "reed2")
    # the storks on the chimney
    x, y = 420, 465
    g.rect(x - 14, y - 26, 28, 40, "wall2")
    g.poly([(x - 48, y - 40), (x + 48, y - 40), (x + 28, y - 22), (x - 28, y - 22)], "wood")
    if g.fine:
        def stork(x, y, s, d):
            g.line([(x - 4 * d, y), (x - 4 * d, y + 40 * s)], 3, "beak"), g.line([(x + 5 * d, y), (x + 5 * d, y + 40 * s)], 3, "beak")
            g.poly([(x - 34 * s * d, y + 6 * s), (x - 6 * s * d, y - 18 * s), (x + 20 * s * d, y - 14 * s), (x + 16 * s * d, y + 6 * s)], "sail")
            g.poly([(x - 40 * s * d, y + 12 * s), (x - 8 * s * d, y - 6 * s), (x + 2 * s * d, y + 4 * s)], "ink")
            g.line([(x + 14 * s * d, y - 8 * s), (x + 24 * s * d, y - 46 * s)], 8 * s, "sail")
            g.disc(x + 25 * s * d, y - 48 * s, 7 * s, "sail")
            g.poly([(x + 29 * s * d, y - 52 * s), (x + 62 * s * d, y - 40 * s), (x + 29 * s * d, y - 45 * s)], "beak")
        stork(x + 14, y - 78, 1, 1), stork(x - 24, y - 72, .8, -1)
    else:
        g.rect(x - 24, y - 84, 48, 44, "sail"), g.rect(x + 24, y - 84, 24, 14.4, "beak")
    g.poly([(980, 700), (980, 560), (1052, 700)], "sail"), g.poly([(968, 700), (968, 584), (926, 700)], "sail")
    g.poly([(916, 706), (1064, 706), (1044, 724), (934, 724)], "accent")
    r = random.Random(11)
    for i in range(210 if g.fine else 26):                          # reeds
        side = r.random()
        x = r.uniform(-10, 330) if side < .5 else r.uniform(1380, 1930)
        h = r.uniform(70, 190) * (1 - abs((x if x < 960 else 1920 - x)) / 700)
        lean = r.uniform(-14, 14)
        g.line([(x, 780), (x + lean, 740 - h)], 4 if g.fine else 24, "reed2" if i % 3 else "reed")
        if g.fine and i % 3 == 0:
            g.line([(x + lean, 740 - h), (x + lean * 1.1, 712 - h)], 9, "wood2")


def grossglockner(g):
    g.sky(1290, 330)
    g.cloud(420, 340, 1)
    g.peak(1500, 760, 520, 360, 92, .5)
    g.peak(300, 760, 540, 340, 95, .5)
    g.peak(1130, 760, 330, 400, 97, .6)
    g.peak(810, 760, 470, 540, 93, .66)                             # the Glockner itself
    g.poly([(560, 640), (700, 600), (860, 616), (1010, 596), (1170, 650), (1330, 760), (380, 760)], "snow")
    g.poly([(860, 616), (1010, 596), (1170, 650), (1330, 760), (900, 760)], "snow2")
    if g.fine:
        for i in range(9):
            g.line([(620 + i * 62, 636 + (i % 3) * 8), (560 + i * 82, 730)], 2.5, "snow2" if i < 5 else "snow")
    g.poly([(-10, 560), (200, 590), (420, 660), (600, 720), (-10, 720)], "green")
    g.poly([(1960, 530), (1700, 570), (1480, 640), (1290, 720), (1960, 720)], "green2")
    # the High Alpine Road, and a yellow Postbus on it
    road = [(1960, 566), (1660, 600), (1520, 622), (1620, 642), (1800, 652), (1640, 676), (1420, 690), (1200, 716)]
    g.line(road, 17, "wall2"), g.line(road, 11, "wall")
    x, y = 1580, 610
    g.rect(x, y - 38, 84, 32, "gold"), g.rect(x, y - 20, 84, 5, "ink")
    if g.fine:
        for i in range(5):
            g.rect(x + 7 + i * 15, y - 33, 11, 11, "window" if g.p["lit"] > .3 else "pane")
        g.disc(x + 18, y - 4, 8, "ink"), g.disc(x + 66, y - 4, 8, "ink")
        for ex, ey, s in ((150, 640, 1), (236, 684, .8), (76, 690, .7)):     # edelweiss
            for i in range(9):
                a = i * 2 * math.pi / 9
                g.poly([(ex + 8 * s * math.cos(a - .5), ey + 6 * s * math.sin(a - .5)), (ex + 34 * s * math.cos(a), ey + 22 * s * math.sin(a)),
                        (ex + 8 * s * math.cos(a + .5), ey + 6 * s * math.sin(a + .5))], "sail")
            for i in range(5):
                g.disc(ex + 6 * s * math.cos(i * 1.26), ey + 4 * s * math.sin(i * 1.26), 4 * s, "gold")
    g.ground(716, "ground", 5, 12)


SCENES = [
    ("01-wien", wien, "Wien", "Stephansdom · Karlskirche · Riesenrad"),
    ("02-niederoesterreich", niederoesterreich, "Niederösterreich", "Stift Melk · Wachau"),
    ("03-oberoesterreich", oberoesterreich, "Oberösterreich", "Hallstatt"),
    ("04-salzburg", salzburg, "Salzburg", "Festung Hohensalzburg · Dom"),
    ("05-tirol", tirol, "Tirol", "Goldenes Dachl · Nordkette"),
    ("06-vorarlberg", vorarlberg, "Vorarlberg", "Martinsturm · Pfänder · Bodensee"),
    ("07-kaernten", kaernten, "Kärnten", "Burg Hochosterwitz"),
    ("08-steiermark", steiermark, "Steiermark", "Grazer Uhrturm"),
    ("09-burgenland", burgenland, "Burgenland", "Neusiedler See · Burg Forchtenstein"),
    ("10-semmering", semmering, "Semmering", "Viadukt über die Kalte Rinne"),
    ("11-grossglockner", grossglockner, "Großglockner", "Hochalpenstraße"),
]
