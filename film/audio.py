"""Sound design + score, fully synthesised at 48 kHz stereo.

Layers: VO bus, music bus (drone / pads / low piano / taiko), SFX bus
(waves, wind, creaks, footsteps, paper, box, rope, rain, thunder, clock,
impacts, risers, whooshes, stingers). Music is side-chain ducked by the VO.
"""
import os, json, math
import numpy as np
from PIL import Image

SR = 48000
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
rng_global = np.random.default_rng(7)

# ---------------------------------------------------------------- helpers
def T(dur):
    return int(round(dur * SR))

def tt(dur):
    return np.arange(T(dur), dtype=np.float32) / SR

def noise(dur, seed=None):
    r = np.random.default_rng(seed if seed is not None else rng_global.integers(1 << 30))
    return r.standard_normal(T(dur)).astype(np.float32)

def fade_edges(x, a=0.005, r=0.01):
    n = len(x)
    na, nr = max(1, int(a * SR)), max(1, int(r * SR))
    x[:na] *= np.linspace(0, 1, na) ** 1.5
    x[-nr:] *= np.linspace(1, 0, nr) ** 1.5
    return x

def onepole_lp(x, fc, sr=SR):
    a = math.exp(-2 * math.pi * fc / sr)
    y = np.empty_like(x)
    acc = 0.0
    b = 1 - a
    for i in range(len(x)):
        acc = b * x[i] + a * acc
        y[i] = acc
    return y

def lp_fast(x, fc, order=2):
    """FFT brickwall-ish lowpass (fast, no phase worries for our purposes)"""
    n = len(x)
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(n, 1 / SR)
    m = 1 / (1 + (f / fc) ** (2 * order))
    return np.fft.irfft(X * m, n).astype(np.float32)

def hp_fast(x, fc, order=2):
    n = len(x)
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(n, 1 / SR)
    m = 1 - 1 / (1 + (f / fc) ** (2 * order))
    return np.fft.irfft(X * m, n).astype(np.float32)

def bp_fast(x, lo, hi, order=2):
    return hp_fast(lp_fast(x, hi, order), lo, order)

def ad(n, a, d, s, r, peak=1.0, sus=0.7):
    """envelope over n samples, times in seconds"""
    a, d, r = max(1, T(a)), max(1, T(d)), max(1, T(r))
    s_n = max(0, n - a - d - r)
    env = np.concatenate([
        np.linspace(0, 1, a) ** 1.2,
        np.linspace(1, sus, d) ** 0.8,
        np.full(s_n, sus),
        np.linspace(sus, 0, r) ** 1.2,
    ])
    env = env[:n] if len(env) >= n else np.pad(env, (0, n - len(env)))
    return env.astype(np.float32) * peak

def stereo(x, pan=0.0, width=0.0, seed=None):
    """mono -> 2ch with constant-power pan; jitter adds a decorrelated tail"""
    pan = np.clip(pan, -1, 1)
    gl = math.cos((pan + 1) * math.pi / 4)
    gr = math.sin((pan + 1) * math.pi / 4)
    L = x * gl
    R = x * gr
    if width:
        d = int(0.004 * SR)
        R = R.copy()
        R[d:] += x[:-d] * width * gr
    return np.stack([L, R], 1).astype(np.float32)

def place(bus, sig, t, gain=1.0, pan=0.0, width=0.0):
    s = stereo(sig * gain, pan, width) if sig.ndim == 1 else sig * gain
    i = T(t)
    if i >= len(bus):
        return
    n = min(len(s), len(bus) - i)
    bus[i:i + n] += s[:n]

