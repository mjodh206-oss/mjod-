"""Music + SFX bed and final mix for the Petrov film."""
import os, json, math, subprocess
import numpy as np
import imageio_ffmpeg
from film.audio import (T, tt, noise, fade_edges, lp_fast, hp_fast, bp_fast, ad, stereo, place,
                        pad, drone, piano, cello, taiko, impact, riser, whoosh, wind, bell,
                        reverb_ir, convolve2, SR)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TIM = json.load(open(os.path.join(ROOT, "audio", "vo2_timing.json")))
SEG = {s["name"]: s for s in TIM["segments"]}
TOTAL = TIM["total"]
S1, S2, S3, S4 = (SEG[f"s{i:02d}"]["start"] for i in (1, 2, 3, 4))
S5, S6, S7 = (SEG[f"s{i:02d}"]["start"] for i in (5, 6, 7))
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


def make_cue(kind, gain=1.0, **kw):
    if kind == "alarm":
        return alarm(kw.get("dur", 2.6), gain)
    if kind == "beep":
        return beep(kw.get("f", 1040.0), kw.get("dur", 0.11), gain)
    if kind == "hum":
        return hum(kw.get("dur", 4.0), gain)
    if kind == "phone":
        return phone_pickup(gain)
    if kind == "space":
        return space_amb(kw.get("dur", 6.0), gain)
    if kind == "click":
        return server_click(gain)
    if kind == "whoosh":
        return whoosh(0.9, gain)
    if kind == "impact":
        return impact(gain)
    if kind == "riser":
        return riser(kw.get("dur", 2.6), gain)
    if kind == "clock":
        return __import__("film.audio", fromlist=["clock"]).clock(gain, n=kw.get("n", 6), rate=kw.get("rate", 0.5))
    if kind == "stinger":
        return __import__("film.audio", fromlist=["stinger"]).stinger(gain)
    if kind == "taiko":
        return taiko(gain)
    if kind == "bell":
        return bell(kw.get("f", 146.83), gain, kw.get("dur", 4.0))
    return np.zeros((T(0.3), 2), np.float32)


