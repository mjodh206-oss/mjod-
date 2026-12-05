"""Core utilities: procedural noise, colour, Arabic typesetting, film grading."""
import os, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import arabic_reshaper
from bidi.algorithm import get_display

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONTS = os.path.join(ROOT, "assets", "fonts")

# ---------------------------------------------------------------- noise
def fbm(h, w, octaves=6, seed=0, persistence=0.5, base=4):
    """Fractal value noise in [0,1], smooth and tile-free."""
    rng = np.random.default_rng(seed)
    out = np.zeros((h, w), np.float32)
    amp, tot = 1.0, 0.0
    for o in range(octaves):
        gh = max(2, int(base * 2 ** o))
        gw = max(2, int(base * 2 ** o * w / h))
        g = rng.random((gh, gw)).astype(np.float32)
        gi = Image.fromarray((g * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)
        out += amp * (np.asarray(gi, np.float32) / 255.0)
        tot += amp
        amp *= persistence
    out /= tot
    return out


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a + 1e-9), 0, 1)
    return t * t * (3 - 2 * t)


def ease(t, kind="inout"):
    t = np.clip(t, 0, 1)
    if kind == "inout":
        return t * t * (3 - 2 * t)
    if kind == "out":
        return 1 - (1 - t) ** 3
    if kind == "in":
        return t ** 3
    if kind == "outquart":
        return 1 - (1 - t) ** 4
    return t


def lerp(a, b, t):
    return a + (b - a) * t


# ---------------------------------------------------------------- colour
def hx(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def vgrad(h, w, stops):
    """Vertical gradient. stops = [(pos0..1, '#rrggbb'), ...]"""
    ys = np.linspace(0, 1, h, dtype=np.float32)
    pos = np.array([s[0] for s in stops], np.float32)
    cols = np.array([hx(s[1]) for s in stops], np.float32)
    img = np.zeros((h, w, 3), np.float32)
    for c in range(3):
        img[:, :, c] = np.interp(ys, pos, cols[:, c])[:, None]
    return img


def radial_glow(h, w, cx, cy, r, colour, strength=1.0, power=2.0):
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / max(r, 1)
    g = np.clip(1 - d, 0, 1) ** power * strength
    return g[:, :, None] * hx(colour)[None, None, :]


def tint_gray(arr, lo="#000000", hi="#ffffff"):
    a = np.clip(arr, 0, 1)[:, :, None]
    return hx(lo) * (1 - a) + hx(hi) * a


# ---------------------------------------------------------------- arabic type
_reshape_cache = {}

_reshaper = arabic_reshaper.ArabicReshaper(configuration={
    'delete_harakat': False, 'support_ligatures': True,
    'use_unshaped_instead_of_isolated': True})


def ar(text):
    if text in _reshape_cache:
        return _reshape_cache[text]
    r = get_display(_reshaper.reshape(text))
    _reshape_cache[text] = r
    return r


_font_cache = {}

def font(name, size, weight=None):
    key = (name, int(size), weight)
    if key in _font_cache:
        return _font_cache[key]
    f = ImageFont.truetype(os.path.join(FONTS, name), int(size))
    if weight:
        try:
            f.set_variation_by_name(weight)
        except Exception:
            try:
                axes = [a["name"] for a in f.get_variation_axes()]
                vals = [160 if "wght" in a else a["default"] for a in axes]
                f.set_variation_by_axes(vals)
            except Exception:
                pass
    _font_cache[key] = f
    return f


def text_size(txt, fnt, rtl=False):
    s = ar(txt) if rtl else txt
    b = fnt.getbbox(s)
    return b[2] - b[0], b[3] - b[1], b


def wrap(txt, fnt, maxw, rtl=False):
    if "\n" in txt:
        out = []
        for part in txt.split("\n"):
            out.extend(wrap(part, fnt, maxw, rtl))
        return out
    words, lines, cur = txt.split(" "), [], ""
    for w0 in words:
        trial = (cur + " " + w0).strip()
        if text_size(trial, fnt, rtl)[0] <= maxw or not cur:
            cur = trial
        else:
            lines.append(cur)
            cur = w0
    if cur:
        lines.append(cur)
    return lines


def draw_text_block(img, txt, fnt, xy, maxw, fill=(255, 255, 255), rtl=True,
                    align="right", leading=1.42, shadow=None, tracking=0.0):
    """Draw wrapped text. xy = anchor point (x, y-top). Returns bottom y."""
    d = ImageDraw.Draw(img)
    lines = wrap(txt, fnt, maxw, rtl)
    x, y = xy
    lh = int(fnt.size * leading)
    for i, ln in enumerate(lines):
        s = ar(ln) if rtl else ln
        anchor = "ra" if align == "right" else ("ma" if align == "center" else "la")
        px = x
        if tracking:
            # manual tracking for latin/display lines
            widths = [d.textlength(ch, font=fnt) for ch in s]
            total = sum(widths) + tracking * (len(s) - 1)
            cx = x - total if align == "right" else (x - total / 2 if align == "center" else x)
            for ch, wch in zip(s, widths):
                if shadow:
                    d.text((cx + shadow[0], y + i * lh + shadow[1]), ch, font=fnt, fill=shadow[2])
                d.text((cx, y + i * lh), ch, font=fnt, fill=fill)
                cx += wch + tracking
        else:
            if shadow:
                d.text((px + shadow[0], y + i * lh + shadow[1]), s, font=fnt, fill=shadow[2], anchor=anchor)
            d.text((px, y + i * lh), s, font=fnt, fill=fill, anchor=anchor)
    return y + len(lines) * lh


# ---------------------------------------------------------------- grading
def gauss(arr, r):
    if r <= 0:
        return arr
    im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))
    im = im.filter(ImageFilter.GaussianBlur(r))
    return np.asarray(im, np.float32)


