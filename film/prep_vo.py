"""Narration prep: trim, tighten internal pauses, and time-compress the VO so the
edit lands inside the 58-62 s target without changing a single word."""
import os, json, subprocess, re
import numpy as np
import imageio_ffmpeg

FF = imageio_ffmpeg.get_ffmpeg_exe()
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SR = 48000

def wav_read(path):
    out = subprocess.run([FF, "-v", "error", "-i", path, "-f", "f32le", "-ac", "1", "-ar", str(SR), "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(out, np.float32).copy()

def wav_write(path, x, sr=SR):
    x = np.clip(x, -1, 1).astype(np.float32)
    subprocess.run([FF, "-v", "error", "-y", "-f", "f32le", "-ac", "1", "-ar", str(sr),
                    "-i", "-", path], input=x.tobytes(), check=True)

def env(x, win=480):
    n = len(x) // win
    e = np.abs(x[:n * win]).reshape(n, win).max(axis=1)
    return e, win

def silence_runs(x, thr=0.008, min_len=0.18):
    e, win = env(x)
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

def trim(x, thr=0.008, pad=0.05):
    runs = silence_runs(x, thr)
    s, e = 0, len(x)
    for (a, b) in runs:
        if a <= SR * 0.02:
            s = max(s, b)
        if b >= len(x) - SR * 0.02:
            e = min(e, a)
    return x[max(0, s - int(pad * SR)):min(len(x), e + int(pad * SR))]

def tighten(x, keep=0.20, thr=0.008):
    """compress internal pauses longer than `keep` seconds"""
    pieces, pos = [], 0
    for (a, b) in silence_runs(x, thr, min_len=keep + 0.06):
        pieces.append(x[pos:a + int(keep * 0.55 * SR)])
        pos = b - int(keep * 0.45 * SR)
    pieces.append(x[pos:])
    return np.concatenate(pieces)

def atempo(x, f):
    tmp_in = "/tmp/_vo_in.wav"; tmp_out = "/tmp/_vo_out.wav"
    wav_write(tmp_in, x)
    subprocess.run([FF, "-v", "error", "-y", "-i", tmp_in, "-filter:a", f"atempo={f:.5f}",
                    "-ar", str(SR), tmp_out], check=True)
    return wav_read(tmp_out)

def main():
    vo_dir = os.path.join(ROOT, "audio", "vo")
    out_dir = os.path.join(ROOT, "audio", "vo_edit")
    os.makedirs(out_dir, exist_ok=True)
    names = sorted(os.listdir(vo_dir))
    base = []
    for n in names:
        if not n.endswith(".mp3"):
            continue
        x = trim(tighten(trim(wav_read(os.path.join(vo_dir, n)))))
        base.append((n[:-4], x))
    raw_total = sum(len(x) for _, x in base) / SR
    # budget: 61.0 s video minus lead-in, inter-line gaps and the end card hold
    lead, gap, tail = 0.55, 0.26, 1.55
    budget = 61.0 - lead - gap * (len(base) - 1) - tail
    f = raw_total / budget
    print(f"raw narration {raw_total:.2f}s  ->  tempo x{f:.3f}  budget {budget:.2f}s")
    meta = {"factor": round(f, 4), "lead": lead, "gap": gap, "tail": tail, "segments": []}
    t = lead
    for name, x in base:
        y = atempo(x, f)
        # peak-normalise each line to a consistent level
        y = y / (np.abs(y).max() + 1e-9) * 0.86
        wav_write(os.path.join(out_dir, name + ".wav"), y)
        dur = len(y) / SR
        meta["segments"].append({"name": name, "start": round(t, 3), "dur": round(dur, 3)})
        t += dur + gap
    meta["total"] = round(t - gap + tail, 3)
    json.dump(meta, open(os.path.join(ROOT, "audio", "vo_timing.json"), "w"), indent=1)
    print(json.dumps(meta, indent=1))

if __name__ == "__main__":
    main()
