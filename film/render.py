"""Frame renderer. 2.5D camera on photographic plates + atmospheric layers,
practical overlays (carved lettering, map route) and film finishing."""
import os, math, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops
from .util import *
from . import edl, titles

W, H = 1080, 1920
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLATE_DIR = os.path.join(ROOT, "assets", "plates")
FPS = edl.FPS

# ------------------------------------------------------------------ caches
_plates = {}
_fg = {}
_vig = None
_fog = None
_grain = None
_rain = None
_dust = None
_text_np = {}
_carved = {}
_map_labels = None


def plate(name):
    if name not in _plates:
        p = os.path.join(PLATE_DIR, name + ".png")
        im = Image.open(p).convert("RGB")
        im = im.resize((int(im.width * 2), int(im.height * 2)), Image.LANCZOS)
        im = im.filter(ImageFilter.UnsharpMask(radius=2.2, percent=55, threshold=2))
        _plates[name] = im
    return _plates[name]


def init_globals():
    global _vig, _fog, _grain, _rain, _dust, _map_labels
    if _vig is not None:
        return
    _vig = vignette(H, W, 0.66, 1.75).astype(np.float32)
    f1 = fbm(H // 2, W // 2, 6, 11, 0.55, 3)
    f2 = fbm(H // 2, W // 2, 5, 23, 0.5, 2)
    f1 = np.asarray(Image.fromarray((f1 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    f2 = np.asarray(Image.fromarray((f2 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    _fog = [np.clip(f1 ** 1.35 * 1.5, 0, 1), np.clip(f2 ** 1.6 * 1.6, 0, 1)]
    _grain = [grain(H, W, 1000 + i, 6.5, 0.22) for i in range(8)]
    # rain: two streak plates
    r = np.random.default_rng(5).random((H, W)).astype(np.float32)
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    rr = np.random.default_rng(9)
    for _ in range(420):
        x, y = rr.uniform(0, W), rr.uniform(0, H)
        ln = rr.uniform(26, 90)
        d.line([(x, y), (x - ln * 0.18, y + ln)], fill=int(rr.uniform(70, 190)), width=1)
    rain1 = np.asarray(im.filter(ImageFilter.GaussianBlur(0.7)), np.float32) / 255.
    im2 = Image.new("L", (W, H), 0)
    d2 = ImageDraw.Draw(im2)
    for _ in range(260):
        x, y = rr.uniform(0, W), rr.uniform(0, H)
        ln = rr.uniform(50, 150)
        d2.line([(x, y), (x - ln * 0.2, y + ln)], fill=int(rr.uniform(40, 120)), width=2)
    rain2 = np.asarray(im2.filter(ImageFilter.GaussianBlur(1.4)), np.float32) / 255.
    _rain = [rain1, rain2]
    d = np.random.default_rng(31)
    _dust = np.stack([d.random(180), d.random(180), d.uniform(0.004, 0.02, 180),
                      d.uniform(0, 6.28, 180), d.uniform(0.6, 2.4, 180)], 1)
    _map_labels = build_map_labels()


# ------------------------------------------------------------------ camera
def camera(img, zoom, cx, cy, rot=0.0, out=(W, H)):
    pw, ph = img.size
    ch = ph / zoom
    cw = ch * out[0] / out[1]
    if cw > pw:
        cw = pw
        ch = cw * out[1] / out[0]
    sx, sy = cx * pw, cy * ph
    x0 = min(max(sx - cw / 2, 0), pw - cw)
    y0 = min(max(sy - ch / 2, 0), ph - ch)
    k = cw / out[0]
    c, s = math.cos(rot), math.sin(rot)
    ox, oy = out[0] / 2, out[1] / 2
    a, b, d, e = k * c, k * s, -k * s, k * c
    ccx = (x0 + cw / 2) - (a * ox + b * oy)
    ccy = (y0 + ch / 2) - (d * ox + e * oy)
    return img.transform(out, Image.AFFINE, (a, b, ccx, d, e, ccy), resample=Image.BICUBIC)


def handheld(t, amp=1.0):
    hx = (math.sin(t * 0.83 + 1.3) * 0.32 + math.sin(t * 2.11 + 0.4) * 0.16) * amp
    hy = (math.sin(t * 1.07 + 2.1) * 0.30 + math.sin(t * 2.71 + 1.1) * 0.14) * amp
    return hx, hy


# ------------------------------------------------------------------ atmos
def add_fog(arr, t, strength=0.22, col=(126, 146, 156), speed=(6.0, 14.0), grad=0.0):
    f1, f2 = _fog
    ox = int(t * speed[1]) % W
    oy = int(t * speed[0]) % H
    m = np.roll(np.roll(f2, ox, axis=1), -oy, axis=0) * 0.62
    m += np.roll(np.roll(f1, int(t * speed[1] * 0.6) % W, axis=1), -int(t * speed[0] * 0.55) % H, axis=0) * 0.38
    m = np.clip(m, 0, 1)[:, :, None]
    if grad:
        yy = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
        m = m * np.clip((yy - 0.35) / max(1e-3, grad), 0, 1) if grad > 0 else m
    a = m * strength
    c = np.array(col, np.float32) * (arr.mean() / 128.0 * 0.55 + 0.55)
    return arr * (1 - a) + np.clip(c, 0, 255) * a


def add_dust(arr, t, strength=1.0, col=(255, 226, 190)):
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    for (x, y, sp, ph, sz) in _dust:
        px = (x + 0.012 * math.sin(t * 0.5 + ph)) % 1.0 * W
        py = (y - sp * t) % 1.0 * H
        r = 1.1 + sz * 0.9
        d.ellipse([px - r, py - r, px + r, py + r], fill=int(70 + 120 * (0.5 + 0.5 * math.sin(t * 2 + ph))))
    m = np.asarray(im.filter(ImageFilter.GaussianBlur(1.1)), np.float32)[:, :, None] / 255.
    return arr + m * np.array(col, np.float32) * 0.55 * strength


def add_rain(arr, t, strength=0.6):
    m = np.roll(_rain[0], int(t * 2400) % H, axis=0) * 0.7 + np.roll(_rain[1], int(t * 1500) % H, axis=0) * 0.5
    return arr + m[:, :, None] * np.array([150, 170, 184], np.float32) * strength


def add_lightning(arr, t, strikes):
    g = 0.0
    for (tl, amp) in strikes:
        d = t - tl
        if 0 <= d < 0.8:
            g += amp * math.exp(-d * 7.0) * (1.0 + 0.6 * math.exp(-d * 30))
    if g > 0.001:
        arr = arr + g * np.array([150, 172, 190], np.float32)
    return np.clip(arr, 0, 255)


def fg_over(arr, name, zoom, cx, cy, rot=0.0, alpha=1.0, tint=None):
    if name not in _fg:
        im = plate(name).convert("RGBA")
        a = np.asarray(im, np.float32)
        lum = a[:, :, :3].max(axis=2)
        alpha_arr = np.clip(lum / 150.0, 0, 1) ** 0.85 * 255
        a[:, :, 3] = alpha_arr
        _fg[name] = Image.fromarray(a.astype(np.uint8), "RGBA")
    lay = camera(_fg[name], zoom, cx, cy, rot, out=(W, H))
    a = np.asarray(lay, np.float32)
    al = a[:, :, 3:4] / 255. * alpha
    rgb = a[:, :, :3]
    if tint is not None:
        rgb = rgb * np.array(tint, np.float32) / 255.
    return arr * (1 - al) + rgb * al


def _leaf_poly(cx, cy, r, ang, aspect=0.42):
    """pointed leaf outline"""
    pts = []
    for i in range(14):
        u = i / 14 * math.tau
        # two arcs meeting at the tips
        rr = r * (abs(math.sin(u)) ** 0.55)
        px = math.cos(u) * rr
        py = math.sin(u) * rr * aspect
        px, py = (px * math.cos(ang) - py * math.sin(ang), px * math.sin(ang) + py * math.cos(ang))
        pts.append((cx + px, cy + py))
    return pts


def add_fg_leaves(arr, t, n=6, speed=1.0, alpha=0.8, seed=12):
    """defocused leaves drifting past the lens: cheap, convincing foreground parallax"""
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    rng = np.random.default_rng(seed)
    for i in range(n):
        ph = rng.uniform(0, 1)
        sp = rng.uniform(0.03, 0.07) * speed
        u = (ph + sp * t) % 1.45 - 0.22
        side = i % 2
        v = rng.uniform(-0.02, 0.10) if side == 0 else rng.uniform(0.86, 1.02)
        x = u * W
        # keep them out of the middle of frame, at the edges only
        x = x if (x < W * 0.26 or W * 0.74 < x) else W + 300
        y = (v + 0.006 * math.sin(t * 0.9 + i * 2)) * H
        r = rng.uniform(45, 85)
        ang = rng.uniform(0, math.tau) + t * 0.05 * (1 if i % 2 else -1)
        d.polygon(_leaf_poly(x, y, r, ang), fill=255)
    m = np.asarray(im.filter(ImageFilter.GaussianBlur(13)), np.float32)[:, :, None] / 255.
    m = np.clip(m, 0, 1) * alpha
    return arr * (1 - m * 0.95) + np.array([11, 14, 15], np.float32) * m


def add_shadows(arr, t, n=4, alpha=0.16):
    """distant human shadows drifting between trees (explicitly a hypothesis, not a fact)"""
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    rng = np.random.default_rng(77)
    for i in range(n):
        prog = ((t * 0.055 + i * 0.27) % 1.0)
        x = -120 + prog * (W + 240)
        base = H * (0.66 + 0.05 * (i % 2))
        h = 150 + 40 * ((i * 37) % 3)
        sway = math.sin(t * 1.4 + i) * 3
        # simple walking silhouette: torso, head, legs
        d.ellipse([x - h * 0.05, base - h * 1.02, x + h * 0.05, base - h * 0.90], fill=255)
        d.polygon([(x - h * 0.075, base - h * 0.90), (x + h * 0.075, base - h * 0.90),
                   (x + h * 0.06, base - h * 0.42), (x - h * 0.06, base - h * 0.42)], fill=255)
        d.line([(x - h * 0.03, base - h * 0.44), (x - h * 0.09 + sway, base)], fill=255, width=int(h * 0.035))
        d.line([(x + h * 0.03, base - h * 0.44), (x + h * 0.09 + sway, base)], fill=255, width=int(h * 0.035))
    m = np.asarray(im.filter(ImageFilter.GaussianBlur(7)), np.float32)[:, :, None] / 255.
    return arr * (1 - m * alpha) + np.array([16, 22, 26], np.float32) * (m * alpha)


# ------------------------------------------------------------- CG walkers
_cg_cache = {}


def _cg_sprites(scale=0.52, blur=2.2, n=30):
    """pre-scaled RGBA sprites from the Cycles-rendered 3D walk cycle.
    returns [(float array, foot_y_frac, figure_h_frac)] so placement is exact."""
    key = (scale, blur, n)
    if key in _cg_cache:
        return _cg_cache[key]
    d = os.path.join(ROOT, "work", "cg_frames")
    if not os.path.isdir(d):
        return None
    files = sorted(f for f in os.listdir(d) if f.endswith(".png"))
    if len(files) < n:
        return None
    out = []
    for f in files[:n]:
        im = Image.open(os.path.join(d, f)).convert("RGBA")
        w = int(im.width * scale); h = int(im.height * scale)
        im = im.resize((w, h), Image.LANCZOS).filter(ImageFilter.GaussianBlur(blur))
        a = np.asarray(im, np.float32) / 255.0
        rows = np.where(a[:, :, 3].max(axis=1) > 0.02)[0]
        top, bot = (rows[0], rows[-1]) if len(rows) else (0, h - 1)
        out.append((a, bot / h, (bot - top) / h))
    _cg_cache[key] = out
    return out


def add_cg_figures(arr, t, alpha=0.92, tint=(96, 112, 120), fog=0.30):
    """three genuinely 3D characters (rigged, cloth-simulated) walking behind the trees"""
    sprites = _cg_sprites()
    if not sprites:
        return arr
    n = len(sprites)
    specs = [  # (period s, phase, feet_y, figure height px, dir, extra distance fog)
        (11.4, 0.00, 0.548, 330, 1, 0.00),
        (14.7, 0.30, 0.520, 292, -1, 0.18),
        (8.6, 0.62, 0.575, 372, 1, 0.34),
    ]
    base = int(t * FPS * 0.92)
    for i, (period, phase, fy, hpx, dirn, extra) in enumerate(specs):
        prog = ((t / period + phase) % 1.0)
        cx = (-0.18 + prog * 1.32) * W
        sp, foot_frac, figh_frac = sprites[(base + i * 7) % n]
        sh, sw = sp.shape[:2]
        sc = hpx / (figh_frac * sh)
        w2, h2 = max(1, int(sw * sc)), max(1, int(sh * sc))
        im = Image.fromarray((sp * 255).astype(np.uint8), "RGBA").resize((w2, h2), Image.LANCZOS)
        if dirn < 0:
            im = im.transpose(Image.FLIP_LEFT_RIGHT)
        a = np.asarray(im, np.float32) / 255.0
        m = a[:, :, 3] * alpha * (0.92 - 0.30 * extra)
        x0 = int(cx - w2 / 2)
        y1 = int(fy * H + foot_frac * h2)
        y0 = y1 - h2
        sx0, sy0 = max(0, x0), max(0, y0)
        sx1, sy1 = min(W, x0 + w2), min(H, y0 + h2)
        if sx1 <= sx0 or sy1 <= sy0:
            continue
        dx0, dy0 = sx0 - x0, sy0 - y0
        mm = m[dy0:dy0 + (sy1 - sy0), dx0:dx0 + (sx1 - sx0)][:, :, None]
        bg_l = arr[sy0:sy1, sx0:sx1]
        # contrast is relative to whatever is behind him: a darker, slightly flatter
        # version of the mist, so he reads on both bright fog and dark foliage
        k = 0.52 - 0.16 * extra
        cc = np.clip(bg_l * k + 10.0 + 14.0 * extra, 0, 255.0)
        cc = cc * 0.82 + a[dy0:dy0 + (sy1 - sy0), dx0:dx0 + (sx1 - sx0), :3] * 0.18
        arr[sy0:sy1, sx0:sx1] = bg_l * (1 - mm) + cc * mm
    return arr


# ------------------------------------------------------------------ carved wood
def _mask_of(txt, size, box_centre, rotate=0.0, tracking=6, latin=True):
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    fnt = font("Cinzel-VF.ttf" if latin else "Amiri-Bold.ttf", size, "Black" if latin else None)
    d.text((W / 2, H / 2), txt, font=fnt, fill=255, anchor="mm")
    if tracking:
        im = Image.new("L", (W, H), 0)
        d = ImageDraw.Draw(im)
        widths = [d.textlength(c, font=fnt) for c in txt]
        total = sum(widths) + tracking * (len(txt) - 1)
        x = W / 2 - total / 2
        for c, wc in zip(txt, widths):
            d.text((x, H / 2), c, font=fnt, fill=255, anchor="lm")
            x += wc + tracking
    bbox = im.getbbox()
    if not bbox:
        return None
    m = im.crop(bbox)
    m = m.rotate(rotate, expand=True, resample=Image.BICUBIC)
    return m, box_centre


def carve_into(plate_img, masks, centre, scale=1.0, depth=0.62):
    """bake carved letters into a copy of the plate (plate resolution)"""
    base = plate_img.copy()
    arr = np.asarray(base, np.float32)
    pw, ph = base.size
    for (m, k) in masks:
        mw, mh = int(m.width * scale), int(m.height * scale)
        if mw < 2 or mh < 2:
            continue
        mm = m.resize((mw, mh), Image.LANCZOS)
        x0 = int(centre[0] * pw - mw / 2)
        y0 = int(centre[1] * ph - mh / 2)
        x0 = max(0, min(pw - mw, x0))
        y0 = max(0, min(ph - mh, y0))
        roi = arr[y0:y0 + mh, x0:x0 + mw]
        mask = np.asarray(mm, np.float32) / 255.
        # grain modulation so the cut follows the fibre
        g = fbm(mh, mw, 4, 55)
        mk = np.clip(mask * (0.88 + 0.24 * g), 0, 1) * k
        # the groove: a soft shadow ring around every stroke
        dil = np.asarray(Image.fromarray((mk * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(9)), np.float32) / 255.
        ring = np.clip(dil - mk, 0, 1)
        roi *= (1 - 0.55 * ring[:, :, None])
        # pale wood exposed inside the cut, still carrying the grain
        lum = roi.mean(axis=2, keepdims=True)
        inner = np.clip(lum * 1.22 + 88, 0, 255) * np.array([1.12, 1.02, 0.88], np.float32)
        roi = roi * (1 - mk[:, :, None]) + inner * mk[:, :, None]
        # occluded lip (upper-left) and chisel light (lower-right)
        dk = np.clip(mk - np.roll(mk, (-2, -1), (0, 1)), 0, 1)
        roi -= dk[:, :, None] * np.array([110, 96, 76], np.float32)
        hi = np.clip(np.roll(mk, (2, 2), (0, 1)) - mk, 0, 1)
        roi += hi[:, :, None] * np.array([215, 196, 160], np.float32) * 0.95
        # slight softness
        arr[y0:y0 + mh, x0:x0 + mw] = roi
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))


def carved_plate(name, txt, centre, size, rotate, n_states, tracking=8):
    key = (name, txt, tuple(centre), size, rotate, n_states)
    if key in _carved:
        return _carved[key]
    base = plate(name)
    m = _mask_of(txt, size, centre, rotate, tracking)
    if m is None:
        return [base] * (n_states + 1)
    mask, _ = m
    out = []
    for k in range(n_states + 1):
        if k == 0:
            out.append(base)
            continue
        # letters appear progressively from right to left? (carved left-to-right here)
        frac = k / n_states
        masks = [(mask, 1.0)]
        # progressive: use a copy of the mask revealed left->right
        mm = Image.new("L", mask.size, 0)
        part = mask.crop((0, 0, max(1, int(mask.width * frac)), mask.height))
        mm.paste(part, (0, 0))
        out.append(carve_into(base, [(mm, 1.0)], centre))
    _carved[key] = out
    return out


# ------------------------------------------------------------------ map overlay
def build_map_labels():
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    f = font("Amiri-Bold.ttf", 54)
    for (txt, xy) in (("رونوك", (0.30, 0.30)), ("هاتيراس", (0.70, 0.72))):
        im = Image.new("RGBA", (600, 160), (0, 0, 0, 0))
        dd = ImageDraw.Draw(im)
        s = ar(txt)
        dd.text((300, 80), s, font=f, fill=(38, 26, 14, 225), anchor="mm")
        bbox = im.getbbox()
        lay.alpha_composite(im.crop(bbox), (int(xy[0] * W), int(xy[1] * H)))
    return lay


def map_overlay(plate_img, t, stage):
    """bake Arabic labels + animated dashed route into the chart plate"""
    base = plate_img.copy()
    pw, ph = base.size
    lay = Image.new("RGBA", (pw, ph), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    # label positions in plate space
    roanoke = (0.395 * pw, 0.445 * ph)
    hatteras = (0.700 * pw, 0.615 * ph)
    f = font("Amiri-Bold.ttf", int(ph * 0.031))
    for txt, pos in (("رونوك", (roanoke[0] - pw * 0.075, roanoke[1] - ph * 0.030)),
                     ("هاتيراس", (hatteras[0] + pw * 0.010, hatteras[1] + ph * 0.034))):
        s = ar(txt)
        for ox, oy in ((-3, 0), (3, 0), (0, -3), (0, 3), (-2, -2), (2, 2)):
            d.text((pos[0] + ox, pos[1] + oy), s, font=f, fill=(238, 222, 190, 140), anchor="mm")
        d.text(pos, s, font=f, fill=(46, 28, 12, 240), anchor="mm")
    # ink markers at the two places
    for pt in (roanoke, hatteras):
        r = ph * 0.0055
        d.ellipse([pt[0] - r, pt[1] - r, pt[0] + r, pt[1] + r], fill=(48, 28, 12, 235))
        d.ellipse([pt[0] - r * 2.2, pt[1] - r * 2.2, pt[0] + r * 2.2, pt[1] + r * 2.2],
                  outline=(70, 44, 22, 190), width=3)
    # dashed route
    prog = 1.0 if stage != "route_out" else np.clip((t - 49.0) / 1.0, 0, 1)
    n = 34
    for i in range(n):
        u = i / (n - 1)
        if u > prog:
            break
        # quadratic curve between the two points
        p0 = np.array(roanoke)
        p1 = np.array(((roanoke[0] + hatteras[0]) / 2 + pw * 0.045, (roanoke[1] + hatteras[1]) / 2 - ph * 0.02))
        p2 = np.array(hatteras)
        pt = (1 - u) ** 2 * p0 + 2 * (1 - u) * u * p1 + u ** 2 * p2
        r = ph * 0.0032
        d.ellipse([pt[0] - r, pt[1] - r, pt[0] + r, pt[1] + r], fill=(58, 34, 16, 235))
    # a small ink highlight at the destination
    if prog > 0.85:
        r = ph * 0.013
        d.ellipse([hatteras[0] - r, hatteras[1] - r, hatteras[0] + r, hatteras[1] + r],
                  outline=(70, 40, 18, 200), width=3)
    base = Image.alpha_composite(base.convert("RGBA"), lay).convert("RGB")
    return base


# ------------------------------------------------------------------ shots
def ease_cam(p, z0, z1, c0, c1):
    e = ease(p, "inout")
    z = z0 + (z1 - z0) * (0.75 * e + 0.25 * p)
    cx = c0[0] + (c1[0] - c0[0]) * e
    cy = c0[1] + (c1[1] - c0[1]) * e
    return z, cx, cy


def render_plate_shot(idx, t):
    sc, t0, t1, kind, pname, cam = edl.SHOTS[idx]
    dur = max(1e-3, t1 - t0)
    p = float(np.clip((t - t0) / dur, 0, 1))
    z, cx, cy = ease_cam(p, cam["z0"], cam["z1"], cam["c0"], cam["c1"])
    hx, hy = handheld(t, cam.get("shake", 1.0))
    cx += hx * 0.0045
    cy += hy * 0.0045
    rot = hx * 0.0022

    img = plate(pname)
    # --- practical elements baked in plate space
    if cam.get("wood"):
        states = carved_plate("post_wood", "CROATOAN", (0.474, 0.575), 58, -2.0, 8, tracking=7)
        n = len(states) - 1
        img = states[int(np.clip((t - 40.55) / 0.30, 0, n))]
        # rack focus: the post is soft until the word resolves
        r = 2.4 * (1 - float(np.clip((t - 40.4) / 2.4, 0, 1))) ** 1.4
        if r > 0.12:
            img = img.filter(ImageFilter.GaussianBlur(r))
    if cam.get("tree"):
        states = carved_plate("tree_cro", "CRO", (0.402, 0.445), 104, -8.0, 3, tracking=6)
        img = states[int(np.clip((t - 44.30) / 0.34, 0, len(states) - 1))]
    if cam.get("maplayers"):
        img = map_overlay(img, t, cam["maplayers"])

    arr = np.asarray(camera(img, z, cx, cy, rot), np.float32)

    # --- atmosphere
    kindf = cam.get("light")
    if kindf == "candle":
        arr = add_fog(arr, t, 0.10, (150, 120, 90), (3, 5))
        arr = add_dust(arr, t, 1.1)
    elif cam.get("storm"):
        arr = add_fog(arr, t, 0.20, (128, 146, 160), (26, 40))
        arr = add_rain(arr, t, 0.55)
        arr = add_lightning(arr, t, [(22.72, 1.0), (24.05, 0.55)])
    elif cam.get("rain"):
        arr = add_rain(arr, t, 0.5)
        arr = add_lightning(arr, t, [(53.82, 0.75)])
        arr = add_fog(arr, t, 0.14, (120, 130, 140), (4, 8))
    elif cam.get("shadows"):
        arr = add_fog(arr, t, 0.26, (140, 156, 164), (5, 9))
        arr = add_cg_figures(arr, t)
    else:
        arr = add_fog(arr, t, 0.17, (132, 150, 160), (5, 10), grad=0.9)

    # ---- foreground parallax elements
    if cam.get("fg") == "foliage":
        arr = add_fg_leaves(arr, t, n=9, speed=1.0, alpha=0.9, seed=5)
    elif cam.get("fg") == "fogfront":
        arr = add_fog(arr, t * 1.4, 0.14, (150, 164, 172), (9, 16), grad=1.3)

    if cam.get("shadows"):
        arr = add_dust(arr, t, 0.7)
    return arr


def render_calendar(t):
    """1587 -> 1590 flip card, pure motion graphic"""
    t0, t1 = 26.35, 29.20
    p = np.clip((t - t0) / (t1 - t0), 0, 1)
    if "cal_bg" not in _carved:
        bgim = camera(plate("cabin_map"), 1.05, 0.50, 0.62).filter(ImageFilter.GaussianBlur(7))
        b = np.asarray(bgim, np.float32) * 0.46
        b += radial_glow(H, W, W * 0.22, H * 0.80, W * 1.35, "#c68a44", 0.42, 2.2)
        _carved["cal_bg"] = Image.fromarray(np.clip(b, 0, 255).astype(np.uint8))
    bg = np.asarray(_carved["cal_bg"], np.float32)

    # candle glow
    bg = bg + radial_glow(H, W, W * 0.30, H * 0.28, W * 1.5, "#c08a4a", 0.55, 2.3)

    years = [1587, 1588, 1589, 1590]
    seg = (t1 - t0) / len(years)
    i = int(np.clip(p * len(years), 0, len(years) - 1))
    local = (t - t0) - i * seg
    flip = np.clip(local / 0.22, 0, 1)            # 0..1 inside each card
    squash = 1.0
    if flip < 0.14:
        squash = max(0.06, abs(math.cos(flip / 0.14 * math.pi / 2)))
    elif flip > 0.86:
        squash = max(0.06, abs(math.sin((flip - 0.86) / 0.14 * math.pi / 2)))

    cw, chh = int(W * 0.66), int(H * 0.22)
    from .scenery import parchment
    parch = parchment(cw, chh, 77 + i)
    card = Image.fromarray(np.clip(parch, 0, 255).astype(np.uint8)).convert("RGBA")
    d = ImageDraw.Draw(card)
    d.rectangle([0, 0, cw - 1, chh - 1], outline=(70, 52, 32, 190), width=4)
    f = font("Cinzel-VF.ttf", int(chh * 0.62), "Black")
    d.text((cw / 2, chh / 2), str(years[i]), font=f, fill=(46, 32, 18, 235), anchor="mm")
    f2 = font("Cinzel-VF.ttf", int(chh * 0.10))
    d.text((cw / 2, chh * 0.86), "ANNO DOMINI", font=f2, fill=(80, 58, 36, 200), anchor="mm")
    ca0 = np.asarray(card, np.float32)
    ca0[:, :, :3] *= 0.92
    card = Image.fromarray(np.clip(ca0, 0, 255).astype(np.uint8)).rotate(0.7, resample=Image.BICUBIC, expand=True)
    card = card.resize((cw, max(2, int(card.size[1] * squash))), Image.BICUBIC)

    x0 = int(W / 2 - cw / 2)
    y0 = int(H * 0.313 + (chh - card.size[1]) / 2)
    out = bg.copy()
    shadow = Image.new("RGBA", card.size, (0, 0, 0, 120))
    ca = np.asarray(card, np.float32)
    al = (ca[:, :, 3:4] / 255.) * 0.98
    # page stack behind the card
    st = Image.new("RGBA", (cw, chh), (0, 0, 0, 0))
    sd = ImageDraw.Draw(st)
    for k in range(4, 0, -1):
        sd.rounded_rectangle([6 + k * 2, 8 + k * 3, cw - 6 + k * 2, chh - 8 + k * 3], radius=3,
                             fill=(96, 78, 56, 120))
    out_s = np.asarray(st, np.float32)
    a_s = out_s[:, :, 3:4] / 255. * 0.9
    rs = out[y0:y0 + chh, x0:x0 + cw]
    out[y0:y0 + chh, x0:x0 + cw] = rs * (1 - a_s) + out_s[:, :, :3] * a_s
    # drop shadow
    sx, sy = x0 + 14, y0 + 22
    h_, w_ = ca.shape[0], ca.shape[1]
    reg = out[sy:sy + h_, sx:sx + w_]
    out[sy:sy + h_, sx:sx + w_] = reg * (1 - al * 0.55)
    reg = out[y0:y0 + h_, x0:x0 + w_]
    out[y0:y0 + h_, x0:x0 + w_] = reg * (1 - al) + ca[:, :, :3] * al
    out = add_dust(out, t, 0.9)
    out = add_fog(out, t, 0.10, (150, 128, 100), (3, 6))
    return out


def render_logo(t):
    arr = np.asarray(plate("aerial"), np.float32)
    arr = camera(Image.fromarray(arr.astype(np.uint8)), 1.25, 0.5, 0.52)
    arr = np.asarray(arr, np.float32)
    arr = add_fog(arr, t, 0.22, (120, 138, 150), (3, 6), grad=1.2)
    arr = arr * 0.42
    card = titles.logo_card(t)
    ca = np.asarray(card, np.float32)
    al = ca[:, :, 3:4] / 255.
    return arr * (1 - al) + ca[:, :, :3] * al


def render_shot(idx, t):
    sc, t0, t1, kind, pname, cam = edl.SHOTS[idx]
    if kind == "black":
        arr = vgrad(H, W, [(0, "#05070a"), (1, "#080b0e")])
        arr = arr + grain(H, W, int(t * 90), 2.2)[:, :, :] * 0.6
        # faint hint of ground and fog appearing
        k = np.clip((t - 0.10) / 0.5, 0, 1)
        if k > 0:
            g = radial_glow(H, W, W * 0.5, H * 0.72, W * 0.9, "#1b2a30", 0.55 * k, 2.0)
            arr = arr + g
        return arr
    if kind == "plate":
        return render_plate_shot(idx, t)
    if kind == "calendar":
        return render_calendar(t)
    if kind == "logo":
        return render_logo(t - t0)
    return np.zeros((H, W, 3), np.float32)


def shot_at(t):
    for i, s in enumerate(edl.SHOTS):
        if s[1] <= t < s[2]:
            return i
    return len(edl.SHOTS) - 1


XFADES = {  # boundary time -> duration
    4.72: 0.10, 5.95: 0.45, 8.30: 0.60, 11.10: 0.35, 13.00: 0.30, 14.25: 0.45,
    16.40: 0.30, 18.25: 0.35, 21.50: 0.50, 24.55: 0.40, 26.35: 0.45, 29.20: 0.60,
    31.40: 0.45, 35.55: 0.55, 38.95: 0.45, 41.40: 0.30, 43.60: 0.45, 46.20: 0.55,
    50.10: 0.50, 53.35: 0.45, 55.90: 0.60, 58.30: 0.70,
}


def compose_plate(t):
    i = shot_at(t)
    arr = render_shot(i, t)
    for bt, bd in XFADES.items():
        if abs(t - bt) < bd / 2:
            j = shot_at(bt + 0.02)
            k = shot_at(bt - 0.02)
            if j != i or k != i:
                a = render_shot(k, t)
                b = render_shot(j, t)
                u = (t - (bt - bd / 2)) / bd
                u = float(np.clip(u, 0, 1))
                u = u * u * (3 - 2 * u)
                arr = a * (1 - u) + b * u
            break
    return arr


def apply_texts(arr, t):
    for spec in edl.TEXTS:
        if not (spec["t0"] <= t <= spec["t1"]):
            continue
        key = tuple(sorted(spec.items(), key=lambda kv: kv[0]))
        if key not in _text_np:
            lay = titles.build(spec)
            _text_np[key] = np.asarray(lay, np.float32)
        a4 = _text_np[key]
        fin = np.clip((t - spec["t0"]) / 0.42, 0, 1)
        fout = np.clip((spec["t1"] - t) / spec.get("out", 0.34), 0, 1)
        k = float(ease(fin, "out") * ease(fout, "out"))
        if k <= 0.002:
            continue
        dy = int((1 - ease(fin, "out")) * 20)
        rgb = a4[:, :, :3]
        al = a4[:, :, 3:4] / 255. * k
        if dy:
            rgb = np.roll(rgb, dy, axis=0)
            al = np.roll(al, dy, axis=0)
            rgb[:dy] = 0
            al[:dy] = 0
        arr = arr * (1 - al) + rgb * al
    return arr


def post(arr, t, flash=0.0):
    # halation / bloom
    arr = bloom(arr, 198, 22, 0.30)
    arr = grade(arr, sat=0.93, contrast=1.05, teal_shadow=0.18)
    arr = arr * _vig
    # impact punch + flash
    d = t - 4.72
    if 0 <= d < 0.42:
        g = math.exp(-d * 5.0)
        arr = arr + g * 42 * np.array([1.0, 0.95, 0.85], np.float32)
        z = 1.0 + 0.045 * math.exp(-d * 8)
        im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))
        cw, chh = int(W / z), int(H / z)
        im = im.crop(((W - cw) // 2, (H - chh) // 2, (W + cw) // 2, (H + chh) // 2)).resize((W, H), Image.BICUBIC)
        arr = np.asarray(im, np.float32)
    # light sweep over the carved word
    d2 = t - 43.02
    if 0 <= d2 < 0.9:
        u = d2 / 0.9
        xs = np.linspace(0, 1, W, dtype=np.float32)[None, :]
        band = np.exp(-((xs - (u * 1.4 - 0.2)) ** 2) / 0.010)
        yy = np.linspace(0, 1, H, dtype=np.float32)[:, None]
        m = band * np.exp(-((yy - 0.5) ** 2) / 0.09) * (1 - u)
        arr = arr + m[:, :, None] * np.array([255, 226, 176], np.float32) * 0.22
    # grain (last, so it sits over type like real film)
    gi = int(t * FPS) % len(_grain)
    arr = arr + _grain[gi]
    return np.clip(arr, 0, 255)


def frame(t):
    arr = compose_plate(t)
    arr = apply_texts(arr, t)
    arr = post(arr, t)
    return np.clip(arr, 0, 255).astype(np.uint8)


def frame_bytes(t):
    return frame(t).tobytes()


def init_worker():
    init_globals()


if __name__ == "__main__":
    init_globals()
    if len(sys.argv) > 1 and sys.argv[1] == "stills":
        os.makedirs(os.path.join(ROOT, "work", "stills"), exist_ok=True)
        for ts in sys.argv[2:]:
            t = float(ts)
            Image.fromarray(frame(t)).save(os.path.join(ROOT, "work", "stills", f"t{t:06.2f}.png"))
            print("frame", t)