# ---------------------------------------------------------------- instruments
def pad(freqs, dur, amp=1.0, attack=2.4, release=3.0, cut=850, detune=0.0035, seed=1):
    n = T(dur)
    out = np.zeros((n, 2), np.float32)
    t = tt(dur)
    r = np.random.default_rng(seed)
    for k, f in enumerate(freqs):
        for j, dt in enumerate((-detune, 0.0, detune)):
            ph0 = r.random() * math.tau
            vib = 1 + 0.0018 * np.sin(2 * math.pi * (0.13 + 0.07 * j) * t + ph0)
            x = np.zeros(n, np.float32)
            for h in range(1, 9):
                x += (1.0 / h ** 1.35) * np.sin(2 * math.pi * f * h * dt * 1.0 * 0 + 2 * math.pi * f * h * vib * t)
            x = lp_fast(x, cut * (1 + 0.1 * k), 2)
            pan = -0.55 + 0.55 * (k / max(1, len(freqs) - 1)) + (j - 1) * 0.18
            env = ad(n, attack, 0.6, 1.0, release, 1.0, 1.0)
            out += stereo(x * env, np.clip(pan, -1, 1)) * amp / (len(freqs) * 3)
    return out

def drone(f, dur, amp=1.0, cut=400, seed=3):
    n = T(dur)
    t = tt(dur)
    x = np.sin(2 * math.pi * f * t) * 0.9 + np.sin(2 * math.pi * f * 1.5 * t) * 0.25
    x += lp_fast(noise(dur, seed), cut) * 0.18
    mod = 0.75 + 0.25 * np.sin(2 * math.pi * 0.07 * t)
    env = ad(n, 1.8, 0.5, 1.0, 2.6)
    return stereo(x * env * mod, 0.0, 0.3) * amp

def piano(f, dur, amp=1.0):
    n = T(dur)
    t = tt(dur)
    mod = 1.2 * np.exp(-2.2 * t) * np.sin(2 * math.pi * f * 2.01 * t)
    x = np.sin(2 * math.pi * f * t + mod) * 0.8 + np.sin(2 * math.pi * f * 3 * t) * 0.12
    env = np.exp(-1.9 * t) * (1 - np.exp(-90 * t))
    x = lp_fast(x * env, 3200)
    return stereo(x * amp, 0.0, 0.15)

def cello(f, dur, amp=1.0):
    n = T(dur); t = tt(dur)
    vib = 1 + 0.006 * np.sin(2 * math.pi * 5.1 * t)
    x = np.zeros(n, np.float32)
    for h in range(1, 10):
        x += (1 / h ** 1.25) * np.sin(2 * math.pi * f * h * vib * t)
    x = lp_fast(x, 1500)
    env = ad(n, 0.35, 0.3, 0.85, 0.8)
    return stereo(x * env * amp, 0.12, 0.25)

def taiko(amp=1.0, seed=11):
    dur = 0.85
    t = tt(dur)
    f = 95 * np.exp(-6 * t) + 42
    x = np.sin(2 * math.pi * np.cumsum(f) / SR) * np.exp(-5.5 * t)
    x += lp_fast(noise(dur, seed), 900) * np.exp(-30 * t) * 0.5
    return stereo(x * amp, 0.0, 0.2)

def impact(amp=1.0, seed=21):
    dur = 2.4
    t = tt(dur)
    f = 62 * np.exp(-2.4 * t) + 26
    sub = np.sin(2 * math.pi * np.cumsum(f) / SR) * np.exp(-2.2 * t)
    hit = lp_fast(noise(0.12, seed), 2600) * np.exp(-28 * tt(0.12))
    body = np.zeros_like(sub)
    body[:len(hit)] += hit * 0.55
    x = sub * 1.0 + body
    x = np.tanh(x * 1.6) * 0.85
    return stereo(x * amp, 0.0, 0.35)

def riser(dur=2.6, amp=1.0, seed=31):
    t = tt(dur)
    nz = noise(dur, seed)
    sweep = np.zeros_like(nz)
    seg = int(len(nz) / 6)
    for i in range(6):
        a, b = i * seg, min(len(nz), (i + 1) * seg)
        sweep[a:b] = bp_fast(nz[a:b], 300 + i * 260, 900 + i * 700)
    env = (t / dur) ** 2.2
    tone = np.sin(2 * math.pi * np.cumsum(180 * np.exp(t / dur * 2.2)) / SR) * 0.12
    x = (sweep * 0.9 + tone) * env
    return stereo(x * amp, 0.0, 0.5)

