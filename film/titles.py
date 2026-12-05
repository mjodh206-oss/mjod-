"""On-screen typography: Arabic display lines, the CROATOAN word, the channel end-card."""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops
from .util import *
from . import edl

W, H = 1080, 1920
GOLD = (232, 195, 138)
CREAM = (245, 238, 226)
DARK = (8, 10, 12)

_cache = {}


def _grad_fill(mask, c0, c1):
    """vertical two-tone gradient applied through a glyph mask"""
    h = mask.size[1]
    g = np.linspace(0, 1, h, dtype=np.float32)[:, None]
    top, bot = hx("#%02x%02x%02x" % c1), hx("#%02x%02x%02x" % c0)
    grad = (top[None, :] * (1 - g) + bot[None, :] * g)
    col = np.repeat(grad[:, None, :], mask.size[0], axis=1)
    a = np.asarray(mask, np.float32)[:, :, None] / 255.0
    rgb = np.clip(col * a + 255 * (1 - a), 0, 255)
    out = Image.fromarray(rgb.astype(np.uint8), "RGB").convert("RGBA")
    out.putalpha(mask)
    return out


def _scrim(size, centre, radius, strength=0.55):
    w, h = size
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    d = np.sqrt(((xx - centre[0]) / radius[0]) ** 2 + ((yy - centre[1]) / radius[1]) ** 2)
    a = np.clip(1 - d, 0, 1) ** 1.6 * strength
    im = Image.new("RGBA", size, (0, 0, 0, 0))
    im.putalpha(Image.fromarray((a * 255).astype(np.uint8)))
    return im


def _glow(layer, radius, colour, strength=0.85):
    a = layer.split()[3].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", layer.size, colour + (0,))
    g.putalpha(a.point(lambda v: int(v * strength)))
    return g


def _text_img(txt, fnt, fill, rtl=True, align="center", tracking=0, stroke=0):
    tmp = Image.new("L", (W, 700), 0)
    d = ImageDraw.Draw(tmp)
    s = ar(txt) if rtl else txt
    if tracking:
        widths = [d.textlength(c, font=fnt) for c in s]
        total = sum(widths) + tracking * (len(s) - 1)
        x = W / 2 - total / 2
        for c, wc in zip(s, widths):
            d.text((x, 0), c, font=fnt, fill=255)
            x += wc + tracking
    else:
        d.text((W / 2, 0), s, font=fnt, fill=255, anchor="ma")
    bbox = tmp.getbbox()
    if not bbox:
        return None
    return tmp.crop(bbox)


