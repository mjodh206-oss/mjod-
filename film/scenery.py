"""Procedural scenery: 16th-c. ships, settlers, forests, huts, maps, carved wood.
Everything is drawn as back-lit silhouette shapes so the imagery stays coherent
and cinematic without needing rendered 3D assets."""
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops
from .util import *


# ================================================================= canvas
class Canvas:
    def __init__(self, w, h, colour=(0, 0, 0, 0)):
        self.w, self.h = int(w), int(h)
        self.im = Image.new("RGBA", (self.w, self.h), colour)
        self.d = ImageDraw.Draw(self.im)

    def paste(self, im, xy=(0, 0)):
        self.im.alpha_composite(im, (int(xy[0]), int(xy[1])))

    def blur(self, r):
        self.im = self.im.filter(ImageFilter.GaussianBlur(r))
        self.d = ImageDraw.Draw(self.im)
        return self

    @property
    def arr(self):
        return np.asarray(self.im, np.float32)


def rgba(col, a=255):
    return (int(col[0]), int(col[1]), int(col[2]), int(a))


def caps(d, p0, p1, w0, w1, col):
    """tapered limb as a filled quad + round caps"""
    x0, y0 = p0
    x1, y1 = p1
    dx, dy = x1 - x0, y1 - y0
    L = math.hypot(dx, dy) or 1e-6
    nx, ny = -dy / L, dx / L
    d.polygon([(x0 + nx * w0, y0 + ny * w0), (x1 + nx * w1, y1 + ny * w1),
               (x1 - nx * w1, y1 - ny * w1), (x0 - nx * w0, y0 - ny * w0)], fill=col)
    d.ellipse([x0 - w0, y0 - w0, x0 + w0, y0 + w0], fill=col)
    d.ellipse([x1 - w1, y1 - w1, x1 + w1, y1 + w1], fill=col)


# ================================================================= terrain
def ridge(w, h, seed, base=0.55, amp=0.12, roughness=0.5, octaves=5):
    """returns y(x) array for a soft hillside"""
    n = fbm(1, 512, octaves=octaves, seed=seed)[0]
    n = n - n.min()
    n = n / (n.max() + 1e-6)
    xs = np.linspace(0, 1, w)
    idx = np.clip((xs * 511).astype(int), 0, 511)
    ys = (base - n[idx] * amp - (np.sin(xs * math.pi * 1.3) * amp * 0.4)) * h
    return ys


def draw_ridge(cv, seed, base, amp, col_top, col_bot, rough=0.5, feather=6):
    w, h = cv.w, cv.h
    ys = ridge(w, h, seed, base, amp, rough)
    poly = [(0, h)] + [(x, ys[x]) for x in range(0, w, 2)] + [(w - 1, h)]
    cv.d.polygon(poly, fill=rgba(col_top))
    if feather:
        m = cv.im.filter(ImageFilter.GaussianBlur(feather))
        cv.im = m
        cv.d = ImageDraw.Draw(cv.im)


# ================================================================= trees
def branch(d, x, y, ang, length, width, depth, rng, col, spread=0.42, droop=0.0):
    if depth <= 0 or length < 4:
        return
    x2 = x + math.cos(ang) * length
    y2 = y + math.sin(ang) * length + droop * length
    caps(d, (x, y), (x2, y2), width, width * 0.62, col)
    n = 2 if depth > 2 else rng.integers(2, 3)
    for i in range(n):
        a = ang + (rng.random() - 0.5) * 2 * spread
        a = a * 0.9 + (math.pi / 2) * 0.1
        branch(d, x2, y2, a, length * rng.uniform(0.58, 0.78), width * 0.62, depth - 1,
               rng, col, spread, droop)


