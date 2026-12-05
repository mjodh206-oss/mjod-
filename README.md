# وراء الحكاية — «عاد بعد 3 سنوات… فوجد مستعمرة كاملة اختفت!»

فيلم قصصي وثائقي عمودي (9:16) عن لغز مستعمرة رونوك المفقودة (1590).

## الملف النهائي
`output/وراء_الحكاية_رونوك_9x16.mp4`
- 1080×1920 (9:16) — H.264 + AAC، 30 إطار/ثانية
- المدة: 60.96 ثانية
- تعليق صوتي عربي فصيح + تصميم صوتي وموسيقى تصويرية (كلها مُركّبة داخل المشروع، بلا حقوق خارجية)

## كيف أُنتج
| الطبقة | الأداة |
|---|---|
| اللوحات البصرية | صور سينمائية مُولّدة (10 لوحات) في `assets/plates` |
| الحركة | كاميرا 2.5D (دولي/تراكينغ/رفع)، ضباب حجمي متحرك، غبار، أوراق أمامية، اهتزاز كاميرا، انتقالات مبنية على العنصر |
| المونتاج | `film/edl.py` — توقيتات مشتقة من قياس التعليق الصوتي الفعلي |
| النصوص العربية | `film/titles.py` — Amiri Bold + Cinzel، تشكيل عربي كامل عبر arabic-reshaper + bidi |
| النحت على الخشب | `carve_into()` في `film/render.py` — حروف محفورة داخل نسيج الخشب مع حرف مضيء وظل |
| الصوت | `film/audio.py` + `film/score.py` — موجات، رياح، أشرعة، حبال، خطوات، ورق، صندوق، مطر، رعد، ساعة، Impacts، Risers |
| التصدير | `film/build.py` (raw frames → x264) |

## إعادة الإنتاج
```bash
pip install numpy pillow imageio-ffmpeg arabic-reshaper python-bidi
python3 -m film.prep_vo        # ضبط إيقاع التعليق الصوتي على 61 ثانية
python3 -m film.score          # ميكس الصوت → audio/master.wav
python3 -m film.build          # تصدير الفيديو → output/
python3 -m film.qc output/...  # فحص المواصفات والجهارة
```

## ملاحظة صريحة
الشخصيات ليست رسومًا ثلاثية الأبعاد متحركة بالمعنى الذي طلبته (تحريك وجه وعينين وأصابع)؛
هذا غير متاح في بيئة العمل الحالية. ما تم تنفيذه: لوحات سينمائية واقعية + حركة كاميرا 2.5D
+ طبقات جوّية حقيقية الحركة + نحت الخشب والخريطة كعناصر رسومية متحركة داخل المشهد.

## 3D character pipeline (headless Blender)

Bpy 4.5.17 runs in this container via stub X11/GL libraries:

```bash
python3 work/mkstubs.py && python3 work/fixstubs.py      # rebuild stubs (only if needed)
LD_LIBRARY_PATH=$PWD/work/xstubs python3 cg/build_char.py   # rig + skin -> work/char_base.blend
LD_LIBRARY_PATH=$PWD/work/xstubs python3 cg/shot.py -- 60 540 960 20   # walk cycle, RGBA PNGs
python3 cg/make_test_clip.py                             # -> output/cg_character_test.mp4
```

`film/render.py::add_cg_figures()` composites those Cycles frames (rigged body,
51 bones, three-phalange fingers, cloth-simulated coat) into the forest shot where the
narration raises the "they moved to Croatoan" hypothesis.
