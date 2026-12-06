"""Franklin expedition renderer — plates, two Cycles CG shots, snow, typography."""
import os, math, json
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from film.util import fbm, vignette, grain, grade, bloom, ease, lerp
from film import titles as TTL

W, H, FPS = 1080, 1920, 30
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLATE_DIR = os.path.join(ROOT, "assets", "plates3")
CG_ROUTE = os.path.join(ROOT, "work", "cg3_route")
CG_SONAR = os.path.join(ROOT, "work", "cg3_sonar")

TIM = json.load(open(os.path.join(ROOT, "audio", "vo3_timing.json")))
SEG = {s["name"]: s for s in TIM["segments"]}
TOTAL = TIM["total"]
S = [SEG[f"s{i:02d}"]["start"] for i in range(1, 9)]
S1, S2, S3, S4, S5, S6, S7, S8 = S
END = SEG["s08"]["end"]
LOGO = TOTAL - 3.2

_plates, _vig, _fog, _grain, _snow, _cg = {}, None, None, None, None, {}
_text_cache = {}


def plate(name):
    if name not in _plates:
        im = Image.open(os.path.join(PLATE_DIR, name + ".png")).convert("RGB")
        im = im.resize((int(im.width * 1.62), int(im.height * 1.62)), Image.LANCZOS)
        im = im.filter(ImageFilter.UnsharpMask(radius=2.0, percent=55, threshold=2))
        _plates[name] = im
    return _plates[name]


def cg_list(folder):
    return sorted(f for f in os.listdir(folder) if f.endswith(".png")) if os.path.isdir(folder) else []


def cg_get(folder, files, idx):
    key = (folder, idx)
    if key in _cg:
        return _cg[key]
    if len(_cg) > 12:
        _cg.clear()
    a = np.asarray(Image.open(os.path.join(folder, files[idx])).convert("RGB"), np.float32)
    _cg[key] = a
    return a


