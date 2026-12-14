"""Scene 2: a rainy neon city. Searchlights, flying traffic, flickering signs, holograms, rain and lightning."""
import math

import numpy as np
from PIL import Image, ImageDraw

from common import *

N = "neon"
CYAN, PINK, VIOLET, AMBER, LIME = (70, 240, 255), (255, 60, 170), (160, 90, 255), (255, 186, 60), (130, 255, 150)
GLYPHS = dict(FONT)
GLYPHS.update({"A": "0110 1001 1001 1111 1001 1001 1001", "J": "0011 0001 0001 0001 0001 1001 0110",
               "H": "1001 1001 1001 1111 1001 1001 1001", "D": "1110 1001 1001 1001 1001 1001 1110",
               "7": "1111 0001 0010 0010 0100 0100 0100", "F": "1111 1000 1000 1110 1000 1000 1000", "T": "11111 00100 00100 00100 00100 00100 00100",
               "L": "1000 1000 1000 1000 1000 1000 1111"})


def t(name, img):
    return save(img, N, name + ".png")


def word(d, text, x, y, cell, color, vertical=False):
    for ch in text:
        rows = GLYPHS[ch].split()
        for r, row in enumerate(rows):
            for k, bit in enumerate(row):
                if bit == "1":
                    d.rectangle([x + k * cell, y + r * cell, x + (k + 1) * cell - 1, y + (r + 1) * cell - 1], fill=(*color, 255))
        if vertical:
            y += 8 * cell + 1
        else:
            x += (len(rows[0]) + 1) * cell


