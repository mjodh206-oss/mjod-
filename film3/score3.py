"""Music + SFX bed and final mix for the Franklin film."""
import os, json, math, subprocess
import numpy as np
import imageio_ffmpeg
from film.audio import (T, tt, noise, fade_edges, lp_fast, hp_fast, bp_fast, ad, stereo, place,
                        pad, drone, piano, cello, taiko, impact, riser, whoosh, wind, bell,
                        creak, clock, paper, reverb_ir, convolve2, SR)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TIM = json.load(open(os.path.join(ROOT, "audio", "vo3_timing.json")))
SEG = {s["name"]: s for s in TIM["segments"]}
TOTAL = TIM["total"]
S1, S2, S3, S4 = (SEG[f"s{i:02d}"]["start"] for i in (1, 2, 3, 4))
S5, S6, S7, S8 = (SEG[f"s{i:02d}"]["start"] for i in (5, 6, 7, 8))
END = SEG["s07"]["end"]
N = T(TOTAL)
FF = imageio_ffmpeg.get_ffmpeg_exe()


def automation(windows, n=None):
    """piecewise gain automation: windows = [(t0, t1, gain_at_t0, gain_at_t1)]"""
    n = n or N
    g = np.ones(n, np.float32)
    for (t0, t1, g0, g1) in windows:
        a, b = int(max(0, t0 * SR)), int(min(n, t1 * SR))
        if b <= a:
            continue
        g[a:b] = np.linspace(g0, g1, b - a)
        g[b:] = g1 if t1 >= n / SR - 0.5 else g[b:]
    return g


# ------------------------------------------------------------------ sfx
def alarm(dur=2.6, amp=1.0):
    t = tt(dur)
    f = np.where(np.sin(2 * math.pi * 0.85 * t) > 0, 780.0, 560.0)
    ph = 2 * math.pi * np.cumsum(f) / SR
    x = np.tanh(np.sin(ph) * 2.2) * 0.5
    x += np.sin(ph * 2.02) * 0.18
    x = lp_fast(x, 4200)
    env = ad(T(dur), 0.05, 0.2, 0.8, 0.6, 1.0, 0.85)
    return stereo(x * env * amp, 0.0, 0.25)


def beep(f=1040.0, dur=0.11, amp=1.0):
    t = tt(dur)
    x = np.sin(2 * math.pi * f * t) * np.exp(-26 * t)
    x += bp_fast(noise(dur, 7), 2000, 8000) * np.exp(-70 * t) * 0.35
    return stereo(x * amp, 0.12, 0.1)


def hum(dur, amp=1.0):
    t = tt(dur)
    x = np.sin(2 * math.pi * 50 * t) * 0.5 + np.sin(2 * math.pi * 100 * t) * 0.22
    x += lp_fast(noise(dur, 12), 260) * 0.5
    x *= 0.6 + 0.4 * np.sin(2 * math.pi * 0.13 * t)
    return stereo(x * amp * 0.5, 0.0, 0.4)


def phone_pickup(amp=1.0):
    d = 0.55
    t = tt(d)
    x = bp_fast(noise(d, 33), 700, 4200) * np.exp(-30 * t) * 0.9
    x += np.sin(2 * math.pi * 3200 * t) * np.exp(-90 * t) * 0.3
    x[int(0.28 * SR):] += bp_fast(noise(d - 0.28, 34), 900, 3000) * np.exp(-30 * tt(d - 0.28)) * 0.35
    return stereo(x * amp, -0.15, 0.2)


def space_amb(dur, amp=1.0):
    x = lp_fast(noise(dur, 55), 700) * 0.6
    t = tt(dur)
    x += np.sin(2 * math.pi * 42 * t) * 0.25
    env = np.clip(np.sin(np.linspace(0, math.pi, len(x))) * 1.6, 0, 1)
    return stereo(x * env * amp, 0.0, 0.6)


def server_click(amp=1.0):
    d = 0.18
    t = tt(d)
    x = bp_fast(noise(d, 66), 1200, 6000) * np.exp(-60 * t)
    return stereo(x * amp, 0.05, 0.15)


def ice_crack(amp=1.0, seed=3):
    d = 0.7
    t = tt(d)
    x = bp_fast(noise(d, seed), 900, 7000) * np.exp(-22 * t) * 0.9
    x += np.sin(2 * math.pi * 58 * t) * np.exp(-9 * t) * 0.8
    x += bp_fast(noise(d, seed + 1), 180, 700) * np.exp(-7 * t) * 0.6
    return stereo(x * amp, -0.05, 0.4)


def ice_grind(dur, amp=1.0, seed=5):
    t = tt(dur)
    x = lp_fast(noise(dur, seed), 320) * 0.9
    x *= 0.55 + 0.45 * np.abs(np.sin(2 * math.pi * 0.7 * t + np.sin(2 * math.pi * 0.23 * t) * 2))
    x += bp_fast(noise(dur, seed + 1), 1400, 6000) * 0.12 * np.abs(np.sin(2 * math.pi * 3.1 * t))
    return stereo(x * amp, 0.0, 0.5)