def tree(cv, x, y, h, seed, col, kind="oak", detail=1.0, lean=0.0):
    rng = np.random.default_rng(seed)
    d = cv.d
    if kind in ("oak",):
        tw = max(2.0, h * 0.045 * detail)
        branch(d, x, y, -math.pi / 2 + lean, h * (0.30 if detail < 1 else 0.34), tw, 6,
               rng, col, 0.5)
        # foliage masses
        n = int(13 * detail) + 5
        for i in range(n):
            a = rng.uniform(0, math.tau)
            r = rng.uniform(0, 1) ** 0.6
            fx = x + math.cos(a) * r * h * 0.30 + lean * h * 0.2
            fy = y - h * (0.55 + 0.32 * rng.random()) + math.sin(a) * r * h * 0.20
            rr = h * rng.uniform(0.045, 0.11)
            d.ellipse([fx - rr, fy - rr * 0.9, fx + rr, fy + rr * 0.9], fill=col)
    else:  # pine
        tr = h * 0.86
        d.rectangle([x - h * 0.012, y - tr * 0.28, x + h * 0.012, y], fill=col)
        layers = 9
        for i in range(layers):
            t = i / layers
            yy = y - tr * (0.18 + 0.82 * t)
            hw = h * 0.20 * (1 - t) ** 0.85 + h * 0.01
            hh = h * 0.20 * (1 - t * 0.6)
            d.polygon([(x - hw, yy), (x + hw, yy), (x, yy - hh)], fill=col)


def forest_band(cv, y_base, h_scale, seed, col, density=1.0, kinds=("oak", "pine"), alpha=255, jitter=0.35):
    rng = np.random.default_rng(seed)
    n = int(cv.w / (34 / max(0.2, density)))
    for i in range(n):
        x = rng.uniform(-40, cv.w + 40)
        hh = h_scale * rng.uniform(1 - jitter, 1 + jitter)
        y = y_base + rng.uniform(-0.02, 0.05) * cv.h
        kind = kinds[rng.integers(0, len(kinds))]
        tree(cv, x, y, hh, rng.integers(0, 100000), rgba(col, alpha), kind)


def foliage_frame(cv, seed, col, side="both", scale=1.0, density=1.0):
    """big soft leaf masses to frame the edges of a shot"""
    rng = np.random.default_rng(seed)
    d = cv.d
    W, H = cv.w, cv.h
    zones = []
    if side in ("both", "left"):
        zones.append((-0.12, 0.30, 0.0, 0.42))
    if side in ("both", "right"):
        zones.append((0.72, 1.14, 0.0, 0.40))
    if side in ("both", "top"):
        zones.append((-0.05, 1.05, -0.12, 0.16))
    for (x0, x1, y0, y1) in zones:
        n = int(150 * density * scale)
        for _ in range(n):
            x = rng.uniform(x0, x1) * W
            y = rng.uniform(y0, y1) * H
            r = rng.uniform(10, 52) * scale
            squish = rng.uniform(0.25, 0.7)
            # leaf shape: rotated ellipse
            box = Image.new("L", (int(r * 2 + 4), int(r * 2 + 4)), 0)
            bd = ImageDraw.Draw(box)
            bd.ellipse([2, r * (1 - squish) + 2, r * 2 + 2, r * (1 + squish) + 2], fill=255)
            box = box.rotate(rng.uniform(0, 360), expand=False, resample=Image.BICUBIC)
            tint = rgba(col, 255)
            layer = Image.new("RGBA", box.size, tint)
            layer.putalpha(box)
            cv.im.alpha_composite(layer, (int(x - r), int(y - r)))
    cv.d = ImageDraw.Draw(cv.im)
    return cv


# ================================================================= settler figures
PROP = dict(head=0.068, neck=0.815, sh=0.775, hip=0.475, knee=0.255, ankle=0.022,
            shoulder_w=0.105, hip_w=0.082, thigh=0.034, shin=0.026, arm=0.024)


