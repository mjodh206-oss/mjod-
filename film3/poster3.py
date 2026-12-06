"""Poster / thumbnail (1080x1350) for the Franklin film."""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from film import titles as TTL
from film.util import font, ease

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PW, PH = 1080, 1350


def build():
    src = Image.open(os.path.join(ROOT, "assets", "plates3", "ships_ice_wide.png")).convert("RGB")
    # cover-crop the 9:16 plate to 4:5
    tw = int(src.height * PW / PH)
    if tw <= src.width:
        x0 = (src.width - tw) // 2
        im = src.crop((x0, 0, x0 + tw, src.height))
    else:
        th = int(src.width * PH / PW)
        y0 = (src.height - th) // 2
        im = src.crop((0, y0, src.width, y0 + th))
    im = im.resize((PW, PH), Image.LANCZOS)
    a = np.asarray(im, np.float32)

    # cold cinematic grade + bottom scrim
    a = a * np.array([0.86, 0.95, 1.06], np.float32)
    a = np.clip((a - 128) * 1.12 + 128, 0, 255)
    yy = np.linspace(0, 1, PH, dtype=np.float32)[:, None, None]
    scrim = np.clip((yy - 0.34) / 0.66, 0, 1) ** 1.5 * 0.86
    a = a * (1 - scrim) + np.array([6, 10, 14], np.float32) * scrim
    arr = np.clip(a, 0, 255)
    im = Image.fromarray(arr.astype(np.uint8))

    lay = Image.new("RGBA", (PW, PH), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)

    # brand mark
    fb = font("Amiri-Regular.ttf", 40)
    br = TTL._text_img("وراء الحكاية", fb, TTL.CREAM)
    gb = TTL._grad_fill(br, (216, 168, 96), (250, 240, 220))
    lay.alpha_composite(gb, (int((PW - br.width) / 2), 54))
    d.line([(PW / 2 - 120, 120), (PW / 2 - 22, 120)], fill=(214, 170, 108, 190), width=2)
    d.line([(PW / 2 + 22, 120), (PW / 2 + 120, 120)], fill=(214, 170, 108, 190), width=2)

    # headline
    f1 = font("Amiri-Bold.ttf", 96)
    lines = ["129 رجلاً", "اختفوا في الجليد…"]
    y = 830
    for ln in lines:
        t = TTL._text_img(ln, f1, TTL.CREAM)
        g = TTL._grad_fill(t, (208, 160, 92), (252, 243, 224))
        sh = Image.new("RGBA", g.size, (0, 0, 0, 0))
        sh.paste((0, 0, 0, 170), (0, 0), t)
        lay.alpha_composite(sh, (int((PW - t.width) / 2 + 3), int(y + 6)))
        lay.alpha_composite(TTL._glow(g, 18, (240, 190, 120), 0.5), (int((PW - t.width) / 2), int(y)))
        lay.alpha_composite(g, (int((PW - t.width) / 2), int(y)))
        y += int(f1.size * 1.06)

    # sub-line
    f2 = font("Amiri-Bold.ttf", 66)
    sub = TTL._text_img("ماذا حدث للبعثة؟", f2, TTL.CREAM)
    g2 = TTL._grad_fill(sub, (214, 172, 108), (250, 236, 210))
    lay.alpha_composite(g2, (int((PW - sub.width) / 2), int(y + 16)))

    # date strip
    f3 = font("Cairo-VF.ttf", 34)
    d.line([(PW / 2 - 150, PH - 78), (PW / 2 + 150, PH - 78)], fill=(214, 170, 108, 120), width=1)
    tag = TTL._text_img("1845 — 2016", f3, TTL.CREAM)
    gt = TTL._grad_fill(tag, (200, 190, 176), (240, 234, 224))
    lay.alpha_composite(gt, (int((PW - tag.width) / 2), PH - 62))

    out = Image.alpha_composite(im.convert("RGBA"), lay).convert("RGB")
    # subtle grain
    rng = np.random.default_rng(9)
    g = rng.normal(0, 5.5, (PH, PW, 1)).repeat(3, axis=2).astype(np.float32)
    out = Image.fromarray(np.clip(np.asarray(out, np.float32) + g, 0, 255).astype(np.uint8))
    p = os.path.join(ROOT, "output", "poster_franklin.jpg")
    out.save(p, quality=92)
    print("poster", p, out.size)
    return p


if __name__ == "__main__":
    build()
