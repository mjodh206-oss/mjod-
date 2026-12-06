"""SRT track carrying the Arabic lines shown on screen (timed to the picture)."""
import os, sys, datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
from film3 import render3 as R


def ts(t):
    ms = int(round(t * 1000))
    h, ms = divmod(ms, 3600000)
    m, ms = divmod(ms, 60000)
    s, ms = divmod(ms, 1000)
    return f"{h:02d}:{m:02d}:{s:02d},{ms:03d}"


def cues():
    out = []
    for spec in R.TEXTS:
        out.append((spec["t0"], min(spec["t1"], R.TOTAL), spec["ar"]))
    out.append((R.LOGO, R.TOTAL - 0.4, "وراء الحكاية\nوراء كل حكاية... سر يستحق الاكتشاف."))
    return out


def main():
    p = os.path.join(ROOT, "output", "franklin_ar.srt")
    with open(p, "w", encoding="utf-8") as f:
        for i, (a, b, txt) in enumerate(cues(), 1):
            f.write(f"{i}\n{ts(a)} --> {ts(b)}\n{txt}\n\n")
    print("srt", p)
    for a, b, txt in cues():
        print(f"{a:6.2f}-{b:6.2f}  {txt.splitlines()[0]}")


if __name__ == "__main__":
    main()