def figure(cv, x, foot_y, h, col, seed=0, phase=0.0, walk=True, kind="man",
           facing=1, lean=0.0, hat=True, cloak=False, arm_up=0.0, rim=None, rim_w=2.0):
    """Back-lit silhouette settler. phase 0..1 drives a walk cycle."""
    d = cv.d
    rng = np.random.default_rng(seed)
    P = PROP
    bob = math.sin(phase * math.tau * 2) * 0.010 * h if walk else 0
    fy = foot_y - bob
    hip = (x, fy - P["hip"] * h)
    sh = (x + lean * h * 0.06, fy - P["sh"] * h)
    neck = (x + lean * h * 0.07, fy - P["neck"] * h)
    head = (x + lean * h * 0.075, fy - (P["neck"] + 0.062) * h)
    hr = P["head"] * h * 0.52

    sw = P["shoulder_w"] * h * (1.18 if kind == "woman" else 1.0)
    hw = P["hip_w"] * h

    # torso / dress
    if kind == "woman":
        hem = fy - 0.02 * h
        wob = math.sin(phase * math.tau) * 0.012 * h
        d.polygon([(sh[0] - sw, sh[1] + 0.02 * h), (sh[0] + sw, sh[1] + 0.02 * h),
                   (hip[0] + hw * 1.9 + wob, hem), (hip[0] - hw * 2.0 + wob, hem)], fill=col)
        d.ellipse([sh[0] - sw * 0.9, sh[1] - 0.02 * h, sh[0] + sw * 0.9, sh[1] + 0.10 * h], fill=col)
        d.rectangle([neck[0] - hr * 0.42, neck[1], neck[0] + hr * 0.42, sh[1] + 0.02 * h], fill=col)
    else:
        d.polygon([(sh[0] - sw, sh[1]), (sh[0] + sw, sh[1]),
                   (hip[0] + hw, hip[1] + 0.03 * h), (hip[0] - hw, hip[1] + 0.03 * h)], fill=col)
        d.rectangle([neck[0] - hr * 0.5, neck[1], neck[0] + hr * 0.5, sh[1] + 0.01 * h], fill=col)
        if cloak:
            d.polygon([(sh[0] - sw * 1.05, sh[1] - 0.01 * h), (sh[0] + sw * 1.05, sh[1] - 0.01 * h),
                       (hip[0] + hw * 1.5, fy - 0.16 * h), (hip[0] - hw * 1.6, fy - 0.15 * h)], fill=col)
        # breeches
        d.polygon([(hip[0] - hw * 1.05, hip[1] - 0.02 * h), (hip[0] + hw * 1.05, hip[1] - 0.02 * h),
                   (hip[0] + hw * 0.8, fy - 0.29 * h), (hip[0] - hw * 0.8, fy - 0.29 * h)], fill=col)
    d.ellipse([head[0] - hr, head[1] - hr, head[0] + hr, head[1] + hr], fill=col)

    if hat:
        brim = hr * (2.5 if kind != "woman" else 1.2)
        d.ellipse([head[0] - brim, head[1] - hr * 1.12, head[0] + brim, head[1] - hr * 0.42], fill=col)
        if kind != "woman":
            d.ellipse([head[0] - hr * 0.95, head[1] - hr * 1.85, head[0] + hr * 0.95, head[1] - hr * 0.85], fill=col)

    # legs
    if kind != "woman":
        for s in (1, -1):
            ph = phase * math.tau + (0 if s > 0 else math.pi)
            sw_ang = math.sin(ph) * (0.48 if walk else 0.05)
            knee_bend = max(0.0, -math.sin(ph)) * 0.55 + 0.12
            kx = hip[0] + s * math.cos(sw_ang) * 0 + math.sin(sw_ang) * P["thigh"] * 0 + math.sin(sw_ang) * h * 0.20
            ky = hip[1] + P["thigh"] * h * 0.78
            kx = hip[0] + math.sin(sw_ang) * h * 0.205 + s * hw * 0.35
            ax = kx + math.sin(sw_ang - knee_bend) * h * 0.20
            ay = fy - max(0.0, (P["ankle"] + 0.02) * h) + abs(math.sin(sw_ang)) * 0.02 * h
            ay = min(ay, fy - 0.004 * h)
            caps(d, hip, (kx, ky), P["thigh"] * h, P["shin"] * h, col)
            caps(d, (kx, ky), (ax, ay), P["shin"] * h, P["shin"] * h * 0.8, col)
            d.ellipse([ax - h * 0.012, ay - h * 0.008, ax + h * 0.035, ay + h * 0.012], fill=col)

    # arms
    for s in (1, -1):
        ph = phase * math.tau + (math.pi if s > 0 else 0)
        a_ang = math.sin(ph) * (0.42 if walk else 0.06) + 0.12
        ex = sh[0] + math.sin(a_ang) * h * 0.20 + s * sw * 0.65
        ey = sh[1] + math.cos(a_ang) * h * 0.20
        wx = ex + math.sin(a_ang * 0.5) * h * 0.18
        wy = ey + h * 0.17
        if arm_up and s > 0:
            ex = sh[0] + h * 0.19
            ey = sh[1] - h * 0.05
            wx = sh[0] + h * 0.20
            wy = sh[1] - h * 0.22 * arm_up
        caps(d, (sh[0] + s * sw * 0.65, sh[1] + 0.01 * h), (ex, ey), P["arm"] * h, P["arm"] * h * 0.85, col)
        caps(d, (ex, ey), (wx, wy), P["arm"] * h * 0.85, P["arm"] * h * 0.6, col)

    if rim:
        # thin rim light on the facing edge
        rc = rgba(rim, 190)
        d.arc([head[0] - hr, head[1] - hr, head[0] + hr, head[1] + hr],
              start=200 if facing > 0 else 0, end=340 if facing > 0 else 140, fill=rc, width=int(max(1, rim_w)))
        d.line([(sh[0] + facing * sw * 0.98, sh[1]), (hip[0] + facing * hw * 0.98, hip[1])],
               fill=rc, width=int(max(1, rim_w)))


