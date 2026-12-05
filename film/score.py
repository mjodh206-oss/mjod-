"""Builds the music + SFX beds and the final master mix."""
import os, json, math
import numpy as np
from .audio import *
from . import edl

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
N = T(edl.TOTAL)


def make_cue(kind, gain=1.0, **kw):
    dur = kw.get("dur", 1.0)
    if kind == "wind":
        return wind(dur, 1.0)
    if kind == "storm_wind":
        return wind(dur, 1.4, cut=1100) + wind(dur, 0.7, seed=99, cut=400) * 0.6
    if kind == "ocean":
        return ocean(dur, 1.0)
    if kind == "rain":
        return rain(dur, 0.8)
    if kind == "thunder":
        return thunder(1.0, dist=kw.get("dist", 1.0))
    if kind == "paper":
        return paper(1.0)
    if kind == "paper_unfold":
        return np.concatenate([paper(1.0), paper(0.7, seed=9), paper(0.5, seed=19)])[:T(1.6)]
    if kind == "quill":
        d = kw.get("dur", 1.6)
        x = bp_fast(noise(d, 33), 2200, 7000) * (0.25 + 0.75 * np.abs(np.sin(2 * math.pi * 6.5 * tt(d))))
        return stereo(x * 0.5, 0.1, 0.2)
    if kind == "ship_creak":
        return creak(1.0, seed=131, dur=1.8, f0=95)
    if kind == "creak_wood":
        return creak(1.0, seed=137, dur=kw.get("dur", 1.2), f0=150)
    if kind == "creak_door":
        return creak(1.0, seed=139, dur=1.6, f0=180)
    if kind == "wood_friction":
        d = kw.get("dur", 2.0)
        t = tt(d)
        x = bp_fast(noise(d, 55), 500, 3000) * (0.3 + 0.7 * np.abs(np.sin(2 * math.pi * 2.2 * t + np.sin(2 * math.pi * 0.4 * t) * 3)))
        return stereo(x * 0.45, -0.05, 0.3)
    if kind == "rope":
        return rope(1.0)
    if kind == "box":
        return box_close(0.8)
    if kind == "box_close":
        return box_close(1.0)
    if kind == "wood_thud":
        d = 0.35
        t = tt(d)
        x = np.sin(2 * math.pi * 70 * t) * np.exp(-26 * t) + lp_fast(noise(d, 77), 800) * np.exp(-40 * t) * 0.6
        return stereo(x * 0.7, -0.1, 0.15)
    if kind == "hammer":
        out = np.zeros(T(1.4), np.float32)
        for i in range(kw.get("n", 3)):
            h = wood_thud = np.sin(2 * math.pi * 150 * tt(0.25)) * np.exp(-30 * tt(0.25)) * 0.5
            h += bp_fast(noise(0.25, 88 + i), 900, 5000) * np.exp(-45 * tt(0.25)) * 0.5
            off = T(i * 0.42)
            out[off:off + len(h)] += h
        return stereo(out, 0.2, 0.2)
    if kind == "step_wood":
        return footstep("wood", 1.0)
    if kind == "step_sand":
        return footstep("sand", 1.0)
    if kind == "step_dirt":
        return footstep("dirt", 1.0)
    if kind == "leaves":
        d = kw.get("dur", 1.6)
        x = np.zeros(T(d), np.float32)
        r = np.random.default_rng(303)
        for _ in range(14):
            off = r.uniform(0, d - 0.3)
            b = bp_fast(noise(0.3, int(r.integers(1, 9999))), 1500, 7000) * np.exp(-14 * tt(0.3))
            x[T(off):T(off) + len(b)] += b * r.uniform(0.2, 0.6)
        return stereo(x, 0.0, 0.4)
    if kind == "branch":
        d = kw.get("dur", 0.9)
        x = bp_fast(noise(d, 44), 600, 3500) * ad(T(d), 0.05, 0.2, 0.4, 0.5, 0.8, 0.4)
        x += bp_fast(noise(d, 45), 2500, 8000) * ad(T(d), 0.1, 0.15, 0.3, 0.6, 0.5, 0.3)
        return stereo(x * 0.55, 0.05, 0.35)
    if kind == "bird":
        return bird(1.0)
    if kind == "clock":
        return clock(1.0, n=kw.get("n", 6), rate=kw.get("rate", 0.5))
    if kind == "riser":
        return riser(kw.get("dur", 2.0), 1.0)
    if kind == "whoosh":
        return whoosh(0.9, 1.0)
    if kind == "reverse_whoosh":
        return whoosh(0.9, 1.0, rev=True)
    if kind == "impact":
        return impact(1.0)
    if kind == "drone_hit":
        return impact(0.45, seed=27)
    if kind == "stinger":
        return stinger(1.0)
    if kind == "reveal":
        return reveal(1.0)
    if kind == "letter_tick":
        d = 0.12
        t = tt(d)
        x = np.sin(2 * math.pi * 420 * t) * np.exp(-70 * t) * 0.5
        x += bp_fast(noise(d, 66), 1200, 6000) * np.exp(-90 * t) * 0.5
        return stereo(x, 0.02, 0.1)
    if kind == "logo_note":
        a = bell(146.83, 1.0, 3.6); b = bell(220.0, 0.5, 3.6)
        return a + b
    return np.zeros((T(0.3), 2), np.float32)