def cues():
    c = [dict(t=0.55, kind="alarm", gain=1.0, dur=2.9)]
    # rising alarm reprise when the screens light up
    c += [dict(t=S3 + 0.05, kind="alarm", gain=0.55, dur=2.2)]
    # radar blips
    for i, dt in enumerate((0.9, 1.35, 1.75, 2.2)):
        c.append(dict(t=S3 + dt, kind="beep", gain=0.55, f=1040 + 60 * i))
    # beats of the alert confirmed
    for i in range(3):
        c.append(dict(t=S3 + 2.55 + i * 0.22, kind="beep", gain=0.4, f=760))
    # room tone under every interior
    for t0, dur in ((0.6, 7.3), (S2, 7.0), (S3, 7.3), (S4, 7.7), (S5, 5.4), (S7, 3.6)):
        c.append(dict(t=t0, kind="hum", gain=0.30, dur=dur))
    # whooshes on the big scene transitions
    for t0 in (S2 - 0.35, S3 - 0.30, S6 - 0.40, S7 - 0.35, END + 0.35):
        c.append(dict(t=t0, kind="whoosh", gain=0.45))
    # the doubt: quiet clock
    c.append(dict(t=S4 + 2.9, kind="clock", gain=0.35, n=7, rate=0.5))
    # handset
    c.append(dict(t=S5 + 0.10, kind="phone", gain=0.8))
    # decision impact
    c.append(dict(t=S5 + 1.15, kind="impact", gain=0.75))
    c.append(dict(t=S3 + 0.30, kind="impact", gain=0.35))
    # space
    c.append(dict(t=S6, kind="space", gain=0.55, dur=9.4))
    # logo
    c.append(dict(t=END + 1.05, kind="bell", gain=0.35, f=110.0, dur=4.4))
    c.append(dict(t=END + 1.05, kind="bell", gain=0.22, f=164.81, dur=4.0))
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
    # bed: dark drone, rising through the first half
    place(bus, drone(48.99, END + 1.0, 0.55, cut=300, seed=3), 0.0, 1.0)
    place(bus, drone(73.42, S4 - S1, 0.25, cut=340, seed=5), 0.6, 1.0)
    # tension pads
    place(bus, pad([98.0, 146.83], S4 - S2, 0.34, attack=3.0, release=3.0, cut=620, seed=11), S2, 1.0)
    place(bus, pad([110.0, 164.81], S5 - S3, 0.40, attack=2.2, release=2.4, cut=700, seed=13), S3 + 0.6, 1.0)
    place(bus, pad([92.5, 138.59], S6 - S4, 0.34, attack=2.4, release=2.6, cut=560, seed=17), S4 + 1.0, 1.0)
    place(bus, pad([116.54, 174.61], S7 - S5, 0.30, attack=1.8, release=2.0, cut=820, seed=19), S5 + 0.4, 1.0)
    # the reveal: airy lift
    place(bus, pad([146.83, 220.0, 293.66], 7.0, 0.34, attack=2.4, release=3.4, cut=1100, seed=23), S6, 1.0)
    # resolution
    place(bus, pad([130.81, 196.0, 261.63], TOTAL - END + 3.0, 0.36, attack=2.6, release=4.0, cut=980, seed=29), END - 1.6, 1.0)
    place(bus, drone(65.41, TOTAL - END + 3.0, 0.30, cut=280, seed=31), END - 1.6, 1.0)

    # heartbeat pulse growing to the decision
    t = S3 + 0.4
    k = 0
    while t < S5 + 1.1:
        g = 0.10 + 0.22 * min(1.0, (t - S3) / max(0.1, (S5 - S3)))
        place(bus, taiko(0.6, seed=40 + k), t, g)
        t += max(0.34, 0.60 - 0.02 * k)
        k += 1
    # three heavy beats under "CRO"-style decision
    for i in range(3):
        place(bus, taiko(0.9, seed=70 + i), S5 + 1.15 + i * 0.30, 0.22 - i * 0.04)
    # piano punctuation
    for (t0, f, a) in [(3.30, 110.0, 0.30), (S2 + 2.2, 146.83, 0.26), (S3 + 3.0, 98.0, 0.28),
                       (S4 + 1.4, 82.41, 0.30), (S5 + 1.15, 73.42, 0.34), (S6 + 0.2, 110.0, 0.24),
                       (S7 + 0.1, 87.31, 0.28), (END + 0.6, 130.81, 0.26)]:
        place(bus, piano(f, 4.0, a), t0, 1.0)
    # low cello line through the doubt
    for (t0, f, a) in [(S4 + 0.4, 73.42, 0.20), (S4 + 2.6, 61.74, 0.20), (S4 + 4.6, 73.42, 0.18)]:
        place(bus, cello(f, 3.2, a), t0, 1.0)
    return bus


# ------------------------------------------------------------------ vo + mix
def wav_read(path):
    out = subprocess.run([FF, "-v", "error", "-i", path, "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(out, np.float32).copy()


def build_vo():
    bus = np.zeros((N, 2), np.float32)
    for s in TIM["segments"]:
        x = wav_read(os.path.join(ROOT, "audio", "vo2_edit", s["name"] + ".wav"))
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
    m_auto = automation([(S4 + 3.6, S4 + 5.2, 0.35, 1.0), (TOTAL - 1.4, TOTAL, 0.0, 1.0),
                         (0.0, 0.55, 0.0, 1.0)])
    music = music * m_auto[:, None]

    ir = reverb_ir(2.3, 205, 3000)
    wet = convolve2(music * 0.45 + sfx * 0.30, ir) * 0.5
    music_r = music + wet * 0.5
    sfx_r = sfx + wet * 0.25

    def rms(x):
        return float(np.sqrt(np.mean(x ** 2)) + 1e-12)

    vo_r, mu_r, fx_r = rms(vo), rms(music_r), rms(sfx_r)
    music_r *= (vo_r * 10 ** (-15.5 / 20)) / mu_r
    sfx_r *= (vo_r * 10 ** (-8.0 / 20)) / fx_r

    duck = 1 - 0.52 * np.clip(env_follow(vo, 0.03, 0.45) / (np.abs(vo).max() + 1e-9) * 2.2, 0, 1)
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
    render_master(os.path.join(ROOT, "audio", "master2.wav"))