def crowd(cv, y, n, h, seed, col, spread=(0.0, 1.0), moving=0.35, phase_off=0.0, rim=None):
    rng = np.random.default_rng(seed)
    for i in range(n):
        fx = rng.uniform(*spread) * cv.w
        hh = h * rng.uniform(0.88, 1.06)
        kind = "woman" if rng.random() < 0.42 else ("child" if rng.random() < 0.18 else "man")
        if kind == "child":
            hh *= 0.62
        ph = rng.random() if rng.random() < moving else 0.0
        figure(cv, fx, y + rng.uniform(-0.012, 0.02) * cv.h, hh, rgba(col),
               seed=rng.integers(0, 99999), phase=ph + phase_off, walk=ph > 0, kind=kind,
               facing=1 if rng.random() < 0.5 else -1, hat=rng.random() < 0.8,
               cloak=rng.random() < 0.4, rim=rim)


# ================================================================= huts / settlement
def hut(cv, x, base_y, w, h, col, seed=0, detail=True, facing=1, rim=None, roof_r=0.62):
    rng = np.random.default_rng(seed)
    d = cv.d
    wall_top = base_y - h * (1 - roof_r)
    # walls
    d.rectangle([x - w / 2, wall_top, x + w / 2, base_y], fill=col)
    # roof (gable seen from front-quarter: two slopes)
    peak = base_y - h
    d.polygon([(x - w * 0.60, wall_top + h * 0.02), (x + w * 0.60, wall_top + h * 0.02),
               (x + w * 0.52, peak + h * 0.20), (x, peak), (x - w * 0.52, peak + h * 0.20)], fill=col)
    if detail:
        # plank lines
        n = max(3, int(w / 9))
        for i in range(1, n):
            xx = x - w / 2 + i * w / n
            d.line([(xx, wall_top), (xx, base_y)], fill=rgba((max(0, col[0] - 6), max(0, col[1] - 6), max(0, col[2] - 6), 255)), width=1)
        # door / window (pure black openings)
        dw, dh = w * 0.17, h * 0.30
        dx = x + facing * w * 0.16
        d.rectangle([dx - dw / 2, base_y - dh, dx + dw / 2, base_y], fill=(2, 3, 4, 255))
        if rng.random() < 0.75:
            ww, wh = w * 0.11, h * 0.12
            wx = x - facing * w * 0.20
            d.rectangle([wx - ww / 2, wall_top + h * 0.10, wx + ww / 2, wall_top + h * 0.10 + wh], fill=(2, 3, 4, 255))
        # roof thatch texture
        for i in range(int(w * 0.5)):
            xx = x - w * 0.58 + i * (w * 1.16 / max(1, int(w * 0.5)))
            d.line([(xx, wall_top + h * 0.03), (xx + rng.uniform(-3, 3), peak + h * 0.16)], fill=(0, 0, 0, 40), width=1)
    if rim:
        rc = rgba(rim, 210)
        d.line([(x + facing * w / 2, wall_top + 2), (x + facing * w / 2, base_y)], fill=rc, width=2)
        d.line([(x + facing * w * 0.55, peak + h * 0.05), (x + facing * w * 0.55, wall_top)], fill=rc, width=2)