def make_cue(kind, gain=1.0, **kw):
    if kind == "ice_crack":
        return ice_crack(gain, kw.get("seed", 3))
    if kind == "ice_grind":
        return ice_grind(kw.get("dur", 6.0), gain, kw.get("seed", 5))
    if kind == "wind":
        return wind(kw.get("dur", 8.0), gain, cut=kw.get("cut", 900))
    if kind == "creak":
        return creak(gain, seed=kw.get("seed", 131), dur=kw.get("dur", 1.5), f0=kw.get("f0", 110))
    if kind == "clock":
        return clock(gain, n=kw.get("n", 6), rate=kw.get("rate", 0.5))
    if kind == "paper":
        return paper(gain)
    if kind == "whoosh":
        return whoosh(0.9, gain)
    if kind == "impact":
        return impact(gain)
    if kind == "riser":
        return riser(kw.get("dur", 2.6), gain)
    if kind == "taiko":
        return taiko(gain)
    if kind == "bell":
        return bell(kw.get("f", 146.83), gain, kw.get("dur", 4.0))
    return np.zeros((T(0.3), 2), np.float32)


def cues():
    c = []
    # continuous polar wind, thickening in the ice scenes
    c.append(dict(t=0.0, kind="wind", gain=0.50, dur=TOTAL, cut=820))
    c.append(dict(t=S3 - 0.4, kind="wind", gain=0.30, dur=S5 - S3 + 2.0, cut=1200))
    c.append(dict(t=50.0, kind="wind", gain=0.12, dur=6.0, cut=600))
    # ice under pressure
    c.append(dict(t=S3 - 0.15, kind="ice_grind", gain=0.45, dur=6.0, seed=5))
    for i, t0 in enumerate((S3 + 0.4, S4 + 0.9, S5 + 2.4, S5 + 7.2)):
        c.append(dict(t=t0, kind="ice_crack", gain=0.55, seed=11 + i))
    # ship timbers
    for i, t0 in enumerate((S3 + 1.6, S4 + 0.4, S5 + 1.5, S5 + 5.4)):
        c.append(dict(t=t0, kind="creak", gain=0.35, seed=131 + i, dur=1.6, f0=95 + 12 * i))
    # the letter
    c.append(dict(t=S5 + 0.10, kind="paper", gain=0.55))
    # decades passing
    c.append(dict(t=S6 + 0.35, kind="clock", gain=0.30, n=6, rate=0.5))
    # transitions
    for t0 in (0.50, S2 - 0.30, S3 - 0.30, S6 - 0.35, S7 - 0.35, END + 0.45):
        c.append(dict(t=t0, kind="whoosh", gain=0.42))
    # discovery hits
    c.append(dict(t=S7 + 0.35, kind="impact", gain=0.70))
    c.append(dict(t=14.30, kind="impact", gain=0.35))
    # end
    c.append(dict(t=END + 0.85, kind="bell", gain=0.34, f=98.0, dur=4.6))
    c.append(dict(t=END + 0.85, kind="bell", gain=0.20, f=146.83, dur=4.2))
    return c


def build_sfx():
    bus = np.zeros((N, 2), np.float32)
    for c in cues():
        sig = make_cue(c["kind"], c.get("gain", 1.0), **{k: v for k, v in c.items() if k not in ("t", "kind", "gain")})
        place(bus, sig, c["t"], 1.0)
    return bus


# ------------------------------------------------------------------ music
def build_music():
    bus = np.zeros((N, 2), np.float32)
    place(bus, drone(55.0, END + 1.0, 0.55, cut=280, seed=3), 0.0, 1.0)
    place(bus, drone(82.41, S5 - S1, 0.24, cut=330, seed=5), 0.8, 1.0)
    place(bus, pad([98.0, 130.81], S4 - S2, 0.30, attack=3.0, release=3.0, cut=560, seed=11), S2, 1.0)
    place(bus, pad([87.31, 130.81], S5 - S3, 0.34, attack=2.4, release=2.6, cut=640, seed=13), S3 + 0.5, 1.0)
    place(bus, pad([82.41, 123.47], S6 - S4, 0.34, attack=2.6, release=2.8, cut=520, seed=17), S4 + 0.8, 1.0)
    place(bus, pad([110.0, 164.81], S7 - S6, 0.30, attack=2.0, release=2.2, cut=780, seed=19), S6 + 0.3, 1.0)
    place(bus, pad([146.83, 220.0, 293.66], TOTAL - S7 + 2.0, 0.32, attack=2.2, release=4.0, cut=1050, seed=23), S7, 1.0)
    place(bus, drone(65.41, TOTAL - END + 3.0, 0.28, cut=260, seed=31), END - 1.2, 1.0)

    # pulse through the search
    t = S4 + 0.3
    k = 0
    while t < S7 - 0.6:
        g = 0.08 + 0.16 * min(1.0, (t - S4) / max(0.1, (S7 - S4)))
        place(bus, taiko(0.6, seed=40 + k), t, g)
        t += max(0.38, 0.66 - 0.02 * k)
        k += 1
    for i in range(3):
        place(bus, taiko(0.9, seed=70 + i), S7 + 0.35 + i * 0.32, 0.20 - i * 0.04)
    # piano punctuation
    for (t0, f, a) in [(4.60, 110.0, 0.28), (S2 + 1.4, 146.83, 0.24), (S3 + 0.6, 98.0, 0.26),
                       (S5 + 0.3, 82.41, 0.28), (S6 + 0.2, 110.0, 0.24), (S7 + 0.35, 73.42, 0.32),
                       (END + 0.5, 130.81, 0.26)]:
        place(bus, piano(f, 4.0, a), t0, 1.0)
    for (t0, f, a) in [(S4 + 0.9, 61.74, 0.20), (S5 + 3.4, 55.0, 0.20), (S6 + 1.2, 61.74, 0.18)]:
        place(bus, cello(f, 3.4, a), t0, 1.0)
    return bus


