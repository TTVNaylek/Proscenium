"""Scene 3: an archipelago in the sky at golden hour. Cloud towers, a great tree, a watchtower, balloons, waterfalls."""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from common import *

N = "islands"
OUT = (38, 34, 66, 255)
LIGHT = (1, -1)          # the sun is up and to the right


def t(name, img):
    return save(img, N, name + ".png")


def shifted(mask, dx, dy):
    """The mask moved by (dx, dy): it wraps sideways, as the clouds tile, and repeats its last row at the bottom."""
    out = np.roll(mask, dx, axis=1)
    if dy > 0:
        out = np.vstack([np.zeros((dy, mask.shape[1]), bool), out[:-dy]])
    elif dy < 0:
        out = np.vstack([out[-dy:], np.repeat(out[-1:], -dy, axis=0)])
    return out


def lit(mask, reach):
    """Pixels of the mask within `reach` of its sunny edge."""
    return mask & ~shifted(mask, -LIGHT[0] * reach, -LIGHT[1] * reach)


def shaded(mask, reach):
    """Pixels of the mask within `reach` of its edge away from the sun."""
    return mask & ~shifted(mask, LIGHT[0] * reach, LIGHT[1] * reach)


def tones(mask, palette, reaches, alpha=255):
    """Paints a mask in bands from its shadow side to its sunny rim: palette = (shadow, body, light, rim)."""
    h, w = mask.shape
    out = np.zeros((h, w, 4))
    out[mask] = (*palette[1], alpha)
    out[shaded(mask, reaches[0])] = (*palette[0], alpha)
    out[lit(mask, reaches[1])] = (*palette[2], alpha)
    out[lit(mask, reaches[2])] = (*palette[3], alpha)
    return out


def outline(img, color=OUT):
    alpha = np.array(img)[..., 3]
    grown = np.array(Image.fromarray(alpha).filter(ImageFilter.MaxFilter(3)))
    edge = np.zeros((*alpha.shape, 4))
    edge[(grown > 0) & (alpha == 0)] = color
    out = rgba(edge)
    out.alpha_composite(img)
    return out


def haze(img, amount, color=(176, 214, 246)):
    a = np.array(img).astype(float)
    a[..., :3] = a[..., :3] * (1 - amount) + np.array(color) * amount
    return rgba(a)


# ------------------------------------------------------------------------------------------------ clouds
def cumulus(seed, count, base, rise, size, palette, alpha=255, sea=False, w=W, h=H):
    """Heaped clouds with flat bases, tiling horizontally. `sea` fills everything under the base line."""
    rng = np.random.default_rng(seed)
    mask = Image.new("L", (w * 3, h))
    d = ImageDraw.Draw(mask)
    for _ in range(count):
        cx = rng.uniform(0, w)
        s = size * rng.uniform(0.55, 1.45)
        floor = base + rng.uniform(-rise, rise) * 0.25
        puffs = []
        for k in range(int(7 + s / 4)):
            dx = rng.uniform(-1.9, 1.9) * s
            lift = (1 - (dx / (2.0 * s)) ** 2) * s * rng.uniform(0.5, 1.25)
            r = s * rng.uniform(0.34, 0.62)
            puffs.append((dx, floor - lift * 0.8, r))
        for shift in (0, w, 2 * w):
            for dx, y, r in puffs:
                d.ellipse([cx + dx + shift - r, y - r, cx + dx + shift + r, y + r], fill=255)
            d.rectangle([cx + shift - 1.9 * s, floor - s * 0.3, cx + shift + 1.9 * s, floor], fill=255)
    m = np.array(mask.crop((w, 0, 2 * w, h))) > 0
    yy = np.mgrid[0:h, 0:w][0]
    m &= yy <= base + rise * 0.25 + 1
    if sea:
        m |= yy > base - 2
    out = tones(m, palette, (max(2, int(size * 0.34)), max(2, int(size * 0.3)), max(1, int(size * 0.09))), alpha)
    # ordered dithering between body and shadow softens the step
    edge = shaded(m, max(3, int(size * 0.5))) & ~shaded(m, max(2, int(size * 0.34)))
    checker = (np.indices((h, w)).sum(0) % 2 == 0)
    out[edge & checker] = (*palette[0], alpha)
    if sea:
        deep = (yy > base + 6) & m
        t_ = np.clip((yy - base - 6) / max(1, h - base - 6), 0, 1)
        mix = np.clip(t_ * 1.6 + np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w] * 0.5, 0, 1)[..., None]
        fade = np.array(palette[1])[None, None, :] * (1 - mix) + np.array(palette[0])[None, None, :] * mix
        out[..., :3] = np.where(deep[..., None], fade, out[..., :3])
    return rgba(out)