AMBIENT = {"wind", "storm_wind", "ocean", "rain"}


def build_sfx():
    bus = np.zeros((N, 2), np.float32)
    amb = np.zeros((N, 2), np.float32)
    for c in edl.cues():
        target = amb if c["kind"] in AMBIENT else bus
        sig = make_cue(c["kind"], c.get("gain", 1.0), **{k: v for k, v in c.items() if k not in ("t", "kind", "gain")})
        place(target, sig, c["t"], c.get("gain", 1.0), pan=0.0, width=0.0)
    return bus, amb


def automation(windows):
    """piecewise gain curve (smooth ramps) -> per-sample curve"""
    g = np.ones(N, np.float32)
    for (t0, t1, val, ramp) in windows:
        a, b = T(t0), min(N, T(t1))
        r = max(1, T(ramp))
        seg = np.ones(b - a, np.float32) * val
        ra = min(r, len(seg))
        seg[:ra] *= np.linspace(1.0, val, ra)
        seg[-ra:] *= np.linspace(val, 1.0, ra)
        g[a:b] = np.minimum(g[a:b], seg)
    return g


def build_music():
    bus = np.zeros((N, 2), np.float32)
    for i, (t0, t1, freqs, amp, kind) in enumerate(edl.MUSIC):
        dur = (t1 - t0) + 3.2
        if kind == "pad":
            sig = pad(freqs, dur, amp, attack=2.0, release=3.0, cut=760, seed=10 + i)
        elif kind == "drone":
            sig = drone(freqs[0], dur, amp, cut=380, seed=20 + i)
            if len(freqs) > 1:
                sig += drone(freqs[-1], dur, amp * 0.35, cut=500, seed=30 + i)
        else:  # storm
            sig = drone(freqs[0], dur, amp, cut=420, seed=40 + i) + pad(freqs, dur, amp * 0.5, attack=1.2, cut=600, seed=41 + i)
        place(bus, sig, t0, 1.0)

    # sparse low piano accents (documentary punctuation)
    for (t, f, a) in [(14.30, 146.83, 0.5), (18.40, 174.61, 0.4), (21.45, 98.00, 0.55),
                      (29.30, 110.00, 0.45), (33.20, 146.83, 0.3), (39.10, 73.42, 0.4),
                      (43.00, 220.00, 0.35), (46.25, 98.00, 0.4), (55.95, 146.83, 0.5)]:
        place(bus, piano(f, 4.0, a), t, 1.0)

    # cello line over the departure
    for (t, f, a) in [(15.10, 146.83, 0.3), (17.60, 174.61, 0.28), (19.60, 146.83, 0.26)]:
        place(bus, cello(f / 2, 3.0, a), t, 1.0)

    # storm pulse + taiko build
    t = 25.60
    k = 0
    while t < 28.9:
        g = 0.18 + 0.16 * min(1.0, (t - 25.6) / 3.0)
        place(bus, taiko(0.7, seed=50 + k), t, g)
        t += max(0.28, 0.62 - 0.03 * k)
        k += 1
    # tension pulse in the theory section
    t = 53.40
    while t < 55.6:
        place(bus, taiko(0.6, seed=80 + int(t * 10)), t, 0.1 + 0.05 * (t - 53.4))
        t += 0.42
    # final swell
    place(bus, pad([146.83, 220.0, 293.66], 5.0, 0.5, attack=1.6, release=2.0, cut=900, seed=91), 55.95, 1.0)
    return bus


