"""Scene 3: floating islands in daylight. Sun rays, cloud decks, waterfalls, windmill, airship, birds."""
import math

import numpy as np
from PIL import Image, ImageDraw

from common import *

N = "islands"
OUT = (46, 40, 70, 255)


def t(name, img):
    return save(img, N, name + ".png")


def clouds(seed, count, y, spread, scale, light, shade, alpha=255, fill_below=False):
    """Puffy clouds that tile horizontally."""
    rng = np.random.default_rng(seed)
    mask = Image.new("L", (W * 3, H))
    under = Image.new("L", (W * 3, H))
    d, u = ImageDraw.Draw(mask), ImageDraw.Draw(under)
    for _ in range(count):
        cx, cy = rng.uniform(0, W), y + rng.uniform(-spread, spread)
        s = scale * rng.uniform(0.6, 1.4)
        puffs = [(rng.uniform(-1.6, 1.6) * s, rng.uniform(-0.25, 0.15) * s) for _ in range(9)]
        for shift in (0, W, 2 * W):
            for dx, dy in puffs:
                r = s * (1 - abs(dx) / (2.4 * s)) * 0.75
                x, yy = cx + dx + shift, cy + dy
                d.ellipse([x - r, yy - r, x + r, yy + r * 0.7], fill=255)
                u.ellipse([x - r * 0.86, yy - r * 0.86 - r * 0.28, x + r * 0.86, yy + r * 0.4 - r * 0.28], fill=255)
    box = (W, 0, 2 * W, H)
    m = np.array(mask.crop(box)) > 0
    top = np.array(under.crop(box)) > 0
    if fill_below:
        m |= (np.mgrid[0:H, 0:W][0] > y + spread)
    out = np.zeros((H, W, 4))
    out[m] = (*shade, alpha)
    out[m & top] = (*light, alpha)
    return rgba(out)