def rays(count, seed, color, strength, cx, cy):
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W]
    ang = np.arctan2(yy - cy, xx - cx)
    dist = np.hypot(xx - cx, yy - cy)
    a = np.zeros((H, W))
    for center in np.linspace(0.6, 3.0, count) + rng.uniform(-0.1, 0.1, count):
        width = rng.uniform(0.025, 0.075)
        a = np.maximum(a, np.clip(1 - np.abs(ang - center) / width, 0, 1))
    a *= np.clip(1 - dist / 520, 0, 1) * np.clip(dist / 46, 0, 1) * strength
    a = np.round((a + np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W] * 8) / 8) * 8
    out = np.zeros((H, W, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def sun():
    img = radial(190, (255, 236, 180), 2.0, 255)
    d = ImageDraw.Draw(img)
    d.ellipse([70, 70, 120, 120], fill=(255, 246, 214, 255))
    d.ellipse([74, 74, 116, 116], fill=(255, 253, 240, 255))
    return img


# ------------------------------------------------------------------------------------------------ land
ROCK = [(74, 56, 92), (134, 92, 96), (190, 136, 110), (236, 190, 140)]
GRASS = [(40, 110, 86), (78, 168, 84), (150, 214, 92), (214, 244, 130)]
GREEN = [(34, 98, 84), (60, 150, 86), (128, 204, 92), (206, 240, 128)]
GOLD = [(150, 78, 60), (222, 138, 60), (250, 196, 84), (255, 238, 160)]
ROSE = [(150, 70, 120), (222, 116, 160), (250, 170, 196), (255, 222, 228)]
TEAL = [(30, 86, 104), (48, 140, 140), (104, 200, 176), (190, 240, 214)]


def land(seed, w, depth, pad=46, spikes=5, lip=5):
    """A floating island: returns (image, ground line per column). The top is nearly flat, the rock tapers in spikes."""
    rng = np.random.default_rng(seed)
    h = pad + depth + 8
    top = pad + np.round(noise1d(rng, w, max(12, w // 5), 3) * 1.6).astype(int)
    xs = np.arange(w)
    u = (xs - w / 2) / (w / 2 - 2)
    body = depth * 0.5 * np.clip(1 - np.abs(u) ** 2.6, 0, 1) ** 0.6
    under = body.copy()
    for _ in range(spikes):
        c = rng.uniform(0.18, 0.82) * w
        half = rng.uniform(0.07, 0.17) * w
        reach = depth * rng.uniform(0.5, 1.0) * (1 - abs(c - w / 2) / (w / 2)) ** 0.5
        under = np.maximum(under, body * 0.6 + reach * np.clip(1 - np.abs(xs - c) / half, 0, 1) ** 1.25)
    under += noise1d(rng, w, 7, 2) * 2.2
    yy, xx = np.mgrid[0:h, 0:w]
    rock = (yy >= top[None, :]) & (yy < (top + under)[None, :]) & (np.abs(u) < 1)[None, :]
    out = tones(rock, ROCK, (max(3, w // 12), max(2, w // 18), 1))
    # strata: darker seams every few pixels, bent by noise
    bend = noise2d(np.random.default_rng(seed + 7), w, h, 16)
    seam = (((yy - top[None, :]) + bend * 10).astype(int) % 7 == 0) & rock
    out[seam, :3] *= 0.82
    crack = (noise2d(np.random.default_rng(seed + 9), w, h, 6) > 0.72) & rock & ~lit(rock, 2)
    out[crack, :3] *= 0.9
    # grass cap, hanging over the rock in scallops
    drip = lip + np.round(1.8 * np.sin(xs * 0.9 + seed) + 1.2 * np.sin(xs * 0.37)).astype(int)
    cap = (yy >= top[None, :] - 2) & (yy < (top + np.maximum(2, drip))[None, :]) & (np.abs(u) < 1.02)[None, :]
    out[cap] = (*GRASS[1], 255)
    out[cap & (yy >= (top + np.maximum(2, drip) - 2)[None, :])] = (*GRASS[0], 255)
    out[cap & (yy <= top[None, :] - 1)] = (*GRASS[2], 255)
    out[cap & (yy == top[None, :] - 2) & ((xx + seed) % 3 != 0)] = (*GRASS[3], 255)
    img = rgba(out)
    d = ImageDraw.Draw(img)
    # vines and roots hang under the lip
    for _ in range(max(3, w // 14)):
        x = int(rng.integers(4, w - 4))
        length = int(rng.integers(6, max(8, int(under[x] * 0.7) + 2)))
        y0 = int(top[x] + drip[x])
        for k in range(length):
            sway_x = x + int(round(math.sin(k * 0.5 + x) * 0.8))
            d.point((sway_x, y0 + k), fill=(*GRASS[0 if k % 3 else 1], 255))
        d.point((x + 1, y0 + length - 2), fill=(*GRASS[2], 255))
    return img, top


def canopy(d_img, cx, cy, r, palette, seed, squash=0.8):
    """A crown of leaves made of overlapping clumps, lit from the sun side."""
    rng = np.random.default_rng(seed)
    w, h = d_img.size
    mask = Image.new("L", (w, h))
    d = ImageDraw.Draw(mask)
    for _ in range(int(9 + r / 2)):
        a, k = rng.uniform(0, 2 * math.pi), rng.uniform(0, 1) ** 0.6
        px, py = cx + math.cos(a) * r * k, cy + math.sin(a) * r * k * squash
        pr = r * rng.uniform(0.3, 0.5)
        d.ellipse([px - pr, py - pr, px + pr, py + pr], fill=255)
    m = np.array(mask) > 0
    art = tones(m, palette, (max(2, int(r * 0.3)), max(2, int(r * 0.42)), max(1, int(r * 0.14))))
    speck = (np.random.default_rng(seed + 1).random((h, w)) > 0.9) & m & ~lit(m, max(1, int(r * 0.14)))
    art[speck & ~shaded(m, max(2, int(r * 0.3))), :3] = palette[2]
    art[speck & shaded(m, max(2, int(r * 0.3))), :3] = palette[1]
    d_img.alpha_composite(outline(rgba(art)))


def trunk(d, x, ground, height, width, lean=0):
    d.polygon([(x - width, ground + 2), (x - width * 0.45 + lean, ground - height), (x + width * 0.45 + lean, ground - height),
               (x + width, ground + 2)], fill=(98, 64, 70, 255), outline=OUT)
    d.line([(x + width * 0.35, ground), (x + width * 0.2 + lean, ground - height + 2)], fill=(150, 100, 84, 255))


def tree(img, x, ground, r, palette, seed):
    d = ImageDraw.Draw(img)
    trunk(d, x, ground, int(r * 1.3), max(1.5, r / 6))
    canopy(img, x, ground - int(r * 1.75), r, palette, seed)


def great_tree(img, x, ground, r, seed):
    """The landmark: a broad trunk with two boughs and three crowns."""
    d = ImageDraw.Draw(img)
    trunk(d, x, ground, int(r * 1.05), r * 0.26, lean=3)
    for side, reach in ((-1, 0.9), (1, 0.75)):
        d.line([(x + 3, ground - r * 0.8), (x + side * r * reach, ground - r * 1.35)], fill=(98, 64, 70, 255), width=4)
        d.line([(x + 3, ground - r * 0.8 - 1), (x + side * r * reach, ground - r * 1.35 - 1)], fill=(150, 100, 84, 255))
    for k in range(4):                                         # roots gripping the ground
        rx = x + (k - 1.5) * r * 0.22
        d.line([(rx, ground - 3), (rx + (k - 1.5) * 3, ground + 2)], fill=(98, 64, 70, 255), width=2)
    canopy(img, x - int(r * 0.85), ground - int(r * 1.45), int(r * 0.62), GOLD, seed + 1)
    canopy(img, x + int(r * 0.8), ground - int(r * 1.5), int(r * 0.58), GOLD, seed + 2)
    canopy(img, x + 4, ground - int(r * 1.95), r, GOLD, seed)


def tower(d, x, ground, hgt=58):
    """Stone watchtower; its window glows and its flag is a separate animated layer."""
    stone, dark, light = (206, 198, 208, 255), (150, 140, 170, 255), (240, 234, 232, 255)
    d.polygon([(x - 10, ground + 2), (x - 8, ground - hgt), (x + 8, ground - hgt), (x + 10, ground + 2)], fill=stone, outline=OUT)
    d.polygon([(x - 9, ground + 1), (x - 7, ground - hgt + 1), (x - 3, ground - hgt + 1), (x - 4, ground + 1)], fill=dark)
    d.line([(x + 6, ground - hgt + 2), (x + 8, ground)], fill=light)
    for row in range(ground - hgt + 7, ground, 7):
        for k, bx in enumerate(range(x - 7, x + 8, 5)):
            d.line([(bx + (row // 7 % 2) * 2, row), (bx + (row // 7 % 2) * 2 + 2, row)], fill=dark)
    d.rectangle([x - 11, ground - hgt - 4, x + 11, ground - hgt], fill=stone, outline=OUT)
    for bx in (x - 11, x - 4, x + 4):
        d.rectangle([bx, ground - hgt - 8, bx + 4, ground - hgt - 4], fill=stone, outline=OUT)
    d.polygon([(x - 9, ground - hgt - 8), (x, ground - hgt - 28), (x + 9, ground - hgt - 8)], fill=(52, 128, 150, 255), outline=OUT)
    d.line([(x + 1, ground - hgt - 25), (x + 7, ground - hgt - 9)], fill=(120, 206, 204, 255))
    d.line([(x, ground - hgt - 28), (x, ground - hgt - 40)], fill=OUT)
    d.rectangle([x - 3, ground - hgt + 12, x + 2, ground - hgt + 21], fill=(255, 214, 110, 255), outline=OUT)
    d.line([(x - 2, ground - hgt + 13), (x - 2, ground - hgt + 20)], fill=(255, 246, 190, 255))
    d.rectangle([x - 3, ground - 11, x + 3, ground + 1], fill=(104, 66, 70, 255), outline=OUT)
    d.rectangle([x - 2, ground - 34, x + 1, ground - 29], fill=(60, 52, 90, 255))


def cottage(d, x, ground, s=1.0, roof=(214, 84, 82)):
    wall, shade = (244, 226, 190, 255), (206, 176, 160, 255)
    d.rectangle([x, ground - 13 * s, x + 22 * s, ground + 1], fill=wall, outline=OUT)
    d.rectangle([x + 1, ground - 12 * s, x + 6 * s, ground], fill=shade)
    d.polygon([(x - 4 * s, ground - 13 * s), (x + 11 * s, ground - 27 * s), (x + 26 * s, ground - 13 * s)], fill=(*roof, 255), outline=OUT)
    d.line([(x + 12 * s, ground - 25 * s), (x + 23 * s, ground - 14 * s)], fill=tuple(min(255, int(c * 1.3)) for c in roof) + (255,))
    d.rectangle([x + 16 * s, ground - 26 * s, x + 19 * s, ground - 18 * s], fill=(160, 140, 156, 255), outline=OUT)
    d.rectangle([x + 4 * s, ground - 9 * s, x + 9 * s, ground - 4 * s], fill=(255, 220, 120, 255), outline=OUT)
    d.rectangle([x + 13 * s, ground - 9 * s, x + 18 * s, ground + 1], fill=(120, 78, 72, 255), outline=OUT)


def flowers(d, top, x0, x1, rng, count):
    for _ in range(count):
        x = int(rng.integers(x0, x1))
        col = [(255, 240, 130), (255, 156, 190), (255, 255, 255), (170, 196, 255)][int(rng.integers(0, 4))]
        d.point((x, int(top[x]) - 4), fill=(*col, 255))
        d.point((x, int(top[x]) - 3), fill=(*GRASS[0], 255))


def bridge(d, x0, y0, x1, y1, sag=9):
    """Rope bridge between two ledges of the same picture."""
    steps = int(abs(x1 - x0))
    for k in range(steps + 1):
        u = k / steps
        x, y = x0 + (x1 - x0) * u, y0 + (y1 - y0) * u + math.sin(u * math.pi) * sag
        d.point((x, y), fill=(120, 84, 72, 255))
        d.point((x, y - 6), fill=(214, 190, 150, 255))
        if k % 4 == 0:
            d.line([(x, y - 6), (x, y)], fill=(170, 132, 104, 255))
        if k % 2 == 0:
            d.point((x, y + 1), fill=(190, 150, 110, 255))


def main_island():
    """The hero picture: a great island joined by a bridge to a smaller one. Returns the image and anchor points."""
    big, top_b = land(31, 250, 150, pad=132, spikes=6, lip=6)
    small, top_s = land(44, 84, 62, pad=40, spikes=3, lip=5)
    img = blank(366, big.height + 4)
    ox, oy = 116, 0                                             # the big island sits to the right
    sx, sy = 0, 132 - 40 + 22                                   # the small one lower, to the left
    img.alpha_composite(outline(small), (sx, sy))
    d = ImageDraw.Draw(img)
    rng = np.random.default_rng(5)
    ground_s = lambda x: sy + int(top_s[x])
    tree(img, sx + 26, ground_s(26) - 1, 13, ROSE, 3)
    cottage(d, sx + 44, ground_s(52) - 1, 0.8, roof=(72, 140, 168))
    flowers(d, top_s + sy, 6, 78, rng, 12) if False else None
    base = blank(*img.size)
    base.alpha_composite(outline(big), (ox, oy))
    img.alpha_composite(base)
    d = ImageDraw.Draw(img)
    ground = lambda x: oy + int(top_b[x - ox])
    bridge(d, sx + 80, ground_s(80) - 1, ox + 6, ground(ox + 6) - 1)
    great_tree(img, ox + 78, ground(ox + 78) - 1, 44, 8)
    d = ImageDraw.Draw(img)
    cottage(d, ox + 132, ground(ox + 140) - 1, 1.15)
    tree(img, ox + 30, ground(ox + 30) - 1, 13, GREEN, 5)
    tree(img, ox + 226, ground(ox + 226) - 1, 11, TEAL, 6)
    d = ImageDraw.Draw(img)
    tower(d, ox + 196, ground(ox + 196) - 1)
    for x in range(ox + 104, ox + 130, 7):                      # fence
        d.line([(x, ground(x) - 7), (x, ground(x))], fill=(170, 124, 96, 255), width=2)
    d.line([(ox + 104, ground(ox + 110) - 5), (ox + 128, ground(ox + 124) - 5)], fill=(214, 170, 124, 255))
    for x in range(ox + 12, ox + 240):                          # flowers
        if rng.random() < 0.2:
            col = [(255, 240, 130), (255, 156, 190), (255, 255, 255), (170, 196, 255)][int(rng.integers(0, 4))]
            d.point((x, ground(x) - 3), fill=(*col, 255))
    for k, x in enumerate((ox + 60, ox + 92, ox + 150, ox + 178)):  # crystals under the rock
        y = ground(x) + 34 + k * 9
        d.polygon([(x, y), (x + 3, y + 4), (x, y + 11), (x - 3, y + 4)], fill=(120, 236, 232, 255), outline=(40, 110, 140, 255))
        d.point((x - 1, y + 3), fill=(255, 255, 255, 255))
    anchors = {"tower": (ox + 196, ground(ox + 196) - 1), "fall_a": (ox + 14, ground(ox + 20) + 3),
               "fall_b": (ox + 232, ground(ox + 236) + 3), "fall_s": (sx + 66, ground_s(70) + 3),
               "crystals": (ox + 50, ground(ox + 50) + 30)}
    return img, anchors


def flag(frames=8, w=22, h=14):
    out = []
    for f in range(frames):
        img = blank(w, h)
        d = ImageDraw.Draw(img)
        for x in range(w - 2):
            y = 3 + math.sin(x * 0.55 - f / frames * 2 * math.pi) * (1 + x * 0.09)
            taper = 7 - x * 0.2
            d.line([(x, y), (x, y + taper)], fill=(238, 86, 92, 255) if x % 7 < 5 else (255, 214, 120, 255))
            d.point((x, y), fill=(255, 160, 150, 255))
        out.append(img)
    return stack(out)


def waterfall(w, h, frames=12, seed=4):
    rng = np.random.default_rng(seed)
    streaks = [(int(rng.integers(1, w - 1)), int(rng.integers(0, 48)), int(rng.integers(6, 20))) for _ in range(w * 2)]
    out = []
    for f in range(frames):
        a = np.zeros((h, w, 4))
        for y in range(h):
            fade = min(1.0, (h - y) / (h * 0.5))
            widen = min(2, int(y / h * 3))
            a[y, 2 - widen:w - 2 + widen] = (104, 190, 240, 215 * fade)
            a[y, 2 - widen] = (70, 150, 220, 215 * fade)
        for x, phase, n in streaks:
            for start in range(phase + f * 4 - 48, h, 48):
                for k in range(n):
                    y = start + k
                    if 0 <= y < h:
                        a[y, x] = (236, 250, 255, 255 * min(1.0, (h - y) / (h * 0.5)))
        out.append(rgba(a))
    return stack(out)


def balloon(colors, size=1.0, seed=0):
    """A hot-air balloon with coloured gores."""
    w, h = int(46 * size), int(74 * size)
    a = np.zeros((h, w, 4))
    cx, cy, rx, ry = w / 2, h * 0.36, w * 0.46, h * 0.34
    yy, xx = np.mgrid[0:h, 0:w] + 0.5
    # envelope: an ellipse narrowing to the mouth
    below = np.clip((yy - cy) / (h * 0.62 - cy), 0, 1)
    half = np.where(yy <= cy, rx * np.sqrt(np.clip(1 - ((yy - cy) / ry) ** 2, 0, 1)),
                    rx * (1 - below ** 1.8 * 0.78) * (yy < h * 0.62))
    inside = np.abs(xx - cx) < half
    u = np.where(half > 0, (xx - cx) / np.maximum(half, 0.01), 0)
    gore = np.floor((np.arcsin(np.clip(u, -1, 1)) / math.pi + 0.5) * 7.999).astype(int)
    cols = np.array(colors)[gore % len(colors)].astype(float)
    cols *= (0.78 + 0.34 * (u * 0.5 + 0.5))[..., None]         # rounder: darker away from the sun
    cols *= np.where(yy < cy - ry * 0.45, 1.1, 1.0)[..., None]
    a[..., :3] = np.round(np.clip(cols, 0, 255) / 10) * 10
    a[..., 3] = inside * 255
    band = inside & (np.abs(yy - cy - ry * 0.25) < 1.6 * size)
    a[band, :3] = (255, 236, 170)
    img = outline(rgba(a))
    d = ImageDraw.Draw(img)
    by = int(h * 0.82)
    for dx in (-0.2, 0.2):
        d.line([(cx + dx * w * 0.9, h * 0.62), (cx + dx * w * 0.45, by)], fill=OUT)
    d.rectangle([cx - w * 0.11, by, cx + w * 0.11, by + h * 0.1], fill=(170, 116, 84, 255), outline=OUT)
    d.line([(cx - w * 0.09, by + 2), (cx + w * 0.09, by + 2)], fill=(222, 170, 116, 255))
    return img


def birds(frames=8):
    out = []
    flock = [(14, 18, 0), (36, 9, 2), (34, 30, 4), (58, 16, 1), (60, 38, 5)]
    for f in range(frames):
        img = blank(78, 48)
        d = ImageDraw.Draw(img)
        for x, y, ph in flock:
            lift = math.sin((f + ph) / frames * 2 * math.pi) * 4
            d.line([(x - 6, y - lift), (x - 2, y - lift * 0.3), (x, y + 1), (x + 2, y - lift * 0.3), (x + 6, y - lift)],
                   fill=(54, 54, 104, 255))
            d.point((x, y + 1), fill=(54, 54, 104, 255))
        out.append(img)
    return stack(out)


def leaf_particle():
    img = blank(8, 8)
    d = ImageDraw.Draw(img)
    d.polygon([(1, 6), (2, 2), (6, 1), (5, 5)], fill=(255, 255, 255, 255))
    d.line([(1, 6), (5, 2)], fill=(190, 190, 190, 255))
    return img


def far_island(seed, w, depth, amount, crown):
    img, top = land(seed, w, depth, pad=34, spikes=3, lip=4)
    img = outline(img)
    off = 1
    tree(img, int(w * 0.35) + off, int(top[int(w * 0.35)]), max(5, w // 9), crown, seed)
    tree(img, int(w * 0.68) + off, int(top[int(w * 0.68)]), max(4, w // 12), GREEN, seed + 1)
    return haze(img, amount)


def build():
    sky = gradient([(0, (30, 74, 176)), (0.3, (58, 130, 222)), (0.58, (126, 196, 244)), (0.78, (236, 226, 214)),
                    (0.9, (255, 208, 170)), (1, (252, 176, 160))], 5)
    soft = t("soft", radial(32, (255, 255, 255), 1.7, 255, 0))
    leaf = t("leaf", leaf_particle())
    sx, sy = 566, 92
    far_c = [(150, 170, 226), (196, 206, 244), (236, 232, 248), (255, 244, 226)]
    mid_c = [(160, 172, 232), (214, 222, 250), (246, 246, 255), (255, 250, 232)]
    warm_c = [(190, 164, 214), (240, 214, 226), (255, 240, 232), (255, 252, 240)]
    front_c = [(196, 190, 236), (236, 232, 250), (255, 255, 255), (255, 255, 255)]
    layers = [
        layer(t("sky", sky), 0.02),
        layer(t("sun", sun()), 0.04, (sx - 95, sy - 95, 190, 190), pulse=pulse(0.1, 6)),
        layer(t("rays_a", rays(9, 1, (255, 240, 196), 64, sx, sy)), 0.07, additive=True, sway=sway(4, 14, sx, sy),
              pulse=pulse(0.5, 8)),
        layer(t("rays_b", rays(7, 2, (255, 220, 170), 54, sx, sy)), 0.09, additive=True, sway=sway(-5, 19, sx, sy, 0.4),
              pulse=pulse(0.6, 11, 0.5)),
        # towering clouds on the horizon, hardly moving
        layer(t("cloud_towers", cumulus(3, 6, 286, 20, 46, far_c, 255)), 0.08, scrollX=1.2),
        layer(t("cloud_high", cumulus(8, 5, 74, 60, 13, mid_c, 225)), 0.1, scrollX=3),
        layer(t("cloud_sea_far", cumulus(4, 16, 300, 10, 22, warm_c, 255, sea=True)), 0.16, scrollX=3.5),
    ]
    far = [(11, 70, 46, 0.5, 250, 108, GREEN, 0.22), (12, 50, 32, 0.6, 352, 70, ROSE, 0.2),
           (13, 86, 56, 0.4, 208, 196, TEAL, 0.3), (14, 44, 30, 0.55, 630, 150, GOLD, 0.26)]
    for i, (seed, w, depth, amount, x, y, crown, d_) in enumerate(far):
        img = far_island(seed, w, depth, amount, crown)
        layers.append(layer(t(f"island_far_{i}", img), d_, (x, y, img.width, img.height), drift=drift(2, 4, 7 + i * 1.9, i * 0.27)))
    flock = t("birds", birds())
    layers += [
        layer(flock, 0.28, (60, 70, 78, 48), frames=8, frameMillis=95, scrollX=15, drift=drift(0, 7, 9)),
        layer(t("balloon_far", haze(balloon([(240, 96, 96), (255, 226, 150)], 0.55), 0.35)), 0.3, (170, 150, 25, 40),
              scrollX=-2.5, drift=drift(0, 5, 12)),
        layer(t("cloud_mid", cumulus(5, 6, 214, 50, 20, mid_c, 240)), 0.34, scrollX=-5),
        layer(t("balloon_mid", haze(balloon([(64, 150, 196), (250, 244, 230), (255, 190, 90)], 0.8), 0.15)), 0.45,
              (392, 22, 36, 59), scrollX=4, drift=drift(0, 7, 10, 0.3)),
    ]
    # the main island, its bridge and what moves with it
    art, at = main_island()
    ix, iy = 296, 48
    move = drift(0, 5, 11)
    fa, fb, fs, tw = at["fall_a"], at["fall_b"], at["fall_s"], at["tower"]
    layers += [
        layer(t("island_main", art), 0.8, (ix, iy, art.width, art.height), drift=move),
        layer(t("fall_a", waterfall(13, 190)), 0.8, (ix + fa[0], iy + fa[1], 13, 190), frames=12, frameMillis=70, drift=move),
        layer(t("fall_b", waterfall(9, 170, seed=9)), 0.8, (ix + fb[0], iy + fb[1], 9, 170), frames=12, frameMillis=60, drift=move),
        layer(t("fall_s", waterfall(7, 150, seed=6)), 0.8, (ix + fs[0], iy + fs[1], 7, 150), frames=12, frameMillis=75, drift=move),
        layer(t("flag", flag()), 0.8, (ix + tw[0] + 1, iy + tw[1] - 58 - 40, 22, 14), frames=8, frameMillis=90, drift=move),
        layer(t("window_glow", radial(40, (255, 214, 120), 1.6, 200)), 0.8, (ix + tw[0] - 20, iy + tw[1] - 58 - 4, 40, 40),
              additive=True, pulse=pulse(0.5, 3.2), drift=move),
        emitter("twinkle", (ix + 150, iy + 170, 150, 70), 14, ["B8FFF8", "FFFFFF"], 1.6, 5, 0.8, soft, additive=True),
        # mist where the falls meet the clouds
        emitter("rise", (ix + fa[0] - 22, 312, 56, 44), 12, ["FFFFFF"], 9, 16, 0.85, soft, opacity=0.75),
        emitter("rise", (ix + fb[0] - 16, 306, 40, 40), 8, ["FFFFFF"], 8, 13, 0.85, soft, opacity=0.65),
    ]
    rock, _ = land(52, 30, 26, pad=10, spikes=2, lip=3)
    stone = t("rock_small", outline(rock))
    layers += [
        layer(stone, 0.9, (276, 236, rock.width, rock.height), drift=drift(2, 7, 6.5, 0.2)),
        layer(stone, 1.0, (598, 262, rock.width, rock.height), drift=drift(-2, 6, 8, 0.6)),
        layer(t("balloon_near", balloon([(236, 84, 100), (255, 220, 120), (250, 246, 236)], 1.25)), 1.0, (236, 24, 57, 92),
              scrollX=6, drift=drift(0, 9, 9, 0.6)),
        layer(flock, 0.95, (430, 300, 78, 48), frames=8, frameMillis=75, scrollX=-30),
        layer(t("cloud_sea_mid", cumulus(7, 13, 338, 8, 26, mid_c, 255, sea=True)), 1.05, scrollX=-9),
        emitter("fall", (220, -10, 460, 380), 26, ["F6C254", "E8903C", "FFE9A0", "B8DC68"], 15, 7, 1.1, leaf),
        emitter("wander", (200, 60, 460, 250), 30, ["FFF8C8", "FFFFFF"], 0.6, 5, 1.15, soft, additive=True),
        emitter("drift", (0, 30, 672, 250), 26, ["FFFFFF"], 50, 1, 1.2, opacity=0.7),
        layer(t("cloud_sea_front", cumulus(9, 8, 362, 5, 36, front_c, 255, sea=True)), 1.3, scrollX=-22),
    ]
    buttons(N, (38, 78, 140), (58, 124, 190), (140, 196, 232), (255, 236, 160), (255, 244, 190), (255, 255, 255))
    colors = {"veil": "0E2A5C", "veilAlpha": 96, "text": "FFFFFF", "textHover": "FFEFA0", "textDisabled": "A8B8CC",
              "subtitle": "FFFFFF", "rule": "FFD884", "ruleShadow": "1C3C70", "brandText": "243C6C", "versionText": "34507C"}
    cursor = {"trail": ["FFFFFF", "FFEFA0", "B8F0FF"], "burst": ["FFEFA0", "FF9CC4", "8CE070", "7AC8FF", "FFFFFF"],
              "light": soft, "lightSize": 120, "tint": "FFD884"}
    art_logo = logo(N, (255, 255, 255), (255, 228, 126), (242, 130, 70), (36, 44, 96), (255, 250, 214))
    return theme(N, N, art_logo, colors, layers, "1E4AB0", cursor)
