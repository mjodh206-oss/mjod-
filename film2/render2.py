"""Petrov film renderer — plates + two Cycles CG shots + motion graphics + typography."""
import os, math, json
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from film.util import fbm, vignette, grain, grade, bloom, ease, lerp, font, draw_text_block
from film import titles as TTL

W, H, FPS = 1080, 1920, 30
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLATE_DIR = os.path.join(ROOT, "assets", "plates2")
CG_GLOBE = os.path.join(ROOT, "work", "cg2_globe")
CG_RADAR = os.path.join(ROOT, "work", "cg2_radar")

TIM = json.load(open(os.path.join(ROOT, "audio", "vo2_timing.json")))
SEG = {s["name"]: s for s in TIM["segments"]}
TOTAL = TIM["total"]
S1, S2, S3, S4 = (SEG[f"s{i:02d}"]["start"] for i in (1, 2, 3, 4))
S5, S6, S7 = (SEG[f"s{i:02d}"]["start"] for i in (5, 6, 7))
END = SEG["s07"]["end"]

_plates, _vig, _fog, _grain, _scan = {}, None, None, None, None
_text_cache, _cg = {}, {}


# ------------------------------------------------------------------ assets
def plate(name):
    if name not in _plates:
        im = Image.open(os.path.join(PLATE_DIR, name + ".png")).convert("RGB")
        im = im.resize((int(im.width * 1.62), int(im.height * 1.62)), Image.LANCZOS)
        im = im.filter(ImageFilter.UnsharpMask(radius=2.0, percent=58, threshold=2))
        _plates[name] = im
    return _plates[name]


def cg_frames(folder):
    return sorted(f for f in os.listdir(folder) if f.endswith(".png")) if os.path.isdir(folder) else []


def cg_frame(folder, files, idx):
    key = (folder, idx)
    if key in _cg:
        return _cg[key]
    if len(_cg) > 14:
        _cg.clear()
    im = Image.open(os.path.join(folder, files[idx])).convert("RGB")
    a = np.asarray(im, np.float32)
    _cg[key] = a
    return a


