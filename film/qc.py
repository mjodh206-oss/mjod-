"""Delivery QC: container/stream facts, loudness, frame sampling, spec checks."""
import os, sys, json, subprocess, re
import numpy as np
import imageio_ffmpeg
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FF = imageio_ffmpeg.get_ffmpeg_exe()


def probe(path):
    out = subprocess.run([FF, "-hide_banner", "-i", path], capture_output=True, text=True).stderr
    info = {}
    m = re.search(r"Duration: (\d+):(\d+):(\d+\.\d+)", out)
    if m:
        info["duration"] = int(m.group(1)) * 3600 + int(m.group(2)) * 60 + float(m.group(3))
    m = re.search(r"Stream #0:0.*Video: (\w+).*?, (\d+)x(\d+)", out)
    if m:
        info["vcodec"], info["width"], info["height"] = m.group(1), int(m.group(2)), int(m.group(3))
    m = re.search(r"(\d+(?:\.\d+)?) fps", out)
    if m:
        info["fps"] = float(m.group(1))
    m = re.search(r"Stream #0:1.*Audio: (\w+).*?(\d+) Hz, (\w+), ([\w.]+)", out)
    if m:
        info["acodec"], info["ar"], info["layout"], info["abitrate"] = m.group(1), int(m.group(2)), m.group(3), m.group(4)
    info["size_mb"] = round(os.path.getsize(path) / 1e6, 2)
    return info


def loudness(path):
    out = subprocess.run([FF, "-hide_banner", "-i", path, "-af", "ebur128=peak=true", "-f", "null", "-"],
                         capture_output=True, text=True).stderr
    summ = out.split("Summary:")[-1]
    res = {}
    for k in ("I:", "LRA:", "Peak:"):
        m = re.search(re.escape(k) + r"\s*(-?\d+(?:\.\d+)?)", summ)
        if m:
            res[k.strip(":")] = float(m.group(1))
    return res


def sample_frames(path, times, outdir):
    os.makedirs(outdir, exist_ok=True)
    paths = []
    for t in times:
        p = os.path.join(outdir, f"qc_{t:05.2f}.jpg")
        subprocess.run([FF, "-v", "error", "-y", "-ss", f"{t:.2f}", "-i", path, "-frames:v", "1", "-q:v", "3", p],
                       check=True)
        paths.append(p)
    return paths


def contact_sheet(paths, outpath, cols=5, tw=270):
    ims = [Image.open(p).convert("RGB") for p in paths]
    th = int(tw * ims[0].height / ims[0].width)
    rows = (len(ims) + cols - 1) // cols
    sheet = Image.new("RGB", (tw * cols, th * rows), (0, 0, 0))
    for i, im in enumerate(ims):
        sheet.paste(im.resize((tw, th)), ((i % cols) * tw, (i // cols) * th))
    sheet.save(outpath)
    return outpath


if __name__ == "__main__":
    path = sys.argv[1]
    print(json.dumps(probe(path), indent=1, ensure_ascii=False))
    print(json.dumps(loudness(path), indent=1))
