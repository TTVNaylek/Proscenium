#!/usr/bin/env python3
"""
Generates the artwork and the theme files of the built-in showcase (needs Pillow and numpy):

    python tools/make_showcase_art.py

Everything is drawn by code, so the showcase carries no third party asset.
"""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "proscenium")
TEXTURES = os.path.join(ASSETS, "textures", "showcase")
W, H = 512, 288
rng = np.random.default_rng(11)


def save(img, *path):
    target = os.path.join(TEXTURES, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    img.save(target, optimize=True)


def rgba(array):
    return Image.fromarray(np.clip(array, 0, 255).astype(np.uint8), "RGBA")


def gradient(stops, step=3, height=H, width=W):
    """Vertical gradient with ordered dithering, which keeps a pixel art look."""
    ys = np.linspace(0, 1, height)
    channels = [np.interp(ys, [s[0] for s in stops], [s[1][c] for s in stops]) for c in range(3)]
    img = np.stack(channels, axis=1)[:, None, :].repeat(width, 1)
    bayer = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0 - 0.5
    img = img + np.tile(bayer, (height // 4 + 1, width // 4 + 1))[:height, :width, None] * step
    img = np.round(img / step) * step
    return rgba(np.dstack([img, np.full((height, width), 255)]))


def radial(size, power=2.0, strength=255, color=(255, 255, 255)):
    yy, xx = np.mgrid[0:size, 0:size] + 0.5
    d = np.hypot(xx - size / 2, yy - size / 2) / (size / 2)
    out = np.zeros((size, size, 4))
    out[..., :3] = color
    out[..., 3] = np.clip(1 - d, 0, 1) ** power * strength
    return rgba(out)


def periodic(x, terms):
    """Sum of sines whose periods divide the width: the result tiles horizontally."""
    return sum(a * np.sin(2 * math.pi * n * x / W + p) for a, n, p in terms)


def ridge(base, terms, color, light=None, jag=0.0, step=2):
    xs = np.arange(W)
    line = base + periodic(xs, terms)
    if jag:
        noise = np.convolve(rng.uniform(-jag, jag, W + 8), np.ones(5) / 5, "same")[:W]
        line = line + noise
    line = (line // step * step).astype(int)
    img = np.zeros((H, W, 4))
    for x in range(W):
        img[line[x]:, x] = (*color, 255)
        if light is not None:
            img[line[x]:line[x] + 2, x] = (*light, 255)
    return img, line


def pine(draw, x, ground, height, color):
    for k in range(height):
        half = int(k / height * height * 0.34) + (1 if k % 5 < 3 else 0)
        draw.line([(x - half, ground - height + k), (x + half, ground - height + k)], fill=color)
    draw.rectangle([x - 1, ground, x + 1, ground + 3], fill=color)


def glow_from(img, radius, gain):
    blurred = np.array(img.filter(ImageFilter.GaussianBlur(radius))).astype(float)
    blurred[..., 3] *= gain
    return rgba(blurred)


# ---------------------------------------------------------------------------- logo, buttons, icons
FONT = {"P": "1110 1001 1001 1110 1000 1000 1000", "R": "1110 1001 1001 1110 1010 1001 1001", "O": "0110 1001 1001 1001 1001 1001 0110",
        "S": "0111 1000 1000 0110 0001 0001 1110", "C": "0111 1000 1000 1000 1000 1000 0111", "E": "1111 1000 1000 1110 1000 1000 1111",
        "N": "1001 1101 1101 1011 1011 1001 1001", "I": "111 010 010 010 010 010 111", "U": "1001 1001 1001 1001 1001 1001 0110",
        "M": "10001 11011 10101 10101 10001 10001 10001"}


def logo(scene, top, bottom, edge):
    cell = 4
    widths = [len(FONT[c].split()[0]) for c in "PROSCENIUM"]
    mask = Image.new("L", (198, 44))
    d = ImageDraw.Draw(mask)
    x = (198 - (sum(widths) * cell + 9 * cell)) // 2
    for c, w in zip("PROSCENIUM", widths):
        for r, row in enumerate(FONT[c].split()):
            for k, bit in enumerate(row):
                if bit == "1":
                    d.rectangle([x + k * cell, 7 + r * cell, x + (k + 1) * cell - 1, 7 + (r + 1) * cell - 1], fill=255)
        x += (w + 1) * cell
    m = np.array(mask) > 0
    outline = np.array(mask.filter(ImageFilter.MaxFilter(5))) > 0
    shadow = np.roll(outline, (3, 2), (0, 1))
    img = np.zeros((44, 198, 4))
    img[shadow] = (0, 0, 0, 130)
    img[outline] = (*edge, 255)
    t = np.clip((np.arange(44) - 7) / 27, 0, 1)[:, None, None]
    face = np.array(top) * (1 - t) + np.array(bottom) * t
    face = face.repeat(198, 1)
    img[..., :3][m] = face[m]
    img[..., 3][m] = 255
    upper = m & ~np.roll(m, 1, 0)
    img[..., :3][upper] = (255, 255, 255)
    save(rgba(img), scene, "logo.png")


def buttons(scene, fill, fill_lit, edge, edge_lit, icon):
    for name, body, border, lit in (("button", fill, edge, False), ("button_highlighted", fill_lit, edge_lit, True),
                                    ("button_disabled", (34, 34, 40), (80, 78, 88), False)):
        img = np.zeros((22, 170, 4))
        img[:] = (6, 4, 8, 230)
        img[1:-1, 1:-1] = (*border, 255)
        t = np.linspace(0, 1, 16)[:, None, None]
        img[3:-3, 3:-3, :3] = np.array(body) * (1.25 - 0.5 * t)
        img[3:-3, 3:-3, 3] = 225
        img[3, 3:-3, :3] = np.minimum(np.array(body) * 1.9, 255)
        for x, y in ((0, 0), (169, 0), (0, 21), (169, 21)):
            img[y, x, 3] = 0
        for x, y in ((2, 2), (166, 2), (2, 18), (166, 18)):           # rivets at the corners
            img[y:y + 2, x:x + 2] = (*(edge_lit if lit else tuple(min(255, int(c * 1.35)) for c in border)), 255)
        save(rgba(img), "..", "gui", "sprites", "showcase", scene, name + ".png")
        meta = {"gui": {"scaling": {"type": "nine_slice", "width": 170, "height": 22, "border": 5}}}
        with open(os.path.join(TEXTURES, "..", "gui", "sprites", "showcase", scene, name + ".png.mcmeta"), "w", newline="\n") as f:
            json.dump(meta, f, indent=2)
    c = (*icon, 255)
    shapes = {
        "singleplayer": lambda d: (d.ellipse([5, 1, 10, 6], fill=c), d.rectangle([3, 8, 12, 14], fill=c)),
        "multiplayer": lambda d: (d.ellipse([2, 2, 6, 6], fill=c), d.rectangle([1, 8, 7, 14], fill=c),
                                  d.ellipse([9, 4, 13, 8], fill=c), d.rectangle([8, 10, 14, 14], fill=c)),
        "mods": lambda d: [d.rectangle([x, y, x + 5, y + 5], fill=c) for x, y in ((2, 2), (9, 2), (2, 9), (9, 9))],
        "options": lambda d: [(d.line([(2, y), (13, y)], fill=c), d.rectangle([x, y - 1, x + 2, y + 1], fill=c))
                              for x, y in ((4, 3), (9, 8), (5, 13))],
        "quit": lambda d: (d.line([(3, 3), (12, 12)], fill=c, width=3), d.line([(12, 3), (3, 12)], fill=c, width=3)),
        "realms": lambda d: (d.polygon([(1, 8), (8, 1), (14, 8)], fill=c), d.rectangle([4, 8, 11, 14], fill=c)),
        "language": lambda d: (d.ellipse([1, 1, 14, 14], outline=c), d.line([(1, 7), (14, 7)], fill=c),
                               d.ellipse([5, 1, 10, 14], outline=c)),
        "accessibility": lambda d: (d.ellipse([6, 1, 9, 4], fill=c), d.line([(2, 6), (13, 6)], fill=c, width=2),
                                    d.line([(8, 6), (8, 10)], fill=c, width=2), d.line([(8, 10), (4, 15)], fill=c, width=2),
                                    d.line([(8, 10), (12, 15)], fill=c, width=2)),
    }
    for name, draw in shapes.items():
        img = Image.new("RGBA", (16, 16))
        draw(ImageDraw.Draw(img))
        save(img, "..", "gui", "sprites", "showcase", scene, "icon_" + name + ".png")


def tex(scene, name):
    return "proscenium:textures/showcase/%s/%s.png" % (scene, name)


def area(x, y, w, h):
    return {"x": x, "y": y, "width": w, "height": h}


def theme(scene, colors, layers, cursor):
    data = {
        "brand": "Proscenium", "modId": "proscenium", "subtitleKey": "proscenium.subtitle." + scene,
        "logo": {"texture": tex(scene, "logo"), "width": 198, "height": 44, "bob": 2.0, "shine": True},
        "layout": {"columnPercent": 5, "logoGap": 14, "buttonWidth": 170, "buttonStep": 26, "fadeMillis": 900, "intro": True},
        "buttons": ["singleplayer", "multiplayer", "mods", "options", "quit"],
        "iconButtons": ["realms", "language", "accessibility"],
        "spritePrefix": "proscenium:showcase/%s/" % scene,
        "colors": colors,
        "background": {"width": W, "height": H, "fill": colors["veil"], "layers": layers},
        "cursor": cursor,
    }
    os.makedirs(os.path.join(ASSETS, "showcase"), exist_ok=True)
    with open(os.path.join(ASSETS, "showcase", scene + ".json"), "w", newline="\n") as f:
        json.dump(data, f, indent=2)


def colors(veil, text, hover, rule):
    return {"veil": veil, "veilAlpha": 120, "text": text, "textHover": hover, "textDisabled": "807C8C", "subtitle": "FFFFFF",
            "rule": rule, "ruleShadow": "08060C", "brandText": hover, "versionText": "C0BCD0"}


LIGHT = "proscenium:textures/showcase/light.png"
DOT = "proscenium:textures/showcase/light.png"


# ---------------------------------------------------------------------------- scene 1: northern camp
def aurora_band(base, height, color_low, color_high, terms, wobble):
    xs = np.arange(W)
    bottom = base + periodic(xs, terms)
    rays = 0.55 + 0.45 * np.sin(2 * math.pi * 37 * xs / W + periodic(xs, [(3, 5, 0)])) * np.sin(2 * math.pi * 11 * xs / W + wobble)
    envelope = np.clip(0.55 + periodic(xs, [(0.45, 2, wobble), (0.25, 5, 1)]), 0, 1)
    yy = np.arange(H)[:, None]
    up = (bottom[None, :] - yy) / (height * (0.7 + 0.3 * rays[None, :]))
    strength = np.where((up >= 0) & (up <= 1), np.clip(1 - up, 0, 1) ** 1.6, 0)
    strength += np.where((up < 0) & (up > -0.08), (1 + up / 0.08) * 0.9, 0)
    mix = np.clip(up, 0, 1)[..., None]
    img = np.zeros((H, W, 4))
    img[..., :3] = np.array(color_low) * (1 - mix) + np.array(color_high) * mix
    img[..., 3] = np.round(np.clip(strength * rays[None, :] * envelope[None, :], 0, 1) * 12) / 12 * 215
    return rgba(img).resize((W // 2, H // 2), Image.NEAREST).resize((W, H), Image.NEAREST)


def northern():
    s = "aurora"
    sky = gradient([(0, (5, 8, 26)), (0.45, (14, 30, 62)), (0.72, (36, 66, 96)), (1, (20, 34, 56))])
    d = ImageDraw.Draw(sky)
    for _ in range(260):
        x, y = int(rng.integers(0, W)), int(rng.integers(0, 190))
        d.point((x, y), fill=(220, 236, 255, int(rng.integers(60, 220))))
    save(sky, s, "sky.png")
    save(radial(96, 1.6, 120, (190, 220, 255)), s, "halo.png")
    moon = Image.new("RGBA", (30, 30))
    d = ImageDraw.Draw(moon)
    d.ellipse([1, 1, 28, 28], fill=(240, 244, 224, 255))
    for cx, cy, r in ((9, 10, 4), (19, 18, 5), (18, 7, 2), (8, 20, 2)):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(208, 214, 204, 255))
    save(moon, s, "moon.png")
    save(aurora_band(120, 92, (60, 255, 160), (120, 80, 220), [(22, 1, 0.4), (10, 3, 2.0)], 0.3), s, "veil_a.png")
    save(aurora_band(92, 70, (80, 220, 255), (200, 90, 200), [(18, 2, 3.0), (7, 5, 0.8)], 2.2), s, "veil_b.png")
    far, line = ridge(172, [(26, 2, 0.5), (14, 5, 2.4), (6, 11, 1.1)], (30, 46, 78), jag=5)
    for x in range(W):                                            # snow on the summits
        depth = max(0, int((178 - line[x]) * 0.75) + int(rng.integers(0, 3)))
        far[line[x]:line[x] + depth, x] = (150, 178, 206, 255)
        far[line[x]:line[x] + min(depth, 2), x] = (214, 232, 244, 255)
    save(rgba(far), s, "mountains.png")
    shore, line = ridge(204, [(5, 3, 1.0), (3, 7, 0.2)], (12, 24, 42))
    img = rgba(shore)
    d = ImageDraw.Draw(img)
    for x in range(0, W, 7):
        pine(d, x + int(rng.integers(-2, 3)), int(line[x]) + 3, int(rng.integers(12, 30)), (12, 24, 42, 255))
    save(img, s, "forest.png")
    lake = np.array(gradient([(0, (18, 40, 64)), (0.74, (24, 62, 86)), (1, (8, 16, 30))])).astype(float)
    lake[:214, :, 3] = 0
    save(rgba(lake), s, "lake.png")
    shimmer = np.zeros((H, W, 4))
    for _ in range(420):
        y = int(rng.integers(216, 262))
        x = int(rng.integers(0, W))
        length = int(rng.integers(3, 14))
        color = (90, 240, 180) if rng.random() < 0.6 else (150, 180, 255)
        for k in range(length):
            shimmer[y, (x + k) % W] = (*color, 170 * math.sin(math.pi * (k + 0.5) / length))
    save(rgba(shimmer), s, "shimmer.png")
    ground, line = ridge(246, [(7, 1, 4.2), (3, 4, 1.0)], (10, 14, 24), light=(66, 90, 124))
    img = rgba(ground)
    d = ImageDraw.Draw(img)
    for x, h in ((12, 76), (38, 52), (214, 40), (236, 62), (488, 92), (466, 58), (506, 66)):
        pine(d, x, int(line[min(x, W - 1)]) + 5, h, (6, 10, 18, 255))
    d.polygon([(340, 250), (370, 212), (404, 250)], fill=(86, 52, 52, 255))
    d.polygon([(370, 212), (404, 250), (388, 250)], fill=(58, 34, 40, 255))
    d.polygon([(359, 250), (370, 225), (381, 250)], fill=(255, 170, 80, 255))
    d.line([(370, 208), (370, 214)], fill=(40, 26, 24, 255), width=2)
    save(img, s, "ground.png")
    # campfire: six frames stacked vertically
    fire = Image.new("RGBA", (32, 40 * 6))
    d = ImageDraw.Draw(fire)
    for f in range(6):
        oy = f * 40
        for color, scale in (((214, 64, 30, 255), 1.0), ((255, 138, 40, 255), 0.76), ((255, 206, 80, 255), 0.5),
                             ((255, 246, 200, 255), 0.26)):
            for k, (dx, h) in enumerate(((-6, 18), (0, 29), (6, 15))):
                height = h * scale * (1 + 0.22 * math.sin(f * 2 * math.pi / 6 + k * 2.1 + scale * 3))
                lean = 2.6 * math.sin(f * 2 * math.pi / 6 + k)
                half = 6 * scale + 1
                cx = 16 + dx * scale
                d.polygon([(cx - half, oy + 33), (cx - half * 0.5, oy + 33 - height * 0.45), (cx + lean, oy + 33 - height),
                           (cx + half * 0.6, oy + 33 - height * 0.4), (cx + half, oy + 33)], fill=color)
        d.line([(5, oy + 37), (27, oy + 31)], fill=(86, 50, 32, 255), width=4)
        d.line([(5, oy + 31), (27, oy + 37)], fill=(60, 34, 26, 255), width=4)
    save(fire, s, "fire.png")
    save(radial(128, 1.8, 150, (255, 140, 50)), s, "fireglow.png")

    layers = [
        {"texture": tex(s, "sky"), "depth": 0.05},
        {"emitter": {"style": "twinkle", "area": area(0, 0, W, 170), "count": 90, "colors": ["FFFFFF", "BFDcFF", "FFE9C0"], "speed": 1.2, "size": 1}, "depth": 0.08},
        {"emitter": {"style": "streak", "area": area(160, 5, 340, 60), "count": 3, "colors": ["FFFFFF", "BFF6FF"], "speed": 190, "size": 1}, "depth": 0.08},
        {"texture": tex(s, "halo"), "area": area(267, -11, 96, 96), "depth": 0.1, "additive": True, "pulse": {"amount": 0.3, "period": 7}},
        {"texture": tex(s, "moon"), "area": area(300, 22, 30, 30), "depth": 0.1},
        {"texture": tex(s, "veil_a"), "depth": 0.15, "additive": True, "scrollX": 7, "pulse": {"amount": 0.45, "period": 9}, "drift": {"x": 0, "y": 5, "period": 11}},
        {"texture": tex(s, "veil_b"), "depth": 0.2, "additive": True, "scrollX": -11, "pulse": {"amount": 0.6, "period": 6.5, "phase": 0.4}, "drift": {"x": 0, "y": 7, "period": 8, "phase": 0.5}},
        {"texture": tex(s, "mountains"), "depth": 0.3},
        {"texture": tex(s, "lake"), "depth": 0.45},
        {"texture": tex(s, "shimmer"), "depth": 0.45, "additive": True, "scrollX": 4, "pulse": {"amount": 0.7, "period": 3.5}},
        {"texture": tex(s, "shimmer"), "depth": 0.45, "additive": True, "scrollX": -6, "opacity": 0.6, "pulse": {"amount": 0.7, "period": 2.7, "phase": 0.5}},
        {"texture": tex(s, "forest"), "depth": 0.5},
        {"emitter": {"style": "fall", "area": area(0, -10, W, 270), "count": 45, "colors": ["DCEBFF"], "speed": 11, "size": 1}, "depth": 0.6, "opacity": 0.7},
        {"texture": tex(s, "ground"), "depth": 0.8},
        {"texture": tex(s, "fireglow"), "area": area(252, 170, 128, 128), "depth": 0.8, "additive": True, "pulse": {"amount": 0.35, "period": 0.7}},
        {"texture": tex(s, "fire"), "area": area(300, 214, 32, 40), "frames": 6, "frameMillis": 95, "depth": 0.8},
        {"emitter": {"style": "rise", "area": area(300, 130, 32, 100), "count": 28, "colors": ["FFB347", "FFE0A3", "FF7A30"], "speed": 22, "size": 1}, "depth": 0.8},
        {"emitter": {"style": "wander", "area": area(20, 200, 470, 70), "count": 26, "colors": ["C8FF7A", "FFF59A"], "speed": 1.0, "size": 3, "texture": DOT}, "depth": 1.0, "additive": True},
    ]
    theme(s, colors("060A18", "E6F4FF", "8CFFC8", "5CC8A8"), layers,
          {"trail": ["8CFFC8", "BFF6FF", "C89CFF"], "burst": ["FFFFFF", "8CFFC8", "FFE0A3", "C89CFF"], "light": LIGHT, "lightSize": 110, "tint": "2A8C78"})
    logo(s, (190, 255, 220), (60, 190, 220), (8, 24, 44))
    buttons(s, (22, 40, 62), (30, 76, 88), (74, 128, 140), (140, 255, 200), (170, 255, 220))


# ---------------------------------------------------------------------------- scene 2: grand stage
def beam(pivot_x, spread, length, color):
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    t = np.clip((yy + 10) / length, 0, 1)
    half = 5 + spread * t
    across = np.clip(1 - np.abs(xx - pivot_x) / half, 0, 1)
    img = np.zeros((H, W, 4))
    img[..., :3] = color
    img[..., 3] = np.round(np.clip(across * 2.2, 0, 1) * (1 - 0.55 * t) * (yy < length) * 8) / 8 * 105
    return rgba(img)


def curtain(width, height, side):
    xs = np.arange(width)
    folds = 0.5 + 0.5 * np.sin(xs / 5.4 + 1.7 * np.sin(xs / 19.0))
    yy = np.arange(height)[:, None]
    inner = xs if side > 0 else width - 1 - xs
    edge = width - 34 * np.sin(np.clip((yy / height - 0.1) / 0.55, 0, 1) * math.pi / 2) ** 2 + 24 * np.clip((yy / height - 0.65) / 0.35, 0, 1)
    shade = np.round((0.28 + 0.72 * folds[None, :] ** 1.5) * 9) / 9
    img = np.zeros((height, width, 4))
    img[..., :3] = np.array((176, 22, 40)) * shade[..., None].repeat(height, 0) * (1 - 0.35 * yy / height)[..., None]
    img[..., 3] = (inner[None, :] < edge) * 255
    gold = (np.abs(inner[None, :] - edge + 3) < 2) & (img[..., 3] > 0)
    img[gold] = (226, 176, 76, 255)
    tie = int(height * 0.66)
    band = img[tie - 4:tie + 4]
    band[band[..., 3] > 0] = (226, 176, 76, 255)
    return rgba(img)


def stage():
    s = "theatre"
    back = gradient([(0, (14, 6, 22)), (0.55, (48, 16, 52)), (1, (20, 6, 24))])
    d = ImageDraw.Draw(back)
    for x in range(0, W, 22):                                              # backdrop folds
        d.line([(x, 0), (x, 220)], fill=(26, 8, 34, 255), width=5)
        d.line([(x + 6, 0), (x + 6, 220)], fill=(60, 22, 62, 255), width=2)
    cx, cy = 360, 130                                                      # painted sunburst
    rays = np.array(back).astype(float)
    yy, xx = np.mgrid[0:H, 0:W]
    ang = np.arctan2(yy - cy, xx - cx)
    dist = np.hypot(xx - cx, yy - cy)
    on = (np.sin(ang * 16) > 0) & (dist < 150) & (dist > 38)
    rays[on, :3] += np.array((52, 26, 20)) * (1 - dist[on] / 150)[:, None] * 2
    back = rgba(rays)
    save(back, s, "backdrop.png")
    star = Image.new("RGBA", (96, 96))
    d = ImageDraw.Draw(star)
    pts = []
    for i in range(10):
        r = 40 if i % 2 == 0 else 17
        a = -math.pi / 2 + i * math.pi / 5
        pts.append((48 + r * math.cos(a), 50 + r * math.sin(a)))
    d.polygon(pts, fill=(255, 205, 92, 255), outline=(120, 60, 20, 255))
    inner = [((x - 48) * 0.6 + 48, (y - 50) * 0.6 + 50) for x, y in pts]
    d.polygon(inner, fill=(255, 236, 168, 255))
    save(star, s, "star.png")
    save(radial(160, 1.5, 150, (255, 196, 90)), s, "starglow.png")
    save(beam(110, 62, 262, (255, 214, 150)), s, "beam_gold.png")
    save(beam(300, 54, 262, (255, 90, 170)), s, "beam_rose.png")
    save(beam(430, 62, 262, (110, 190, 255)), s, "beam_blue.png")
    floor = np.zeros((H, W, 4))
    for y in range(224, H):
        t = (y - 224) / (H - 224)
        floor[y, :] = (*(np.array((120, 70, 40)) * (0.55 + 0.6 * t)), 255)
    img = rgba(floor)
    d = ImageDraw.Draw(img)
    for x in range(-400, 920, 30):                                         # boards running to the vanishing point
        d.line([(256 + (x - 256) * 0.42, 224), (x, H)], fill=(52, 28, 20, 255), width=1)
    d.line([(0, 224), (W, 224)], fill=(236, 180, 90, 255), width=2)
    d.ellipse([290, 234, 430, 266], fill=(176, 112, 62, 255))
    d.ellipse([312, 239, 408, 261], fill=(214, 148, 84, 255))
    save(img, s, "floor.png")
    for side, name in ((1, "curtain_left"), (-1, "curtain_right")):
        sheet = Image.new("RGBA", (W, H))
        part = curtain(96, H, side)
        sheet.paste(part, (0 if side > 0 else W - 96, 0))
        save(sheet, s, name + ".png")
    valance = np.zeros((H, W, 4))
    for x in range(W):
        low = int(24 + 15 * abs(math.sin(x / W * math.pi * 7)))
        shade = 0.35 + 0.65 * (0.5 + 0.5 * math.sin(x / 4.2)) ** 1.4
        for y in range(low):
            valance[y, x] = (*(np.array((190, 26, 44)) * shade * (1 - 0.3 * y / low)), 255)
        valance[low - 3:low, x] = (226, 176, 76, 255)
        if x % 4 < 2:
            valance[low:low + 3, x] = (190, 140, 60, 255)
    save(rgba(valance), s, "valance.png")
    heads = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(heads)
    for row, base, color in ((0, 276, (24, 10, 26)), (1, 290, (10, 4, 14))):
        x = -8 + row * 14
        while x < W + 20:
            r = int(rng.integers(9, 13))
            y = base + int(rng.integers(-3, 4))
            d.ellipse([x - r, y - r - 6, x + r, y + r - 6], fill=(*color, 255))
            d.rounded_rectangle([x - r - 6, y + 2, x + r + 6, y + 40], radius=9, fill=(*color, 255))
            x += int(rng.integers(30, 44))
    save(heads, s, "audience.png")

    def spot(name, x, degrees, period, phase):
        return {"texture": tex(s, name), "depth": 0.45, "additive": True,
                "sway": {"degrees": degrees, "period": period, "phase": phase, "pivotX": x, "pivotY": -10},
                "pulse": {"amount": 0.25, "period": period / 2}}

    layers = [
        {"texture": tex(s, "backdrop"), "depth": 0.1},
        {"emitter": {"style": "twinkle", "area": area(96, 40, 330, 170), "count": 60, "colors": ["FFD98A", "FFFFFF", "FF9AC8"], "speed": 1.6, "size": 1}, "depth": 0.15},
        {"texture": tex(s, "starglow"), "area": area(280, 50, 160, 160), "depth": 0.25, "additive": True, "pulse": {"amount": 0.5, "period": 3.2}},
        {"texture": tex(s, "star"), "area": area(312, 80, 96, 96), "depth": 0.3, "drift": {"x": 0, "y": 6, "period": 4.5}, "sway": {"degrees": 8, "period": 7, "pivotX": 360, "pivotY": 130}},
        {"texture": tex(s, "floor"), "depth": 0.4},
        spot("beam_gold", 110, -34, 8.0, 0.0),
        spot("beam_rose", 300, 30, 6.2, 0.35),
        spot("beam_blue", 430, 36, 7.1, 0.7),
        {"emitter": {"style": "fall", "area": area(60, 0, 400, 250), "count": 70, "colors": ["FFCF5A", "FF6FA8", "6FD8FF", "B8FF7A"], "speed": 26, "size": 2}, "depth": 0.6},
        {"emitter": {"style": "wander", "area": area(100, 60, 320, 170), "count": 22, "colors": ["FFE6B0"], "speed": 0.7, "size": 5, "texture": DOT}, "depth": 0.65, "additive": True},
        {"texture": tex(s, "curtain_left"), "depth": 0.8, "drift": {"x": 3, "y": 0, "period": 6}},
        {"texture": tex(s, "curtain_right"), "depth": 0.8, "drift": {"x": 3, "y": 0, "period": 6, "phase": 0.5}},
        {"texture": tex(s, "valance"), "depth": 0.7},
        {"texture": tex(s, "audience"), "depth": 1.0, "drift": {"x": 0, "y": 1.5, "period": 2.4}},
    ]
    theme(s, colors("12060F", "FFEFD6", "FFD97A", "E2B04C"), layers,
          {"trail": ["FFD97A", "FF9AC8", "FFFFFF"], "burst": ["FFCF5A", "FF6FA8", "6FD8FF", "B8FF7A", "FFFFFF"], "light": LIGHT, "lightSize": 130, "tint": "A86A28"})
    logo(s, (255, 240, 180), (232, 130, 40), (58, 8, 18))
    buttons(s, (86, 16, 32), (140, 30, 46), (176, 128, 56), (255, 224, 130), (255, 224, 150))


# ---------------------------------------------------------------------------- scene 3: deep sea
def rays(count, seed):
    local = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    total = np.zeros((H, W))
    for _ in range(count):
        top = local.uniform(60, 460)
        half = local.uniform(6, 18) * (1 + yy / H)
        lean = (top - 256) * yy / H * 0.55
        total += np.clip(1 - np.abs(xx - top - lean) / half, 0, 1) * np.clip(1 - yy / local.uniform(190, 280), 0, 1)
    img = np.zeros((H, W, 4))
    img[..., :3] = (140, 232, 255)
    img[..., 3] = np.round(np.clip(total, 0, 1) * 10) / 10 * 110
    return rgba(img)


def jellyfish(size, color, glow):
    sheet = Image.new("RGBA", (size, size * 2 * 8))
    for f in range(8):
        d = ImageDraw.Draw(sheet)
        oy = f * size * 2
        squeeze = math.sin(f / 8 * 2 * math.pi)
        half = size * (0.40 - 0.07 * squeeze)
        tall = size * (0.34 + 0.08 * squeeze)
        cx, top = size / 2, oy + size * 0.28 - tall * 0.3
        d.pieslice([cx - half, top, cx + half, top + tall * 2], 180, 360, fill=(*color, 215))
        d.rectangle([cx - half, top + tall - 2, cx + half, top + tall + 1], fill=(*glow, 235))
        d.pieslice([cx - half * 0.6, top + 3, cx + half * 0.6, top + tall * 1.5], 180, 360, fill=(*glow, 130))
        for i in range(5):
            x0 = cx - half * 0.75 + i * half * 0.375
            pts = [(x0 + math.sin(f / 8 * 2 * math.pi - k * 0.8 + i) * k * 0.55, top + tall + k * size * 0.17) for k in range(8)]
            d.line(pts, fill=(*(glow if i % 2 else color), 180), width=1)
    return sheet


def fish(color, facing):
    img = Image.new("RGBA", (20, 12))
    d = ImageDraw.Draw(img)
    d.ellipse([5, 2, 18, 9], fill=(*color, 255))
    d.polygon([(7, 6), (0, 1), (0, 11)], fill=(*color, 255))
    d.point((15, 4), fill=(10, 14, 20, 255))
    return img if facing > 0 else img.transpose(Image.FLIP_LEFT_RIGHT)


def deep():
    s = "abyss"
    save(gradient([(0, (24, 110, 140)), (0.3, (10, 58, 98)), (0.7, (5, 24, 56)), (1, (3, 8, 22))]), s, "water.png")
    save(rays(7, 3), s, "rays_a.png")
    save(rays(6, 9), s, "rays_b.png")
    far, line = ridge(222, [(22, 2, 1.0), (12, 6, 0.3), (5, 13, 2.0)], (8, 34, 62), jag=7)
    save(rgba(far), s, "reef_far.png")
    near, line = ridge(236, [(12, 3, 2.6), (7, 8, 0.9)], (4, 14, 30), light=(26, 86, 106), jag=4)
    img = rgba(near)
    d = ImageDraw.Draw(img)
    for _ in range(26):                                                    # glowing corals
        x = int(rng.integers(6, W - 6))
        y = int(line[x])
        color = [(255, 96, 170), (80, 240, 220), (180, 120, 255), (255, 170, 80)][int(rng.integers(0, 4))]
        for b in range(int(rng.integers(3, 7))):
            tx, ty = x + int(rng.integers(-9, 10)), y - int(rng.integers(5, 20))
            d.line([(x, y + 3), ((x + tx) // 2, ty + 5), (tx, ty)], fill=(*color, 255), width=2)
            d.rectangle([tx - 1, ty - 2, tx + 1, ty], fill=(240, 255, 255, 255))
    save(img, s, "reef_near.png")
    save(glow_from(img.crop((0, 200, W, H)), 4, 0.9).transform((W, H), Image.AFFINE, (1, 0, 0, 0, 1, -200)), s, "coral_glow.png")
    kelp = Image.new("RGBA", (W, H * 8))
    d = ImageDraw.Draw(kelp)
    stems = [(8, 170), (24, 120), (214, 90), (480, 190), (500, 140), (458, 100)]
    for f in range(8):
        for i, (x, h) in enumerate(stems):
            pts = [(x + math.sin(f / 8 * 2 * math.pi + k * 0.55 + i) * k * 0.7, f * H + H - k * h / 12) for k in range(13)]
            d.line(pts, fill=(10, 62, 58, 255), width=4)
            for k in range(2, 12):
                px, py = pts[k]
                side = 1 if k % 2 else -1
                d.polygon([(px, py), (px + side * 11, py - 8), (px + side * 5, py + 2)], fill=(16, 92, 76, 255))
    save(kelp, s, "kelp.png")
    for name, size, color, glow in (("jelly_rose", 48, (230, 90, 190), (255, 190, 240)), ("jelly_cyan", 34, (60, 190, 220), (180, 255, 250)),
                                    ("jelly_violet", 24, (140, 110, 230), (220, 200, 255))):
        save(jellyfish(size, color, glow), s, name + ".png")
    save(radial(96, 1.7, 130, (255, 110, 210)), s, "glow_rose.png")
    save(radial(72, 1.7, 130, (80, 235, 240)), s, "glow_cyan.png")
    save(fish((255, 150, 80), 1), s, "fish_a.png")
    save(fish((110, 220, 210), -1), s, "fish_b.png")
    whale = Image.new("RGBA", (130, 52))
    d = ImageDraw.Draw(whale)
    d.ellipse([4, 10, 98, 40], fill=(6, 30, 58, 255))
    d.polygon([(90, 20), (118, 24), (129, 8), (124, 27), (129, 44), (116, 30), (88, 34)], fill=(6, 30, 58, 255))
    d.polygon([(40, 36), (58, 51), (56, 36)], fill=(6, 30, 58, 255))
    d.arc([10, 14, 70, 38], 20, 90, fill=(40, 90, 120, 255))
    d.rectangle([18, 22, 19, 23], fill=(150, 220, 230, 255))
    save(whale, s, "whale.png")

    def jelly(name, x, y, size, depth, period, phase, rise):
        sprite = {"texture": tex(s, name), "area": area(x, y, size, size * 2), "frames": 8, "frameMillis": 140, "depth": depth,
                  "scrollY": -rise, "drift": {"x": 10, "y": 7, "period": period, "phase": phase}}
        return sprite

    def swim(name, y, speed, depth, x):
        return {"texture": tex(s, name), "area": area(x, y, 20, 12), "depth": depth, "scrollX": speed,
                "drift": {"x": 0, "y": 5, "period": 3, "phase": x / 100}}

    layers = [
        {"texture": tex(s, "water"), "depth": 0.05},
        {"texture": tex(s, "rays_a"), "depth": 0.15, "additive": True, "sway": {"degrees": 5, "period": 11, "pivotX": 256, "pivotY": -40}, "pulse": {"amount": 0.55, "period": 6}},
        {"texture": tex(s, "rays_b"), "depth": 0.2, "additive": True, "sway": {"degrees": -6, "period": 14, "pivotX": 256, "pivotY": -40}, "pulse": {"amount": 0.65, "period": 8, "phase": 0.5}},
        {"texture": tex(s, "whale"), "area": area(200, 96, 130, 52), "depth": 0.2, "scrollX": -9, "opacity": 0.85, "drift": {"x": 0, "y": 8, "period": 9}},
        {"emitter": {"style": "drift", "area": area(0, 20, W, 230), "count": 70, "colors": ["8FE8F0", "BFFFF0"], "speed": 8, "size": 1}, "depth": 0.3, "opacity": 0.6},
        {"texture": tex(s, "reef_far"), "depth": 0.35},
        swim("fish_a", 150, 26, 0.45, 20), swim("fish_a", 164, 26, 0.45, 48), swim("fish_a", 142, 26, 0.45, 70),
        swim("fish_b", 196, -19, 0.55, 300), swim("fish_b", 208, -19, 0.55, 334),
        jelly("jelly_violet", 262, 150, 24, 0.5, 7, 0.2, 5),
        {"texture": tex(s, "glow_cyan"), "area": area(386, 56, 72, 72), "depth": 0.65, "additive": True, "drift": {"x": 10, "y": 7, "period": 6}, "pulse": {"amount": 0.5, "period": 2.2}},
        jelly("jelly_cyan", 405, 74, 34, 0.65, 6, 0.0, 0),
        {"texture": tex(s, "glow_rose"), "area": area(314, 70, 96, 96), "depth": 0.75, "additive": True, "drift": {"x": 10, "y": 7, "period": 8, "phase": 0.4}, "pulse": {"amount": 0.45, "period": 2.8}},
        jelly("jelly_rose", 338, 94, 48, 0.75, 8, 0.4, 0),
        {"texture": tex(s, "reef_near"), "depth": 0.8},
        {"texture": tex(s, "coral_glow"), "depth": 0.8, "additive": True, "pulse": {"amount": 0.75, "period": 4}},
        {"emitter": {"style": "rise", "area": area(300, 20, 150, 250), "count": 38, "colors": ["CFF8FF", "9FE4FF"], "speed": 24, "size": 2}, "depth": 0.85},
        {"emitter": {"style": "wander", "area": area(10, 40, 490, 220), "count": 34, "colors": ["5CFFE0", "7AB8FF", "FF8CE0"], "speed": 0.8, "size": 4, "texture": DOT}, "depth": 0.9, "additive": True},
        {"texture": tex(s, "kelp"), "frames": 8, "frameMillis": 260, "depth": 1.0},
    ]
    theme(s, colors("030A18", "DDF8FF", "6CF2E4", "3CC0C8"), layers,
          {"trail": ["9FE4FF", "CFF8FF", "5CFFE0"], "burst": ["CFF8FF", "5CFFE0", "FF8CE0", "7AB8FF"], "light": LIGHT, "lightSize": 140, "tint": "1E7A8C"})
    logo(s, (200, 250, 255), (40, 150, 220), (3, 20, 44))
    buttons(s, (8, 40, 66), (14, 78, 96), (46, 118, 136), (110, 242, 228), (150, 244, 236))


def icon():
    """Mod and project icon: a night stage framed by its curtains (the proscenium)."""
    size = 64
    sky = np.array(gradient([(0, (8, 10, 34)), (0.6, (30, 52, 92)), (1, (52, 80, 108))], 4, size, size))
    img = rgba(sky.astype(float))
    d = ImageDraw.Draw(img)
    for _ in range(40):
        d.point((int(rng.integers(12, 52)), int(rng.integers(10, 34))), fill=(220, 236, 255, 255))
    for k, color in enumerate(((60, 255, 170), (70, 214, 200), (110, 150, 230))):
        for x in range(10, 54):
            y = int(19 + k * 4 + 4 * math.sin(x / 7 + k * 1.7))
            d.line([(x, y - 3), (x, y)], fill=tuple(int(c * (0.55 + 0.45 * ((x + k) % 3 > 0))) for c in color) + (255,))
    d.ellipse([39, 13, 47, 21], fill=(244, 246, 224, 255))
    d.polygon([(8, 50), (22, 34), (30, 44), (40, 30), (56, 50)], fill=(28, 44, 74, 255))
    d.polygon([(34, 41), (40, 30), (46, 39), (42, 37), (40, 40), (38, 37)], fill=(226, 240, 248, 255))
    d.rectangle([0, 49, 63, 63], fill=(132, 80, 46, 255))
    for x in range(-40, 110, 9):
        d.line([(32 + (x - 32) * 0.5, 49), (x, 63)], fill=(84, 48, 30, 255))
    d.line([(0, 49), (63, 49)], fill=(240, 188, 96, 255))
    for color, scale in (((222, 70, 32, 255), 1.0), ((255, 150, 44, 255), 0.7), ((255, 236, 150, 255), 0.4)):
        d.polygon([(32 - 7 * scale, 54), (32 - 3 * scale, 54 - 7 * scale), (32, 54 - 15 * scale), (32 + 4 * scale, 54 - 6 * scale),
                   (32 + 7 * scale, 54)], fill=color)
    for side, x in ((1, 0), (-1, 64 - 17)):
        part = curtain(17, 64, side).resize((17, 64), Image.NEAREST)
        img.alpha_composite(part, (x, 0))
    for x in range(size):
        low = int(7 + 4 * abs(math.sin(x / size * math.pi * 3)))
        for y in range(low):
            shade = 0.45 + 0.55 * (0.5 + 0.5 * math.sin(x / 1.6))
            img.putpixel((x, y), (int(196 * shade), int(28 * shade), int(46 * shade), 255))
        img.putpixel((x, low), (232, 182, 80, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 63, 63], outline=(232, 182, 80, 255), width=2)
    large = img.resize((512, 512), Image.NEAREST)
    large.save(os.path.join(ASSETS, "..", "..", "proscenium.png"), optimize=True)
    os.makedirs(os.path.join(ASSETS, "..", "..", "..", "..", "..", "publishing"), exist_ok=True)
    large.save(os.path.join(ASSETS, "..", "..", "..", "..", "..", "publishing", "icon.png"), optimize=True)


if __name__ == "__main__":
    save(radial(64, 1.5, 255), "light.png")
    northern()
    stage()
    deep()
    icon()
    print("showcase generated")
