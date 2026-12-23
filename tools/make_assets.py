#!/usr/bin/env python3
"""Generates CrazyCircle's sound effects (res/raw/*.wav) and the PNG launcher icons for Android 7.x.
The vector logo itself lives in res/drawable/ic_logo.xml; the PNGs here are drawn to match it."""
import math, os, random, struct, wave
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SR = 22050


def write(name, samples):
    os.makedirs(os.path.join(RES, "raw"), exist_ok=True)
    peak = max(1e-6, max(abs(s) for s in samples))
    with wave.open(os.path.join(RES, "raw", name + ".wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s / peak * 0.8)) * 32767)) for s in samples))


def tone(freqs, dur, decay=8.0, attack=0.004):
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = min(1.0, t / attack) * math.exp(-decay * t)
        out.append(env * sum(a * math.sin(2 * math.pi * f * t) for f, a in freqs))
    return out


def sounds():
    write("tick", tone([(1800, 1.0), (3600, 0.3)], 0.03, decay=140))
    n = int(SR * 0.09)
    write("pop", [math.exp(-40 * i / SR) * math.sin(2 * math.pi * (380 + 5200 * i / SR) * i / SR) for i in range(n)])
    write("ding", tone([(880, 1.0), (1320, 0.45), (1760, 0.2)], 0.7, decay=6))
    rnd = random.Random(3)
    n = int(SR * 0.45)
    prev, out = 0.0, []
    for i in range(n):
        t = i / n
        prev = prev * 0.92 + rnd.uniform(-1, 1) * 0.08  # soft low-pass noise
        out.append(prev * math.sin(math.pi * t) ** 1.5)
    write("whoosh", out)
    beep = tone([(523, 1.0), (1046, 0.25)], 0.16, decay=10)
    write("buzz", beep + [0.0] * int(SR * 0.06) + tone([(392, 1.0), (784, 0.25)], 0.28, decay=7))
    fan = []
    for f in (523.25, 659.25, 783.99, 1046.5):
        fan += tone([(f, 1.0), (f * 2, 0.3)], 0.14 if f < 1000 else 0.5, decay=9 if f < 1000 else 4)
    write("fanfare", fan)


CORAL, PEACH, FACE, INK, ORCHID, ORCHID_DK, BG = (224, 96, 110), (245, 166, 128), (244, 200, 79), (26, 24, 30), (176, 79, 214), (91, 35, 120), (30, 27, 34)


def draw_logo(size, round_bg):
    s = 4
    S = size * s
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if round_bg:
        d.ellipse([0, 0, S - 1, S - 1], fill=BG)
    else:
        d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.22), fill=BG)
    k = S / 108.0  # same 108-unit grid as the adaptive icon, scaled so the art fills the legacy icon
    k *= 1.35
    ox = S / 2 - 54 * k
    oy = S / 2 - 54 * k

    def P(x, y):
        return (ox + x * k, oy + y * k)

    cx, cy, r = 52, 54, 26
    ro = r + 6  # PIL draws the width inwards from the box, so the band is 20..32 around the centre line 26
    d.arc([*P(cx - ro, cy - ro), *P(cx + ro, cy + ro)], start=50, end=310, fill=CORAL, width=int(12 * k))
    for a in (50, 310):  # round caps
        x, y = P(cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))
        d.ellipse([x - 6 * k, y - 6 * k, x + 6 * k, y + 6 * k], fill=CORAL)
    r2 = 30.5
    d.arc([*P(cx - r2, cy - r2), *P(cx + r2, cy + r2)], start=140, end=235, fill=PEACH, width=int(3 * k))
    d.ellipse([*P(37, 39), *P(67, 69)], fill=FACE, outline=INK, width=max(1, int(2 * k)))
    d.ellipse([*P(44.9, 47.6), *P(48.1, 52.4)], fill=INK)
    d.line([P(54.5, 50.5), P(57.5, 48.6), P(60.5, 50.5)], fill=INK, width=max(1, int(2 * k)), joint="curve")
    pts = [P(44 + i * 17 / 20, 57 + 8 * math.sin(math.pi * i / 20) - (i / 20) * 1) for i in range(21)]
    d.line(pts, fill=INK, width=max(1, int(2.2 * k)), joint="curve")
    star = []
    for i in range(8):
        ang = math.pi / 2 * (i // 2) - math.pi / 2 + (math.pi / 4 if i % 2 else 0)
        rad = 9 if i % 2 == 0 else 2.6
        star.append(P(80 + rad * math.cos(ang), 42 + rad * math.sin(ang)))
    d.polygon(star, fill=ORCHID, outline=ORCHID_DK)
    return img.resize((size, size), Image.LANCZOS)


LOGO = os.path.join(ROOT, "docs", "brand", "crazycircle-logo.png")  # the user's artwork (Dec 2026)


def logo_icon(size, round_bg):
    """Legacy launcher icons and the store icon come straight from the supplied artwork."""
    src = Image.open(LOGO).convert("RGBA")
    w, h = src.size
    side = min(w, h)
    src = src.crop(((w - side) // 2, (h - side) // 2, (w + side) // 2, (h + side) // 2))
    S = size * 4
    big = src.resize((S, S), Image.LANCZOS)
    mask = Image.new("L", (S, S), 0)
    md = ImageDraw.Draw(mask)
    if round_bg:
        md.ellipse([0, 0, S - 1, S - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.22), fill=255)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(big, (0, 0), mask)
    return out.resize((size, size), Image.LANCZOS)


def icons():
    for dens, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        d = os.path.join(RES, f"mipmap-{dens}")
        os.makedirs(d, exist_ok=True)
        logo_icon(px, False).save(os.path.join(d, "ic_launcher.png"))
        logo_icon(px, True).save(os.path.join(d, "ic_launcher_round.png"))
    os.makedirs(os.path.join(ROOT, "docs", "store"), exist_ok=True)
    Image.open(LOGO).convert("RGB").crop((0, 1, 722, 723)).resize((512, 512), Image.LANCZOS).save(
        os.path.join(ROOT, "docs", "store", "play-icon-512.png"))


if __name__ == "__main__":
    if "--icons" not in os.sys.argv:
        sounds()
    icons()
    print("sounds and icons written")