def whoosh(dur=0.9, amp=1.0, rev=False, seed=41):
    nz = noise(dur, seed)
    t = tt(dur)
    x = np.zeros_like(nz)
    for i in range(5):
        a = i * len(nz) // 5
        b = min(len(nz), (i + 1) * len(nz) // 5)
        fc = 500 * (2.0 ** i)
        x[a:b] = bp_fast(nz[a:b], fc * 0.6, fc * 1.8)
    env = np.sin(np.pi * t / dur) ** 1.5
    x *= env
    if rev:
        x = x[::-1].copy()
    return stereo(x * amp, 0.0, 0.7)

def wind(dur, amp=1.0, seed=51, cut=700):
    nz = noise(dur, seed)
    x = lp_fast(nz, cut)
    t = tt(dur)
    g = 0.55 + 0.45 * np.sin(2 * math.pi * 0.09 * t + 1.1) * np.sin(2 * math.pi * 0.023 * t + 0.4)
    g += 0.18 * np.sin(2 * math.pi * 0.31 * t + 2.0)
    x = x * np.clip(g, 0.05, 1.2)
    return stereo(x * amp, 0.0, 0.6)

def ocean(dur, amp=1.0, seed=61):
    nz = noise(dur, seed)
    x = lp_fast(nz, 520)
    t = tt(dur)
    swell = 0.5 + 0.5 * np.sin(2 * math.pi * 0.115 * t + 0.3) ** 2
    wash = hp_fast(noise(dur, seed + 1), 1800) * 0.12 * swell
    x = x * (0.55 + 0.6 * swell) + wash
    return stereo(x * amp, 0.0, 0.75)

def rain(dur, amp=1.0, seed=71):
    x = hp_fast(noise(dur, seed), 900) * 0.5 + lp_fast(noise(dur, seed + 2), 3000) * 0.3
    return stereo(x * amp, 0.0, 0.8)

def thunder(amp=1.0, seed=81, dist=1.0):
    dur = 3.4
    nz = noise(dur, seed)
    x = lp_fast(nz, 180) * np.exp(-1.1 * tt(dur))
    crack = lp_fast(noise(0.25, seed + 3), 2200) * np.exp(-12 * tt(0.25))
    out = np.zeros(T(dur), np.float32)
    out += x
    out[:len(crack)] += crack * 0.35 * (1 - dist * 0.5)
    return stereo(out * amp, 0.1, 0.6)

def footstep(surface="wood", amp=1.0, seed=91):
    if surface == "wood":
        dur = 0.22
        t = tt(dur)
        body = np.sin(2 * math.pi * 78 * t) * np.exp(-22 * t) * 0.7
        x = body + bp_fast(noise(dur, seed), 250, 1600) * np.exp(-40 * t) * 0.6
        return stereo(x * amp, 0.0, 0.1)
    if surface == "sand":
        dur = 0.30
        x = bp_fast(noise(dur, seed), 700, 4200) * np.exp(-18 * tt(dur))
        return stereo(x * amp, 0.0, 0.2)
    dur = 0.26
    x = bp_fast(noise(dur, seed), 300, 1600) * np.exp(-24 * tt(dur))
    return stereo(x * amp, 0.0, 0.15)

def paper(amp=1.0, seed=101):
    dur = 0.55
    t = tt(dur)
    nz = noise(dur, seed)
    mod = (0.4 + 0.6 * np.abs(np.sin(2 * math.pi * 11 * t))) * np.exp(-6 * t)
    x = bp_fast(nz, 1800, 8000) * mod
    return stereo(x * amp, -0.2, 0.3)

def box_close(amp=1.0, seed=111):
    dur = 0.6
    t = tt(dur)
    knock = np.sin(2 * math.pi * 120 * t) * np.exp(-38 * t)
    cr = bp_fast(noise(dur, seed), 1500, 6000) * np.exp(-55 * t) * 0.5
    x = knock + cr
    return stereo(x * amp, 0.1, 0.2)

def rope(amp=1.0, seed=121):
    dur = 1.4
    t = tt(dur)
    nz = noise(dur, seed)
    mod = 0.35 + 0.65 * np.abs(np.sin(2 * math.pi * 7.5 * t + np.sin(2 * math.pi * 0.7 * t) * 2))
    x = bp_fast(nz, 400, 2400) * mod * np.exp(-1.2 * t)
    return stereo(x * amp, 0.25, 0.3)

def creak(amp=1.0, seed=131, dur=1.5, f0=120):
    t = tt(dur)
    f = f0 * (1 - 0.25 * t / dur) * (1 + 0.02 * np.sin(2 * math.pi * 4 * t))
    x = np.sin(2 * math.pi * np.cumsum(f) / SR) * 0.5
    x += bp_fast(noise(dur, seed), 300, 1800) * 0.5
    env = np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.7
    return stereo(x * env * amp, -0.1, 0.2)

def clock(amp=1.0, n=1, rate=0.5, seed=141):
    dur = rate * n + 0.2
    out = np.zeros(T(dur), np.float32)
    for i in range(n):
        tick = bp_fast(noise(0.05, seed + i), 1800, 5200) * np.exp(-60 * tt(0.05))
        out[T(i * rate):T(i * rate) + len(tick)] += tick * 0.8
        tock = np.sin(2 * math.pi * 1400 * tt(0.04)) * np.exp(-70 * tt(0.04)) * 0.2
        out[T(i * rate + 0.01):T(i * rate + 0.01) + len(tock)] += tock
    return stereo(out * amp, 0.15, 0.1)

def bird(amp=1.0, seed=151):
    dur = 0.5
    t = tt(dur)
    f = 2400 + 1500 * np.sin(2 * math.pi * 9 * t) * np.exp(-2 * t)
    x = np.sin(2 * math.pi * np.cumsum(f) / SR) * np.exp(-5 * t)
    x += np.sin(2 * math.pi * np.cumsum(f * 0.5) / SR) * np.exp(-9 * t) * 0.5
    return stereo(x * amp * 0.5, 0.6, 0.4)

def stinger(amp=1.0, seed=161):
    dur = 1.6
    t = tt(dur)
    x = np.zeros(T(dur), np.float32)
    for f in (1174.7, 1244.5, 1661.2):
        x += np.sin(2 * math.pi * f * t) * (0.6 + 0.4 * np.sin(2 * math.pi * 7 * t))
    x = x * np.exp(-2.6 * t)
    x += lp_fast(noise(dur, seed), 500) * np.exp(-9 * t) * 0.4
    return stereo(x * amp * 0.35, 0.0, 0.5)

def reveal(amp=1.0):
    dur = 3.0
    t = tt(dur)
    tone = np.sin(2 * math.pi * 55 * t) * np.exp(-0.8 * t) * 0.8
    shimmer = sum(np.sin(2 * math.pi * f * t) * np.exp(-1.4 * t) for f in (880, 1320, 1760)) * 0.06
    return stereo(tone + shimmer, 0.0, 0.4) * amp

def bell(f, amp=1.0, dur=3.4):
    n = T(dur); t = tt(dur)
    x = np.zeros(n, np.float32)
    for k, a in ((1, 1.0), (2.01, 0.4), (2.98, 0.18), (4.1, 0.08)):
        x += a * np.sin(2 * math.pi * f * k * t) * np.exp(-(1.1 + 0.5 * k) * t)
    return stereo(x * amp, 0.0, 0.3)

# ---------------------------------------------------------------- reverb
def reverb_ir(dur=2.2, seed=201, damp=3000):
    n = T(dur)
    t = tt(dur)
    ir = noise(dur, seed) * np.exp(-3.0 * t)
    ir = lp_fast(ir, damp)
    ir[:T(0.012)] *= np.linspace(0, 1, T(0.012))
    return ir / (np.abs(ir).sum() ** 0.5 + 1e-9)

def convolve2(x, ir):
    n = len(x) + len(ir) - 1
    nfft = 1 << (n - 1).bit_length()
    out = np.zeros((len(x), 2), np.float32)
    for c in range(2):
        X = np.fft.rfft(x[:, c], nfft)
        I = np.fft.rfft(ir, nfft)
        out[:, c] = np.fft.irfft(X * I, nfft)[:len(x)]
    return out
