"""Draws Spoonie's swappable 2D face decals (brows + mouth + buck tooth) as transparent PNGs.

Run with any Python that has Pillow: python faces.py OUT_DIR
The decal covers head-local x -0.37..0.41, z 0.08..0.70; eyes stay 3D, so their areas stay empty.
"""
import math
import sys
from PIL import Image, ImageDraw

OUT = sys.argv[1]
W, H = 1024, 814
PX = W / 0.78  # pixels per head unit
INK = (58, 22, 16, 255)
MOUTH = (120, 24, 30, 255)
TONGUE = (235, 110, 120, 255)
TOOTH = (250, 248, 240, 255)
SS = 2  # supersample for smooth edges


def uv(x, z):
    return ((x + 0.37) * PX * SS, (0.70 - z) * PX * SS)


def line(d, pts, width=0.022):
    pts = [uv(*p) for p in pts]
    w = int(width * PX * SS)
    d.line(pts, fill=INK, width=w, joint="curve")
    r = w / 2
    for x, y in (pts[0], pts[-1]):
        d.ellipse((x - r, y - r, x + r, y + r), fill=INK)


def curve(cx, cz, half_w, bend, n=24):
    """Parabola through (cx-half_w, cz) .. (cx+half_w, cz); bend>0 smiles, bend<0 frowns."""
    return [(cx + half_w * t, cz - bend * (1 - t * t)) for t in (i / n * 2 - 1 for i in range(n + 1))]


def brow(d, cx, cz, half_w, tilt, arch=0.0):
    """tilt>0 raises the inner (toward face center) end."""
    inner = 1 if cx < 0.02 else -1
    pts = []
    for i in range(13):
        t = i / 12 * 2 - 1
        x = cx + half_w * t
        z = cz + tilt * t * inner + arch * (1 - t * t)
        pts.append((x, z))
    line(d, pts, 0.03)


def tooth(d, x=0.02, z=0.215, w=0.07, h=0.075):
    x0, y0 = uv(x - w / 2, z)
    x1, y1 = uv(x + w / 2, z - h)
    d.rounded_rectangle((x0, y0, x1, y1), radius=int(0.012 * PX * SS), fill=TOOTH, outline=INK,
                        width=int(0.008 * PX * SS))


def open_mouth(d, cx, cz, rx, rz, tongue=True):
    x0, y0 = uv(cx - rx, cz + rz)
    x1, y1 = uv(cx + rx, cz - rz)
    d.ellipse((x0, y0, x1, y1), fill=MOUTH, outline=INK, width=int(0.012 * PX * SS))
    if tongue:
        tx0, ty0 = uv(cx - rx * 0.6, cz - rz * 0.25)
        tx1, ty1 = uv(cx + rx * 0.6, cz - rz * 0.95)
        d.ellipse((tx0, ty0, tx1, ty1), fill=TONGUE)


def face(name, draw_fn):
    img = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(img))
    img.resize((W, H), Image.LANCZOS).save(f"{OUT}/face_{name}.png")


BL, BR = (-0.17, 0.62), (0.2, 0.565)  # brow centers above the big and small eye


def neutral(d):
    brow(d, *BL, 0.1, 0.0, 0.01)
    brow(d, *BR, 0.07, 0.0, 0.01)
    line(d, curve(0.02, 0.22, 0.12, 0.025))
    tooth(d, z=0.205)


def worried(d):
    brow(d, BL[0], BL[1] + 0.01, 0.1, 0.035)
    brow(d, BR[0], BR[1] + 0.01, 0.07, 0.03)
    line(d, [(0.02 + 0.1 * t, 0.2 + 0.012 * math.sin(t * 9)) for t in (i / 20 * 2 - 1 for i in range(21))])
    tooth(d, z=0.2)


def panic(d):
    brow(d, BL[0], BL[1] + 0.012, 0.1, 0.04, 0.008)
    brow(d, BR[0], BR[1] + 0.03, 0.07, 0.04, 0.01)
    open_mouth(d, 0.02, 0.17, 0.13, 0.085)
    tooth(d, z=0.255, h=0.07)


def relief(d):
    brow(d, BL[0], BL[1] + 0.01, 0.1, -0.005, 0.02)
    brow(d, BR[0], BR[1] + 0.01, 0.07, -0.005, 0.02)
    x0, y0 = uv(-0.12, 0.29)
    x1, y1 = uv(0.16, 0.1)
    d.chord((x0, y0, x1, y1), 0, 180, fill=MOUTH, outline=INK, width=int(0.012 * PX * SS))
    tx0, ty0 = uv(-0.05, 0.16)
    tx1, ty1 = uv(0.09, 0.1)
    d.chord((tx0, ty0, tx1, ty1), 180, 360, fill=TONGUE)
    tooth(d, z=0.2, h=0.065)


def smug(d):
    brow(d, BL[0], BL[1] - 0.02, 0.1, -0.02)
    brow(d, BR[0], BR[1] + 0.05, 0.07, 0.0, 0.03)
    line(d, [(-0.09 + 0.22 * t, 0.2 + 0.07 * t ** 2.2) for t in (i / 20 for i in range(21))])
    tooth(d, x=0.0, z=0.207)


def shock(d):
    brow(d, BL[0], BL[1] + 0.015, 0.09, 0.0, 0.03)
    brow(d, BR[0], BR[1] + 0.06, 0.065, 0.0, 0.03)
    open_mouth(d, 0.02, 0.16, 0.07, 0.085, tongue=False)
    tooth(d, z=0.245, h=0.06)


def deadpan(d):
    brow(d, BL[0], BL[1] - 0.025, 0.1, 0.0)
    brow(d, BR[0], BR[1] - 0.015, 0.07, 0.0)
    line(d, [(-0.1, 0.2), (0.14, 0.2)])
    tooth(d, z=0.2)


def sad(d):
    brow(d, BL[0], BL[1] + 0.005, 0.1, 0.04)
    brow(d, BR[0], BR[1] + 0.005, 0.07, 0.035)
    line(d, curve(0.02, 0.17, 0.12, -0.05))
    tooth(d, z=0.218, h=0.06)


for name, fn in [("neutral", neutral), ("worried", worried), ("panic", panic), ("relief", relief),
                 ("smug", smug), ("shock", shock), ("deadpan", deadpan), ("sad", sad)]:
    face(name, fn)
print("faces written to", OUT)