def rays(count, seed, color, strength, cx, cy):
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W]
    ang = np.arctan2(yy - cy, xx - cx)
    dist = np.hypot(xx - cx, yy - cy)
    a = np.zeros((H, W))
    for center in np.linspace(0.35, 2.9, count) + rng.uniform(-0.1, 0.1, count):
        width = rng.uniform(0.03, 0.09)
        a = np.maximum(a, np.clip(1 - np.abs(ang - center) / width, 0, 1))
    a *= np.clip(1 - dist / 480, 0, 1) * np.clip(dist / 40, 0, 1) * strength
    a = np.round((a + np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W] * 8) / 8) * 8
    out = np.zeros((H, W, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def island(seed, w, h, grass_h, haze=0.0, deco=None):
    """A chunk of land: grass on top, layered rock tapering underneath. `haze` fades it into the sky."""
    rng = np.random.default_rng(seed)
    img = blank(w, h + 40)
    top = 40
    half = w / 2 - 3
    pts = []
    edge = noise1d(rng, w, 14)
    for x in range(w):
        k = max(0.0, 1 - ((x - w / 2) / half) ** 2)
        depth = h * (k ** 0.75) * (0.78 + 0.3 * edge[x]) if k > 0 else 0
        pts.append((x, depth))
    a = np.zeros((h + 40, w, 4))
    rock = noise2d(np.random.default_rng(seed + 1), w, h + 40, 12)
    for x, depth in pts:
        if depth <= 1:
            continue
        surface = top + int(edge[x] * 2)
        for y in range(surface, min(h + 39, int(surface + depth))):
            rel = (y - surface) / max(1, h)
            band = int((y + rock[y, x] * 9) // 7) % 2
            base = np.array((164, 112, 92) if band else (146, 94, 88)) * (1.15 - rel * 0.62)
            if rock[y, x] > 0.63:
                base = base * 1.14
            if x > w * 0.64 + (rock[y, x] - 0.5) * 34 + BAYER[y % 4, x % 4] * 9:
                base = base * 0.82
            a[y, x] = (*base, 255)
        g = grass_h + int(2.5 * math.sin(x * 0.55) + rng.integers(0, 3))
        for y in range(surface - 2, surface + g):
            col = (170, 226, 92) if y < surface + 1 else (108, 188, 78) if y < surface + g * 0.55 else (70, 140, 74)
            a[y, x] = (*col, 255)
    img = rgba(a)
    d = ImageDraw.Draw(img)
    if deco:
        deco(d, w, top - 1, rng)
    alpha = np.array(img)[..., 3]
    dil = np.array(Image.fromarray(alpha).filter(ImageFilter.MaxFilter(3)))
    outline = np.zeros_like(np.array(img))
    outline[(dil > 0) & (alpha == 0)] = OUT
    out = rgba(outline)
    out.alpha_composite(img)
    if haze:
        f = np.array(out).astype(float)
        f[..., :3] = f[..., :3] * (1 - haze) + np.array((172, 214, 248)) * haze
        out = rgba(f)
    return out


def tree(d, x, ground, r, rng, leaves):
    d.rectangle([x - max(1, r // 7), ground - r, x + max(1, r // 7), ground + 1], fill=(104, 66, 62, 255))
    blobs = [(x, ground - r * 1.7, r * 0.8), (x - r * 0.7, ground - r * 1.25, r * 0.6),
             (x + r * 0.7, ground - r * 1.3, r * 0.62)]
    for bx, by, br in blobs:
        d.ellipse([bx - br, by - br, bx + br, by + br], fill=(*leaves[0], 255))
    for bx, by, br in blobs:
        d.ellipse([bx - br * 0.8, by - br * 0.95, bx + br * 0.5, by + br * 0.35], fill=(*leaves[1], 255))
        for _ in range(int(br)):
            px, py = bx + rng.uniform(-br, br) * 0.7, by + rng.uniform(-br, br) * 0.7
            d.rectangle([px, py, px + 1, py], fill=(*leaves[2], 255))


def home(d, x, ground, s):
    d.rectangle([x, ground - 14 * s, x + 20 * s, ground + 1], fill=(240, 218, 180, 255), outline=OUT)
    d.polygon([(x - 4 * s, ground - 14 * s), (x + 10 * s, ground - 27 * s), (x + 24 * s, ground - 14 * s)],
              fill=(218, 82, 78, 255), outline=OUT)
    d.line([(x + 10 * s, ground - 27 * s), (x - 2 * s, ground - 16 * s)], fill=(255, 140, 110, 255))
    d.rectangle([x + 3 * s, ground - 9 * s, x + 7 * s, ground - 5 * s], fill=(110, 190, 232, 255), outline=OUT)
    d.rectangle([x + 12 * s, ground - 9 * s, x + 16 * s, ground + 1], fill=(124, 78, 66, 255), outline=OUT)
    d.rectangle([x + 16 * s, ground - 26 * s, x + 19 * s, ground - 19 * s], fill=(150, 130, 140, 255), outline=OUT)


GREEN = [(52, 128, 82), (86, 172, 82), (170, 224, 100)]
PINK = [(190, 90, 140), (238, 134, 176), (255, 200, 218)]
AUTUMN = [(184, 94, 54), (238, 146, 58), (255, 206, 96)]


def main_deco(d, w, ground, rng):
    tree(d, 44, ground, 22, rng, GREEN)
    tree(d, w - 36, ground, 17, rng, AUTUMN)
    home(d, 98, ground, 1.5)
    tree(d, 158, ground, 11, rng, PINK)
    # the tower of the windmill: its blades are a separate animated layer
    d.polygon([(192, ground + 1), (198, ground - 36), (216, ground - 36), (222, ground + 1)], fill=(232, 224, 214, 255), outline=OUT)
    d.polygon([(194, ground - 36), (207, ground - 48), (220, ground - 36)], fill=(218, 82, 78, 255), outline=OUT)
    d.rectangle([203, ground - 14, 211, ground + 1], fill=(124, 78, 66, 255), outline=OUT)
    for _ in range(46):
        x = int(rng.integers(14, w - 14))
        col = [(255, 240, 120), (255, 150, 180), (255, 255, 255), (150, 180, 255)][int(rng.integers(0, 4))]
        d.point((x, ground - 2), fill=(*col, 255))
        d.point((x, ground - 1), fill=(60, 140, 70, 255))
    for x in range(60, 96, 8):
        d.line([(x, ground - 6), (x, ground + 1)], fill=(150, 104, 80, 255), width=2)
    d.line([(60, ground - 4), (92, ground - 4)], fill=(190, 140, 100, 255))


def small_deco(leaves):
    def deco(d, w, ground, rng):
        tree(d, int(w * 0.36), ground, max(6, w // 9), rng, leaves)
        tree(d, int(w * 0.66), ground, max(4, w // 13), rng, GREEN)
    return deco


def house_deco(d, w, ground, rng):
    home(d, int(w * 0.42), ground, 1.0)
    tree(d, int(w * 0.22), ground, 10, rng, PINK)


def windmill(frames=12, size=84):
    out = []
    c = size / 2
    for f in range(frames):
        img = blank(size, size)
        d = ImageDraw.Draw(img)
        for k in range(4):
            a = f / frames * math.pi / 2 + k * math.pi / 2
            ux, uy = math.cos(a), math.sin(a)
            vx, vy = -uy, ux
            quad = [(c + ux * r + vx * s, c + uy * r + vy * s) for r, s in ((9, 1), (39, 1), (39, 11), (9, 8))]
            d.polygon(quad, fill=(246, 240, 226, 255), outline=OUT)
            for r in (17, 25, 33):
                d.line([(c + ux * r + vx, c + uy * r + vy), (c + ux * r + vx * 9, c + uy * r + vy * 9)], fill=(180, 150, 130, 255))
            d.line([(c, c), (c + ux * 40, c + uy * 40)], fill=(124, 78, 66, 255), width=2)
        d.ellipse([c - 4, c - 4, c + 4, c + 4], fill=(218, 82, 78, 255), outline=OUT)
        out.append(img)
    return stack(out)


def waterfall(w, h, frames=12, seed=4):
    rng = np.random.default_rng(seed)
    streaks = [(int(rng.integers(1, w - 1)), int(rng.integers(0, 48)), int(rng.integers(6, 20))) for _ in range(w * 2)]
    out = []
    for f in range(frames):
        a = np.zeros((h, w, 4))
        for y in range(h):
            fade = min(1.0, (h - y) / (h * 0.55))
            widen = int(y / h * 2)
            a[y, 2 - min(2, widen):w - 2 + min(2, widen)] = (118, 196, 244, 200 * fade)
        for x, phase, n in streaks:
            for start in range(phase + f * 4 - 48, h, 48):
                for k in range(n):
                    y = start + k
                    if 0 <= y < h:
                        a[y, x] = (232, 250, 255, 255 * min(1.0, (h - y) / (h * 0.55)))
        out.append(rgba(a))
    return stack(out)


def airship(frames=8):
    out = []
    for f in range(frames):
        img = blank(150, 96)
        d = ImageDraw.Draw(img)
        d.ellipse([22, 4, 132, 48], fill=(226, 92, 82, 255), outline=OUT)
        for x0, x1 in ((40, 114), (62, 92)):
            d.arc([x0, 4, x1, 48], 0, 360, fill=(250, 214, 150, 255), width=3)
        d.arc([26, 7, 128, 40], 190, 290, fill=(255, 170, 140, 255), width=3)
        d.polygon([(28, 20), (6, 4), (14, 26), (6, 48), (28, 34)], fill=(250, 214, 150, 255), outline=OUT)
        for x in (50, 76, 102):
            d.line([(x, 46), (66 + (x - 50) // 2, 62)], fill=OUT)
        d.polygon([(52, 62), (112, 62), (102, 80), (62, 80)], fill=(150, 96, 72, 255), outline=OUT)
        d.line([(55, 66), (109, 66)], fill=(214, 160, 100, 255))
        for x in range(66, 100, 11):
            d.ellipse([x, 69, x + 5, 74], fill=(150, 220, 255, 255), outline=OUT)
        h = abs(math.cos(f / frames * math.pi)) * 13 + 1
        d.ellipse([42, 71 - h, 48, 71 + h], fill=(240, 244, 255, 190))
        d.rectangle([46, 70, 56, 72], fill=OUT)
        for k in range(4):                                     # the pennant waves
            x = 108 + k * 9
            y = 82 + math.sin(f / frames * 2 * math.pi + k) * 2.5
            d.polygon([(x, y), (x + 9, y + math.sin(f / frames * 2 * math.pi + k + 1) * 2.5), (x + 9, y + 7), (x, y + 8)],
                      fill=(96, 160, 232, 255))
        d.line([(102, 76), (108, 84)], fill=OUT)
        out.append(img)
    return stack(out)


def birds(frames=8):
    out = []
    flock = [(14, 18, 0), (36, 9, 2), (34, 30, 4), (58, 16, 1), (60, 38, 5)]
    for f in range(frames):
        img = blank(78, 48)
        d = ImageDraw.Draw(img)
        for x, y, ph in flock:
            lift = math.sin((f + ph) / frames * 2 * math.pi) * 5
            d.line([(x - 7, y - lift), (x - 3, y - lift * 0.3), (x, y + 1), (x + 3, y - lift * 0.3), (x + 7, y - lift)],
                   fill=(62, 62, 104, 255), width=2)
        out.append(img)
    return stack(out)


def rainbow():
    yy, xx = np.mgrid[0:H, 0:W]
    r = np.hypot(xx - 470, yy - 360)
    colors = [(255, 110, 120), (255, 176, 90), (255, 240, 120), (130, 230, 130), (100, 190, 255), (170, 130, 240)]
    out = np.zeros((H, W, 4))
    fade = np.clip((330 - yy) / 120, 0, 1)
    for i, c in enumerate(colors):
        m = (r >= 262 - i * 5) & (r < 267 - i * 5)
        out[m, :3] = c
        out[m, 3] = 120 * fade[m]
    return rgba(out)


def leaf_particle():
    img = blank(8, 8)
    d = ImageDraw.Draw(img)
    d.polygon([(1, 6), (2, 2), (6, 1), (5, 5)], fill=(255, 255, 255, 255))
    d.line([(1, 6), (5, 2)], fill=(190, 190, 190, 255))
    return img


def sun():
    img = radial(150, (255, 240, 190), 2.2, 255)
    ImageDraw.Draw(img).ellipse([53, 53, 97, 97], fill=(255, 253, 232, 255))
    return img


def build():
    sky = gradient([(0, (48, 100, 204)), (0.35, (86, 158, 236)), (0.65, (156, 212, 250)), (0.85, (255, 226, 196)),
                    (1, (255, 196, 180))], 5)
    soft = t("soft", radial(32, (255, 255, 255), 1.7, 255, 0))
    leaf = t("leaf", leaf_particle())
    sx, sy = 560, 56
    layers = [
        layer(t("sky", sky), 0.02),
        layer(t("sun", sun()), 0.04, (sx - 75, sy - 75, 150, 150), pulse=pulse(0.12, 5)),
        layer(t("rays_a", rays(8, 1, (255, 244, 200), 70, sx, sy)), 0.08, additive=True, sway=sway(5, 13, sx, sy),
              pulse=pulse(0.5, 7)),
        layer(t("rays_b", rays(6, 2, (255, 226, 180), 60, sx, sy)), 0.1, additive=True, sway=sway(-6, 17, sx, sy, 0.4),
              pulse=pulse(0.6, 9, 0.5)),
        layer(t("rainbow", rainbow()), 0.12, additive=True, pulse=pulse(0.6, 12)),
        layer(t("cloud_high", clouds(3, 9, 70, 40, 12, (240, 248, 255), (198, 222, 250), 210)), 0.1, scrollX=2.5),
        layer(t("cloud_sea_far", clouds(4, 30, 282, 12, 30, (250, 232, 236), (206, 194, 232), 255, True)), 0.2, scrollX=4),
    ]
    far = [(11, 74, 40, 0.55, 262, 96, small_deco(GREEN), 0.25), (12, 52, 28, 0.62, 372, 58, small_deco(PINK), 0.22),
           (13, 92, 52, 0.42, 584, 140, small_deco(AUTUMN), 0.35)]
    for i, (seed, w, h, haze, x, y, deco, depth) in enumerate(far):
        img = island(seed, w, h, 4, haze, deco)
        layers.append(layer(t(f"island_far_{i}", img), depth, (x, y, w, h + 40), drift=drift(2, 4, 7 + i * 1.7, i * 0.3)))
    flock = t("birds", birds())
    layers += [
        layer(flock, 0.3, (80, 52, 78, 48), frames=8, frameMillis=95, scrollX=17, drift=drift(0, 8, 9)),
        layer(t("cloud_mid", clouds(5, 7, 190, 40, 19, (255, 255, 255), (194, 214, 248), 235)), 0.35, scrollX=-6),
        layer(t("airship", airship()), 0.45, (150, 40, 150, 96), frames=8, frameMillis=90, scrollX=12, drift=drift(0, 6, 8)),
    ]
    # a middle island with a house and its waterfall: both share the drift so they move as one
    move = drift(1, 5, 9.5, 0.55)
    mid = island(21, 112, 66, 5, 0.12, house_deco)
    layers += [
        layer(t("fall_mid", waterfall(9, 120, seed=6)), 0.6, (316, 236, 9, 120), frames=12, frameMillis=75, drift=move),
        layer(t("island_mid", mid), 0.6, (274, 196, 112, 106), drift=move),
    ]
    # the main island, its windmill and two waterfalls
    big = drift(0, 6, 11)
    iw, ih, ix, iy = 262, 130, 382, 182
    ground = iy + 39
    layers += [
        layer(t("island_main", island(31, iw, ih, 8, 0.0, main_deco)), 0.85, (ix, iy, iw, ih + 40), drift=big),
        layer(t("fall_a", waterfall(18, 170)), 0.85, (ix + 66, ground + 4, 18, 170), frames=12, frameMillis=70, drift=big),
        layer(t("fall_b", waterfall(10, 110, seed=9)), 0.85, (ix + 214, ground + 5, 10, 110), frames=12, frameMillis=60,
              drift=big),
        layer(t("windmill", windmill()), 0.85, (ix + 207 - 42, ground - 34 - 42, 84, 84), frames=12, frameMillis=90, drift=big),
        emitter("twinkle", (ix + 40, 340, 80, 36), 24, ["FFFFFF", "C8F0FF"], 2.6, 7, 0.85, soft, additive=True),
        emitter("rise", (ix + 90, ground - 90, 24, 52), 9, ["FFFFFF"], 12, 14, 0.85, soft, opacity=0.7),
        layer(flock, 0.9, (420, 330, 78, 48), frames=8, frameMillis=75, scrollX=-34),
        layer(t("cloud_low", clouds(7, 24, 366, 8, 25, (255, 255, 255), (206, 220, 250), 245, True)), 1.1, scrollX=-13),
        emitter("fall", (180, -10, 500, 390), 34, ["8CD060", "F0A040", "F088B0", "C8E870"], 17, 7, 1.15, leaf),
        emitter("wander", (200, 60, 460, 290), 44, ["FFF8C0", "FFFFFF", "C8FFD0"], 0.7, 6, 1.2, soft, additive=True),
        emitter("drift", (0, 40, 672, 260), 34, ["FFFFFF"], 46, 1, 1.25, opacity=0.8),
        layer(t("cloud_front", clouds(9, 3, 372, 4, 38, (255, 255, 255), (214, 226, 252), 215)), 1.35, scrollX=-30),
    ]
    buttons(N, (48, 96, 150), (76, 150, 204), (150, 206, 236), (255, 244, 170), (255, 250, 200), (255, 255, 255))
    colors = {"veil": "123060", "veilAlpha": 80, "text": "FFFFFF", "textHover": "FFF4A0", "textDisabled": "A8B8CC",
              "subtitle": "FFFFFF", "rule": "FFE08C", "ruleShadow": "1C3C70", "brandText": "27406E", "versionText": "34507C"}
    cursor = {"trail": ["FFFFFF", "FFF4A0", "B8F0FF"], "burst": ["FFF4A0", "FF9CC4", "8CE070", "7AC8FF", "FFFFFF"],
              "light": soft, "lightSize": 120, "tint": "FFE08C"}
    art = logo(N, (255, 255, 255), (255, 232, 130), (244, 136, 70), (40, 46, 96), (255, 255, 220))
    return theme(N, N, art, colors, layers, "3064CC", cursor)