def palisade(cv, y, x0, x1, h, col, seed=0, rim=None):
    rng = np.random.default_rng(seed)
    d = cv.d
    x = x0
    while x < x1:
        pw = rng.uniform(h * 0.09, h * 0.13)
        hh = h * rng.uniform(0.85, 1.06)
        d.polygon([(x, y), (x + pw, y), (x + pw, y - hh), (x + pw / 2, y - hh - h * 0.10), (x, y - hh)], fill=col)
        x += pw * 0.96
    if rim:
        d.line([(x0, y - h), (x1, y - h)], fill=rgba(rim, 120), width=2)


def settlement(cv, base_y, seed, col, scale=1.0, n=5, spread=(0.02, 0.98), detail=True, rim=None, paths=True):
    rng = np.random.default_rng(seed)
    xs = np.linspace(spread[0], spread[1], n) * cv.w
    for i, x in enumerate(xs):
        w = rng.uniform(0.10, 0.17) * cv.w * scale
        hh = rng.uniform(0.13, 0.19) * cv.h * scale
        hut(cv, x + rng.uniform(-20, 20), base_y + rng.uniform(-0.01, 0.01) * cv.h, w, hh,
            rgba(col), seed=rng.integers(0, 9999), detail=detail,
            facing=1 if rng.random() < 0.5 else -1, rim=rim)


# ================================================================= ship
def _bez(p0, p1, p2, p3, n=40):
    t = np.linspace(0, 1, n)[:, None]
    p = ((1 - t) ** 3) * p0 + 3 * ((1 - t) ** 2) * t * p1 + 3 * (1 - t) * t ** 2 * p2 + t ** 3 * p3
    return [(float(a), float(b)) for a, b in p]


