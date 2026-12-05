"""Character test clip: the Cycles-rendered RGBA walk cycle played against a neutral
studio backdrop, so the rig/cloth animation can be inspected without the film's fog.

    python3 cg/make_test_clip.py      -> output/cg_character_test.mp4
"""
import os, subprocess, numpy as np
import imageio_ffmpeg

FF = imageio_ffmpeg.get_ffmpeg_exe()
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "work", "cg_frames")
TMP = "/tmp/cgtest"
W, H, FPS = 1080, 1920, 30
N = 90            # 3 s of walking, no loop seam
FIG_H = 1020      # px
FLOOR = 0.845     # feet line


def backdrop():
    y = np.linspace(0, 1, H)[:, None]
    top = np.array([152, 162, 168], np.float32)
    bot = np.array([86, 96, 102], np.float32)
    g = top[None, :] * (1 - y) + bot[None, :] * y
    arr = np.repeat(g[:, None, :], W, axis=1)
    # soft radial falloff
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    r = np.sqrt(((xx - W * 0.5) / W) ** 2 + ((yy - H * 0.42) / H) ** 2)
    arr *= (1.0 - 0.22 * np.clip(r * 1.7, 0, 1))[:, :, None]
    # floor band
    fl = (yy / H > FLOOR).astype(np.float32)
    fl = np.asarray(Image.fromarray((fl * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(28)), np.float32) / 255.0
    arr = arr * (1 - 0.16 * fl[:, :, None])
    return arr


def main():
    files = sorted(f for f in os.listdir(SRC) if f.endswith(".png"))
    frames = []
    for f in files:
        im = Image.open(os.path.join(SRC, f)).convert("RGBA")
        frames.append(np.asarray(im, np.float32) / 255.0)
    a0 = frames[0]
    rows = np.where(a0[:, :, 3].max(axis=1) > 0.02)[0]
    top, bot = rows[0], rows[-1]
    sc = FIG_H / (bot - top)
    w2, h2 = int(a0.shape[1] * sc), int(a0.shape[0] * sc)

    bg = backdrop()
    os.makedirs(TMP, exist_ok=True)
    feet_y = int(FLOOR * H)
    for i in range(N):
        arr = bg.copy()
        sp = frames[(i * 2) % len(frames)]           # 30 fps playback of a 60-frame cycle
        im = Image.fromarray((sp * 255).astype(np.uint8), "RGBA").resize((w2, h2), Image.LANCZOS)
        a = np.asarray(im, np.float32) / 255.0
        t = i / (N - 1)
        cx = int((0.33 + 0.34 * t) * W)
        x0 = cx - w2 // 2
        y0 = feet_y - int(bot * sc)
        # contact shadow
        sh = Image.new("L", (W, H), 0)
        d = ImageDraw.Draw(sh)
        d.ellipse([cx - w2 * 0.115, feet_y - 20, cx + w2 * 0.115, feet_y + 20], fill=200)
        sh = sh.filter(ImageFilter.GaussianBlur(16))
        m = np.asarray(sh, np.float32)[:, :, None] / 255.0
        arr = arr * (1 - m) + np.array([40, 46, 50], np.float32) * m
        # blit figure
        sx0, sy0 = max(0, x0), max(0, y0)
        sx1, sy1 = min(W, x0 + w2), min(H, y0 + h2)
        dx0, dy0 = sx0 - x0, sy0 - y0
        mm = a[dy0:dy0 + (sy1 - sy0), dx0:dx0 + (sx1 - sx0), 3][:, :, None]
        cc = a[dy0:dy0 + (sy1 - sy0), dx0:dx0 + (sx1 - sx0), :3]
        cc = cc * 0.9 + np.array([0.05, 0.055, 0.06], np.float32)   # lift out of pure black
        arr[sy0:sy1, sx0:sx1] = arr[sy0:sy1, sx0:sx1] * (1 - mm) + cc * mm
        Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8)).save(os.path.join(TMP, f"t_{i:04d}.png"))

    out = os.path.join(ROOT, "output", "cg_character_test.mp4")
    subprocess.run([FF, "-y", "-loglevel", "error", "-framerate", str(FPS),
                    "-i", os.path.join(TMP, "t_%04d.png"), "-c:v", "libx264",
                    "-preset", "medium", "-crf", "20", "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart", out], check=True)
    print("wrote", out, os.path.getsize(out) / 1e6, "MB")


main()
