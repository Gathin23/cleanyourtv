#!/usr/bin/env python3
"""Builds wallpapers/ from eight photos of Chilean Patagonia on Wikimedia Commons (credited in CREDITS.md and in captions.txt).

Each original is fetched from Commons (or read from ORIGINALS if it is already there, under its Commons name),
checked against the SHA-256 below, converted to sRGB if it carries another colour profile (some carry Adobe RGB or
Display P3; read as sRGB they come out dull), cropped to 16:9 with the box given, resized to 1920x1080,
darkened toward the bottom (the dock), the top-left corner (the clock) and a little under the top-right buttons,
and saved as a JPEG with no EXIF or other metadata.

Usage: python3 prepare_wallpapers.py ORIGINALS   (needs Pillow; ORIGINALS is a folder for the downloads)
"""
import hashlib
import io
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

from PIL import Image, ImageChops, ImageCms, ImageDraw, ImageFilter

W, H = 1920, 1080
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "wallpapers")
COMMONS = "https://upload.wikimedia.org/wikipedia/commons/"

# (output name, Commons path, SHA-256 of the original, crop box (left, top, right, bottom) on the original)
SOURCES = [
    ("01-paine-sunrise.jpg", "4/43/Sunrise_at_the_End_of_the_Earth_%2815628242938%29.jpg",
     "b082e8db18e0a35d0ebffb301db38262e06e98fc91f396b2e7797bcbdd2413bf", (0, 133, 5970, 3491)),
    ("02-towers-at-sunrise.jpg", "8/82/Torres_del_paine_at_sunrise.jpg",
     "1440d8a002f9ef24176d998c4449cd1288658385e5388f1577a9e0837f1d2d4f", (0, 160, 3072, 1888)),
    ("03-lake-pehoe.jpg", "b/b0/Amancer_en_Lago_Peho%C3%A9.jpg",
     "c9c11123b3f470e064f19426410508fb3bb5e57914464dd0d5b6c4713bc5d8b2", (0, 290, 5568, 3422)),
    ("04-grey-glacier.jpg", "8/86/Glaciar_Grey_tras_desprendimiento_en_2017.jpg",
     "c91a9ee36d24cbb83d93d81c6200b72dd8dc0588ec09c2a9ccb9aa76218a84f9", (0, 0, 4608, 2592)),
    ("05-marble-chapel.jpg", "9/9f/Capilla_de_Marmol_2017.jpg",
     "244ee1043d0e7e3ecbc7bd71b71738eebdaa5f01a1cdc2d09ffb58da18262e85", (0, 0, 5344, 3006)),
    ("06-marble-cathedral.jpg", "1/1e/Catedral_de_M%C3%A1rmol_en_Lago_General_Carrera.jpg",
     "29ab2b3331e9bcaab5e2856f6a14033e405c047cb73b2cc923b6f19cd6004692", (0, 0, 3612, 2032)),
    ("07-cerro-castillo.jpg", "a/a9/Cerro_Castillo%2C_Ays%C3%A9n..JPG",
     "ca2fc1e4e4353dc2b207a577fcb2fdf839e08833a1a1027d676f1c40bde14af8", (0, 0, 2816, 1584)),
    ("08-laguna-amarga.jpg", "3/39/Amanecer_en_Laguna_Amarga_1.jpg",
     "54b9fe8aaf4c72a4829ce940a6086ea7be1cfda2f44ef47c7037fe73620cc3fe", (0, 290, 5568, 3422)),
]


