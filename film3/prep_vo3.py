"""Prepare the Petrov narration: trim, tighten pauses, time-compress to the target,
and export per-scene segments plus a timing table.

    python3 -m film2.prep_vo2
"""
import os, json, subprocess
import numpy as np
import imageio_ffmpeg

FF = imageio_ffmpeg.get_ffmpeg_exe()
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SR = 48000
VO = os.path.join(ROOT, "audio")
OUT = os.path.join(VO, "vo3_edit")
NSEG = 8
TOTAL_TARGET = 70.4
TAIL = 6.0          # logo hold at the end
GAPS = {1: 0.45, 2: 0.50, 3: 0.50, 4: 0.60, 5: 0.55, 6: 0.55, 7: 0.70, 8: 0.0}


def wav_read(path):
    out = subprocess.run([FF, "-v", "error", "-i", path, "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(out, np.float32).copy()


def wav_write(path, x, sr=SR):
    x = np.clip(x, -1, 1).astype(np.float32)
    subprocess.run([FF, "-v", "error", "-y", "-f", "f32le", "-ac", "1", "-ar", str(sr),
                    "-i", "-", path], input=x.tobytes(), check=True)


def silence_runs(x, thr=0.008, min_len=0.16):
    win = 480
    n = len(x) // win
    e = np.abs(x[:n * win]).reshape(n, win).max(axis=1)
    quiet = e < thr
    runs, i = [], 0
    while i < len(quiet):
        if quiet[i]:
            j = i
            while j < len(quiet) and quiet[j]:
                j += 1
            if (j - i) * win / SR >= min_len:
                runs.append((i * win, j * win))
            i = j
        else:
            i += 1
    return runs


def trim(x, thr=0.008, pad=0.04):
    runs = silence_runs(x, thr)
    s, e = 0, len(x)
    for (a, b) in runs:
        if a <= SR * 0.03:
            s = max(s, b)
        if b >= len(x) - SR * 0.03:
            e = min(e, a)
    return x[max(0, s - int(pad * SR)):min(len(x), e + int(pad * SR))]


def tighten(x, keep=0.16, thr=0.008):
    pieces, pos = [], 0
    for (a, b) in silence_runs(x, thr, min_len=keep + 0.05):
        pieces.append(x[pos:a + int(keep * 0.45 * SR)])
        pos = b - int(keep * 0.35 * SR)
    pieces.append(x[pos:])
    y = np.concatenate(pieces)
    return y


def atempo(x, k):
    """resample-based speed change (pitch preserved by ffmpeg atempo on a temp file)"""
    p_in, p_out = "/tmp/_vo_in.wav", "/tmp/_vo_out.wav"
    wav_write(p_in, x)
    subprocess.run([FF, "-v", "error", "-y", "-i", p_in, "-filter:a", f"atempo={k:.6f}",
                    "-ar", str(SR), p_out], check=True)
    return wav_read(p_out)


def main():
    os.makedirs(OUT, exist_ok=True)
    raw = []
    for i in range(1, NSEG + 1):
        x = wav_read(os.path.join(VO, f"vo3_{i:02d}.mp3"))
        x = tighten(trim(x))
        raw.append(x)
    total_raw = sum(len(x) / SR for x in raw)
    gaps = sum(GAPS[i] for i in range(1, NSEG + 1) if i < NSEG)
    k = total_raw / max(1.0, TOTAL_TARGET - TAIL - gaps)
    k = min(1.45, max(1.0, k))
    print(f"raw speech {total_raw:.2f}s  gaps {gaps:.2f}s  -> tempo {k:.3f}x")

    segs, t = [], 0.0
    for i, x in enumerate(raw, start=1):
        y = atempo(x, k)
        name = f"s{i:02d}"
        wav_write(os.path.join(OUT, name + ".wav"), y)
        d = len(y) / SR
        segs.append(dict(name=name, start=round(t, 3), dur=round(d, 3), end=round(t + d, 3)))
        t += d + GAPS[i]
    total = round(t - GAPS[NSEG] + TAIL, 3)
    json.dump(dict(segments=segs, tempo=k, total=total, tail=TAIL),
              open(os.path.join(VO, "vo3_timing.json"), "w"), ensure_ascii=False, indent=1)
    for s in segs:
        print(f"  {s['name']}  {s['start']:6.2f} -> {s['end']:6.2f}  ({s['dur']:.2f}s)")
    print("TOTAL", total)


if __name__ == "__main__":
    main()