def build(spec):
    """returns RGBA full-frame layer for a text spec (cached)"""
    key = tuple(sorted(spec.items(), key=lambda kv: kv[0]))
    if key in _cache:
        return _cache[key]
    style = spec["style"]
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    if style == "impact":
        fnt = font("Amiri-Bold.ttf", int(spec.get("size", 152)))
        lines = wrap(spec["ar"], fnt, 940, rtl=True)
        imgs = [_text_img(l, fnt, CREAM) for l in lines]
        imgs = [i for i in imgs if i is not None]
        total_h = sum(i.size[1] for i in imgs) + int(fnt.size * 0.22) * (len(imgs) - 1)
        y = spec["y"] * H - total_h / 2
        cy = spec["y"] * H
        scrim = _scrim((W, H), (W / 2, cy), (520, 220), 0.55)
        layer.alpha_composite(scrim)
        for im in imgs:
            g = _grad_fill(im, (206, 158, 92), (250, 240, 220))
            sh = Image.new("RGBA", g.size, (0, 0, 0, 0))
            sh.paste((0, 0, 0, 170), (0, 0), im)
            layer.alpha_composite(sh, (int(W / 2 - im.size[0] / 2 + 3), int(y + 5)))
            layer.alpha_composite(_glow(g, 16, (240, 190, 120), 0.55), (int(W / 2 - im.size[0] / 2), int(y)))
            layer.alpha_composite(g, (int(W / 2 - im.size[0] / 2), int(y)))
            y += im.size[1] + int(fnt.size * 0.22)

    elif style == "quote":
        fnt = font("Amiri-Bold.ttf", int(spec.get("size", 82)))
        im = _text_img(spec["ar"], fnt, CREAM)
        y = spec["y"] * H
        scrim = _scrim((W, H), (W / 2, y + 30), (470, 150), 0.5)
        layer.alpha_composite(scrim)
        # thin gold rule above
        d = ImageDraw.Draw(layer)
        rw = 150
        d.line([(W / 2 - rw, y - 34), (W / 2 + rw, y - 34)], fill=(214, 170, 108, 200), width=3)
        d.ellipse([W / 2 - 5, y - 39, W / 2 + 5, y - 29], fill=(232, 195, 138, 230))
        g = _grad_fill(im, (214, 202, 182), (250, 246, 238))
        sh = Image.new("RGBA", g.size, (0, 0, 0, 0))
        sh.paste((0, 0, 0, 160), (0, 0), im)
        layer.alpha_composite(sh, (int(W / 2 - im.size[0] / 2 + 2), int(y + 3)))
        layer.alpha_composite(g, (int(W / 2 - im.size[0] / 2), int(y)))

    elif style == "chip":
        fnt = font("Amiri-Bold.ttf", 64)
        im = _text_img(spec["ar"], fnt, CREAM)
        y = spec["y"] * H
        pad_x, pad_y = 46, 26
        bw, bh = im.size[0] + pad_x * 2, im.size[1] + pad_y * 2
        box = Image.new("RGBA", (int(bw), int(bh)), (0, 0, 0, 0))
        bd = ImageDraw.Draw(box)
        bd.rounded_rectangle([0, 0, bw - 1, bh - 1], radius=12, fill=(6, 8, 10, 168),
                             outline=(214, 170, 108, 210), width=2)
        x0, y0 = int(W / 2 - bw / 2), int(y - bh / 2)
        layer.alpha_composite(box, (x0, y0))
        g = _grad_fill(im, (222, 186, 130), (248, 236, 214))
        layer.alpha_composite(g, (int(W / 2 - im.size[0] / 2), int(y - im.size[1] / 2)))

    elif style == "latin":
        fnt = font("Cinzel-VF.ttf", 128, "Black")
        im = _text_img(spec["latin"], fnt, CREAM, rtl=False, tracking=16)
        y = spec["y"] * H
        scrim = _scrim((W, H), (W / 2, y + 40), (520, 230), 0.6)
        layer.alpha_composite(scrim)
        g = _grad_fill(im, (222, 180, 112), (252, 240, 216))
        layer.alpha_composite(_glow(g, 24, (230, 180, 110), 0.6), (int(W / 2 - im.size[0] / 2), int(y)))
        layer.alpha_composite(g, (int(W / 2 - im.size[0] / 2), int(y)))
        if spec.get("ar"):
            f2 = font("Amiri-Bold.ttf", 58)
            im2 = _text_img(spec["ar"], f2, CREAM)
            g2 = _grad_fill(im2, (200, 190, 176), (240, 234, 224))
            layer.alpha_composite(g2, (int(W / 2 - im2.size[0] / 2), int(y + im.size[1] + 26)))

    _cache[key] = layer
    return layer


def logo_card(t):
    """channel end card; t = seconds into the card"""
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # soft dark backdrop so the wordmark reads
    a = np.clip(np.sin(np.clip(t / 1.1, 0, 1) * math.pi / 2) * 0.86, 0, 1)
    layer.alpha_composite(Image.new("RGBA", (W, H), (4, 6, 8, int(a * 255))))

    f1 = font("Amiri-Bold.ttf", 148)
    im1 = _text_img("وراء الحكاية", f1, CREAM)
    f2 = font("Amiri-Regular.ttf", 52)
    im2 = _text_img("وراء كل حكاية... سر يستحق الاكتشاف.", f2, CREAM)

    rise = int((1 - ease(min(1, t / 0.9), "out")) * 26)
    y1 = int(H * 0.44) + rise
    g1 = _grad_fill(im1, (216, 168, 96), (252, 242, 222))
    layer.alpha_composite(_glow(g1, 26, (230, 180, 110), 0.55), (int(W / 2 - im1.size[0] / 2), y1))
    layer.alpha_composite(g1, (int(W / 2 - im1.size[0] / 2), y1))

    ry = y1 + im1.size[1] + 34
    rw = 210
    d.line([(W / 2 - rw, ry), (W / 2 - 26, ry)], fill=(214, 170, 108, 205), width=3)
    d.line([(W / 2 + 26, ry), (W / 2 + rw, ry)], fill=(214, 170, 108, 205), width=3)
    d.ellipse([W / 2 - 7, ry - 7, W / 2 + 7, ry + 7], fill=(232, 195, 138, 235))

    y2 = ry + 48
    g2 = _grad_fill(im2, (196, 186, 172), (240, 236, 228))
    layer.alpha_composite(g2, (int(W / 2 - im2.size[0] / 2), y2))

    # fade out at the very end
    if t > 1.75:
        k = np.clip((t - 1.75) / 0.7, 0, 1)
        arr = np.asarray(layer, np.float32)
        arr[:, :, 3] *= (1 - k)
        layer = Image.fromarray(arr.astype(np.uint8), "RGBA")
    return layer