def skyline(seed, base, hmin, hmax, wmin, wmax, body, edge, lit_ratio, palette, step=6):
    rng = np.random.default_rng(seed)
    img, light = blank(), blank()
    d, ld = ImageDraw.Draw(img), ImageDraw.Draw(light)
    x = -8
    while x < W:
        w = int(rng.integers(wmin, wmax))
        h = int(rng.integers(hmin, hmax))
        if x < 280:
            h = int(h * 0.7)          # the buttons need a calmer corner
        top = base - h
        d.rectangle([x, top, x + w, H], fill=(*body, 255))
        d.line([(x, top), (x, H)], fill=(*edge, 255))
        d.line([(x, top), (x + w, top)], fill=(*edge, 255))
        kind = rng.integers(0, 4)
        if kind == 0:
            d.rectangle([x + w // 3, top - 8, x + 2 * w // 3, top], fill=(*body, 255))
            d.line([(x + w // 2, top - 26), (x + w // 2, top - 8)], fill=(*edge, 255))
            ld.rectangle([x + w // 2 - 1, top - 28, x + w // 2, top - 26], fill=(255, 50, 70, 255))
        elif kind == 1:
            d.polygon([(x, top), (x + w, top - 12), (x + w, top)], fill=(*body, 255))
        color = palette[int(rng.integers(0, len(palette)))]
        for wy in range(top + 5, min(H - 4, base + 60), step):
            row_lit = rng.random() < 0.85
            for wx in range(x + 4, x + w - 3, 5):
                if row_lit and rng.random() < lit_ratio:
                    ld.rectangle([wx, wy, wx + 2, wy + 1], fill=(*color, int(rng.integers(120, 256))))
        if rng.random() < 0.3:
            sx = x + int(rng.integers(3, max(4, w - 4)))
            ld.line([(sx, top + 4), (sx, base + 20)], fill=(*palette[int(rng.integers(0, len(palette)))], 230))
        x += w + int(rng.integers(1, 9))
    img.alpha_composite(light)
    return img, glow(light, 3, 1.3)


def haze(color, y, spread, strength):
    yy = np.mgrid[0:H, 0:W][0]
    a = np.clip(1 - np.abs(yy - y) / spread, 0, 1) ** 1.5 * strength
    a = np.round((a + np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W] * 9) / 9) * 9
    out = np.zeros((H, W, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def beam(x, color, strength):
    """A searchlight pointing up from (x, 300)."""
    yy, xx = np.mgrid[0:H, 0:W]
    dist = 300 - yy
    half = 3 + np.maximum(dist, 0) * 0.12
    a = np.clip(1 - np.abs(xx - x) / half, 0, 1) ** 0.8 * np.clip(1 - dist / 330, 0, 1) * (dist > 0) * strength
    a = np.round((a + np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W] * 10) / 10) * 10
    out = np.zeros((H, W, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def car(color, flip=False):
    img = blank(54, 16)
    d = ImageDraw.Draw(img)
    for k in range(26):
        d.line([(k, 9), (k, 10)], fill=(255, 80, 70, int(k * 6)))
    d.polygon([(24, 9), (30, 4), (42, 4), (50, 9), (48, 12), (26, 12)], fill=(22, 20, 44, 255), outline=(*color, 255))
    d.polygon([(32, 6), (40, 6), (44, 8), (30, 8)], fill=(150, 220, 255, 255))
    d.rectangle([49, 9, 52, 10], fill=(255, 250, 200, 255))
    d.line([(29, 13), (45, 13)], fill=(*color, 255))
    out = glow(img, 3, 0.9)
    out.alpha_composite(img)
    return out.transpose(Image.FLIP_LEFT_RIGHT) if flip else out


def blimp(frames=24):
    out = []
    messages = ["JSON", "HUD", "F7"]
    for f in range(frames):
        img = blank(140, 64)
        d = ImageDraw.Draw(img)
        d.ellipse([8, 4, 132, 44], fill=(34, 30, 66, 255), outline=(120, 100, 190, 255))
        d.polygon([(14, 22), (0, 6), (22, 14)], fill=(70, 50, 120, 255))
        d.polygon([(14, 28), (0, 44), (22, 36)], fill=(70, 50, 120, 255))
        d.rectangle([54, 46, 88, 54], fill=(26, 22, 50, 255), outline=(120, 100, 190, 255))
        for x in range(58, 86, 8):
            d.rectangle([x, 49, x + 4, 51], fill=(*AMBER, 255))
        d.line([(60, 43), (60, 46)], fill=(120, 100, 190, 255))
        d.line([(82, 43), (82, 46)], fill=(120, 100, 190, 255))
        screen = blank(140, 64)
        sd = ImageDraw.Draw(screen)
        sd.rectangle([36, 12, 106, 36], fill=(8, 18, 36, 255), outline=(*CYAN, 255))
        msg = messages[f // 8]
        width = sum(len(GLYPHS[c].split()[0]) + 1 for c in msg) * 2 - 2
        word(sd, msg, 71 - width // 2, 17, 2, [CYAN, PINK, AMBER][f // 8])
        if f % 8 == 0:
            sd.rectangle([37, 22, 105, 26], fill=(255, 255, 255, 220))
        img.alpha_composite(screen)
        if f % 2:
            d.rectangle([4, 24, 6, 26], fill=(255, 60, 60, 255))
        out.append(img)
    return stack(out)


def sign(w, h, text, color, frame_color, cell=3, vertical=False, off=()):
    """A neon sign over 24 frames; `off` lists the frames where the tube flickers out."""
    frames = []
    for f in range(24):
        img = blank(w, h)
        d = ImageDraw.Draw(img)
        d.rectangle([5, 5, w - 6, h - 6], fill=(10, 6, 24, 235))
        on = f not in off
        tube = blank(w, h)
        td = ImageDraw.Draw(tube)
        td.rectangle([6, 6, w - 7, h - 7], outline=(*frame_color, 255))
        tw = (len(GLYPHS[text[0]].split()[0]) if vertical else sum(len(GLYPHS[c].split()[0]) + 1 for c in text) - 1) * cell
        th = (len(text) * 8 - 1 if vertical else 7) * cell
        if on:
            word(td, text, (w - tw) // 2, (h - th) // 2, cell, color, vertical)
        else:
            word(td, text, (w - tw) // 2, (h - th) // 2, cell, tuple(c // 3 for c in color), vertical)
        for k in range(3):
            if (f // 3) % 3 == k:
                td.rectangle([9 + k * 5, h - 11, 11 + k * 5, h - 10], fill=(255, 255, 255, 255))
        halo = glow(tube, 4, 1.5 if on else 0.6)
        img.alpha_composite(halo)
        img.alpha_composite(tube)
        frames.append(img)
    return stack(frames)


def hologram(frames=24):
    """A holographic koi circling above a ring."""
    out = []
    for f in range(frames):
        p = f / frames * 2 * math.pi
        img = blank(130, 120)
        d = ImageDraw.Draw(img)
        for r, a in ((52, 150), (40, 90), (28, 60)):
            d.ellipse([65 - r, 104 - r // 5, 65 + r, 104 + r // 5], outline=(*CYAN, a))
        d.polygon([(25, 100), (105, 100), (88, 30), (42, 30)], fill=(*CYAN, 18))
        for k, base in enumerate((0, math.pi)):
            col = (CYAN, PINK)[k]
            pts = []
            for i in range(14):
                a = p + base - i * 0.17
                pts.append((65 + math.cos(a) * 36, 56 + math.sin(a) * 17 + math.sin(p * 2 + i * 0.5) * 2 + k * 6, i))
            for x, y, i in reversed(pts):
                r = 7 * (1 - i / 16)
                d.ellipse([x - r, y - r * 0.7, x + r, y + r * 0.7], fill=(*col, 190 - i * 8))
            tx, ty, _ = pts[-1]
            d.polygon([(tx, ty), (tx - 9, ty - 8), (tx - 4, ty), (tx - 9, ty + 8)], fill=(*col, 120))
            hx, hy, _ = pts[0]
            d.point((hx, hy - 1), fill=(255, 255, 255, 255))
        a = np.array(img)
        a[(np.mgrid[0:120, 0:130][0] + f) % 4 == 0, 3] //= 3
        img = rgba(a)
        halo = glow(img, 3, 1.1)
        halo.alpha_composite(img)
        out.append(halo)
    return stack(out)


def rain(seed, count, length, alpha, color):
    """Slanted streaks that tile in both directions."""
    rng = np.random.default_rng(seed)
    a = np.zeros((H, W, 4))
    a[..., :3] = color
    for _ in range(count):
        x, y = rng.integers(0, W), rng.integers(0, H)
        n = int(rng.integers(length // 2, length))
        for k in range(n):
            a[(y + k) % H, (x - k // 3) % W, 3] = alpha * (k + 1) / n
    return rgba(a)


def lightning(frames=48, w=220, h=200):
    rng = np.random.default_rng(12)
    out = [blank(w, h) for _ in range(frames)]

    def bolt(d, x, y, end, width):
        while y < end:
            nx, ny = x + rng.integers(-16, 17), y + rng.integers(8, 20)
            d.line([(x, y), (nx, ny)], fill=(240, 235, 255, 255), width=width)
            if width > 1 and rng.random() < 0.3:
                bolt(d, nx, ny, ny + int(rng.integers(20, 60)), 1)
            x, y = nx, ny

    img = blank(w, h)
    bolt(ImageDraw.Draw(img), 110, 0, 190, 2)
    lit = glow(img, 7, 2.2)
    lit.alpha_composite(img)
    for f, k in ((3, 1.0), (4, 0.35), (5, 0.9), (6, 0.4), (7, 0.15)):
        a = np.array(lit).astype(float)
        a[..., 3] *= k
        out[f] = rgba(a)
    return stack(out)


def flash(frames=48):
    """The whole sky lights up on the frames of the bolt."""
    out = []
    sky = np.array(haze((170, 150, 255), 60, 260, 120)).astype(float)
    for f in range(frames):
        k = {3: 1.0, 4: 0.3, 5: 0.8, 6: 0.35, 7: 0.12}.get(f, 0)
        a = sky.copy()
        a[..., 3] *= k
        out.append(rgba(a) if k else blank())
    return stack(out)


def rooftop():
    img = blank()
    d = ImageDraw.Draw(img)
    body, rim, dark = (14, 10, 30, 255), (110, 70, 170, 255), (7, 5, 18, 255)
    d.polygon([(0, 346), (200, 346), (206, 356), (330, 356), (336, 322), (672, 322), (672, H), (0, H)], fill=body)
    d.line([(0, 346), (200, 346), (206, 356), (330, 356), (336, 322), (672, 322)], fill=rim, width=2)
    for x in range(344, 672, 26):
        d.line([(x, 306), (x, 322)], fill=rim)
    d.line([(336, 306), (672, 306)], fill=rim, width=2)
    d.rectangle([596, 262, 650, 322], fill=dark, outline=rim)
    for y in range(272, 316, 8):
        d.line([(602, y), (644, y)], fill=(40, 28, 70, 255))
    d.ellipse([608, 250, 638, 266], fill=dark, outline=rim)
    d.line([(372, 232), (372, 322)], fill=rim, width=2)
    for y, n in ((240, 14), (254, 10), (268, 7)):
        d.line([(372 - n, y), (372 + n, y)], fill=rim)
    d.line([(0, 6), (120, 40), (260, 44), (372, 232)], fill=(30, 20, 52, 255))
    d.line([(372, 232), (500, 130), (672, 96)], fill=(30, 20, 52, 255))
    # a figure with a lit umbrella, and a cat
    d.polygon([(452, 322), (457, 284), (472, 284), (479, 322)], fill=dark)
    d.ellipse([458, 270, 472, 284], fill=dark)
    d.line([(478, 300), (478, 258)], fill=(*CYAN, 255))
    d.pieslice([446, 242, 510, 284], 180, 360, fill=(30, 20, 56, 255))
    d.arc([446, 242, 510, 284], 180, 360, fill=(*PINK, 255), width=2)
    d.line([(446, 263), (510, 263)], fill=(*CYAN, 255))
    d.line([(474, 284), (473, 321)], fill=(*VIOLET, 255))
    d.ellipse([532, 294, 546, 306], fill=dark)
    d.polygon([(533, 297), (534, 290), (538, 295)], fill=dark)
    d.polygon([(545, 297), (544, 290), (540, 295)], fill=dark)
    d.rectangle([534, 304, 548, 306], fill=dark)
    d.line([(548, 305), (558, 298), (556, 292)], fill=dark, width=2)
    d.point((536, 298), fill=(*LIME, 255))
    d.point((541, 298), fill=(*LIME, 255))
    return img


def reflections():
    rng = np.random.default_rng(14)
    img = blank()
    d = ImageDraw.Draw(img)
    for _ in range(150):
        x = int(rng.integers(0, 660))
        base = 349 if x < 200 else 359 if x < 330 else 325
        y = int(rng.integers(base, H - 2))
        col = [CYAN, PINK, VIOLET, AMBER][int(rng.integers(0, 4))]
        n = int(rng.integers(3, 22))
        d.line([(x, y), (x + n, y)], fill=(*col, int(rng.integers(50, 170))))
    return img


def drop_particle():
    img = blank(8, 8)
    d = ImageDraw.Draw(img)
    d.arc([0, 3, 7, 8], 180, 360, fill=(255, 255, 255, 255))
    d.point((1, 2), fill=(255, 255, 255, 200))
    d.point((6, 1), fill=(255, 255, 255, 200))
    return img


def build():
    sky = gradient([(0, (5, 4, 20)), (0.35, (20, 10, 52)), (0.62, (76, 24, 104)), (0.8, (180, 48, 130)), (1, (60, 20, 80))], 5)
    soft = t("soft", radial(32, (255, 255, 255), 1.7, 255, 0))
    drop = t("drop", drop_particle())
    far, far_light = skyline(3, 262, 50, 150, 18, 40, (38, 20, 74), (88, 46, 130), 0.3, [VIOLET, PINK, (110, 150, 255)], 5)
    mid, mid_light = skyline(8, 300, 50, 175, 28, 58, (22, 13, 48), (72, 44, 118), 0.26, [CYAN, AMBER, PINK], 6)

    layers = [
        layer(t("sky", sky), 0.02),
        emitter("twinkle", (0, 0, 672, 110), 60, ["A8B8FF", "FFFFFF"], 0.8, 1, 0.05),
        layer(t("moon", radial(120, (255, 120, 200), 0.6, 210)), 0.06, (494, 22, 120, 120), pulse=pulse(0.15, 9)),
        layer(t("flash", flash()), 0.05, frames=48, frameMillis=90, additive=True),
        layer(t("bolt", lightning()), 0.1, (300, 0, 220, 200), frames=48, frameMillis=90, additive=True),
        layer(t("beam_a", beam(330, (130, 200, 255), 120)), 0.12, additive=True, sway=sway(24, 11, 330, 300)),
        layer(t("beam_b", beam(560, (255, 110, 210), 110)), 0.14, additive=True, sway=sway(-28, 14, 560, 300, 0.3)),
        layer(t("far", far), 0.2),
        layer(t("far_light", far_light), 0.2, additive=True, pulse=pulse(0.35, 5)),
        layer(t("haze_far", haze((190, 60, 160), 262, 100, 130)), 0.22),
    ]
    blue, red, gold = t("car_cyan", car(CYAN)), t("car_pink", car(PINK, True)), t("car_amber", car(AMBER))
    for tex, x, y, speed, depth in ((blue, 20, 96, 62, 0.26), (blue, 330, 112, 54, 0.26), (red, 200, 132, -44, 0.3),
                                    (red, 560, 148, -50, 0.3)):
        layers.append(layer(tex, depth, (x, y, 54, 16), scrollX=speed, opacity=0.8, drift=drift(0, 3, 3.3)))
    layers += [
        layer(t("blimp", blimp()), 0.28, (300, 28, 140, 64), frames=24, frameMillis=250, scrollX=9, drift=drift(0, 5, 11)),
        layer(t("mid", mid), 0.45),
        layer(t("mid_light", mid_light), 0.45, additive=True, pulse=pulse(0.3, 3.7, 0.4)),
        layer(t("haze_mid", haze((90, 40, 150), 322, 90, 140)), 0.48),
        emitter("drift", (0, 60, 672, 250), 40, ["46F0FF", "FF3CAA", "FFFFFF"], 26, 1, 0.5, additive=True),
        layer(t("sign_hotel", sign(40, 168, "HOTEL", PINK, VIOLET, 2, True, (3, 5, 17))), 0.55, (610, 78, 40, 168),
              frames=24, frameMillis=110),
        layer(t("sign_mods", sign(96, 42, "MODS", CYAN, PINK, 3, False, (11, 12, 14))), 0.55, (300, 214, 96, 42),
              frames=24, frameMillis=130),
        layer(t("sign_hud", sign(70, 38, "HUD", AMBER, AMBER, 3, False, (20,))), 0.58, (532, 196, 70, 38),
              frames=24, frameMillis=170),
        layer(t("sign_open", sign(34, 106, "JSON", LIME, CYAN, 2, True, (8, 9))), 0.6, (268, 128, 34, 106),
              frames=24, frameMillis=150),
        layer(t("holo_glow", radial(180, CYAN, 2.0, 90)), 0.62, (350, 110, 180, 180), additive=True, pulse=pulse(0.5, 3)),
        layer(t("hologram", hologram()), 0.62, (376, 130, 130, 120), frames=24, frameMillis=90, additive=True,
              drift=drift(0, 4, 6)),
    ]
    layers += [
        layer(blue, 0.7, (100, 250, 54, 16), scrollX=96),
        layer(red, 0.72, (480, 62, 54, 16), scrollX=-82),
        layer(t("rain_far", rain(1, 520, 12, 90, (150, 170, 255))), 0.5, scrollX=-70, scrollY=210),
        layer(t("rooftop", rooftop()), 1.0),
        layer(t("reflections", reflections()), 1.0, additive=True, pulse=pulse(0.7, 2.2), drift=drift(3, 0, 5)),
        layer(t("umbrella_glow", radial(110, PINK, 2.0, 110)), 1.0, (423, 208, 110, 110), additive=True, pulse=pulse(0.3, 2.4)),
        layer(t("beacon", radial(24, (255, 60, 70), 1.4, 255)), 1.0, (360, 220, 24, 24), additive=True, pulse=pulse(1.0, 1.4)),
        emitter("rise", (598, 180, 52, 74), 26, ["8C7AC8", "6C60A8"], 16, 16, 1.0, soft, opacity=0.5),
        emitter("twinkle", (336, 318, 330, 6), 34, ["BEE0FF", "FFFFFF"], 3.2, 7, 1.0, drop),
        emitter("twinkle", (6, 342, 190, 6), 18, ["BEE0FF", "FFFFFF"], 3.5, 7, 1.0, drop),
        layer(t("rain_near", rain(2, 230, 30, 130, (200, 220, 255))), 1.2, scrollX=-150, scrollY=430),
        emitter("wander", (260, 60, 400, 260), 14, ["46F0FF", "FF3CAA", "A05AFF"], 0.6, 18, 1.3, soft, additive=True,
                opacity=0.65),
    ]
    buttons(N, (34, 22, 78), (66, 30, 128), (110, 76, 190), (70, 240, 255), (255, 80, 190), (150, 244, 255))
    colors = {"veil": "070416", "veilAlpha": 130, "text": "D8F4FF", "textHover": "FF8CD4", "textDisabled": "6C648C",
              "subtitle": "A8F4FF", "rule": "FF3CAA", "ruleShadow": "1A0A30", "brandText": "46F0FF", "versionText": "B4A8D8"}
    cursor = {"trail": ["46F0FF", "FF3CAA", "A05AFF"], "burst": ["46F0FF", "FF3CAA", "FFFFFF", "82FF96"],
              "light": soft, "lightSize": 150, "tint": "5A2CB4"}
    art = logo(N, (220, 255, 255), (70, 240, 255), (210, 60, 220), (20, 6, 48), (255, 50, 180))
    return theme(N, N, art, colors, layers, "05040F", cursor)
