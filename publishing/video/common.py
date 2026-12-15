"""Drawing helpers shared by the video scenes (Pillow and numpy)."""
import json
import math
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, "pack")
TEXTURES = os.path.join(PACK, "assets", "video", "textures")
W, H = 672, 378
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0 - 0.5


def write_json(data, *path):
    target = os.path.join(*path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    with open(target, "w", newline="\n", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def save(img, *path):
    """Saves under assets/video/textures and returns the resource location."""
    target = os.path.join(TEXTURES, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    img.save(target, optimize=True)
    return "video:textures/" + "/".join(path)


def rgba(array):
    return Image.fromarray(np.clip(array, 0, 255).astype(np.uint8), "RGBA")


def blank(w=W, h=H):
    return Image.new("RGBA", (w, h))


def over(base, top, x=0, y=0):
    """Alpha composite of `top` on `base` at any position, clipped."""
    layer = blank(*base.size)
    layer.paste(top, (int(x), int(y)))
    base.alpha_composite(layer)
    return base


def gradient(stops, step=4, w=W, h=H):
    """Vertical gradient with ordered dithering, which keeps a pixel art look."""
    ys = np.linspace(0, 1, h)
    ch = [np.interp(ys, [s[0] for s in stops], [s[1][c] for s in stops]) for c in range(3)]
    img = np.stack(ch, axis=1)[:, None, :].repeat(w, 1)
    img = img + np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w, None] * step
    img = np.round(img / step) * step
    return rgba(np.dstack([img, np.full((h, w), 255)]))


def radial(size, color=(255, 255, 255), power=2.0, strength=255, levels=14):
    """Soft round light, in dithered steps."""
    yy, xx = np.mgrid[0:size, 0:size] + 0.5
    d = np.hypot(xx - size / 2, yy - size / 2) / (size / 2)
    a = np.clip(1 - d, 0, 1) ** power * strength
    if levels:
        step = strength / levels
        a = np.round((a + np.tile(BAYER, (size // 4 + 1, size // 4 + 1))[:size, :size] * step) / step) * step
        a[d >= 1] = 0
    out = np.zeros((size, size, 4))
    out[..., :3] = color
    out[..., 3] = a
    return rgba(out)


def glow(img, radius, gain=1.0):
    """Halo of an image: blurred copy with boosted alpha."""
    pre = np.array(img).astype(float)
    pre[..., :3] *= pre[..., 3:] / 255
    blurred = np.array(rgba(pre).filter(ImageFilter.GaussianBlur(radius))).astype(float)
    a = blurred[..., 3:]
    blurred[..., :3] = np.where(a > 0, blurred[..., :3] * 255 / np.maximum(a, 1), 0)
    blurred[..., 3] *= gain
    return rgba(blurred)


def stack(frames):
    """Animation frames stacked vertically, as the library reads them."""
    w, h = frames[0].size
    out = blank(w, h * len(frames))
    for i, f in enumerate(frames):
        out.paste(f, (0, i * h))
    return out


def noise1d(rng, n, scale, octaves=4):
    """Smooth random line that tiles over n."""
    out = np.zeros(n)
    amp = 1.0
    cells = max(2, n // scale)
    for _ in range(octaves):
        pts = rng.uniform(-1, 1, cells)
        x = np.arange(n) / n * cells
        i = x.astype(int) % cells
        f = x - np.floor(x)
        f = f * f * (3 - 2 * f)
        out += amp * (pts[i] * (1 - f) + pts[(i + 1) % cells] * f)
        amp *= 0.5
        cells *= 2
    return out


def noise2d(rng, w, h, cell, octaves=4):
    """Value noise in 0..1 that tiles in both directions."""
    out = np.zeros((h, w))
    amp, total = 1.0, 0.0
    cx, cy = max(1, w // cell), max(1, h // cell)
    for _ in range(octaves):
        grid = rng.random((cy, cx))
        x = np.arange(w) / w * cx
        y = np.arange(h) / h * cy
        xi, yi = x.astype(int), y.astype(int)
        fx, fy = x - xi, y - yi
        fx, fy = fx * fx * (3 - 2 * fx), (fy * fy * (3 - 2 * fy))[:, None]
        a = grid[np.ix_(yi % cy, xi % cx)]
        b = grid[np.ix_(yi % cy, (xi + 1) % cx)]
        c = grid[np.ix_((yi + 1) % cy, xi % cx)]
        d = grid[np.ix_((yi + 1) % cy, (xi + 1) % cx)]
        out += amp * ((a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy)
        total += amp
        amp *= 0.55
        cx, cy = cx * 2, cy * 2
    return out / total


def mountains(rng, base, amp, scale, color, rim=None, bottom=None, w=W, h=H):
    """A ridge filling everything below it, with an optional lit crest and a gradient towards the bottom."""
    line = (base + noise1d(rng, w, scale) * amp).astype(int)
    yy = np.mgrid[0:h, 0:w][0]
    inside = yy >= line[None, :]
    img = np.zeros((h, w, 4))
    t = np.clip((yy - base + amp) / max(1, h - base + amp), 0, 1)[..., None]
    low = np.array(bottom if bottom else color)
    body = np.array(color) * (1 - t) + low * t
    body = np.round((body + np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w, None] * 5) / 5) * 5
    img[..., :3] = body
    img[..., 3] = inside * 255
    if rim:
        crest = inside & (yy < line[None, :] + 2)
        img[..., :3][crest] = rim
    return rgba(img)


# ------------------------------------------------------------------------------------------ interface art
FONT = {"P": "1110 1001 1001 1110 1000 1000 1000", "R": "1110 1001 1001 1110 1010 1001 1001",
        "O": "0110 1001 1001 1001 1001 1001 0110", "S": "0111 1000 1000 0110 0001 0001 1110",
        "C": "0111 1000 1000 1000 1000 1000 0111", "E": "1111 1000 1000 1110 1000 1000 1111",
        "N": "1001 1101 1101 1011 1011 1001 1001", "I": "111 010 010 010 010 010 111",
        "U": "1001 1001 1001 1001 1001 1001 0110", "M": "10001 11011 10101 10101 10001 10001 10001"}
LOGO_W, LOGO_H = 226, 52


def logo(scene, top, middle, bottom, edge, halo):
    cell = 4
    word = "PROSCENIUM"
    widths = [len(FONT[c].split()[0]) for c in word]
    total = sum(widths) * cell + (len(word) - 1) * cell
    mask = Image.new("L", (LOGO_W, LOGO_H))
    d = ImageDraw.Draw(mask)
    x = (LOGO_W - total) // 2
    for c, w in zip(word, widths):
        for r, row in enumerate(FONT[c].split()):
            for k, bit in enumerate(row):
                if bit == "1":
                    d.rectangle([x + k * cell, 9 + r * cell, x + (k + 1) * cell - 1, 9 + (r + 1) * cell - 1], fill=255)
        x += (w + 1) * cell
    m = np.array(mask) > 0
    outline = np.array(mask.filter(ImageFilter.MaxFilter(5))) > 0
    shadow = np.roll(outline, (3, 2), (0, 1))
    light = np.array(mask.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(4))).astype(float)
    img = np.zeros((LOGO_H, LOGO_W, 4))
    img[..., :3] = halo
    img[..., 3] = light * 0.75
    img[shadow] = (0, 0, 0, 160)
    img[outline] = (*edge, 255)
    ys = np.clip((np.arange(LOGO_H) - 9) / 27, 0, 1)
    face = np.stack([np.interp(ys, [0, 0.5, 1], [top[c], middle[c], bottom[c]]) for c in range(3)], 1)
    face = np.round(face / 12) * 12
    face = face[:, None, :].repeat(LOGO_W, 1)
    img[..., :3][m] = face[m]
    img[..., 3][m] = 255
    img[..., :3][m & ~np.roll(m, 1, 0)] = (255, 255, 255)
    img[..., :3][m & ~np.roll(m, -1, 0)] = tuple(int(c * 0.6) for c in bottom)
    out = rgba(img)
    d = ImageDraw.Draw(out)
    for side in (-1, 1):                                    # diamonds and a rule under the word
        for k in range(46):
            a = int(255 * (1 - k / 46))
            d.point((LOGO_W // 2 + side * (8 + k), 44), fill=(*middle, a))
            d.point((LOGO_W // 2 + side * (8 + k), 45), fill=(*edge, a))
    cx = LOGO_W // 2
    d.polygon([(cx, 40), (cx + 4, 44), (cx, 48), (cx - 4, 44)], fill=(*middle, 255), outline=(*edge, 255))
    d.point((cx - 1, 43), fill=(255, 255, 255, 255))
    return {"texture": save(out, scene, "logo.png"), "width": LOGO_W, "height": LOGO_H, "bob": 2.0, "shine": True}


def _button(body, border, accent, alpha, sheen=None):
    bw, bh = 170, 22
    img = np.zeros((bh, bw, 4))
    img[:] = (6, 4, 10, 235)
    img[1:-1, 1:-1] = (*border, 255)
    img[2:-2, 2:-2] = (10, 6, 14, 235)
    t = np.linspace(0, 1, bh - 6)[:, None, None]
    img[3:-3, 3:-3, :3] = np.array(body) * (1.35 - 0.65 * t)
    img[3:-3, 3:-3, 3] = alpha
    img[3, 3:-3, :3] = np.minimum(np.array(body) * 2.1, 255)
    if sheen is not None:
        yy, xx = np.mgrid[3:bh - 3, 3:bw - 3]
        band = np.clip(1 - np.abs(xx + yy * 0.8 - sheen) / 16, 0, 1)[..., None]
        img[3:-3, 3:-3, :3] += np.array(accent) * band * 0.55
        for x in range(1, bw - 1):                           # light running along the border
            k = max(0.0, 1 - abs(x - sheen) / 30)
            for y in (1, bh - 2):
                img[y, x, :3] = img[y, x, :3] * (1 - k) + 255 * k
    for x, y in ((0, 0), (bw - 1, 0), (0, bh - 1), (bw - 1, bh - 1)):
        img[y, x, 3] = 0
    for x, y in ((2, 2), (bw - 4, 2), (2, bh - 4), (bw - 4, bh - 4)):
        img[y:y + 2, x:x + 2] = (*accent, 255)
    return rgba(img)


def buttons(scene, fill, fill_lit, edge, edge_lit, accent, icon):
    """Nine-slice buttons; the highlighted one is animated through its mcmeta."""
    folder = os.path.join(TEXTURES, "gui", "sprites", scene)
    os.makedirs(folder, exist_ok=True)
    scaling = {"type": "nine_slice", "width": 170, "height": 22, "border": 5}
    plain = {"button": _button(fill, edge, tuple(int(c * 0.75) for c in accent), 215),
             "button_disabled": _button((34, 34, 40), (80, 78, 88), (96, 94, 104), 210)}
    for name, img in plain.items():
        img.save(os.path.join(folder, name + ".png"))
        write_json({"gui": {"scaling": scaling}}, folder, name + ".png.mcmeta")
    frames = [_button(fill_lit, edge_lit, accent, 240, sheen=-30 + i * 11) for i in range(22)]
    frames += [_button(fill_lit, edge_lit, accent, 240)] * 6
    stack(frames).save(os.path.join(folder, "button_highlighted.png"))
    write_json({"animation": {"width": 170, "height": 22, "frametime": 1}, "gui": {"scaling": scaling}},
               folder, "button_highlighted.png.mcmeta")
    icons(folder, icon)


def icons(folder, color):
    c = (*color, 255)
    shapes = {
        "singleplayer": lambda d: (d.ellipse([5, 1, 10, 6], fill=c), d.polygon([(3, 14), (5, 8), (10, 8), (12, 14)], fill=c)),
        "multiplayer": lambda d: (d.ellipse([2, 2, 6, 6], fill=c), d.rectangle([1, 8, 7, 14], fill=c),
                                  d.ellipse([9, 4, 13, 8], fill=c), d.rectangle([9, 10, 14, 14], fill=c)),
        "mods": lambda d: [d.rectangle([x, y, x + 5, y + 5], fill=c) for x, y in ((2, 2), (9, 2), (2, 9), (9, 9))],
        "options": lambda d: [(d.line([(2, y), (13, y)], fill=c), d.rectangle([x, y - 1, x + 2, y + 1], fill=c))
                              for x, y in ((4, 3), (9, 8), (5, 13))],
        "quit": lambda d: (d.line([(3, 3), (12, 12)], fill=c, width=3), d.line([(12, 3), (3, 12)], fill=c, width=3)),
        "realms": lambda d: (d.polygon([(1, 8), (8, 1), (14, 8)], fill=c), d.rectangle([4, 8, 11, 14], fill=c)),
        "language": lambda d: (d.ellipse([1, 1, 14, 14], outline=c), d.line([(1, 7), (14, 7)], fill=c),
                               d.ellipse([5, 1, 10, 14], outline=c)),
        "accessibility": lambda d: (d.ellipse([6, 1, 9, 4], fill=c), d.line([(2, 6), (13, 6)], fill=c, width=2),
                                    d.line([(7, 6), (7, 10)], fill=c, width=2), d.line([(7, 10), (4, 14)], fill=c),
                                    d.line([(8, 10), (11, 14)], fill=c)),
    }
    for name, shape in shapes.items():
        img = blank(16, 16)
        shape(ImageDraw.Draw(img))
        a = np.array(img)
        shadow = np.roll(a, (1, 1), (0, 1))
        shadow[..., :3] = 0
        out = rgba(shadow)
        out.alpha_composite(img)
        out.save(os.path.join(folder, "icon_" + name + ".png"))


def theme(scene, subtitle, art_logo, colors, layers, fill, cursor):
    return {
        "brand": "Proscenium", "modId": "proscenium", "subtitleKey": "video.subtitle." + subtitle, "logo": art_logo,
        "layout": {"columnPercent": 5, "logoGap": 16, "buttonWidth": 170, "buttonStep": 26, "fadeMillis": 900, "intro": True},
        "buttons": ["singleplayer", "multiplayer", "mods", "options", "quit"],
        "iconButtons": ["realms", "language", "accessibility"],
        "spritePrefix": "video:" + scene + "/", "colors": colors,
        "background": {"width": W, "height": H, "fill": fill, "layers": layers}, "cursor": cursor}


def layer(texture, depth, area=None, **extra):
    out = {"texture": texture, "depth": depth}
    if area:
        out["area"] = {"x": int(area[0]), "y": int(area[1]), "width": int(area[2]), "height": int(area[3])}
    out.update(extra)
    return out


def emitter(style, area, count, colors, speed, size, depth, texture=None, **extra):
    e = {"style": style, "area": {"x": area[0], "y": area[1], "width": area[2], "height": area[3]},
         "count": count, "colors": colors, "speed": speed, "size": size}
    if texture:
        e["texture"] = texture
    return {"depth": depth, "emitter": e, **extra}


def drift(x, y, period, phase=0.0):
    return {"x": x, "y": y, "period": period, "phase": phase}


def sway(degrees, period, pivot_x, pivot_y, phase=0.0):
    return {"degrees": degrees, "period": period, "phase": phase, "pivotX": int(pivot_x), "pivotY": int(pivot_y)}


def pulse(amount, period, phase=0.0):
    return {"amount": amount, "period": period, "phase": phase}