# ------------------------------------------------------------------ vo + mix
def wav_read(path):
    out = subprocess.run([FF, "-v", "error", "-i", path, "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(out, np.float32).copy()


def build_vo():
    bus = np.zeros((N, 2), np.float32)
    for s in TIM["segments"]:
        x = wav_read(os.path.join(ROOT, "audio", "vo3_edit", s["name"] + ".wav"))
        body = lp_fast(x, 7200)
        x = x * 0.66 + body * 0.54
        x = np.tanh(x * 1.12) * 0.9
        x = hp_fast(x, 78)
        place(bus, stereo(x, 0.0, 0.05), s["start"], 1.0)
    return bus


def env_follow(x, att=0.02, rel=0.35):
    e = np.abs(x).max(axis=1) if x.ndim == 2 else np.abs(x)
    win = 256
    n = len(e) // win
    e = e[:n * win].reshape(n, win).max(axis=1)
    a = math.exp(-1 / (att * SR / win))
    r = math.exp(-1 / (rel * SR / win))
    out = np.empty_like(e)
    acc = 0.0
    for i, v in enumerate(e):
        coeff = a if v > acc else r
        acc = coeff * acc + (1 - coeff) * v
        out[i] = acc
    out = np.repeat(out, win)
    return np.pad(out, (0, max(0, len(x) - len(out))))[:len(x)]


def limit(x, ceiling=0.95):
    th = ceiling * 0.72
    a = np.abs(x)
    m = a > th
    x = x.copy()
    x[m] = np.sign(x[m]) * (th + (ceiling - th) * np.tanh((a[m] - th) / (ceiling - th)))
    return x


def write_wav(path, x, sr=SR):
    x = np.clip(x, -1, 1)
    raw = x.astype(np.float32).tobytes()
    subprocess.run([FF, "-v", "error", "-y", "-f", "f32le", "-ac", "2", "-ar", str(sr),
                    "-i", "-", "-c:a", "pcm_s16le", path], input=raw, check=True)


def render_master(out_path, verbose=True):
    vo = build_vo()
    music = build_music()
    sfx = build_sfx()

    # near-silence under the "is the system wrong?" beat
    m_auto = automation([(S3 - 0.6, S3 + 0.9, 0.45, 1.0), (S6 - 0.5, S6 + 0.7, 0.40, 1.0),
                         (TOTAL - 1.4, TOTAL, 0.0, 1.0), (0.0, 0.55, 0.0, 1.0)])
    music = music * m_auto[:, None]

    ir = reverb_ir(2.3, 205, 3000)
    wet = convolve2(music * 0.45 + sfx * 0.30, ir) * 0.5
    music_r = music + wet * 0.5
    sfx_r = sfx + wet * 0.25

    def rms(x):
        return float(np.sqrt(np.mean(x ** 2)) + 1e-12)

    vo_r, mu_r, fx_r = rms(vo), rms(music_r), rms(sfx_r)
    music_r *= (vo_r * 10 ** (-13.2 / 20)) / mu_r
    sfx_r *= (vo_r * 10 ** (-7.2 / 20)) / fx_r

    duck = 1 - 0.46 * np.clip(env_follow(vo, 0.03, 0.45) / (np.abs(vo).max() + 1e-9) * 2.2, 0, 1)
    music_r *= duck[:, None]

    mix = vo + music_r + sfx_r
    cur = float(np.sqrt(np.mean(mix ** 2)))
    mix *= min(3.2, 0.115 / (cur + 1e-9))
    mix *= 1.0 / (np.abs(mix).max() + 1e-9) * 1.25
    mix = limit(mix, 0.92)
    mix[:T(0.05)] *= np.linspace(0, 1, T(0.05))[:, None]
    fade = T(1.3)
    mix[-fade:] *= np.linspace(1, 0, fade)[:, None] ** 1.2
    if verbose:
        print(f"vo {rms(vo):.4f} music {rms(music_r):.4f} sfx {rms(sfx_r):.4f} peak {np.abs(mix).max():.3f}")
    write_wav(out_path, mix)
    return mix


if __name__ == "__main__":
    render_master(os.path.join(ROOT, "audio", "master3.wav"))
