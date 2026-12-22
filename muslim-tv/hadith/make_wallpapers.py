"""Draws hadith wallpapers for the home screen: a short hadith in Arabic with its meaning in the TV's language and its
source, over an Islamic-style background drawn in code (an eight-pointed star lattice, a lit arch, or a crescent night
over domes), or on one of the pictures in backgrounds/ (made for Muslim TV; its README.md says how). The hadith are in hadith.json beside this file.

    tools/venv/bin/python -I muslim-tv/hadith/make_wallpapers.py OUT_DIR [LANG]

LANG is en (the default), bn, ur, id, tr, fr, or ar (Arabic alone). Arabic, Bangla and Urdu need Pillow's complex
text layout (libraqm with FriBiDi): `--check LANG` prints "ok" when this Python can draw LANG, or what it can draw
instead. Fonts: the Noto fonts in fonts/ (SIL OFL), Liberation Serif or Georgia for the Latin languages, and Outfit.
The clock, the prayer line and the apps sit on the left and at the bottom of Home, so the hadith goes in the upper
right, the one quiet part of the screen.
"""
import math
import os
import random
import sys

import json

# Windows: Pillow finds FriBiDi (for Arabic, Bangla and Urdu) only as a DLL on the search path. MSYS2's
# `pacman -S mingw-w64-ucrt-x86_64-fribidi` puts libfribidi-0.dll in one of these.
if os.name == "nt":
    for _d in ("C:/msys64/ucrt64/bin", "C:/msys64/mingw64/bin", os.environ.get("FRIBIDI_DIR", "")):
        if _d and os.path.isdir(_d):
            os.environ["PATH"] = _d + os.pathsep + os.environ.get("PATH", "")
            try:
                os.add_dll_directory(_d)
            except (AttributeError, OSError):
                pass

from PIL import Image, ImageDraw, ImageFilter, ImageFont, features

W, H = 1920, 1080
S = 2  # drawn at twice the size, then scaled down, for smooth lines
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
GOLD = (232, 196, 104)


RAQM = features.check("raqm")


def font(paths, size):
    for p in paths:
        if os.path.exists(p):
            return ImageFont.truetype(p, size, layout_engine=ImageFont.Layout.RAQM if RAQM else ImageFont.Layout.BASIC)
    return ImageFont.load_default(size)


SERIF = ["/usr/share/fonts/truetype/liberation/LiberationSerif-Italic.ttf", "C:/Windows/Fonts/georgiai.ttf",
         "/System/Library/Fonts/Supplemental/Georgia Italic.ttf", "C:/Windows/Fonts/timesi.ttf"]