def fetch(folder, path, sha):
    # kept under its Commons name, so ORIGINALS can never be mistaken for wallpapers/ and its built files
    name = os.path.join(folder, urllib.parse.unquote(path.rsplit("/", 1)[1]))
    if not os.path.exists(name):
        req = urllib.request.Request(COMMONS + path, headers={"User-Agent": "CleanYourTV-themes (github.com/Gathin23/cleanyourtv)"})
        for attempt in range(5):  # Commons answers 429 to quick runs of downloads; wait and try again
            try:
                with urllib.request.urlopen(req, timeout=180) as r:
                    data = r.read()
                break
            except urllib.error.HTTPError as e:
                if e.code != 429 or attempt == 4:
                    raise
                time.sleep(15 * (attempt + 1))
        with open(name, "wb") as f:
            f.write(data)
    data = open(name, "rb").read()
    if data[:3] != b"\xff\xd8\xff":
        sys.exit(f"{name} is not a JPEG")
    if hashlib.sha256(data).hexdigest() != sha:
        sys.exit(f"{name} is not the file this theme was made from (SHA-256 differs)")
    return name


def icc_profile(name):
    """The colour profile a JPEG carries, or None. Pillow stops looking at the frame header, and one original
    (the Tallinn market) keeps its Adobe RGB profile after it, so the segments are read here up to the scan."""
    data = open(name, "rb").read()
    chunks, i = {}, 2
    while i + 4 <= len(data) and data[i] == 0xFF and data[i + 1] != 0xDA:
        size = int.from_bytes(data[i + 2:i + 4], "big")
        body = data[i + 4:i + 2 + size]
        if data[i + 1] == 0xE2 and body[:12] == b"ICC_PROFILE\0":
            chunks[body[12]] = body[14:]
        i += 2 + size
    return b"".join(chunks[n] for n in sorted(chunks)) or None


def shade(img):
    """The same darkening as the other wallpaper themes: bottom for the dock, top-left for the clock, top-right buttons."""
    mask = Image.new("L", (W, H), 0)
    md = ImageDraw.Draw(mask)
    for y in range(H):
        t = max(0.0, (y - H * 0.55) / (H * 0.45))
        md.line([(0, y), (W, y)], fill=int(255 * 0.6 * t ** 1.3))
    corner = Image.new("L", (W, H), 0)
    ImageDraw.Draw(corner).ellipse([-520, -420, 780, 440], fill=int(255 * 0.62))
    ImageDraw.Draw(corner).ellipse([1220, 30, 2120, 340], fill=int(255 * 0.45))
    mask = ImageChops.lighter(mask, corner.filter(ImageFilter.GaussianBlur(160)))
    return Image.composite(Image.new("RGB", (W, H), (4, 2, 6)), img, mask)


def main(folder):
    os.makedirs(folder, exist_ok=True)
    os.makedirs(OUT, exist_ok=True)
    for out, path, sha, box in SOURCES:
        x0, y0, x1, y1 = box
        if abs((x1 - x0) * 9 - (y1 - y0) * 16) > 16:
            sys.exit(f"{out}: crop box is not 16:9")
        name = fetch(folder, path, sha)
        src = Image.open(name)
        src.load()
        icc = icc_profile(name)
        if icc:  # convert("RGB") alone would keep Adobe RGB or Display P3 values and the TV would read them as sRGB
            src = ImageCms.profileToProfile(src, ImageCms.ImageCmsProfile(io.BytesIO(icc)),
                                            ImageCms.createProfile("sRGB"), outputMode="RGB")
        img = src.convert("RGB").crop(box).resize((W, H), Image.LANCZOS)
        # a new image with only the pixels: no EXIF, ICC or XMP from the original is carried over
        clean = Image.new("RGB", (W, H))
        clean.paste(shade(img))
        for quality in range(86, 49, -2):  # the best quality that stays under 300 KB, as the theme guide asks
            dest = os.path.join(OUT, out)
            clean.save(dest, quality=quality, optimize=True, progressive=True)
            if os.path.getsize(dest) <= 300 * 1024:
                break
        else:
            sys.exit(f"{out}: still over 300 KB at quality 50")
        print("wrote", os.path.join("wallpapers", out), os.path.getsize(dest))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__.strip().splitlines()[-1])
    main(sys.argv[1])