def vignette(h, w, strength=0.55, power=2.2):
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = (xx - w / 2) / (w / 2)
    ny = (yy - h / 2) / (h / 2)
    r = np.sqrt(nx ** 2 * 0.85 + ny ** 2 * 1.0)
    v = 1 - strength * np.clip(r / 1.35, 0, 1) ** power
    return v[:, :, None]


def bloom(img, thresh=200, radius=18, amount=0.55):
    a = np.clip(img - thresh, 0, 255) / max(1e-6, (255 - thresh))
    b = gauss(a, radius)
    return img + b * amount


def grain(h, w, seed, amount=7.0, chroma=0.25):
    rng = np.random.default_rng(seed)
    n = rng.normal(0, amount, (h, w, 1)).astype(np.float32)
    if chroma:
        n = n + rng.normal(0, amount * chroma, (h, w, 3)).astype(np.float32)
    return n


def grade(img, lift=(0.012, 0.018, 0.024), gain=(1.02, 1.0, 0.97),
          contrast=1.06, sat=1.0, teal_shadow=0.16):
    x = img / 255.0
    # filmic-ish contrast around 0.42
    x = (x - 0.42) * contrast + 0.42
    # teal in shadows / warm in highlights
    lum = x[:, :, 0] * 0.299 + x[:, :, 1] * 0.587 + x[:, :, 2] * 0.114
    shadowmask = np.clip(1 - lum * 2.2, 0, 1)[:, :, None]
    teal = np.array([0.05, 0.13, 0.16], np.float32)
    x = x * (1 - teal_shadow * shadowmask) + teal * teal_shadow * shadowmask
    warm = np.clip((lum - 0.55) * 2.0, 0, 1)[:, :, None]
    x = x + warm * np.array([0.05, 0.02, -0.02], np.float32)
    x = x * np.array(gain, np.float32)[None, None, :] + np.array(lift, np.float32)[None, None, :]
    if sat != 1.0:
        l = (x[:, :, 0] * 0.299 + x[:, :, 1] * 0.587 + x[:, :, 2] * 0.114)[:, :, None]
        x = l + (x - l) * sat
    return np.clip(x * 255.0, 0, 255)


def resize_rgb(arr, size, resample=Image.LANCZOS):
    return np.asarray(Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)).resize(size, resample), np.float32)


def over(base, layer_rgb, layer_a):
    """alpha composite float arrays"""
    a = layer_a[:, :, None] if layer_a.ndim == 2 else layer_a
    return base * (1 - a) + layer_rgb * a


def to_img(arr):
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))


def add_light(img, mask, colour, strength=1.0):
    return img + mask[:, :, None] * hx(colour)[None, None, :] * strength