SANS = [os.path.join(ROOT, "launcher/app/src/main/res/font/outfit.ttf"), "C:/Windows/Fonts/segoeui.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]
FONTS = os.path.join(HERE, "fonts")
NASKH = [os.path.join(FONTS, "NotoNaskhArabic.ttf")]
BENGALI = [os.path.join(FONTS, "NotoSerifBengali.ttf")]
NASTALIQ = [os.path.join(FONTS, "NotoNastaliqUrdu.ttf")]

# Per language: the font for the meaning and for the source, the direction, and the names of the collections.
LANGS = {
    "en": dict(text=SERIF, src=SANS, rtl=False, shaped=False, digits=None, books={}),
    "id": dict(text=SERIF, src=SANS, rtl=False, shaped=False, digits=None, books={
        "Sahih al-Bukhari": "Shahih Bukhari", "Sahih Muslim": "Shahih Muslim", "Jami` at-Tirmidhi": "Jami' at-Tirmidzi",
        "Sunan Abi Dawud": "Sunan Abu Dawud", "Sunan Ibn Majah": "Sunan Ibnu Majah"}),
    "tr": dict(text=SERIF, src=SANS, rtl=False, shaped=False, digits=None, books={
        "Sahih al-Bukhari": "Buhârî", "Sahih Muslim": "Müslim", "Jami` at-Tirmidhi": "Tirmizî",
        "Sunan Abi Dawud": "Ebû Dâvûd", "Sunan Ibn Majah": "İbn Mâce"}),
    "fr": dict(text=SERIF, src=SANS, rtl=False, shaped=False, digits=None, books={
        "Jami` at-Tirmidhi": "Jami' at-Tirmidhi"}),
    "bn": dict(text=BENGALI, src=BENGALI, rtl=False, shaped=True, digits="০১২৩৪৫৬৭৮৯", books={
        "Sahih al-Bukhari": "সহীহ বুখারী", "Sahih Muslim": "সহীহ মুসলিম", "Jami` at-Tirmidhi": "জামে আত-তিরমিযী",
        "Sunan Abi Dawud": "সুনান আবু দাউদ", "Sunan Ibn Majah": "সুনান ইবনু মাজাহ"}),
    "ur": dict(text=NASTALIQ, src=NASKH, rtl=True, shaped=True, digits="۰۱۲۳۴۵۶۷۸۹", books={
        "Sahih al-Bukhari": "صحیح بخاری", "Sahih Muslim": "صحیح مسلم", "Jami` at-Tirmidhi": "جامع ترمذی",
        "Sunan Abi Dawud": "سنن ابوداؤد", "Sunan Ibn Majah": "سنن ابن ماجہ"}),
    "ar": dict(text=None, src=NASKH, rtl=True, shaped=True, digits="٠١٢٣٤٥٦٧٨٩", books={
        "Sahih al-Bukhari": "صحيح البخاري", "Sahih Muslim": "صحيح مسلم", "Jami` at-Tirmidhi": "جامع الترمذي",
        "Sunan Abi Dawud": "سنن أبي داود", "Sunan Ibn Majah": "سنن ابن ماجه"}),
}


def source_in(lang, source):
    """ "Sahih Muslim 2564" in the language: the collection's own name there, and its digits."""
    spec = LANGS[lang]
    book, num = source.rsplit(" ", 1)
    if spec["digits"]:
        num = "".join(spec["digits"][int(c)] if c.isdigit() else c for c in num)
    return spec["books"].get(book, book) + " " + num



def gradient(top, bottom):
    img = Image.new("RGB", (W * S, H * S))
    d = ImageDraw.Draw(img)
    for y in range(H * S):
        t = y / (H * S - 1)
        d.line([(0, y), (W * S, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return img


def star8(cx, cy, r):
    """An eight-pointed star (khatam): two squares, one turned 45 degrees."""
    pts = []
    for i in range(16):
        a = math.pi / 8 * i - math.pi / 2
        rr = r if i % 2 == 0 else r * 0.72
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


def fade_mask(strength_left=1.0):
    """White on the right, fading to black toward the left and the bottom: patterns stay off the clock and dock."""
    m = Image.new("L", (W * S, H * S))
    d = ImageDraw.Draw(m)
    for x in range(0, W * S, 4):
        t = max(0.0, min(1.0, (x / (W * S) - 0.30) / 0.45))
        d.rectangle([x, 0, x + 3, H * S], fill=round(255 * t ** strength_left))
    v = Image.new("L", (W * S, H * S))
    dv = ImageDraw.Draw(v)
    for y in range(0, H * S, 4):
        t = max(0.0, min(1.0, 1 - (y / (H * S) - 0.55) / 0.35))
        dv.rectangle([0, y, W * S, y + 3], fill=round(255 * t))
    from PIL import ImageChops
    return ImageChops.multiply(m, v)


def bg_lattice():
    img = gradient((10, 32, 38), (4, 10, 14))
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    step = 150 * S
    for row in range(-1, H * S // step + 2):
        for col in range(-1, W * S // step + 2):
            cx = col * step + (step // 2 if row % 2 else 0)
            cy = row * step * 0.87
            d.polygon(star8(cx, cy, step * 0.42), outline=GOLD + (120,), width=2 * S)
            d.regular_polygon((cx, cy, step * 0.20), 8, rotation=22.5, outline=GOLD + (70,), width=S)
    alpha = layer.getchannel("A").point(lambda a: a)
    from PIL import ImageChops
    layer.putalpha(ImageChops.multiply(alpha, fade_mask()))
    img.paste(layer, (0, 0), layer)
    return img


def bg_arch():
    img = gradient((26, 18, 34), (6, 5, 10))
    # Warm light where the lamp hangs.
    glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([1170 * S, 200 * S, 1670 * S, 700 * S], fill=(232, 170, 90, 70))
    glow = glow.filter(ImageFilter.GaussianBlur(120 * S))
    img.paste(glow, (0, 0), glow)
    d = ImageDraw.Draw(img, "RGBA")
    # A pointed arch: two arcs, each centred on the other side's springing point, on two columns.
    cx, base, hw0, spring = 1525 * S, 1040 * S, 285 * S, 660 * S
    for inset, a in ((0, 150), (24 * S, 80)):
        hw = hw0 - inset
        lx, rx, r = cx - hw, cx + hw, 2 * hw
        d.arc([rx - r, spring - r, rx + r, spring + r], 180, 240, fill=GOLD + (a,), width=3 * S)
        d.arc([lx - r, spring - r, lx + r, spring + r], 300, 360, fill=GOLD + (a,), width=3 * S)
        d.line([(lx, spring), (lx, base)], fill=GOLD + (a,), width=3 * S)
        d.line([(rx, spring), (rx, base)], fill=GOLD + (a,), width=3 * S)
    top = spring - int(hw0 * math.sqrt(3))
    # The lamp on its chain.
    d.line([(cx, top + 30 * S), (cx, 250 * S)], fill=GOLD + (120,), width=2 * S)
    d.polygon([(cx - 14 * S, 250 * S), (cx + 14 * S, 250 * S), (cx + 20 * S, 282 * S), (cx, 300 * S), (cx - 20 * S, 282 * S)],
              fill=(240, 190, 110, 200))
    return img


def bg_night():
    img = gradient((14, 18, 48), (4, 6, 16))
    d = ImageDraw.Draw(img, "RGBA")
    rnd = random.Random(7)
    for _ in range(260):
        x, y = rnd.randrange(W * S), rnd.randrange(int(H * S * 0.75))
        r = rnd.choice((1, 1, 1, 2)) * S
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, rnd.randrange(60, 200)))
    # Crescent: a moon with a darker disc over it.
    mx, my, mr = 1180 * S, 95 * S, 40 * S   # between the date and the buttons, clear of both
    d.ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=(246, 226, 170, 255))
    d.ellipse([mx - mr + 17 * S, my - mr - 8 * S, mx + mr + 17 * S, my + mr - 8 * S], fill=(14, 18, 48, 255))
    # Domes and minarets along the bottom, behind the dock.
    sil = (3, 4, 12, 255)
    y0 = 905 * S
    d.rectangle([0, y0, W * S, H * S], fill=sil)
    for cx, r in ((1180, 120), (1480, 170), (1760, 100), (300, 90), (620, 130)):
        cx, r = cx * S, r * S
        d.rectangle([cx - r, y0 - r // 2, cx + r, y0], fill=sil)
        d.pieslice([cx - r, y0 - r // 2 - r, cx + r, y0 - r // 2 + r], 180, 360, fill=sil)
        d.line([(cx, y0 - r // 2 - r), (cx, y0 - r // 2 - r - 40 * S)], fill=sil, width=4 * S)
    for mx2, h in ((1300, 420), (1660, 360), (470, 330)):
        mx2, h = mx2 * S, h * S
        d.rectangle([mx2 - 14 * S, y0 - h, mx2 + 14 * S, y0], fill=sil)
        d.polygon([(mx2 - 18 * S, y0 - h), (mx2 + 18 * S, y0 - h), (mx2, y0 - h - 60 * S)], fill=sil)
        d.rectangle([mx2 - 22 * S, y0 - h * 0.7, mx2 + 22 * S, y0 - h * 0.7 + 12 * S], fill=sil)
    return img


def bg_photo(path):
    """One of the pictures in backgrounds/, made for this: the upper right calm, the bottom and left darker."""
    img = Image.open(path).convert("RGB").resize((W * S, H * S), Image.LANCZOS)
    # Darker on the left (the clock and the prayer line) and along the bottom (the apps), so they read over any
    # picture; the upper right, where the hadith goes, keeps its light.
    small = Image.new("L", (192, 108))
    small.putdata([round(255 * max(0.72 * max(0.0, 1 - x / 150) ** 0.9, 0.6 * max(0.0, (y - 60) / 48) ** 1.3))
                   for y in range(108) for x in range(192)])
    return Image.composite(Image.new("RGB", img.size, (0, 0, 0)), img, small.resize(img.size, Image.BICUBIC))


# Each background with the box its hadith goes in: (left, right, top, alignment). The pictures in backgrounds/ come
# first, with one of the three drawn in code after every fifth, so most hadith land on a picture and some on a pattern.
DRAWN = [(bg_lattice, (1250, 1800, 280, "right")), (bg_arch, (1290, 1760, 340, "center")),
         (bg_night, (1250, 1800, 280, "right"))]
PHOTO_DIR = os.path.join(HERE, "backgrounds")
PHOTOS = [((lambda p=os.path.join(PHOTO_DIR, n): bg_photo(p)), (1250, 1800, 280, "right"))
          for n in sorted(os.listdir(PHOTO_DIR)) if n.lower().endswith((".jpg", ".jpeg", ".png"))] \
    if os.path.isdir(PHOTO_DIR) else []
BACKGROUNDS = []
# The drawn backgrounds are spread evenly between the pictures.
_after = {round((k + 1) * len(PHOTOS) / (len(DRAWN) + 1)) - 1: d for k, d in enumerate(DRAWN)}
for _n, _photo in enumerate(PHOTOS):
    BACKGROUNDS.append(_photo)
    if _n in _after:
        BACKGROUNDS.append(_after[_n])
BACKGROUNDS += [b for b in DRAWN if b not in BACKGROUNDS]


def wrap(draw, text, f, width, **kw):
    lines, line = [], ""
    for word in text.split():
        trial = (line + " " + word).strip()
        if draw.textlength(trial, font=f, **kw) <= width or not line:
            line = trial
        else:
            lines.append(line)
            line = word
    lines.append(line)
    return lines


# The lowest the words may reach: below it come the prayer line's neighbours and the dock.
BOTTOM = 690   # the top of the dock on Home: the words never run behind the apps


def layout(d, text, paths, width, sizes, max_lines, kw, line_gap):
    """The largest size in sizes at which text fits in max_lines; returns (font, lines, line height)."""
    for size in sizes:
        f = font(paths, size * S)
        lines = wrap(d, text, f, width, **kw)
        if len(lines) <= max_lines:
            break
    return f, lines, int(size * line_gap * S)


def draw_hadith(img, item, lang, box):
    """Arabic on top, a short gold rule, the meaning in lang, then the source. lang "ar": the Arabic alone."""
    d = ImageDraw.Draw(img)
    box_l, box_r, box_t, align = box[0] * S, box[1] * S, box[2] * S, box[3]
    width = box_r - box_l
    spec = LANGS[lang]
    ar_kw = dict(direction="rtl", language="ar") if RAQM else {}
    tr_kw = {}
    if RAQM and spec["shaped"] and lang != "ar":
        tr_kw = dict(direction="rtl" if spec["rtl"] else "ltr", language=lang)

    blocks = []   # (font, lines, line height, colour, kw, rtl)
    show_arabic = RAQM
    for scale in (1.0, 0.9, 0.8, 0.72, 0.64):
        blocks = []
        if show_arabic:
            sizes = [round(x * scale) for x in (60, 56, 52, 48, 44)]
            f, lines, lh = layout(d, item["ar"], NASKH, width, sizes, 3, ar_kw, 1.55)
            blocks.append((f, lines, lh, GOLD_LIGHT, ar_kw, True))
        if lang != "ar":
            quoted = item[lang] if spec["rtl"] or spec["shaped"] else "\u201c" + item[lang] + "\u201d"
            if lang == "ur":
                sizes, gap = [round(x * scale) for x in (36, 34, 32, 30)], 2.0
            elif lang == "bn":
                sizes, gap = [round(x * scale) for x in (40, 38, 36, 34)], 1.55
            else:
                sizes, gap = [round(x * scale) for x in (44, 42, 40, 38, 36)], 1.35
            f, lines, lh = layout(d, quoted, spec["text"], width, sizes, 4, tr_kw, gap)
            blocks.append((f, lines, lh, (246, 240, 226), tr_kw, spec["rtl"]))
        height = sum(lh * len(lines) for _, lines, lh, _, _, _ in blocks) + 70 * S * (len(blocks) - 1) + 70 * S
        if box_t + height <= BOTTOM * S:
            break

    src_kw = dict(direction="rtl", language=lang) if RAQM and spec["rtl"] else {}
    if RAQM and lang == "bn":
        src_kw = dict(language="bn")
    fs = font(spec["src"], 26 * S)
    src = source_in(lang, item["source"])
    src = src + " \u2014" if spec["rtl"] else "\u2014 " + src
    bottom = box_t + height
    # A soft shade behind the words, so a pattern never runs through them; darker on a bright picture (a sunlit sky).
    from PIL import ImageStat
    lum = ImageStat.Stat(img.crop((int(box_l), int(box_t), int(box_r), int(bottom))).convert("L")).mean[0]
    alpha = 160 + max(0, min(70, round((lum - 60) * 1.2)))
    shade = Image.new("RGBA", img.size, (0, 0, 0, 0))
    if lum < 60:
        ImageDraw.Draw(shade).rounded_rectangle([box_l - 60 * S, box_t - 50 * S, box_r + 60 * S, bottom + 50 * S],
                                                radius=60 * S, fill=(0, 0, 0, alpha))
        shade = shade.filter(ImageFilter.GaussianBlur(40 * S))
    else:
        # A bright picture (a sunlit sky): the whole upper right darkens smoothly toward its corner, like evening
        # light, instead of a box that would show its edges.
        small = Image.new("L", (192, 108))
        far = math.hypot(192 * 0.80, 108 * 1.25)
        small.putdata([round(min(alpha + 25, 235) * max(0.0, 1 - math.hypot(192 - x, y * 0.85) / far) ** 1.2)
                       for y in range(108) for x in range(192)])
        shade.putalpha(small.resize(img.size, Image.BICUBIC))
    img.paste(shade, (0, 0), shade)
    d = ImageDraw.Draw(img)

    def x_for(w, rtl):
        if align == "center":
            return (box_l + box_r - w) / 2
        return box_r - w   # the right edge: where Arabic starts, and where the Latin text lines up with it

    y = box_t
    for n, (f, lines, lh, colour, kw, rtl) in enumerate(blocks):
        if n:
            rule = 120 * S
            cx = (box_l + box_r) / 2 if align == "center" else box_r - rule
            d.line([(cx - (rule / 2 if align == "center" else 0), y + 22 * S),
                    (cx + (rule / 2 if align == "center" else rule), y + 22 * S)], fill=GOLD, width=2 * S)
            y += 60 * S
        for ln in lines:
            d.text((x_for(d.textlength(ln, font=f, **kw), rtl), y), ln, font=f, fill=colour, **kw)
            y += lh
    d.text((x_for(d.textlength(src, font=fs, **src_kw), spec["rtl"]), y + 18 * S), src, font=fs, fill=GOLD, **src_kw)


GOLD_LIGHT = (240, 214, 150)


def can_draw(lang):
    """lang itself when this Python can draw it with the Arabic; otherwise the best it can do, and why."""
    if lang not in LANGS:
        return "en", "no hadith in '%s' yet: English" % lang
    if RAQM:
        return lang, "ok"
    if LANGS[lang]["shaped"]:
        return "en", "this Python cannot join Arabic, Bangla or Urdu letters (no libraqm/FriBiDi): English without the Arabic"
    return lang, "this Python cannot join Arabic letters (no libraqm/FriBiDi): the meaning without the Arabic"


def main():
    args = sys.argv[1:]
    if args[:1] == ["--check"]:
        lang, why = can_draw(args[1] if len(args) > 1 else "en")
        print(lang if why == "ok" else lang + "\t" + why)
        return
    out = args[0] if args else os.path.join(HERE, "wallpapers")
    lang, why = can_draw(args[1] if len(args) > 1 else "en")
    if why != "ok":
        print("Note: " + why, file=sys.stderr)
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(HERE, "hadith.json"), encoding="utf-8") as fh:
        items = [h for h in json.load(fh)["hadith"] if h.get("ar") and (lang == "ar" or h.get(lang))]
    caps = []
    for i, item in enumerate(items, 1):
        background, box = BACKGROUNDS[(i - 1) % len(BACKGROUNDS)]
        img = background()
        draw_hadith(img, item, lang, box)
        name = "%02d.jpg" % i
        img.resize((W, H), Image.LANCZOS).save(os.path.join(out, name), quality=86, optimize=True)
        caps.append(name + "\t" + item["source"])
    with open(os.path.join(out, "captions.txt"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(caps) + "\n")
    print("%d hadith wallpapers (%s) in %s" % (len(items), lang, out))


if __name__ == "__main__":
    main()