def init_globals():
    global _vig, _fog, _grain, _scan
    if _vig is not None:
        return
    _vig = vignette(H, W, 0.62, 1.7).astype(np.float32)
    f1 = fbm(H // 2, W // 2, 6, 41, 0.55, 3)
    f2 = fbm(H // 2, W // 2, 5, 57, 0.5, 2)
    f1 = np.asarray(Image.fromarray((f1 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    f2 = np.asarray(Image.fromarray((f2 * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), np.float32) / 255.
    _fog = [np.clip(f1 ** 1.4 * 1.5, 0, 1), np.clip(f2 ** 1.7 * 1.6, 0, 1)]
    _grain = [grain(H, W, 2000 + i, 6.0, 0.20) for i in range(8)]
    lines = np.zeros((H, W), np.float32)
    lines[::4, :] = 1.0
    _scan = lines


# ------------------------------------------------------------------ camera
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
    hx = (math.sin(t * 0.77 + 1.3) * 0.34 + math.sin(t * 1.93 + 0.4) * 0.15) * amp
    hy = (math.sin(t * 1.01 + 2.1) * 0.31 + math.sin(t * 2.53 + 1.1) * 0.13) * amp
    return hx, hy


def base(name, zoom, cx, cy, rot=0.0, t=0.0, shake=0.0):
    hx, hy = handheld(t, shake)
    im = cam(plate(name), zoom, cx + hx * 0.004, cy + hy * 0.004, rot)
    return np.asarray(im, np.float32)


def red_pulse(t, rate=1.55, base_v=0.55):
    s = math.sin(t * rate * math.tau)
    s = 0.5 + 0.5 * s
    s = s ** 1.8
    return base_v + (1 - base_v) * s


def apply_red(arr, p, strength=0.16):
    r = arr[:, :, 0] * (1 + strength * p)
    g = arr[:, :, 1] * (1 + strength * 0.15 * p)
    b = arr[:, :, 2] * (1 - 0.12 * p)
    return np.clip(np.stack([r, g, b], -1), 0, 255)


def add_fog(arr, t, strength=0.16, col=(120, 138, 150), speed=(5.0, 11.0), scale=1.0):
    f1, f2 = _fog
    ox = int(t * speed[1]) % W
    oy = int(t * speed[0]) % H
    m = np.roll(np.roll(f2, ox, axis=1), -oy, axis=0) * 0.62
    m += np.roll(np.roll(f1, int(t * speed[1] * 0.6) % W, axis=1), -int(t * speed[0] * 0.55) % H, axis=0) * 0.38
    m = np.clip(m * scale, 0, 1)[:, :, None]
    c = np.array(col, np.float32) * (arr.mean() / 128.0 * 0.5 + 0.6)
    a = m * strength
    return arr * (1 - a) + np.clip(c, 0, 255) * a


def add_scanlines(arr, t, amount=0.10, col=(150, 255, 200)):
    roll = int(t * 90) % H
    m = np.roll(_scan, roll, axis=0)[:, :, None]
    return arr * (1 - m * amount) + np.array(col, np.float32) * m * amount * 0.25


def add_dust(arr, t, n=90, col=(255, 208, 168), strength=1.0, seed=3):
    rng = np.random.default_rng(seed)
    xs, ys = rng.random(n), rng.random(n)
    ph = rng.random(n) * 6.28
    sp = rng.uniform(0.01, 0.05, n)
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    for i in range(n):
        x = (xs[i] + 0.008 * math.sin(t * 0.4 + ph[i])) % 1 * W
        y = (ys[i] - sp[i] * t) % 1 * H
        r = 1.4 + 1.4 * (0.5 + 0.5 * math.sin(t * 1.7 + ph[i]))
        d.ellipse([x - r, y - r, x + r, y + r], fill=int(45 + 80 * (0.5 + 0.5 * math.sin(t + ph[i]))))
    m = np.asarray(im.filter(ImageFilter.GaussianBlur(1.3)), np.float32)[:, :, None] / 255.
    return arr + m * np.array(col, np.float32) * 0.5 * strength


# ------------------------------------------------------------------ shots
def shot_black(t):
    arr = np.zeros((H, W, 3), np.float32) + np.array([3, 4, 5], np.float32)
    return arr


ROOM_VARIANTS = {
    "push":  dict(z0=1.02, z1=1.30, c=(0.50, 0.52), rot=0.0, red=0.24),
    "left":  dict(z0=1.42, z1=1.58, c=(0.24, 0.56), rot=-0.035, red=0.30),
    "panel": dict(z0=1.34, z1=1.48, c=(0.52, 0.34), rot=0.028, red=0.34),
    "calm":  dict(z0=1.16, z1=1.06, c=(0.50, 0.48), rot=0.0, red=0.07),
}


def shot_room_wide(t, u, dur, variant="push"):
    v = ROOM_VARIANTS[variant]
    z = lerp(v["z0"], v["z1"], ease(u, "inout"))
    arr = base("control_room", z, v["c"][0], v["c"][1], rot=v["rot"], t=t, shake=1.2)
    p = red_pulse(t, 1.55 if variant != "calm" else 0.9)
    arr = apply_red(arr, p, v["red"])
    arr = add_dust(arr, t, strength=1.1)
    arr = add_fog(arr, t, 0.09 if variant != "calm" else 0.14, (120, 90, 84) if variant != "calm" else (110, 122, 132))
    if variant == "calm":
        arr = arr * 0.92 + np.array([12, 18, 24], np.float32) * 0.08
    return arr


def shot_officer_medium(t, u, dur, start=1.10, end=1.26, cx=0.52, cy=0.47):
    z = lerp(start, end, ease(u, "inout"))
    arr = base("officer_medium", z, cx, cy, t=t, shake=1.0)
    p = red_pulse(t, 1.9)
    arr = apply_red(arr, p, 0.26)
    arr = add_dust(arr, t, strength=0.7, seed=5)
    arr = add_fog(arr, t, 0.07, (110, 88, 84), (3, 7))
    return arr


def shot_officer_face(t, u, dur, start=1.06, end=1.20, cx=0.50, cy=0.44):
    z = lerp(start, end, ease(u, "inout"))
    arr = base("officer_face", z, cx, cy, t=t, shake=0.8)
    p = red_pulse(t, 1.35)
    arr = apply_red(arr, p, 0.20)
    arr = add_fog(arr, t, 0.05, (96, 78, 76), (2, 5))
    return arr


def shot_clock(t, u, dur):
    z = lerp(1.22, 1.34, ease(u, "inout"))
    arr = base("clock", z, 0.50, 0.46, t=t, shake=0.9)
    arr = apply_red(arr, red_pulse(t, 2.0), 0.18)
    arr = add_fog(arr, t, 0.06, (110, 80, 74), (2, 4))
    return arr


def shot_phone(t, u, dur):
    z = lerp(1.10, 1.30, ease(u, "inout"))
    arr = base("phone", z, 0.52, 0.50, t=t, shake=1.1)
    arr = apply_red(arr, red_pulse(t, 2.4), 0.30)
    return arr


def shot_globe(t, u, dur):
    files = cg_frames(CG_GLOBE)
    n = len(files)
    idx = min(n - 1, int(u ** 0.92 * (n - 1)))
    a = cg_frame(CG_GLOBE, files, idx)
    im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
    arr = np.asarray(im, np.float32)
    # slow push so the CG move reads even while the frames hold
    z = lerp(1.42, 1.56, ease(u, "inout"))
    arr = np.asarray(cam(Image.fromarray(arr.astype(np.uint8)), z, 0.5, 0.44), np.float32)
    arr = add_fog(arr, t, 0.05, (60, 90, 120), (2, 6))
    return arr


def shot_radar(t, u, dur):
    files = cg_frames(CG_RADAR)
    if not files:
        return shot_room_wide(t, u, dur, "left")
    files = files[:60]
    n = len(files)
    idx = min(n - 1, int(u * (n - 1)))
    a = cg_frame(CG_RADAR, files, idx)
    im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    hh = im.height
    im = im.crop((0, int(hh * 0.235), im.width, int(hh * 0.80))).resize((W, H), Image.LANCZOS)
    arr = np.asarray(im, np.float32)
    arr = arr * 0.86
    z = lerp(1.10, 1.00, ease(u, "inout"))
    arr = np.asarray(cam(Image.fromarray(arr.astype(np.uint8)), z, 0.5, 0.5), np.float32)
    arr = add_scanlines(arr, t, 0.07)
    arr = add_dust(arr, t, strength=0.5, col=(190, 255, 210), seed=7)
    return arr


def shot_earth(t, u, dur, col=(88, 116, 140)):
    z = lerp(1.06, 1.18, ease(u, "inout"))
    arr = base("earth_limb", z, 0.50, 0.56, t=t, shake=0.5)
    arr = add_fog(arr, t, 0.05, col, (2, 5))
    return arr


def shot_clouds(t, u, dur):
    z = lerp(1.03, 1.22, ease(u, "inout"))
    arr = base("clouds_sun", z, 0.50, 0.42, t=t, shake=0.6)
    arr = add_fog(arr, t, 0.06, (170, 186, 200), (3, 7))
    return arr


def draw_schematic(arr, u):
    """sun -> cloud deck -> sensor: the false reading, drawn as a motion graphic"""
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    sun = (W * 0.22, H * 0.24)
    cloud = (W * 0.50, H * 0.52)
    sensor = (W * 0.80, H * 0.36)
    # sun disc + rays
    pulse = 0.5 + 0.5 * math.sin(u * math.tau * 2.0)
    r0 = 16 + 2 * pulse
    for k in range(3):
        rr = r0 + 16 + k * 20 + 4 * pulse
        d.ellipse([sun[0] - rr, sun[1] - rr, sun[0] + rr, sun[1] + rr],
                  outline=(255, 214, 160, int(110 - 30 * k)), width=2)
    d.ellipse([sun[0] - r0, sun[1] - r0, sun[0] + r0, sun[1] + r0], fill=(255, 226, 178, 190))
    # incoming sunlight (dashed, animated)
    prog = min(1.0, u * 1.8)
    steps = 22
    for k in range(steps):
        f0, f1 = k / steps, (k + 0.55) / steps
        if f0 > prog:
            break
        f1 = min(f1, prog)
        x0 = lerp(sun[0], cloud[0], f0); y0 = lerp(sun[1], cloud[1], f0)
        x1 = lerp(sun[0], cloud[0], f1); y1 = lerp(sun[1], cloud[1], f1)
        d.line([(x0, y0), (x1, y1)], fill=(255, 232, 190, 210), width=5)
    # cloud deck highlight
    if prog >= 0.98:
        g = min(1.0, (u - 0.55) * 4)
        rr = 60 + 22 * pulse
        d.ellipse([cloud[0] - rr, cloud[1] - rr * 0.55, cloud[0] + rr, cloud[1] + rr * 0.55],
                  outline=(255, 240, 210, int(150 * g)), width=4)
    # reflected ray to the sensor
    if u > 0.55:
        f = min(1.0, (u - 0.55) / 0.30)
        steps2 = 18
        for k in range(steps2):
            f0, f1 = k / steps2, (k + 0.55) / steps2
            if f0 > f:
                break
            f1 = min(f1, f)
            x0 = lerp(cloud[0], sensor[0], f0); y0 = lerp(cloud[1], sensor[1], f0)
            x1 = lerp(cloud[0], sensor[0], f1); y1 = lerp(cloud[1], sensor[1], f1)
            d.line([(x0, y0), (x1, y1)], fill=(190, 230, 255, 200), width=5)
    # sensor + false alarm blip
    if u > 0.82:
        pr = min(1.0, (u - 0.82) / 0.18)
        s = 26
        d.rectangle([sensor[0] - s, sensor[1] - s, sensor[0] + s, sensor[1] + s],
                    outline=(210, 236, 255, 230), width=4)
        d.line([(sensor[0], sensor[1] - s), (sensor[0], sensor[1] - s - 22)], fill=(210, 236, 255, 230), width=4)
        rr = 18 + 46 * pr
        d.ellipse([sensor[0] - rr, sensor[1] - rr, sensor[0] + rr, sensor[1] + rr],
                  outline=(255, 90, 70, int(240 * (1 - pr))), width=5)
        if pr > 0.35:
            d.ellipse([sensor[0] - 9, sensor[1] - 9, sensor[0] + 9, sensor[1] + 9],
                      fill=(255, 78, 58, int(255 * min(1, (pr - 0.35) * 3))))
    im = im.filter(ImageFilter.GaussianBlur(1.1))
    a = np.asarray(im, np.float32)
    al = (a[:, :, 3:4] / 255.0) * 0.92
    return arr * (1 - al) + a[:, :, :3] * al


def shot_schematic(t, u, dur):
    arr = shot_clouds(t, u * 0.6, dur)
    arr = arr * 0.62 + np.array([8, 12, 18], np.float32) * 0.38
    arr = draw_schematic(arr, u)
    return arr


# ------------------------------------------------------------------ timeline
TEXTS = [
    dict(t0=0.95, t1=3.85, style="impact", ar="النظام أعلن: هجوم نووي!", y=0.635, size=104),
    dict(t0=S2 + 0.25, t1=S2 + 2.55, style="chip", ar="26 سبتمبر 1983", y=0.80),
    dict(t0=S3 + 0.35, t1=S3 + 4.30, style="impact", ar="إشارات متتالية…\nولا تأكيد مستقل!", y=0.635, size=100),
    dict(t0=S4 + 1.55, t1=S4 + 5.60, style="quote", ar="هل النظام مخطئ؟", y=0.74, size=78),
    dict(t0=S5 + 0.85, t1=S5 + 4.10, style="impact", ar="اعتبره إنذاراً كاذباً!", y=0.635, size=112),
    dict(t0=S6 + 3.35, t1=S6 + 7.20, style="impact", ar="انعكاس ضوء الشمس\nخدع النظام!", y=0.70, size=100),
]


def shots():
    """(t0, t1, fn) — built from the measured VO timings"""
    s = []
    s.append((0.00, 0.55, lambda t, u, d: shot_black(t)))
    s.append((0.55, 3.30, lambda t, u, d: shot_room_wide(t, u, d)))
    s.append((3.30, S2, lambda t, u, d: shot_officer_medium(t, u, d, 1.12, 1.30, 0.53, 0.46)))
    s.append((S2, S2 + 2.30, lambda t, u, d: shot_room_wide(t, u, d, "panel")))
    s.append((S2 + 2.30, S2 + 5.95, lambda t, u, d: shot_globe(t, u, d)))
    s.append((S2 + 5.95, S3, lambda t, u, d: shot_room_wide(t, u, d, "left")))
    s.append((S3, S3 + 2.00, lambda t, u, d: shot_radar(t, u, d)))
    s.append((S3 + 2.00, S3 + 4.30, lambda t, u, d: shot_officer_medium(t, u, d, 1.10, 1.34, 0.50, 0.44)))
    s.append((S3 + 4.30, S4, lambda t, u, d: shot_room_wide(t, u, d, "left")))
    s.append((S4, S4 + 3.70, lambda t, u, d: shot_officer_face(t, u, d, 1.07, 1.19, 0.50, 0.43)))
    s.append((S4 + 3.70, S4 + 5.05, lambda t, u, d: shot_clock(t, u, d)))
    s.append((S4 + 5.05, S5, lambda t, u, d: shot_officer_face(t, u, d, 1.16, 1.32, 0.52, 0.48)))
    s.append((S5, S5 + 2.05, lambda t, u, d: shot_phone(t, u, d)))
    s.append((S5 + 2.05, S6, lambda t, u, d: shot_officer_medium(t, u, d, 1.20, 1.06, 0.50, 0.48)))
    s.append((S6, S6 + 3.45, lambda t, u, d: shot_earth(t, u, d)))
    s.append((S6 + 3.45, S6 + 6.55, lambda t, u, d: shot_clouds(t, u, d)))
    s.append((S6 + 6.55, S7, lambda t, u, d: shot_schematic(t, u, d)))
    s.append((S7, S7 + 3.50, lambda t, u, d: shot_room_wide(t, u, d, "calm")))
    s.append((S7 + 3.50, END + 0.75, lambda t, u, d: shot_earth(t, u, d, (70, 96, 126))))
    s.append((END + 0.75, TOTAL, lambda t, u, d: shot_black(t)))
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
            if spec.get("plate", True) and spec["style"] == "impact":
                bb = lay.getbbox()
                if bb:
                    pad = 34
                    box = (max(0, bb[0] - pad), max(0, bb[1] - pad),
                           min(W, bb[2] + pad), min(H, bb[3] + pad))
                    plate_im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
                    dp = ImageDraw.Draw(plate_im)
                    dp.rounded_rectangle([box[0], box[1], box[2], box[3]], radius=26,
                                         fill=(4, 6, 9, 132))
                    plate_im = plate_im.filter(ImageFilter.GaussianBlur(9))
                    plate_im.alpha_composite(lay)
                    lay = plate_im
            a = np.asarray(lay, np.float32)
            a[:, :, 3] *= max(0.0, min(1.0, fade))
            out = Image.fromarray(a.astype(np.uint8), "RGBA")
    return out


def post(arr, t):
    arr = bloom(arr, 196, 20, 0.26)
    arr = grade(arr, sat=0.94, contrast=1.06, teal_shadow=0.20)
    arr = arr * _vig
    # bass impact punch at the decision
    for (ti, amp) in ((S5 + 1.15, 1.0), (S3 + 0.30, 0.5)):
        d = t - ti
        if 0 <= d < 0.34:
            g = math.exp(-d * 6.5) * amp
            arr = arr + g * 34 * np.array([1.0, 0.96, 0.90], np.float32)
    gi = int(t * FPS) % len(_grain)
    arr = arr + _grain[gi]
    # final fade to black
    if t > TOTAL - 1.15:
        k = max(0.0, min(1.0, (TOTAL - t) / 1.15))
        arr = arr * (k ** 0.9)
    return np.clip(arr, 0, 255)


def frame(t):
    arr = None
    a, b, fn = current(t)
    u = (t - a) / max(1e-6, (b - a))
    arr = fn(t, u, b - a)
    # end card
    lt = t - (END + 0.75)
    if lt >= 0:
        lay = TTL.logo_card(min(1.70, lt))
        al = np.asarray(lay, np.float32)
        m = al[:, :, 3:4] / 255.0
        arr = arr * (1 - m * 0.98) + al[:, :, :3] * m * 0.98
        # keep a dark base under the card
        base_dark = np.array([4, 6, 8], np.float32)
        if lt < 0.9:
            k = 1 - lt / 0.9
            arr = arr * (1 - k * 0.6) + base_dark * k * 0.6
    tl = text_layer(t)
    if tl is not None and lt < 0:
        # protect the type: a soft dark band behind it, centred on the line
        yb = 0.47
        for spec in TEXTS:
            if spec["t0"] <= t < spec["t1"]:
                yb = spec["y"] + (0.02 if spec["style"] == "impact" else 0.0)
        yy = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
        band = np.exp(-((yy - yb) ** 2) / 0.0085) * 0.55
        arr = arr * (1 - band)
        al = np.asarray(tl, np.float32)
        m = al[:, :, 3:4] / 255.0
        arr = arr * (1 - m) + al[:, :, :3] * m
    arr = post(arr, t)
    return np.clip(arr, 0, 255).astype(np.uint8)


def frame_bytes(t):
    return frame(t).tobytes()


def NW():
    return int(round(TOTAL * FPS))


def init_worker():
    init_globals()
    global _SHOTS
    _SHOTS = shots()