def load_vo():
    bus = np.zeros((N, 2), np.float32)
    for s in edl.VO["segments"]:
        p = os.path.join(ROOT, "audio", "vo_edit", s["name"] + ".wav")
        x = wav_read_mono(p) if hasattr(edl, "_") else None
        bus_ = None
    return bus


def wav_read_mono(path):
    import subprocess, imageio_ffmpeg
    out = subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-v", "error", "-i", path,
                          "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(out, np.float32).copy()


def build_vo():
    bus = np.zeros((N, 2), np.float32)
    for s in edl.VO["segments"]:
        p = os.path.join(ROOT, "audio", "vo_edit", s["name"] + ".wav")
        x = wav_read_mono(p)
        # gentle de-esser-ish tilt: keep body, soften sibilance
        body = lp_fast(x, 7000)
        x = x * 0.65 + body * 0.55
        x = np.tanh(x * 1.15) * 0.9           # soft compression colour
        x = hp_fast(x, 75)
        place(bus, stereo(x, 0.0, 0.05), s["start"], 1.0)
    return bus


def env_follow(x, att=0.02, rel=0.35):
    e = np.abs(x).max(axis=1) if x.ndim == 2 else np.abs(x)
    # block max then smooth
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
    """soft-knee peak limiter that leaves everything under the knee untouched"""
    th = ceiling * 0.72
    a = np.abs(x)
    m = a > th
    x = x.copy()
    x[m] = np.sign(x[m]) * (th + (ceiling - th) * np.tanh((a[m] - th) / (ceiling - th)))
    return x


def render_master(out_path, verbose=True):
    vo = build_vo()
    music = build_music()
    sfx, amb = build_sfx()

    # --- dynamics: music/ambience drop away where the film needs air
    m_auto = automation([(4.60, 5.60, 0.05, 0.10), (37.30, 39.20, 0.10, 0.60), (60.10, 61.20, 0.30, 1.0)])
    a_auto = automation([(37.30, 39.00, 0.12, 0.50), (4.72, 5.20, 0.25, 0.08), (60.10, 61.20, 0.25, 1.0)])
    music = music * m_auto[:, None]
    amb = amb * a_auto[:, None]

    # reverb send for music + sfx only (keeps the narrator dry and present)
    ir = reverb_ir(2.4, 201, 2600)
    wet = convolve2(music * 0.5 + sfx * 0.35, ir) * 0.5
    music_r = music + wet * 0.55
    sfx_r = sfx + wet * 0.30 + amb * 0.55

    def rms(x):
        return float(np.sqrt(np.mean(x ** 2)) + 1e-12)

    # level targets: voice forward, music low, fx supportive
    vo_r, mu_r, fx_r = rms(vo), rms(music_r), rms(sfx_r)
    music_r *= (vo_r * 10 ** (-15 / 20)) / mu_r
    sfx_r *= (vo_r * 10 ** (-7.5 / 20)) / fx_r

    # side-chain duck the music under the narrator
    duck = 1 - 0.5 * np.clip(env_follow(vo, 0.03, 0.45) / (np.abs(vo).max() + 1e-9) * 2.2, 0, 1)
    music_r *= duck[:, None]

    mix = vo + music_r + sfx_r
    # program loudness: bring the integrated level up to a web-delivery feel
    cur = float(np.sqrt(np.mean(mix ** 2)))
    mix *= min(3.2, 0.115 / (cur + 1e-9))
    mix *= 1.0 / (np.abs(mix).max() + 1e-9) * 1.25
    mix = limit(mix, 0.92)
    # fades
    mix[:T(0.05)] *= np.linspace(0, 1, T(0.05))[:, None]
    fade = T(1.2)
    mix[-fade:] *= np.linspace(1, 0, fade)[:, None] ** 1.2
    if verbose:
        print(f"vo rms {rms(vo):.4f} | music rms {rms(music_r):.4f} | sfx rms {rms(sfx_r):.4f}")
        print(f"master peak {np.abs(mix).max():.3f}  rms {rms(mix):.4f}")
    write_wav(out_path, mix)
    return mix


def write_wav(path, x, sr=SR):
    import subprocess, imageio_ffmpeg
    x = np.clip(x, -1, 1)
    raw = x.astype(np.float32).tobytes()
    subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-v", "error", "-y", "-f", "f32le", "-ac", "2",
                    "-ar", str(sr), "-i", "-", "-c:a", "pcm_s16le", path], input=raw, check=True)


if __name__ == "__main__":
    render_master(os.path.join(ROOT, "audio", "master.wav"))