def ship(cv, cx, cy, L, col, seed=0, facing=1, rim=None, sail_fill=None, angle=0.0,
         sails=True, detail=1.0, fog_dim=0.0):
    """16th-century galleon, side view. cy = waterline."""
    rng = np.random.default_rng(seed)
    tmp = Canvas(int(L * 2.6), int(L * 2.2))
    d = tmp.d
    ox, oy = tmp.w / 2, tmp.h * 0.72
    S = L
    F = facing

    def P(x, y):
        return (ox + F * x * S, oy + y * S)

    # ---- hull
    deck = 0.0
    top = [(P(-0.50, -0.145)), (P(-0.46, -0.20)), (P(-0.30, -0.185)), (P(-0.18, -0.105)),
           (P(0.02, -0.10)), (P(0.20, -0.135)), (P(0.34, -0.175)), (P(0.475, -0.205))]
    stern = _bez(np.array(P(-0.50, -0.145)), np.array(P(-0.545, 0.02)),
                 np.array(P(-0.42, 0.085)), np.array(P(-0.30, 0.075)), 18)
    keel = _bez(np.array(P(-0.30, 0.075)), np.array(P(-0.02, 0.125)),
                np.array(P(0.26, 0.105)), np.array(P(0.475, -0.205)), 30)
    d.polygon(top + stern + keel, fill=rgba(col))
    # bowsprit
    caps(d, P(0.475, -0.195), P(0.66, -0.30), S * 0.012, S * 0.006, rgba(col))
    # stern castle detail line + gunports
    if detail:
        for i in range(5):
            gx = -0.16 + i * 0.115
            d.rectangle([P(gx, -0.02)[0], P(gx, -0.02)[1], P(gx, -0.02)[0] + S * 0.022,
                         P(gx, -0.02)[1] + S * 0.022], fill=(0, 0, 0, 120))
        # deck line
        d.line([P(-0.44, -0.10), P(0.30, -0.09)], fill=(0, 0, 0, 90), width=max(1, int(S * 0.006)))

    # ---- masts & sails
    masts = [(-0.26, 1.00, 0.95), (0.02, 1.14, 1.0), (0.30, 0.86, 0.8)]  # x, height, scale
    for mi, (mx, mh, ms) in enumerate(masts):
        top_y = -mh
        caps(d, P(mx, -0.10), P(mx, top_y), S * 0.008, S * 0.005, rgba(col))
        # yard arms and sails
        levels = [(0.30, 0.62), (0.52, 0.52)] if ms > 0.9 else [(0.34, 0.50)]
        for li, (ly, lw) in enumerate(levels):
            yb = -mh * ly
            d.line([P(mx - lw / 2, yb), P(mx + lw / 2, yb)], fill=rgba(col), width=max(2, int(S * 0.008)))
            if not sails:
                continue
            sh_top = yb + S * 0.005
            sh_bot = yb + mh * (0.24 if li == 0 else 0.20)
            billow = (0.055 + 0.02 * math.sin(mi)) * (1 - fog_dim)
            pts = [P(mx - lw * 0.46, sh_top - (-mh) * 0), P(mx + lw * 0.46, sh_top)]
            # top edge at yard
            top_pts = [(P(mx - lw * 0.46, yb)[0], P(mx - lw * 0.46, yb)[1]),
                       (P(mx + lw * 0.46, yb)[0], P(mx + lw * 0.46, yb)[1])]
            bot = _bez(np.array(P(mx + lw * 0.46, yb + mh * 0.20)),
                       np.array(P(mx + lw * 0.18, yb + mh * 0.31)),
                       np.array(P(mx - lw * 0.18, yb + mh * 0.31)),
                       np.array(P(mx - lw * 0.46, yb + mh * 0.20)), 16)
            poly = top_pts + bot
            d.polygon(poly, fill=rgba(sail_fill if sail_fill else col))
            # seams
            for k in range(1, 6):
                fx = mx - lw * 0.46 + k * (lw * 0.92 / 6)
                d.line([P(fx, yb), P(fx, yb + mh * 0.22)], fill=(0, 0, 0, 46), width=1)
        # mast top flag
        d.polygon([P(mx, top_y), P(mx + 0.10, top_y - 0.012), P(mx, top_y - 0.05)], fill=rgba(col))
        # rigging
        if detail:
            for (tx, ty) in [(-0.47, -0.16), (0.45, -0.18), (0.60, -0.28)]:
                d.line([P(mx, -0.10), P(tx, ty)], fill=(0, 0, 0, 110), width=max(1, int(S * 0.004)))
            for tx in (-0.26, 0.02, 0.30):
                pass
            # ratlines
            for sx in (-0.36, 0.14, 0.40):
                d.line([P(mx, -0.10), P(sx, 0.0)], fill=(0, 0, 0, 90), width=1)

    # lantern
    if detail:
        lx, ly = P(-0.50, -0.20)
        d.ellipse([lx - S * 0.016, ly - S * 0.016, lx + S * 0.016, ly + S * 0.016], fill=rgba((255, 196, 110), 200))

    if angle:
        tmp.im = tmp.im.rotate(angle * 180 / math.pi, resample=Image.BICUBIC, center=(ox, oy))
        tmp.d = ImageDraw.Draw(tmp.im)

    if rim:
        # rim light along the hull top edge
        tmp.d.line([P(-0.46, -0.195 * 1.005), P(0.47, -0.205)], fill=rgba(rim, 170), width=max(1, int(S * 0.006)))

    cv.paste(tmp.im, (int(cx - ox), int(cy - oy)))


