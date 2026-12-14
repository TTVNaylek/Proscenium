"""Scene 1: lantern festival on a lake at night. Fireworks, sky lanterns, a paper dragon, swaying strings."""
import math

import numpy as np
from PIL import Image, ImageDraw

from common import *

N = "festival"
HORIZON = 248


def t(name, img):
    return save(img, N, name + ".png")


def moon():
    img = radial(64, (255, 244, 214), 0.25, 255, 0)
    a = np.array(img).astype(float)
    yy, xx = np.mgrid[0:64, 0:64]
    disc = np.hypot(xx - 31.5, yy - 31.5) < 26
    a[..., 3] = disc * 255
    shade = noise2d(np.random.default_rng(3), 64, 64, 16)
    a[..., :3] *= (0.82 + 0.3 * shade)[..., None]
    return rgba(a)


def clouds(seed, color, y, spread, strength, cell):
    rng = np.random.default_rng(seed)
    n = noise2d(rng, W, H, cell, 5)
    n2 = noise2d(rng, W, H, cell * 2, 3)
    yy = np.mgrid[0:H, 0:W][0]
    band = np.clip(1 - np.abs(yy - y - (n2 - 0.5) * 50) / spread, 0, 1)
    a = np.clip((n * 1.7 - 0.62), 0, 1) * band * strength
    a = np.round((a + np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W] * 22) / 22) * 22
    out = np.zeros((H, W, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def firework(color, core, seed, size=144, count=44):
    """A rocket climbs, bursts, falls in glittering trails, then the sky stays empty for a moment."""
    rng = np.random.default_rng(seed)
    angles = np.concatenate([np.linspace(0, 2 * math.pi, 40, endpoint=False), rng.uniform(0, 2 * math.pi, 30)])
    speeds = np.concatenate([np.full(40, 64.0) + rng.uniform(-2, 2, 40), rng.uniform(14, 46, 30)])
    c = size / 2
    frames = []
    for f in range(count):
        img = blank(size, size)
        d = ImageDraw.Draw(img)
        if f < 6:
            y = size - 6 - (size / 2 - 6) * (1 - (1 - f / 6) ** 2)
            for k in range(14):
                d.rectangle([c + math.sin(k + f), y + k * 2, c + math.sin(k + f) + 1, y + k * 2 + 1],
                            fill=(255, 220, 160, 255 - k * 18))
            d.rectangle([c - 1, y - 2, c + 1, y], fill=(255, 255, 255, 255))
        elif f < 32:
            p = (f - 6) / 26
            for a, s in zip(angles, speeds):
                for k in range(8):
                    q = max(0.0, p - k * 0.03)
                    r = s * (1 - (1 - q) ** 3)
                    x = c + math.cos(a) * r
                    y = c + math.sin(a) * r + 22 * q * q
                    fade = (1 - p ** 2) * (1 - k / 8.5)
                    if p > 0.65 and rng.random() < 0.35:
                        continue
                    col = core if k == 0 and p < 0.5 else color
                    sz = 2 if k == 0 and p < 0.45 else 1 if k < 3 else 0
                    d.rectangle([x, y, x + sz, y + sz], fill=(*col, int(255 * fade)))
            halo = glow(img, 5, 2.4 * (1 - p * 0.7))
            if p < 0.3:
                halo.alpha_composite(radial(size, color, 1.6, int(190 * (1 - p / 0.3))))
            halo.alpha_composite(img)
            img = halo
        frames.append(img)
    return stack(frames)


def roof(d, cx, y, half, color, rim):
    d.polygon([(cx - half - 9, y - 1), (cx - half, y), (cx - half * 0.45, y - 9), (cx + half * 0.45, y - 9),
               (cx + half, y), (cx + half + 9, y - 1), (cx + half + 2, y + 4), (cx - half - 2, y + 4)], fill=color)
    d.line([(cx - half - 9, y - 1), (cx - half, y), (cx - half * 0.45, y - 9), (cx + half * 0.45, y - 9),
            (cx + half, y), (cx + half + 9, y - 1)], fill=rim)


def pagoda(d, lights, rng, cx, ground, floors, half, body, rim):
    y = ground
    for i in range(floors):
        w = half - i * half * 0.13
        d.rectangle([cx - w * 0.72, y - 18, cx + w * 0.72, y], fill=body)
        for x in range(int(cx - w * 0.6), int(cx + w * 0.6), 7):
            if rng.random() < 0.7:
                lights.rectangle([x, y - 11, x + 2, y - 5], fill=(255, 178, 74, 255))
        roof(d, cx, y - 20, w, body, rim)
        y -= 25
    d.line([(cx, y - 14), (cx, y + 4)], fill=rim, width=2)
    d.ellipse([cx - 2, y - 18, cx + 2, y - 14], fill=(255, 200, 100, 255))


def town():
    rng = np.random.default_rng(21)
    img, light = blank(), blank()
    d, ld = ImageDraw.Draw(img), ImageDraw.Draw(light)
    body, rim = (24, 17, 48, 255), (112, 62, 104, 255)
    x = -10
    while x < W + 20:
        w = int(rng.integers(22, 52))
        h = int(rng.integers(12, 30))
        d.rectangle([x, HORIZON - h, x + w, HORIZON + 4], fill=body)
        roof(d, x + w / 2, HORIZON - h - 2, w / 2, body, rim)
        for wx in range(x + 4, x + w - 4, 8):
            if rng.random() < 0.55:
                ld.rectangle([wx, HORIZON - h + 7, wx + 3, HORIZON - h + 11], fill=(255, 166, 66, 255))
        x += w + int(rng.integers(0, 14))
    pagoda(d, ld, rng, 470, HORIZON, 5, 46, body, rim)
    pagoda(d, ld, rng, 596, HORIZON, 3, 30, body, rim)
    pagoda(d, ld, rng, 318, HORIZON, 2, 24, body, rim)
    lit = glow(light, 5, 1.8)
    lit.alpha_composite(light)
    img.alpha_composite(light)
    return img, lit


def lake():
    img = blank()
    base = gradient([(0, (92, 42, 86)), (0.18, (46, 28, 78)), (0.55, (18, 18, 52)), (1, (6, 8, 26))], 4, W, H - HORIZON)
    img.paste(base, (0, HORIZON))
    return img


def reflection(town_img, lit):
    """The town mirrored in the water, broken into horizontal strips."""
    rng = np.random.default_rng(5)
    top = HORIZON - 120
    mirrored = town_img.crop((0, top, W, HORIZON)).transpose(Image.FLIP_TOP_BOTTOM)
    glowm = lit.crop((0, top, W, HORIZON)).transpose(Image.FLIP_TOP_BOTTOM)
    mirrored.alpha_composite(glowm)
    out = blank()
    for y in range(0, 120, 2):
        row = mirrored.crop((0, y, W, y + 1))
        a = np.array(row).astype(float)
        a[..., 3] *= 0.7 * (1 - y / 120)
        over(out, rgba(a), math.sin(y * 0.55) * (1 + y / 24) + rng.integers(-1, 2), HORIZON + y)
    return out


def shimmer(seed, color, density):
    rng = np.random.default_rng(seed)
    img = blank()
    d = ImageDraw.Draw(img)
    for _ in range(density):
        y = int(HORIZON + 2 + rng.power(1.3) * (H - HORIZON - 4))
        x = int(rng.integers(0, W - 30))
        n = int(3 + (y - HORIZON) / 130 * 22 * rng.random())
        a = int(rng.integers(50, 150))
        d.line([(x, y), (x + n, y)], fill=(*color, a))
        d.line([(x + 2, y), (x + max(2, n - 3), y)], fill=(*color, min(255, a + 60)))
    return img


def lantern_particle(size=16):
    """White paper lantern, tinted by the emitter."""
    img = blank(size, size)
    d = ImageDraw.Draw(img)
    d.polygon([(4, 2), (11, 2), (13, 5), (11, 12), (4, 12), (2, 5)], fill=(255, 255, 255, 255))
    d.line([(4, 2), (11, 2)], fill=(200, 200, 200, 255))
    d.line([(5, 3), (5, 11)], fill=(215, 215, 215, 255))
    d.line([(10, 3), (10, 11)], fill=(215, 215, 215, 255))
    d.rectangle([6, 12, 9, 13], fill=(150, 150, 150, 255))
    d.rectangle([7, 10, 8, 11], fill=(255, 255, 255, 255))
    return img


def petal_particle():
    img = blank(8, 8)
    d = ImageDraw.Draw(img)
    d.polygon([(1, 3), (3, 1), (5, 2), (7, 1), (6, 4), (3, 6)], fill=(255, 255, 255, 255))
    d.line([(2, 4), (4, 3)], fill=(215, 215, 215, 255))
    return img


def dragon(frames=16):
    """A paper dragon undulating, head to the right."""
    w, h = 190, 56
    out = []
    for f in range(frames):
        img = blank(w, h)
        d = ImageDraw.Draw(img)
        phase = f / frames * 2 * math.pi
        pts = []
        for i in range(26):
            x = 12 + i * 5.9
            amp = 11 * (1 - i / 34)
            y = 28 + math.sin(phase - i * 0.42) * amp
            r = 2.5 + min(i, 10) * 0.62
            pts.append((x, y, r))
        for i, (x, y, r) in enumerate(pts):
            d.polygon([(x - 4, y - r), (x, y - r - 5), (x + 3, y - r)], fill=(255, 196, 72, 255))
            if i in (7, 17):
                step = math.sin(phase + i) * 3
                d.line([(x, y + r - 1), (x - 4 + step, y + r + 7), (x + 1 + step, y + r + 8)], fill=(255, 196, 72, 255), width=2)
            d.ellipse([x - r - 1, y - r, x + r + 1, y + r], fill=(196, 36, 48, 255))
            d.ellipse([x - r + 1, y, x + r - 1, y + r - 1], fill=(255, 140, 56, 255))
            d.arc([x - r, y - r + 1, x + r, y + r - 1], 200, 340, fill=(255, 92, 64, 255))
        tx, ty, _ = pts[0]
        for k in (-6, 0, 6):
            d.line([(tx, ty), (tx - 12, ty + k + math.sin(phase + k) * 3)], fill=(255, 196, 72, 255), width=2)
        hx, hy, _ = pts[-1]
        d.polygon([(hx - 4, hy - 10), (hx + 12, hy - 8), (hx + 24, hy - 2), (hx + 20, hy + 1), (hx + 8, hy + 1),
                   (hx + 20, hy + 6), (hx + 8, hy + 10), (hx - 4, hy + 8)], fill=(210, 40, 50, 255), outline=(255, 196, 72, 255))
        d.line([(hx, hy - 10), (hx - 10, hy - 19)], fill=(255, 220, 130, 255), width=2)
        d.line([(hx + 6, hy - 9), (hx - 1, hy - 20)], fill=(255, 220, 130, 255), width=2)
        d.line([(hx + 20, hy - 1), (hx + 30, hy + math.sin(phase) * 6)], fill=(255, 220, 130, 255))
        d.rectangle([hx + 8, hy - 6, hx + 11, hy - 3], fill=(255, 255, 220, 255))
        d.point((hx + 10, hy - 5), fill=(20, 10, 20, 255))
        halo = glow(img, 5, 0.75)
        halo.alpha_composite(img)
        out.append(halo)
    return stack(out)


def boat():
    img = blank(76, 44)
    d = ImageDraw.Draw(img)
    hull, rim = (30, 18, 34, 255), (150, 84, 74, 255)
    d.polygon([(2, 26), (16, 36), (58, 36), (74, 24), (60, 30), (14, 30)], fill=hull)
    d.line([(2, 26), (14, 30), (60, 30), (74, 24)], fill=rim)
    d.rectangle([22, 18, 46, 30], fill=hull)
    d.polygon([(17, 19), (24, 12), (44, 12), (51, 19)], fill=(52, 24, 44, 255))
    d.line([(24, 12), (44, 12)], fill=rim)
    for x in (26, 34):
        d.rectangle([x, 21, x + 5, 27], fill=(255, 180, 80, 255))
    d.line([(62, 10), (62, 30)], fill=rim)
    d.ellipse([58, 8, 67, 17], fill=(255, 92, 58, 255))
    d.rectangle([61, 10, 63, 15], fill=(255, 210, 130, 255))
    d.line([(14, 16), (10, 38)], fill=hull, width=2)
    d.ellipse([11, 14, 17, 20], fill=hull)
    d.rectangle([12, 20, 17, 30], fill=hull)
    light = glow(img.crop((20, 6, 70, 30)), 6, 0.7)
    out = blank(76, 44)
    over(out, light, 20, 6)
    out.alpha_composite(img)
    return out


def bridge():
    img = blank()
    d = ImageDraw.Draw(img)
    wood, rim, dark = (50, 18, 36, 255), (176, 62, 62, 255), (24, 9, 22, 255)
    top = [(x, 322 - 46 * math.sin(math.pi * (x - 360) / 340)) for x in range(360, W + 20, 4)]
    under = [(x, y + 13 + 4 * math.sin(math.pi * (x - 360) / 340)) for x, y in top]
    d.polygon(top + under[::-1], fill=wood)
    d.line(top, fill=rim, width=2)
    d.line(under, fill=dark, width=2)
    for x, y in top[::7]:
        d.line([(x, y), (x, y - 17)], fill=rim, width=3)
        d.rectangle([x - 2, y - 20, x + 2, y - 17], fill=(255, 190, 96, 255))
        d.rectangle([x - 2, y + 10, x + 2, H], fill=dark)
    d.line([(x, y - 14) for x, y in top], fill=rim, width=2)
    d.line([(x, y - 7) for x, y in top], fill=dark)
    # two people watching the sky
    for px, cloak in ((486, (24, 10, 30, 255)), (502, (18, 8, 26, 255))):
        py = int(322 - 46 * math.sin(math.pi * (px - 360) / 340))
        d.polygon([(px - 7, py), (px - 4, py - 19), (px + 4, py - 19), (px + 7, py)], fill=cloak)
        d.ellipse([px - 4, py - 28, px + 4, py - 19], fill=cloak)
        d.line([(px + 4, py - 27), (px + 4, py - 12)], fill=(255, 170, 100, 200))
    return img


def hanging(h, color, w=34):
    """One lantern on its string: the texture starts at the pivot."""
    img = blank(w, h)
    d = ImageDraw.Draw(img)
    cx = w // 2
    d.line([(cx, 0), (cx, h - 38)], fill=(36, 18, 30, 255))
    y = h - 38
    d.rectangle([cx - 7, y, cx + 7, y + 3], fill=(40, 20, 28, 255))
    d.ellipse([cx - 13, y + 2, cx + 13, y + 24], fill=(*color, 255))
    d.ellipse([cx - 8, y + 5, cx + 8, y + 21], fill=tuple(min(255, c + 55) for c in color) + (255,))
    d.ellipse([cx - 4, y + 8, cx + 4, y + 17], fill=(255, 236, 170, 255))
    for k in (-8, 0, 8):
        d.arc([cx - abs(k) - 2, y + 2, cx + abs(k) + 2, y + 24], 90 if k < 0 else 270, 270 if k < 0 else 90,
              fill=(120, 24, 30, 255))
    d.rectangle([cx - 7, y + 23, cx + 7, y + 26], fill=(40, 20, 28, 255))
    for k in (-3, 0, 3):
        d.line([(cx + k, y + 27), (cx + k, y + 36 - abs(k))], fill=(255, 190, 80, 255))
    return img


def branch():
    rng = np.random.default_rng(8)
    img = blank()
    d = ImageDraw.Draw(img)
    wood = (24, 10, 24, 255)
    tips = []

    def grow(x, y, ang, length, width):
        x2, y2 = x + math.cos(ang) * length, y + math.sin(ang) * length
        d.line([(x, y), (x2, y2)], fill=wood, width=max(1, int(width)))
        tips.append((x2, y2))
        if width > 1.4:
            grow(x2, y2, ang + rng.uniform(-0.25, 0.35), length * 0.84, width * 0.72)
            grow(x2, y2, ang + rng.uniform(0.5, 1.0) * rng.choice([-1, 1]), length * 0.62, width * 0.5)

    grow(690, 20, math.pi * 0.98, 46, 11)
    grow(690, 62, math.pi * 1.04, 30, 6)
    for x, y in tips:
        for _ in range(int(rng.integers(5, 13))):
            bx, by = x + rng.normal(0, 7), y + rng.normal(0, 5)
            r = int(rng.integers(1, 4))
            col = [(255, 150, 190), (228, 104, 164), (255, 196, 220), (170, 70, 136)][int(rng.integers(0, 4))]
            d.ellipse([bx - r, by - r, bx + r, by + r], fill=(*col, 255))
            if r == 3:
                d.point((bx, by), fill=(255, 236, 160, 255))
    return img


def reeds():
    rng = np.random.default_rng(9)
    frames = []
    blades = [(int(x), rng.uniform(18, 58), rng.uniform(0, 6)) for x in
              np.concatenate([rng.uniform(0, 150, 70), rng.uniform(560, 672, 60)])]
    for f in range(8):
        img = blank()
        d = ImageDraw.Draw(img)
        for x, length, ph in blades:
            bend = math.sin(f / 8 * 2 * math.pi + ph + x * 0.03) * length * 0.09
            d.line([(x, H), (x + bend * 0.35, H - length * 0.6), (x + bend + 3, H - length)], fill=(8, 6, 18, 255), width=2)
            if int(x) % 5 == 0:
                d.ellipse([x + bend + 1, H - length - 8, x + bend + 5, H - length + 2], fill=(30, 12, 26, 255))
        frames.append(img)
    return stack(frames)


def build():
    sky = gradient([(0, (6, 6, 28)), (0.28, (20, 14, 58)), (0.46, (56, 28, 90)), (0.58, (132, 52, 98)),
                    (0.655, (236, 120, 90)), (1, (236, 120, 90))], 5)
    town_img, lit = town()
    lantern = t("lantern", lantern_particle())
    soft = t("soft", radial(32, (255, 255, 255), 1.7, 255, 0))
    petal = t("petal", petal_particle())
    rng = np.random.default_rng(2)

    layers = [
        layer(t("sky", sky), 0.02),
        emitter("twinkle", (0, 0, 672, 170), 190, ["FFFFFF", "B8C8FF", "FFE8C0"], 1.0, 1, 0.06),
        emitter("twinkle", (20, 0, 630, 130), 22, ["FFFFFF", "C8E0FF"], 0.7, 5, 0.08, soft, additive=True),
        emitter("streak", (280, 0, 360, 80), 3, ["FFFFFF", "A8E4FF"], 190, 1, 0.1),
        layer(t("moon_glow", radial(180, (255, 214, 170), 2.0, 120)), 0.1, (300, -34, 180, 180),
              additive=True, pulse=pulse(0.3, 7)),
        layer(t("moon", moon()), 0.1, (358, 24, 64, 64)),
        layer(t("cloud_far", clouds(31, (120, 70, 140), 150, 60, 150, 48)), 0.12, scrollX=3.0),
        layer(t("cloud_near", clouds(47, (236, 120, 120), 196, 38, 130, 32)), 0.18, scrollX=-5.0, opacity=0.85),
    ]
    # fireworks: different lengths and speeds, so that the show never repeats the same way
    # colour, heart, position, frames, duration of a frame
    shows = [((255, 80, 120), (255, 240, 220), (372, 36), 40, 75), ((80, 215, 255), (240, 255, 255), (462, 66), 46, 70),
             ((255, 195, 60), (255, 252, 220), (262, 8), 52, 80), ((190, 110, 255), (250, 235, 255), (496, 4), 36, 90),
             ((100, 255, 150), (240, 255, 235), (60, -6), 58, 65), ((255, 130, 60), (255, 245, 225), (404, -20), 62, 60)]
    for i, (color, core, (x, y), count, ms) in enumerate(shows):
        layers.append(layer(t(f"firework_{i}", firework(color, core, 100 + i, 144, count)), 0.16, (x, y, 144, 144),
                            frames=count, frameMillis=ms, additive=True))
    layers += [
        layer(t("mount_far", mountains(np.random.default_rng(1), 212, 30, 150, (74, 38, 94), (190, 90, 118), (112, 48, 92))), 0.22),
        layer(t("mount_near", mountains(np.random.default_rng(4), 236, 22, 100, (44, 24, 70), (116, 58, 100), (40, 20, 60))), 0.32),
    ]
    far = (0, 40, 672, 210)
    layers += [
        emitter("rise", far, 60, ["FF9C4A", "FFC066", "FF7048"], 7, 5, 0.28, lantern),
        emitter("rise", far, 60, ["FF8030", "FFA840", "FF5030"], 7, 16, 0.28, soft, additive=True, opacity=0.55),
        layer(t("town", town_img), 0.42),
        layer(t("town_light", lit), 0.42, additive=True, pulse=pulse(0.45, 3.4)),
        layer(t("lake", lake()), 0.42),
        layer(t("reflection", reflection(town_img, lit)), 0.46, drift=drift(2, 0, 4)),
        layer(t("shimmer_a", shimmer(1, (255, 176, 110), 190)), 0.5, additive=True, scrollX=7, pulse=pulse(0.5, 3)),
        layer(t("shimmer_b", shimmer(2, (150, 150, 255), 170)), 0.55, additive=True, scrollX=-11, pulse=pulse(0.5, 4.2, 0.5)),
        layer(t("moon_water", radial(120, (255, 214, 170), 1.6, 90)), 0.48, (330, 262, 120, 120), additive=True,
              pulse=pulse(0.5, 2.6)),
    ]
    boat_img = t("boat", boat())
    layers += [
        layer(boat_img, 0.55, (90, 254, 76, 44), scrollX=5.5, drift=drift(0, 1.5, 3.2)),
        layer(boat_img, 0.62, (390, 278, 76, 44), scrollX=3.5, drift=drift(0, 2, 4.1, 0.4)),
        layer(t("dragon", dragon()), 0.5, (40, 112, 190, 56), frames=16, frameMillis=85, scrollX=24, drift=drift(0, 12, 8)),
    ]
    near = (300, 20, 372, 330)
    layers += [
        emitter("rise", near, 16, ["FFB45A", "FFD27A", "FF8250"], 13, 12, 0.75, lantern),
        emitter("rise", near, 16, ["FF8C30", "FFB040", "FF5A30"], 13, 42, 0.75, soft, additive=True, opacity=0.5),
        layer(t("bridge", bridge()), 0.85),
    ]
    # hanging lanterns across the top: the halo shares the pivot and the period of its lantern
    halo = t("halo", radial(72, (255, 140, 70), 1.8, 150))
    reds, golds = (214, 46, 48), (232, 128, 40)
    for i, (x, h, color) in enumerate([(300, 64, reds), (340, 88, golds), (386, 58, reds), (624, 120, reds), (578, 86, golds)]):
        move = sway(7 + i % 3 * 2, 3.6 + i * 0.45, x, -6, rng.random())
        layers.append(layer(halo, 1.0, (x - 36, h - 66, 72, 72), additive=True, sway=move, pulse=pulse(0.35, 1.7 + i * 0.3)))
        layers.append(layer(t(f"hanging_{i}", hanging(h, color)), 1.0, (x - 17, -6, 34, h), sway=move))
    layers += [
        layer(t("branch", branch()), 1.15, sway=sway(0.8, 6.5, 690, 30)),
        emitter("fall", (180, -10, 500, 390), 46, ["FF9CC4", "FFC4DC", "E874AC"], 22, 5, 1.1, petal),
        emitter("wander", (0, 250, 672, 120), 40, ["FFE27A", "BFFF8A"], 0.8, 7, 1.2, soft, additive=True),
        layer(t("reeds", reeds()), 1.35, frames=8, frameMillis=190),
    ]
    buttons(N, (96, 24, 44), (168, 44, 52), (176, 106, 60), (255, 204, 100), (255, 214, 120), (255, 226, 160))
    colors = {"veil": "0A0620", "veilAlpha": 105, "text": "FFE9CC", "textHover": "FFF2A8", "textDisabled": "8C7C84",
              "subtitle": "FFE2B8", "rule": "FFA84C", "ruleShadow": "2A0C18", "brandText": "FFC470", "versionText": "D8C0CC"}
    cursor = {"trail": ["FFD27A", "FF8C4A", "FFF0C0"], "burst": ["FFD27A", "FF5A78", "7AE0FF", "B478FF", "FFFFFF"],
              "light": soft, "lightSize": 130, "tint": "A8502C"}
    art = logo(N, (255, 244, 196), (255, 176, 70), (216, 54, 60), (48, 8, 24), (255, 120, 50))
    return theme(N, N, art, colors, layers, "06061C", cursor)
