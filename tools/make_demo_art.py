#!/usr/bin/env python3
"""Generates the placeholder artwork of the demo (needs Pillow and numpy): python tools/make_demo_art.py"""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "demo", "resources", "assets", "proscenium_demo", "textures", "gui")
W, H = 512, 288
rng = np.random.default_rng(7)


def save(img, *path):
    target = os.path.join(ROOT, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    img.save(target)


def ridge(color, base, amp, period, trees=False):
    img = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(img)
    phase = rng.uniform(0, 6)
    for x in range(W):
        y = int(base + amp * math.sin(x / period + phase) + amp * 0.4 * math.sin(x / (period * 0.37) + phase * 2))
        y = y // 2 * 2
        d.line([(x, y), (x, H)], fill=color)
        if trees and x % 9 == 0:
            top = y - int(rng.integers(8, 22))
            for k in range(top, y + 2):
                half = (k - top) // 3
                d.line([(x - half, k), (x + half, k)], fill=color)
    return img


t = np.linspace(0, 1, H)[:, None, None]
sky = (np.array([14, 12, 30]) * (1 - t) + np.array([70, 44, 84]) * t).repeat(W, 1)
sky = Image.fromarray((sky // 4 * 4).astype(np.uint8)).convert("RGBA")
d = ImageDraw.Draw(sky)
for _ in range(220):
    x, y = int(rng.integers(0, W)), int(rng.integers(0, H * 2 // 3))
    d.point((x, y), fill=(255, 244, 220, int(rng.integers(90, 255))))
d.ellipse([392, 42, 428, 78], fill=(244, 232, 200))
d.ellipse([404, 38, 438, 72], fill=(30, 22, 48))
save(sky, "title", "bg_sky.png")
save(ridge((44, 32, 66, 255), 190, 18, 46), "title", "bg_hills.png")

camp = ridge((26, 22, 42, 255), 232, 4, 70, trees=False)
d = ImageDraw.Draw(camp)
d.polygon([(396, 232), (428, 196), (462, 232)], fill=(112, 72, 52))
d.polygon([(420, 232), (428, 210), (438, 232)], fill=(36, 24, 30))
for dx, h, c in ((-8, 14, (255, 130, 50)), (-2, 22, (255, 170, 60)), (5, 12, (255, 220, 120))):
    d.polygon([(366 + dx - 6, 230), (366 + dx, 230 - h), (366 + dx + 6, 230)], fill=c)
d.line([(352, 231), (380, 227)], fill=(70, 44, 32), width=4)
d.line([(352, 227), (380, 231)], fill=(54, 34, 26), width=4)
save(camp, "title", "bg_camp.png")
save(ridge((12, 10, 22, 255), 268, 6, 30, trees=True), "title", "bg_front.png")

yy, xx = np.mgrid[0:96, 0:128]
a = np.clip(1 - np.hypot((xx - 64) / 64, (yy - 52) / 46), 0, 1) ** 2
glow = np.zeros((96, 128, 4), np.uint8)
glow[..., :3] = (255, 150, 60)
glow[..., 3] = (a * 150).astype(np.uint8)
save(Image.fromarray(glow, "RGBA"), "title", "glow.png")

# logo: blocky letters on a 5x7 grid
FONT = {"P": "1110 1001 1001 1110 1000 1000 1000", "R": "1110 1001 1001 1110 1010 1001 1001", "O": "0110 1001 1001 1001 1001 1001 0110",
        "S": "0111 1000 1000 0110 0001 0001 1110", "C": "0111 1000 1000 1000 1000 1000 0111", "E": "1111 1000 1000 1110 1000 1000 1111",
        "N": "1001 1101 1101 1011 1011 1001 1001", "I": "111 010 010 010 010 010 111", "U": "1001 1001 1001 1001 1001 1001 0110",
        "M": "10001 11011 10101 10101 10001 10001 10001"}
logo = Image.new("RGBA", (198, 40))
d = ImageDraw.Draw(logo)
widths = [len(FONT[c].split()[0]) for c in "PROSCENIUM"]
cell = 4
x = (198 - (sum(widths) * cell + 9 * cell)) // 2
for c, w in zip("PROSCENIUM", widths):
    for r, row in enumerate(FONT[c].split()):
        for k, bit in enumerate(row):
            if bit == "1":
                px, py = x + k * cell, 5 + r * cell
                d.rectangle([px + 2, py + 2, px + cell + 1, py + cell + 1], fill=(20, 10, 24, 255))
                d.rectangle([px, py, px + cell - 1, py + cell - 1], fill=(255, 214 - r * 14, 132 - r * 10, 255))
    x += (w + 1) * cell
save(logo, "title", "logo.png")

# buttons (nine-slice sprites) and 16x16 icons
for name, fill, edge in (("button", (38, 28, 48), (122, 94, 68)), ("button_highlighted", (62, 40, 60), (255, 196, 110)),
                         ("button_disabled", (30, 28, 36), (74, 70, 80))):
    img = Image.new("RGBA", (170, 22))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 169, 21], fill=(10, 6, 14, 255))
    d.rectangle([1, 1, 168, 20], fill=edge + (255,))
    d.rectangle([3, 3, 166, 18], fill=fill + (235,))
    save(img, "sprites", "title", name + ".png")
    meta = {"gui": {"scaling": {"type": "nine_slice", "width": 170, "height": 22, "border": 4}}}
    with open(os.path.join(ROOT, "sprites", "title", name + ".png.mcmeta"), "w", newline="\n") as f:
        json.dump(meta, f, indent=2)

C = (255, 224, 160, 255)
ICONS = {
    "singleplayer": lambda d: (d.ellipse([5, 1, 10, 6], fill=C), d.rectangle([3, 8, 12, 14], fill=C)),
    "multiplayer": lambda d: (d.ellipse([2, 2, 6, 6], fill=C), d.rectangle([1, 8, 7, 14], fill=C), d.ellipse([9, 4, 13, 8], fill=C), d.rectangle([8, 10, 14, 14], fill=C)),
    "mods": lambda d: [d.rectangle([x, y, x + 5, y + 5], fill=C) for x, y in ((2, 2), (9, 2), (2, 9), (9, 9))],
    "options": lambda d: [(d.line([(2, y), (13, y)], fill=C), d.rectangle([x, y - 1, x + 2, y + 1], fill=C)) for x, y in ((4, 3), (9, 8), (5, 13))],
    "quit": lambda d: (d.line([(3, 3), (12, 12)], fill=C, width=3), d.line([(12, 3), (3, 12)], fill=C, width=3)),
    "realms": lambda d: (d.polygon([(1, 8), (8, 1), (14, 8)], fill=C), d.rectangle([4, 8, 11, 14], fill=C)),
    "language": lambda d: (d.ellipse([1, 1, 14, 14], outline=C), d.line([(1, 7), (14, 7)], fill=C), d.ellipse([5, 1, 10, 14], outline=C)),
    "accessibility": lambda d: (d.ellipse([6, 1, 9, 4], fill=C), d.line([(2, 6), (13, 6)], fill=C, width=2), d.line([(8, 6), (8, 10)], fill=C, width=2), d.line([(8, 10), (4, 15)], fill=C, width=2), d.line([(8, 10), (12, 15)], fill=C, width=2)),
}
for name, draw in ICONS.items():
    img = Image.new("RGBA", (16, 16))
    draw(ImageDraw.Draw(img))
    save(img, "sprites", "title", "icon_" + name + ".png")