def init_globals():
    global _vig, _fog, _grain, _snow
    if _vig is not None:
        return
    _vig = vignette(H, W, 0.64, 1.7).astype(np.float32)
    f1 = fbm(H // 2, W // 2, 6, 71, 0.55, 3)
    f2 = fbm(H // 2, W // 2, 5, 83, 0.5, 2)
    f1 = np.asarray(Image.fromarray((f1 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    f2 = np.asarray(Image.fromarray((f2 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    _fog = [np.clip(f1 ** 1.4 * 1.5, 0, 1), np.clip(f2 ** 1.7 * 1.6, 0, 1)]
    _grain = [grain(H, W, 3000 + i, 6.0, 0.18) for i in range(8)]
    rng = np.random.default_rng(17)
    n = 420
    _snow = dict(x=rng.random(n), y=rng.random(n), sp=rng.uniform(0.05, 0.22, n),
                 sw=rng.uniform(0.02, 0.09, n), ph=rng.random(n) * 6.28,
                 sz=rng.uniform(1.0, 2.6, n))


def cam(img, zoom, cx, cy, rot=0.0, out=(W, H)):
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
    hx = (math.sin(t * 0.71 + 1.1) * 0.32 + math.sin(t * 1.87 + 0.5) * 0.14) * amp
    hy = (math.sin(t * 0.97 + 2.3) * 0.29 + math.sin(t * 2.41 + 1.4) * 0.12) * amp
    return hx, hy


def base(name, zoom, cx, cy, rot=0.0, t=0.0, shake=0.0):
    hx, hy = handheld(t, shake)
    im = cam(plate(name), zoom, cx + hx * 0.004, cy + hy * 0.004, rot)
    return np.asarray(im, np.float32)


def add_fog(arr, t, strength=0.14, col=(150, 172, 190), speed=(4.0, 10.0)):
    f1, f2 = _fog
    ox = int(t * speed[1]) % W
    oy = int(t * speed[0]) % H
    m = np.roll(np.roll(f2, ox, axis=1), -oy, axis=0) * 0.6
    m += np.roll(np.roll(f1, int(t * speed[1] * 0.6) % W, axis=1), -int(t * speed[0] * 0.55) % H, axis=0) * 0.4
    m = np.clip(m, 0, 1)[:, :, None]
    c = np.array(col, np.float32) * (arr.mean() / 128.0 * 0.5 + 0.6)
    a = m * strength
    return arr * (1 - a) + np.clip(c, 0, 255) * a


def add_snow(arr, t, strength=1.0, wind=0.09, col=(236, 244, 252)):
    s = _snow
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    for i in range(len(s["x"])):
        px = (s["x"][i] + (wind + s["sw"][i]) * t + 0.01 * math.sin(t * 1.3 + s["ph"][i])) % 1.0 * W
        py = (s["y"][i] + s["sp"][i] * t) % 1.0 * H
        r = s["sz"][i]
        ln = 6 + 26 * s["sp"][i]
        d.line([(px, py), (px - ln * 0.55, py - ln)], fill=int(90 + 120 * s["sp"][i] * 4), width=int(max(1, r)))
    m = np.asarray(im.filter(ImageFilter.GaussianBlur(0.8)), np.float32)[:, :, None] / 255.
    return arr + m * np.array(col, np.float32) * 0.85 * strength


# ------------------------------------------------------------------ shots
def shot_black(t):
    return np.zeros((H, W, 3), np.float32) + np.array([4, 6, 9], np.float32)


def shot_ships(t, u, dur, z0=1.00, z1=1.42, cy0=0.52, cy1=0.44, cx=0.50, snow=0.5):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("ships_ice_wide", z, cx, lerp(cy0, cy1, ease(u, "inout")), t=t, shake=1.1)
    arr = add_fog(arr, t, 0.12, (168, 190, 208))
    if snow:
        arr = add_snow(arr, t, snow)
    return arr


def shot_harbour(t, u, dur, z0=1.04, z1=1.20, cx=0.50, cy=0.52):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("harbour_1845", z, cx, cy, t=t, shake=0.9)
    arr = add_fog(arr, t, 0.10, (176, 190, 200))
    return arr


def shot_storm(t, u, dur, z0=1.03, z1=1.18, cx=0.48, cy=0.50):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("ice_storm", z, cx, cy, t=t, shake=1.4)
    arr = add_fog(arr, t, 0.16, (196, 212, 226))
    arr = add_snow(arr, t, 1.25, wind=0.16)
    return arr


def shot_deck(t, u, dur):
    z = lerp(1.08, 1.24, ease(u, "inout"))
    arr = base("below_deck", z, 0.50, 0.48, t=t, shake=0.8)
    arr = add_fog(arr, t, 0.08, (150, 140, 130))
    return arr


def shot_letter(t, u, dur, z0=1.04, z1=1.16, cx=0.50, cy=0.50):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("letter", z, cx, cy, t=t, shake=0.7)
    arr = add_fog(arr, t, 0.05, (140, 120, 100))
    return arr


def shot_men(t, u, dur, z0=1.06, z1=1.28, cx=0.50, cy=0.48):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("men_ice", z, cx, cy, t=t, shake=0.7)
    arr = add_fog(arr, t, 0.13, (200, 214, 226))
    arr = add_snow(arr, t, 0.7, wind=0.12)
    return arr


def shot_modern(t, u, dur):
    z = lerp(1.04, 1.18, ease(u, "inout"))
    arr = base("ice_modern", z, 0.50, 0.46, t=t, shake=0.6)
    arr = add_fog(arr, t, 0.09, (170, 190, 205))
    return arr


def shot_wreck(t, u, dur, z0=1.02, z1=1.16, cx=0.50, cy=0.50):
    z = lerp(z0, z1, ease(u, "inout"))
    arr = base("underwater_wreck", z, cx, cy, t=t, shake=0.8)
    # drifting particulate + cold caustic flicker
    fl = 0.94 + 0.06 * math.sin(t * 1.7 + 0.4)
    arr = arr * fl
    arr = add_fog(arr, t, 0.10, (90, 150, 180), (2, 5))
    return arr


def shot_cg(folder, t, u, dur, z0=1.12, z1=1.00, dim=0.9, cy=0.5):
    files = cg_list(folder)
    if not files:
        return shot_modern(t, u, dur)
    idx = min(len(files) - 1, int(u * (len(files) - 1)))
    a = cg_get(folder, files, idx)
    im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
    arr = np.asarray(im, np.float32) * dim
    z = lerp(z0, z1, ease(u, "inout"))
    arr = np.asarray(cam(Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)), z, 0.5, cy), np.float32)
    return arr


# ------------------------------------------------------------------ timeline
TEXTS = [
    dict(t0=0.95, t1=4.30, style="impact", ar="129 رجلاً…\nاختفوا بلا عودة!", y=0.635, size=104),
    dict(t0=5.05, t1=8.30, style="chip", ar="1845 — بعثة فرانكلين", y=0.80),
    dict(t0=14.35, t1=17.60, style="impact", ar="الجليد أغلق الطريق!", y=0.655, size=104),
    dict(t0=25.95, t1=29.30, style="impact", ar="رسالة كشفت ما حدث!", y=0.70, size=104),
    dict(t0=36.60, t1=40.25, style="impact", ar="لم يعد أحد منهم!", y=0.635, size=110),
    dict(t0=52.20, t1=54.30, style="chip", ar="2014 — إريبوس", y=0.80),
    dict(t0=54.55, t1=56.45, style="chip", ar="2016 — تيرور", y=0.80),
    dict(t0=58.75, t1=63.40, style="impact", ar="بعد أكثر من 150 عاماً…\nعُثر على السفينتين!", y=0.70, size=92),
]


def shots():
    s = []
    add = lambda a, b, fn: s.append((a, b, fn))
    add(0.00, 0.55, lambda t, u, d: shot_black(t))
    add(0.55, 4.60, lambda t, u, d: shot_ships(t, u, d))
    add(4.60, 8.47, lambda t, u, d: shot_harbour(t, u, d))
    add(8.47, 11.10, lambda t, u, d: shot_harbour(t, u, d, 1.52, 1.64, 0.30, 0.55))
    add(11.10, 13.90, lambda t, u, d: shot_cg(CG_ROUTE, t, u, d, 1.34, 1.18, 0.95, 0.60))
    add(13.90, 16.89, lambda t, u, d: shot_storm(t, u, d))
    add(16.89, 19.90, lambda t, u, d: shot_storm(t, u, d, 1.28, 1.14, 0.42, 0.46))
    add(19.90, 22.30, lambda t, u, d: shot_deck(t, u, d))
    add(22.30, 25.44, lambda t, u, d: shot_letter(t, u, d))
    add(25.44, 28.90, lambda t, u, d: shot_letter(t, u, d, 1.18, 1.32, 0.55, 0.56))
    add(28.90, 32.60, lambda t, u, d: shot_ships(t, u, d, 1.28, 1.14, 0.50, 0.52, 0.44, 0.3))
    add(32.60, 40.27, lambda t, u, d: shot_men(t, u, d))
    add(40.27, 43.60, lambda t, u, d: shot_men(t, u, d, 1.26, 1.05, 0.52, 0.52))
    add(43.60, 47.53, lambda t, u, d: shot_modern(t, u, d))
    add(47.53, 50.10, lambda t, u, d: shot_wreck(t, u, d))
    add(50.10, 52.10, lambda t, u, d: shot_cg(CG_SONAR, t, u, d, 1.22, 1.10, 0.92, 0.50))
    add(52.10, 56.49, lambda t, u, d: shot_wreck(t, u, d, 1.28, 1.44, 0.50, 0.46))
    add(56.49, 58.60, lambda t, u, d: shot_wreck(t, u, d, 1.20, 1.06, 0.34, 0.54))
    add(58.60, LOGO, lambda t, u, d: shot_ships(t, u, d, 1.20, 1.02, 0.50, 0.50, 0.50, 0.35))
    add(LOGO, TOTAL, lambda t, u, d: shot_black(t))
    return s


_SHOTS = None


def current(t):
    global _SHOTS
    if _SHOTS is None:
        _SHOTS = shots()
    for (a, b, fn) in _SHOTS:
        if a <= t < b:
            return a, b, fn
    return _SHOTS[-1]


def text_layer(t):
    out = None
    for spec in TEXTS:
        if spec["t0"] <= t < spec["t1"]:
            d = t - spec["t0"]
            fade = min(1.0, d / 0.30) * min(1.0, (spec["t1"] - t) / 0.30)
            lay = TTL.build({k: v for k, v in spec.items() if k not in ("t0", "t1")})
            if spec["style"] == "impact":
                bb = lay.getbbox()
                if bb:
                    pad = 34
                    box = (max(0, bb[0] - pad), max(0, bb[1] - pad), min(W, bb[2] + pad), min(H, bb[3] + pad))
                    pl = Image.new("RGBA", (W, H), (0, 0, 0, 0))
                    ImageDraw.Draw(pl).rounded_rectangle([box[0], box[1], box[2], box[3]], radius=26,
                                                         fill=(4, 8, 12, 128))
                    pl = pl.filter(ImageFilter.GaussianBlur(9))
                    pl.alpha_composite(lay)
                    lay = pl
            a = np.asarray(lay, np.float32)
            a[:, :, 3] *= max(0.0, min(1.0, fade))
            out = Image.fromarray(a.astype(np.uint8), "RGBA")
    return out


def post(arr, t):
    arr = bloom(arr, 198, 20, 0.24)
    arr = grade(arr, sat=0.90, contrast=1.07, teal_shadow=0.28)
    arr = arr * _vig
    for (ti, amp) in ((S7 + 0.35, 0.9), (14.30, 0.5)):
        d = t - ti
        if 0 <= d < 0.36:
            g = math.exp(-d * 6.0) * amp
            arr = arr + g * 32 * np.array([0.92, 0.97, 1.0], np.float32)
    arr = arr + _grain[int(t * FPS) % len(_grain)]
    if t > TOTAL - 1.2:
        k = max(0.0, min(1.0, (TOTAL - t) / 1.2))
        arr = arr * (k ** 0.9)
    return np.clip(arr, 0, 255)


def frame(t):
    a, b, fn = current(t)
    u = (t - a) / max(1e-6, (b - a))
    arr = fn(t, u, b - a)
    lt = t - LOGO
    if lt >= 0:
        lay = TTL.logo_card(min(1.70, lt))
        al = np.asarray(lay, np.float32)
        m = al[:, :, 3:4] / 255.0
        arr = arr * (1 - m * 0.98) + al[:, :, :3] * m * 0.98
        if lt < 0.9:
            k = 1 - lt / 0.9
            arr = arr * (1 - k * 0.6) + np.array([4, 7, 10], np.float32) * k * 0.6
    tl = text_layer(t)
    if tl is not None and lt < 0:
        al = np.asarray(tl, np.float32)
        m = al[:, :, 3:4] / 255.0
        arr = arr * (1 - m) + al[:, :, :3] * m
    return post(arr, t)


def frame_bytes(t):
    return frame(t).tobytes()


def NW():
    return int(round(TOTAL * FPS))


def init_worker():
    init_globals()
    global _SHOTS
    _SHOTS = shots()