def water(cv, y0, seed, dark, light, glow_col=None, glow_y=None, rows=1.0):
    """horizontal wave streaks with perspective compression"""
    rng = np.random.default_rng(seed)
    w, h = cv.w, cv.h
    d = cv.d
    for i in range(int(240 * rows)):
        t = rng.random() ** 0.7
        y = y0 + t * (h - y0)
        depth = (y - y0) / max(1, (h - y0))
        ln = rng.uniform(0.01, 0.13) * w * (0.4 + depth * 1.4)
        x = rng.uniform(-0.1, 1.0) * w
        a = int(30 + 90 * depth * rng.random())
        col = light if rng.random() < 0.55 else dark
        d.line([(x, y), (x + ln, y + rng.uniform(-2, 2))], fill=rgba(col, a), width=max(1, int(1 + depth * 3)))
    if glow_col:
        g = radial_glow(h, w, w * 0.5, glow_y, w * 0.9, glow_col, 0.55, 2.0)
        a = np.asarray(cv.im, np.float32)
        a[:, :, :3] += g
        cv.im = to_img(a).convert("RGBA")
        cv.d = ImageDraw.Draw(cv.im)


# ================================================================= map
def parchment(w, h, seed, base="#cbb083", edge="#8d7350"):
    n = fbm(h, w, 6, seed)
    n2 = fbm(h, w, 3, seed + 7)
    col = hx(base)[None, None, :] * (0.82 + 0.30 * n[:, :, None])
    col *= (0.92 + 0.14 * n2[:, :, None])
    # vignette / burnt edges
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    d = np.minimum(np.minimum(xx, w - xx), np.minimum(yy, h - yy)) / (min(w, h) * 0.14)
    burn = np.clip(1 - d, 0, 1) ** 2
    col = col * (1 - 0.55 * burn[:, :, None]) + hx(edge)[None, None, :] * 0.55 * burn[:, :, None]
    return col


def coast(img_draw, pts, width=3, col=(60, 46, 30, 220)):
    img_draw.line(pts, fill=col, width=width, joint="curve")


def compass(cv, cx, cy, r, col=(70, 52, 34, 230)):
    d = cv.d
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=col, width=max(1, int(r * 0.05)))
    d.ellipse([cx - r * 0.72, cy - r * 0.72, cx + r * 0.72, cy + r * 0.72], outline=col, width=1)
    for i in range(8):
        a = i * math.pi / 4
        l = r * (0.95 if i % 2 == 0 else 0.66)
        d.polygon([(cx + math.cos(a) * l, cy + math.sin(a) * l),
                   (cx + math.cos(a + 0.12) * r * 0.16, cy + math.sin(a + 0.12) * r * 0.16),
                   (cx + math.cos(a - 0.12) * r * 0.16, cy + math.sin(a - 0.12) * r * 0.16)], fill=col)


def wood(w, h, seed, base="#3a2a1c", dark="#20150e", light="#5b4229", grain=1.0, vertical=False):
    n = fbm(h, w, 6, seed, base=3)
    xs = np.linspace(0, 1, w if not vertical else h)
    fib = (np.sin(xs * 90 * grain + n[0, 0] * 6) * 0.5 + 0.5)
    if vertical:
        fib = np.tile(fib[:, None], (1, w))
    else:
        fib = np.tile(fib[None, :], (h, 1))
    t = np.clip(0.45 * n + 0.55 * fib, 0, 1)
    col = hx(dark)[None, None, :] * (1 - t[:, :, None]) + hx(light)[None, None, :] * t[:, :, None]
    # knots
    rng = np.random.default_rng(seed + 3)
    for _ in range(int(6 * grain) + 2):
        kx, ky = rng.uniform(0, w), rng.uniform(0, h)
        yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
        r = np.sqrt((xx - kx) ** 2 + ((yy - ky) * 2.2) ** 2)
        ring = np.exp(-(r / (w * 0.02 + 8)) ** 2 * 1.4) * 0.5
        col *= (1 - ring[:, :, None] * 0.8)
    return np.clip(col, 0, 255)
