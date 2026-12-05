"""Timeline (EDL) derived from the measured narration, + shot list."""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VO = json.load(open(os.path.join(ROOT, "audio", "vo_timing.json")))
SEG = {s["name"]: s for s in VO["segments"]}

TOTAL = 60.96
FPS = 30

# ---- scene windows (s) -------------------------------------------------
SCENES = [
    ("hook",     0.00,  5.95),
    ("settle",   5.95, 14.25),
    ("depart",  14.25, 21.50),
    ("wait",    21.50, 29.20),
    ("return",  29.20, 38.95),
    ("word",    38.95, 46.20),
    ("theory",  46.20, 55.90),
    ("end",     55.90, TOTAL),
]

# ---- shots: (scene, t0, t1, kind, plate, camera params) ----------------
# cam: (zoom0, zoom1, cx0, cy0, cx1, cy1)  (cx,cy normalised 0..1 look-at)
SHOTS = [
    ("hook",   0.00, 0.62, "black",   None,          None),
    ("hook",   0.62, 3.10, "plate",   "walk_in",     dict(z0=1.16, z1=1.28, c0=(0.50, 0.52), c1=(0.50, 0.47), fg="foliage")),
    ("hook",   3.10, 4.72, "plate",   "walk_in",     dict(z0=1.28, z1=1.42, c0=(0.50, 0.47), c1=(0.50, 0.42), fg="foliage")),
    ("hook",   4.72, 5.95, "plate",   "test_hook_bg", dict(z0=1.04, z1=1.12, c0=(0.50, 0.55), c1=(0.50, 0.52))),

    ("settle", 5.95,  8.30, "plate",  "map_atlantic", dict(z0=1.02, z1=1.14, c0=(0.50, 0.50), c1=(0.56, 0.44), light="candle")),
    ("settle", 8.30, 11.10, "plate",  "ship_approach", dict(z0=1.05, z1=1.20, c0=(0.50, 0.55), c1=(0.52, 0.48))),
    ("settle", 11.10, 13.00, "plate", "landing",     dict(z0=1.02, z1=1.16, c0=(0.50, 0.60), c1=(0.46, 0.55), fg="fogfront")),
    ("settle", 13.00, 14.25, "plate", "village_build", dict(z0=1.05, z1=1.14, c0=(0.50, 0.55), c1=(0.50, 0.50))),

    ("depart", 14.25, 16.40, "plate", "cabin_map",   dict(z0=1.06, z1=1.22, c0=(0.52, 0.55), c1=(0.58, 0.60), light="candle")),
    ("depart", 16.40, 18.25, "plate", "cabin_map",   dict(z0=1.42, z1=1.58, c0=(0.60, 0.72), c1=(0.55, 0.68), light="candle")),
    ("depart", 18.25, 21.50, "plate", "landing",     dict(z0=1.22, z1=1.34, c0=(0.52, 0.72), c1=(0.58, 0.66))),

    ("wait",   21.50, 24.55, "plate", "storm_ship",  dict(z0=1.04, z1=1.18, c0=(0.52, 0.45), c1=(0.48, 0.50), storm=True)),
    ("wait",   24.55, 26.35, "plate", "white_sea",   dict(z0=1.06, z1=1.16, c0=(0.50, 0.50), c1=(0.50, 0.44))),
    ("wait",   26.35, 29.20, "calendar", None,       dict()),

    ("return", 29.20, 31.40, "plate", "aerial",      dict(z0=1.10, z1=1.02, c0=(0.50, 0.50), c1=(0.50, 0.52))),
    ("return", 31.40, 35.55, "plate", "walk_in",     dict(z0=1.02, z1=1.20, c0=(0.50, 0.72), c1=(0.50, 0.50), fg="fogfront")),
    ("return", 35.55, 38.95, "plate", "white_face",  dict(z0=1.10, z1=1.02, c0=(0.46, 0.40), c1=(0.50, 0.44))),

    ("word",   38.95, 41.40, "plate", "post_wood",   dict(z0=1.20, z1=1.85, c0=(0.45, 0.58), c1=(0.474, 0.56), wood="partial")),
    ("word",   41.40, 43.60, "plate", "post_wood",   dict(z0=2.05, z1=2.55, c0=(0.474, 0.56), c1=(0.474, 0.555), wood="full")),
    ("word",   43.60, 46.20, "plate", "tree_cro",    dict(z0=1.10, z1=1.34, c0=(0.40, 0.47), c1=(0.405, 0.44), tree="CRO")),

    ("theory", 46.20, 50.10, "plate", "map_coast",   dict(z0=1.00, z1=1.14, c0=(0.50, 0.48), c1=(0.54, 0.46), maplayers="route_out")),
    ("theory", 50.10, 53.35, "plate", "tree_cro",    dict(z0=1.20, z1=1.30, c0=(0.55, 0.55), c1=(0.50, 0.50), shadows=True)),
    ("theory", 53.35, 55.90, "plate", "map_coast",   dict(z0=1.34, z1=1.46, c0=(0.60, 0.62), c1=(0.62, 0.66), maplayers="route_full", rain=True)),

    ("end",    55.90, 58.30, "plate", "aerial",      dict(z0=1.02, z1=1.22, c0=(0.50, 0.50), c1=(0.50, 0.56))),
    ("end",    58.30, TOTAL, "logo",   None,          dict()),
]

