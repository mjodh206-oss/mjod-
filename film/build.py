"""Render frames to disk in resumable chunks, concat, then mux the mastered audio.
No shared pipes with the encoder, so memory stays inside the sandbox budget."""
import os, sys, math, time, subprocess
import numpy as np
from multiprocessing import Pool
from PIL import Image
import imageio_ffmpeg

from . import edl
from . import render as R

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FF = imageio_ffmpeg.get_ffmpeg_exe()
OUT = os.path.join(ROOT, "output")
TMP = "/tmp/roanoke_frames"
NF = int(round(edl.TOTAL * edl.FPS))
CHUNK = 320
ENC = ["-c:v", "libx264", "-preset", "medium", "-crf", "26", "-tune", "film",
       "-vf", "hqdn3d=1.0:1.0:5:5", "-pix_fmt", "yuv420p", "-profile:v", "high", "-level", "4.2",
       "-threads", "2", "-x264-params", "threads=2:lookahead-threads=1:rc-lookahead=20:keyint=60:min-keyint=30",
       "-an"]


def work(i):
    p = os.path.join(TMP, f"f{i:05d}.png")
    if not os.path.exists(p):
        Image.fromarray(R.frame(i / edl.FPS)).save(p, compress_level=1)
    return i


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(TMP, exist_ok=True)
    nch = math.ceil(NF / CHUNK)
    t0 = time.time()
    R.init_globals()
    with Pool(2, initializer=R.init_worker) as pool:
        for c in range(nch):
            a, b = c * CHUNK, min(NF, (c + 1) * CHUNK)
            path = os.path.join(TMP, f"chunk_{c:02d}.mp4")
            if os.path.exists(path) and os.path.getsize(path) > 10000:
                print(f"chunk {c} cached", flush=True)
                continue
            batch = 80
            done = 0
            for s0 in range(a, b, batch):
                pool.map(work, range(s0, min(b, s0 + batch)))
                done += min(b, s0 + batch) - s0
                print(f"chunk {c} frame {done}/{b-a}  {time.time()-t0:6.1f}s", flush=True)
            cmd = [FF, "-y", "-hide_banner", "-loglevel", "error", "-framerate", str(edl.FPS),
                   "-start_number", str(a), "-i", os.path.join(TMP, "f%05d.png"),
                   "-frames:v", str(b - a)] + ENC + [path]
            r = subprocess.run(cmd)
            if r.returncode != 0:
                raise RuntimeError(f"ffmpeg failed on chunk {c}")
            print(f"chunk {c} done {os.path.getsize(path)/1e6:.1f} MB", flush=True)
            for i in range(a, b):
                try:
                    os.remove(os.path.join(TMP, f"f{i:05d}.png"))
                except OSError:
                    pass

    lst = os.path.join(TMP, "list.txt")
    with open(lst, "w") as f:
        for c in range(nch):
            f.write(f"file '{os.path.join(TMP, f'chunk_{c:02d}.mp4')}'\n")
    video = os.path.join(TMP, "video_all.mp4")
    subprocess.run([FF, "-y", "-hide_banner", "-loglevel", "error", "-f", "concat", "-safe", "0",
                    "-i", lst, "-c", "copy", video], check=True)
    tmp_final = os.path.join(TMP, "final.mp4")
    subprocess.run([FF, "-y", "-hide_banner", "-loglevel", "error",
                    "-i", video, "-i", os.path.join(ROOT, "audio", "master.wav"),
                    "-map", "0:v:0", "-map", "1:a:0", "-c:v", "copy",
                    "-af", "volume=-1.5dB", "-c:a", "aac", "-b:a", "192k", "-ar", "48000",
                    "-movflags", "+faststart", "-shortest", tmp_final], check=True)
    final = os.path.join(OUT, "roanoke_9x16_final.mp4")
    os.replace(tmp_final, final)
    print("FINAL:", final, round(os.path.getsize(final) / 1e6, 1), "MB", flush=True)


if __name__ == "__main__":
    main()
