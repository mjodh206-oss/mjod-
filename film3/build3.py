"""Render the Franklin film in resumable chunks, concat, mux the mastered audio."""
import os, sys, math, subprocess, time
import multiprocessing as mp
import imageio_ffmpeg

from . import render3 as R

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TMP = "/tmp/franklin_frames"
OUT = os.path.join(ROOT, "output")
FF = imageio_ffmpeg.get_ffmpeg_exe()
CHUNK = 320
ENC = ["-c:v", "libx264", "-preset", "slow", "-crf", "19", "-pix_fmt", "yuv420p", "-g", "60"]


def work(i):
    t = i / R.FPS
    p = os.path.join(TMP, f"f{i:05d}.png")
    if os.path.exists(p):
        return i
    from PIL import Image
    Image.fromarray(R.frame(t).astype("uint8")).save(p)
    return i


def main():
    os.makedirs(TMP, exist_ok=True)
    os.makedirs(OUT, exist_ok=True)
    NF = R.NW()
    nch = math.ceil(NF / CHUNK)
    only = [int(a) for a in sys.argv[1:]] or list(range(nch))
    with mp.Pool(2, initializer=R.init_worker) as pool:
        for c in only:
            a, b = c * CHUNK, min(NF, (c + 1) * CHUNK)
            path = os.path.join(TMP, f"chunk_{c:02d}.mp4")
            if os.path.exists(path) and os.path.getsize(path) > 10000:
                print(f"chunk {c} cached", flush=True)
                continue
            t0 = time.time()
            for s0 in range(a, b, 40):
                pool.map(work, range(s0, min(b, s0 + 40)))
                done = min(b, s0 + 40) - a
                print(f"chunk {c} frame {done}/{b-a}  {time.time()-t0:6.1f}s", flush=True)
            lst = os.path.join(TMP, f"l{c}.txt")
            with open(lst, "w") as f:
                for i in range(a, b):
                    f.write(f"file '{os.path.join(TMP, f'f{i:05d}.png')}'\n")
                    f.write(f"duration {1/R.FPS:.6f}\n")
            subprocess.run([FF, "-y", "-hide_banner", "-loglevel", "error", "-f", "concat", "-safe", "0",
                            "-r", str(R.FPS), "-i", lst, *ENC, path], check=True)
            print(f"chunk {c} done {os.path.getsize(path)/1e6:.1f} MB", flush=True)
            for i in range(a, b):
                try:
                    os.remove(os.path.join(TMP, f"f{i:05d}.png"))
                except OSError:
                    pass
    missing = [c for c in range(nch) if not os.path.exists(os.path.join(TMP, f"chunk_{c:02d}.mp4"))]
    if missing:
        print("chunks still missing:", missing, flush=True)
        return
    lst = os.path.join(TMP, "list.txt")
    with open(lst, "w") as f:
        for c in range(nch):
            f.write(f"file '{os.path.join(TMP, f'chunk_{c:02d}.mp4')}'\n")
    video = os.path.join(TMP, "video_all.mp4")
    subprocess.run([FF, "-y", "-hide_banner", "-loglevel", "error", "-f", "concat", "-safe", "0",
                    "-i", lst, "-c", "copy", video], check=True)
    final = os.path.join(OUT, "franklin_9x16.mp4")
    subprocess.run([FF, "-y", "-hide_banner", "-loglevel", "error",
                    "-i", video, "-i", os.path.join(ROOT, "audio", "master3.wav"),
                    "-map", "0:v:0", "-map", "1:a:0", "-c:v", "copy",
                    "-af", "volume=-1.5dB", "-c:a", "aac", "-b:a", "192k", "-ar", "48000",
                    "-movflags", "+faststart", "-shortest", final], check=True)
    print("FINAL:", final, round(os.path.getsize(final) / 1e6, 1), "MB", flush=True)


if __name__ == "__main__":
    main()