# ---- on-screen text ----------------------------------------------------
TEXTS = [
    dict(t0=4.78, t1=5.95, style="impact", ar="قرية كاملة... اختفت؟!", y=0.44, out=0.20),
    dict(t0=6.55, t1=9.35, style="chip",   ar="1587 — 117 مستوطناً", y=0.74),
    dict(t0=15.20, t1=18.05, style="quote", ar="عاد لجلب المساعدة...", y=0.70),
    dict(t0=25.55, t1=28.85, style="quote", ar="ثلاث سنوات من الانتظار", y=0.745),
    dict(t0=36.15, t1=38.85, style="impact", ar="لا أحد هنا...", y=0.735),
    dict(t0=42.95, t1=44.05, style="latin", latin="CROATOAN", ar="كرواتوان", y=0.30),
    dict(t0=50.20, t1=53.20, style="quote", ar="هل انتقلوا إلى كرواتوان؟", y=0.70),
    dict(t0=56.55, t1=58.30, style="impact", ar="ما الذي حدث لهم؟", y=0.34),
]

# ---- sound cues --------------------------------------------------------
def cues():
    c = []
    add = lambda t, k, g=1.0, **kw: c.append(dict(t=t, kind=k, gain=g, **kw))
    # hook
    add(0.00, "wind", 0.5, dur=6.0)
    add(0.28, "step_wood", 0.75); add(0.62, "step_wood", 0.6); add(0.95, "step_wood", 0.5)
    add(0.70, "branch", 0.8, dur=0.9)
    add(1.55, "step_dirt", 0.35); add(2.05, "step_dirt", 0.3)
    add(4.72, "impact", 1.0); add(4.74, "stinger", 0.55)
    add(4.95, "reverse_whoosh", 0.45)
    # settle
    add(5.90, "ocean", 0.55, dur=8.6)
    add(6.30, "paper", 0.45); add(6.75, "paper", 0.3)
    add(8.35, "ship_creak", 0.5); add(8.90, "rope", 0.4); add(9.60, "rope", 0.3)
    add(11.15, "step_sand", 0.55); add(11.55, "step_sand", 0.45); add(12.10, "step_sand", 0.4)
    add(11.80, "box", 0.45); add(12.60, "wood_thud", 0.4); add(13.20, "wood_thud", 0.35)
    add(13.30, "hammer", 0.4, n=3)
    # departure
    add(14.35, "paper", 0.55); add(15.00, "quill", 0.4, dur=2.2)
    add(16.55, "paper", 0.5)
    add(18.30, "box_close", 0.7); add(18.55, "rope", 0.4); add(18.90, "step_wood", 0.4)
    add(19.40, "creak_door", 0.35)
    # wait / storm
    add(21.50, "storm_wind", 0.85, dur=7.7); add(21.60, "rain", 0.5, dur=7.6)
    add(22.70, "thunder", 0.5, dist=1.0); add(23.90, "ship_creak", 0.6)
    add(24.10, "thunder", 0.35, dist=0.8)
    add(24.60, "wind", 0.45, dur=3.0)
    add(26.40, "clock", 0.5, n=8, rate=0.5)
    add(27.00, "clock", 0.45, n=10, rate=0.32)
    add(28.10, "clock", 0.4, n=8, rate=0.18)
    add(27.30, "riser", 0.55, dur=1.9)
    # return
    add(29.25, "ocean", 0.35, dur=9.5)
    add(30.00, "wind", 0.4, dur=8.0)
    add(29.55, "step_wood", 0.4)
    add(31.50, "step_dirt", 0.7); add(32.20, "step_dirt", 0.6); add(32.90, "step_dirt", 0.55)
    add(33.60, "step_dirt", 0.5); add(34.30, "step_dirt", 0.45); add(35.00, "step_dirt", 0.4)
    add(31.70, "leaves", 0.5, dur=2.0); add(33.20, "bird", 0.25)
    add(35.70, "wind", 0.35, dur=3.2)
    add(36.30, "drone_hit", 0.4)
    # word
    add(39.00, "wood_friction", 0.7, dur=2.4)
    add(39.60, "creak_wood", 0.35, dur=1.2)
    add(41.30, "riser", 0.4, dur=1.5)
    for i, off in enumerate([0.0, 0.16, 0.33, 0.52, 0.70, 0.88, 1.06, 1.24]):
        add(41.40 + off, "letter_tick", 0.35 + 0.03 * i)
    add(43.00, "reveal", 0.85); add(43.05, "impact", 0.55)
    add(43.60, "wind", 0.25, dur=2.6)
    add(44.55, "creak_wood", 0.3, dur=1.4)
    # theory
    add(46.25, "paper_unfold", 0.6); add(46.90, "drone_hit", 0.35)
    add(50.05, "whoosh", 0.6); add(50.90, "wind", 0.3, dur=2.5)
    add(53.35, "rain", 0.35, dur=2.6); add(53.80, "thunder", 0.45, dist=0.9)
    add(54.60, "riser", 0.45, dur=1.3)
    # end
    add(55.95, "wind", 0.35, dur=4.0)
    add(56.85, "reverse_whoosh", 0.35)
    add(58.40, "logo_note", 0.9)
    add(60.40, "fade", 0.0)
    return sorted(c, key=lambda d: d["t"])

# ---- score -------------------------------------------------------------
MUSIC = [
    # (t0, t1, chord freqs, amp, kind)
    (5.95, 14.30, [146.83, 174.61, 220.00, 329.63], 0.55, "pad"),      # Dm add9
    (14.26, 21.50, [116.54, 146.83, 174.61], 0.5, "pad"),              # Bb
    (21.50, 29.20, [98.00, 116.54, 146.83], 0.55, "storm"),            # Gm
    (29.18, 38.95, [73.42], 0.5, "drone"),
    (38.95, 46.20, [73.42, 110.00, 174.61], 0.45, "drone"),
    (46.20, 51.20, [98.00, 146.83, 196.00], 0.5, "pad"),               # Gm
    (51.20, 55.90, [110.00, 164.81, 220.00], 0.55, "pad"),             # A
    (55.90, 60.96, [73.42, 110.00, 146.83, 220.00], 0.6, "pad"),       # Dm
]
