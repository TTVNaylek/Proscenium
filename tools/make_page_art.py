"""Draw the pictures of the CurseForge and Modrinth page: python tools/make_page_art.py [name...]

Animated banner, section headers, cards and buttons, written to publishing/page/images/. Everything comes from the library:
the curtains, buttons, panels and icons of its showcase, and the stills of `./gradlew runCapture`, which must be run first.
A picture is shown at half its size on the page: no text under 34 px.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "publishing" / "page" / "images"
SHOTS = ROOT / "build" / "capture" / "screenshots"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "proscenium"
SHOW, SPRITES = ASSETS / "textures" / "showcase", ASSETS / "textures" / "gui" / "sprites" / "showcase"
W, M, PIXEL = 1600, 60, 5                                       # width of a card, its margin, size of a pixel of the game

GOLD, TEXT, MUTED = (255, 217, 122), (255, 239, 214), (178, 160, 176)
ROSE, CYAN, RED = (255, 154, 200), (126, 224, 255), (255, 112, 100)
TINTS = {"*": GOLD, "_": ROSE, "^": CYAN}
FACES = {"gold": ((255, 243, 196), (255, 205, 110), (226, 126, 40)), "rose": ((255, 226, 240), (255, 140, 190), (190, 52, 120)),
         "cyan": ((226, 250, 255), (120, 214, 250), (40, 118, 190))}

# the letters of the logo, and the rest of the alphabet drawn the same way
FONT = {k: v.split() for k, v in {
    "A": "0110 1001 1001 1111 1001 1001 1001", "B": "1110 1001 1001 1110 1001 1001 1110", "C": "0111 1000 1000 1000 1000 1000 0111",
    "D": "1110 1001 1001 1001 1001 1001 1110", "E": "1111 1000 1000 1110 1000 1000 1111", "F": "1111 1000 1000 1110 1000 1000 1000",
    "G": "0111 1000 1000 1011 1001 1001 0111", "H": "1001 1001 1001 1111 1001 1001 1001", "I": "111 010 010 010 010 010 111",
    "J": "0011 0001 0001 0001 0001 1001 0110", "K": "1001 1001 1010 1100 1010 1001 1001", "L": "1000 1000 1000 1000 1000 1000 1111",
    "M": "10001 11011 10101 10101 10001 10001 10001", "N": "1001 1101 1101 1011 1011 1001 1001", "O": "0110 1001 1001 1001 1001 1001 0110",
    "P": "1110 1001 1001 1110 1000 1000 1000", "Q": "0110 1001 1001 1001 1001 1011 0111", "R": "1110 1001 1001 1110 1010 1001 1001",
    "S": "0111 1000 1000 0110 0001 0001 1110", "T": "11111 00100 00100 00100 00100 00100 00100", "U": "1001 1001 1001 1001 1001 1001 0110",
    "V": "10001 10001 10001 10001 01010 01010 00100", "W": "10001 10001 10001 10101 10101 11011 10001", "X": "1001 1001 1001 0110 1001 1001 1001",
    "Y": "10001 10001 01010 00100 00100 00100 00100", "Z": "1111 0001 0010 0100 0100 1000 1111", " ": "00 00 00 00 00 00 00",
    ".": "0 0 0 0 0 0 1", ",": "00 00 00 00 00 01 10", "'": "1 1 0 0 0 0 0", "?": "0110 1001 0001 0010 0100 0000 0100",
    "3": "1110 0001 0001 0110 0001 0001 1110", "+": "00000 00100 00100 11111 00100 00100 00000"}.items()}


# ------------------------------------------------------------------ text
def lettering(text, e, face="gold"):
    """A word in the style of the logo: gradient, light upper edge, dark red outline and shadow. `e` is the size of a cell / 2."""
    cells = np.zeros((7, sum(len(FONT[c][0]) + 1 for c in text) - 1), bool)
    x = 0
    for c in text:
        for r, row in enumerate(FONT[c]):
            for k, bit in enumerate(row):
                cells[r, x + k] = bit == "1"
        x += len(FONT[c][0]) + 1
    m = np.pad(cells.repeat(2, 0).repeat(2, 1), ((2, 4), (2, 4)))
    outline = np.zeros_like(m)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            outline |= np.roll(np.roll(m, dy, 0), dx, 1)
    shadow = np.roll(np.roll(outline, 2, 0), 1, 1)
    im = np.zeros((*m.shape, 4), np.uint8)
    im[shadow] = (0, 0, 0, 150)
    im[outline] = (58, 6, 18, 255)
    top, middle, bottom = (np.array(c, float) for c in FACES[face])
    for y in range(14):
        t = y / 13
        color = top + (middle - top) * t * 2 if t < 0.5 else middle + (bottom - middle) * (t * 2 - 1)
        im[y + 2][m[y + 2]] = (*color.astype(int), 255)
    im[m & ~np.roll(m, 1, 0)] = (255, 255, 246, 255)
    return Image.fromarray(im).resize((m.shape[1] * e, m.shape[0] * e), Image.NEAREST)


def title(o, x, y, text, e=5, face="gold", center=False, most=None):
    im = lettering(text, e, face)
    while most and im.width > most:
        e -= 1
        im = lettering(text, e, face)
    o.alpha_composite(im, (x - (im.width // 2 if center else 0), y))


def write(o, x, y, text, size=44, ink=TEXT, anchor="l", spacing=1.3, file="constanb.ttf"):
    """Lines of text; words between *stars* are gold, _underscores_ rose, ^carets^ blue."""
    font, draw = ImageFont.truetype(file, size), ImageDraw.Draw(o)
    for line in text.split("\n"):
        parts, current, color = [], "", ink
        for c in line:
            if c in TINTS:
                parts.append((current, color))
                current, color = "", TINTS[c] if color == ink else ink
            else:
                current += c
        parts.append((current, color))
        width = sum(draw.textlength(p, font) for p, _ in parts)
        at = x - (width / 2 if anchor == "m" else 0)
        assert at >= 0 and at + width <= o.width, (line, round(at), round(width), o.width)
        for p, c in parts:
            draw.text((at + 3, y + 3), p, font=font, fill=(0, 0, 0, 200))
            draw.text((at, y), p, font=font, fill=c + (255,))
            at += draw.textlength(p, font)
        y += round(size * spacing)


# ------------------------------------------------------------------ materials
def load(path):
    return Image.open(path).convert("RGBA")


def shadow(im, d=6, strength=170):
    o = Image.new("RGBA", (im.width + d, im.height + d))
    black = Image.new("RGBA", im.size, (0, 0, 0, 255))
    black.putalpha(im.getchannel("A").point(lambda a: a * strength // 255))
    o.alpha_composite(black, (d, d))
    o.alpha_composite(im)
    return o


def sliced(path, w, h, b, e):
    """A sprite of the showcase at the size wanted, its corners kept."""
    s, (cw, ch) = load(path), (w // e, h // e)
    o = s.crop((b, b, s.width - b, s.height - b)).resize((cw - 2 * b, ch - 2 * b), Image.NEAREST)
    full = Image.new("RGBA", (cw, ch))
    full.paste(o, (b, b))
    for box, at, size in (((b, 0, s.width - b, b), (b, 0), (cw - 2 * b, b)), ((b, s.height - b, s.width - b, s.height), (b, ch - b), (cw - 2 * b, b)),
                          ((0, b, b, s.height - b), (0, b), (b, ch - 2 * b)), ((s.width - b, b, s.width, s.height - b), (cw - b, b), (b, ch - 2 * b))):
        full.paste(s.crop(box).resize(size, Image.NEAREST), at)
    for sx, dx in ((0, 0), (s.width - b, cw - b)):
        for sy, dy in ((0, 0), (s.height - b, ch - b)):
            full.paste(s.crop((sx, sy, sx + b, sy + b)), (dx, dy))
    return full.resize((w, h), Image.NEAREST)


def panel(w, h, seed=1):
    """The panel of the demo HUD, lined with the velvet of the stage."""
    o = sliced(SHOW / "hud" / "panel_vitals.png", w, h, 8, PIXEL)
    cw, ch = w // PIXEL - 8, h // PIXEL - 8
    xx, yy = np.meshgrid(np.arange(cw), np.arange(ch))
    fold = np.sin(xx / 5.3 + seed) * 0.5 + np.sin(xx / 2.9 + seed * 2) * 0.3 + np.sin(xx / 13.0 + seed * 3) * 0.4
    fold = np.floor((fold * (0.75 + 0.25 * np.cos(yy / ch * np.pi))) * 3 + (xx + yy) % 2 * 0.5) / 3
    velvet = np.zeros((ch, cw, 4), np.uint8)
    velvet[..., :3] = np.clip(np.array((40, 13, 33)) + fold[..., None] * np.array((17, 5, 13)), 0, 255)
    velvet[..., 3] = 255
    o.paste(Image.fromarray(velvet).resize((cw * PIXEL, ch * PIXEL), Image.NEAREST), (4 * PIXEL, 4 * PIXEL))
    corners = sliced(SHOW / "hud" / "panel_vitals.png", w, h, 8, PIXEL)  # the gold corners go over the velvet
    a = np.asarray(corners).astype(int)
    bright = Image.fromarray(((a[..., 0] > 90) * 255).astype(np.uint8))
    o.paste(corners, (0, 0), bright)
    return o


def niche(w, h, glow=(96, 58, 20), edge=(176, 124, 58)):
    """A dark recess with a stage light at the bottom of it."""
    w, h = w // 4 * 4, h // 4 * 4
    yy, xx = np.mgrid[0:h // 4, 0:w // 4]
    light = np.clip(1 - np.hypot((xx - w / 8) / (w / 7), (yy - h / 6) / (h / 6.4)), 0, 1) ** 1.2
    light = np.floor(light * 9 + (xx + yy) % 2 * 0.5) / 9
    a = np.zeros((h // 4, w // 4, 4), np.uint8)
    a[..., :3] = np.clip(np.array((16, 8, 18)) + light[..., None] * np.array(glow), 0, 255)
    a[..., 3] = 255
    im = Image.fromarray(a).resize((w, h), Image.NEAREST)
    draw = ImageDraw.Draw(im)
    draw.rectangle((0, 0, w - 1, h - 1), outline=(10, 4, 12, 255), width=8)
    draw.rectangle((4, 4, w - 5, h - 5), outline=edge + (255,), width=4)
    return im


def shot(name, w, h, box=None, light=1.0):
    im = Image.open(SHOTS / f"{name}.png").convert("RGB").crop(box)
    k = max(w / im.width, h / im.height)
    im = im.resize((max(w, round(im.width * k)), max(h, round(im.height * k))), Image.NEAREST if k >= 2 and k == int(k) else Image.LANCZOS)
    x, y = (im.width - w) // 2, (im.height - h) // 2
    return ImageEnhance.Brightness(im.crop((x, y, x + w, y + h))).enhance(light)


def framed(o, im, x, y, edge=(226, 176, 76)):
    draw, (w, h) = ImageDraw.Draw(o), im.size
    draw.rectangle((x - 13, y - 13, x + w + 12, y + h + 12), fill=(10, 4, 12, 255))
    draw.rectangle((x - 9, y - 9, x + w + 8, y + h + 8), outline=edge + (255,), width=5)
    o.paste(im, (x, y))


def symbol(path, size, part=None):
    """A picture of the showcase enlarged without smoothing; `part` is the top and the bottom of what is kept of it."""
    im = load(ASSETS / "textures" / f"{path}.png")
    if part:
        im = im.crop((0, part[0], im.width, part[1]))
    im = im.crop(im.getchannel("A").point(lambda a: 255 * (a > 90)).getbbox())
    k = size / max(im.size)
    k = int(k + 0.25) if k >= 1 else k
    return im.resize((round(im.width * k), round(im.height * k)), Image.NEAREST if k >= 1 else Image.LANCZOS)


LANTERN, STAR, MOON, COMPASS = "showcase/festival/hanging_1", "showcase/theatre/star", "showcase/aurora/moon", "showcase/hud/compass_north"
GEM, JELLY, HEART, FIRE = "showcase/hud/card_gem", "showcase/abyss/jelly_rose", "showcase/hud/heart", "showcase/aurora/fire"
BALLOON = "showcase/islands/balloon_near"
ICON = "gui/sprites/showcase/theatre/icon_"
PARTS = {GEM: (0, 15), JELLY: (0, 64), FIRE: (0, 40), LANTERN: (47, 88)}


def sign(name, size):
    return symbol(name, size, PARTS.get(name))


def middle(o, im, x, y):
    o.alpha_composite(im, (x - im.width // 2, y - im.height // 2))


def keep(o, name):
    OUT.mkdir(parents=True, exist_ok=True)
    o.save(OUT / f"{name}.webp", quality=90, method=6)


# ------------------------------------------------------------------ banner: the curtain rises on the six scenes
SCENES = (("festival", "LANTERN NIGHT", 90), ("aurora", "NORTHERN CAMP", 0), ("neon", "NEON RAIN", 80),
          ("theatre", "GRAND STAGE", 0), ("islands", "SKY ISLANDS", 120), ("abyss", "DEEP SEA", 0))


def add(scene, layer, at, strength=1.0):
    """Additive blending, as the game draws lights."""
    full = Image.new("RGBA", scene.size, (0, 0, 0, 0))
    full.paste(layer, at)
    alpha = full.getchannel("A").point(lambda a: int(a * strength))
    lit = ImageChops.multiply(full.convert("RGB"), Image.merge("RGB", (alpha,) * 3))
    return ImageChops.add(scene.convert("RGB"), lit).convert("RGBA")


def scenery(name, seconds):
    """The scenery of a theme, without its menu: its textured layers and a few of its lights, at a given time."""
    theme = json.loads((ASSETS / "showcase" / f"{name}.json").read_text(encoding="utf-8"))["background"]
    size = theme.get("width", 512), theme.get("height", 288)
    o = Image.new("RGBA", size, tuple(bytes.fromhex(theme.get("fill", "000000"))) + (255,))
    rng = np.random.default_rng(7)
    for layer in theme["layers"]:
        if "texture" in layer and "emitter" not in layer:
            im = load(ASSETS / layer["texture"].split(":")[1])
            count = layer.get("frames", 1)
            if count > 1:
                tall = im.height // count
                index = int(seconds * 1000 / layer.get("frameMillis", 100)) % count
                im = im.crop((0, index * tall, im.width, (index + 1) * tall))
            box = layer.get("area", {"x": 0, "y": 0, "width": size[0], "height": size[1]})
            if im.size != (box["width"], box["height"]):
                im = im.resize((box["width"], box["height"]), Image.NEAREST)
            drift = layer.get("drift", {})
            wave = np.sin(seconds / drift.get("period", 1) * 2 * np.pi) if drift else 0
            at = round(box["x"] + drift.get("x", 0) * wave), round(box["y"] + drift.get("y", 0) * wave)
            strength = layer.get("opacity", 1.0) * (0.8 if "pulse" in layer else 1)
            if layer.get("additive"):
                o = add(o, im, at, strength)
            else:
                if strength < 1:
                    im.putalpha(im.getchannel("A").point(lambda a, s=strength: int(a * s)))
                full = Image.new("RGBA", size)
                full.paste(im, at)
                o.alpha_composite(full)
        elif "emitter" in layer and layer["emitter"].get("colors"):
            emitter, draw = layer["emitter"], ImageDraw.Draw(o)
            box = emitter.get("area", {"x": 0, "y": 0, "width": size[0], "height": size[1]})
            for _ in range(min(emitter.get("count", 20), 90) // 2):
                x, y = box["x"] + rng.uniform(0, box["width"]), box["y"] + rng.uniform(0, box["height"])
                color = tuple(bytes.fromhex(emitter["colors"][rng.integers(len(emitter["colors"]))][-6:]))
                if rng.uniform() < 0.7:
                    draw.point((x, y), fill=color + (255,))
    return o


def banner(name="banner"):
    left, right = (load(SHOW / "theatre" / f"curtain_{side}.png") for side in ("left", "right"))
    valance, audience, logo = (load(SHOW / "theatre" / f"{n}.png") for n in ("valance", "audience", "logo"))
    left, right = left.crop((0, 0, 96, 288)), right.crop((right.width - 96, 0, right.width, 288))
    line = lettering("SET THE STAGE.", 1)
    halo = Image.new("RGBA", (512, 288), (6, 2, 12, 0))                # darker behind the name, whatever the scene
    ImageDraw.Draw(halo).rounded_rectangle((146, 84, 366, 166), 30, fill=(6, 2, 12, 150))
    halo = halo.filter(ImageFilter.GaussianBlur(16))
    images, times = [], []

    def stage(scene, shut, dim=0.0):
        o = scene.copy()
        if dim:
            o = Image.blend(o, Image.new("RGBA", o.size, (8, 3, 10, 255)), dim)
        wide = round(72 + (262 - 72) * shut)
        o.alpha_composite(left.resize((wide, 288), Image.NEAREST), (0, 0))
        o.alpha_composite(right.resize((wide, 288), Image.NEAREST), (512 - wide, 0))
        o.alpha_composite(valance)
        o.alpha_composite(audience)
        o.alpha_composite(halo)
        o.alpha_composite(logo, ((512 - logo.width) // 2, 92))
        o.alpha_composite(line, ((512 - line.width) // 2, 142))
        return o.convert("RGB").crop((0, 0, 512, 288)).resize((1024, 576), Image.NEAREST)

    for k, (scene, _, x) in enumerate(SCENES):
        views = [scenery(scene, 1.6 + i * 0.35).crop((x, 0 if scene in ("aurora", "theatre", "abyss") else 60, x + 512, 288 if scene in ("aurora", "theatre", "abyss") else 348)) for i in range(5)]
        for shut, dim, time in ((1, 0.6, 260), (0.8, 0.4, 70), (0.45, 0.2, 70), (0.15, 0, 80)):
            images.append(stage(views[0], shut, dim))
            times.append(time)
        for view in views:
            images.append(stage(view, 0))
            times.append(420)
        for shut, dim, time in ((0.2, 0, 70), (0.55, 0.2, 70), (0.85, 0.4, 70)):
            images.append(stage(views[-1], shut, dim))
            times.append(time)
    # the first picture is the one a reader sees without animation: an open stage
    turn = 5
    images, times = images[turn:] + images[:turn], times[turn:] + times[:turn]
    OUT.mkdir(parents=True, exist_ok=True)
    images[0].save(OUT / f"{name}.webp", save_all=True, append_images=images[1:], duration=times, loop=0, quality=72, method=4)


# ------------------------------------------------------------------ headers and buttons
def header(name, text, drawing, lit=False):
    h, above = 170, 40
    o = Image.new("RGBA", (W, h + above))
    o.alpha_composite(sliced(SPRITES / "theatre" / ("button_highlighted.png" if lit else "button.png"), W, h, 5, 5), (0, above))
    glow = Image.new("RGBA", o.size)
    ImageDraw.Draw(glow).ellipse((20, above + 5, 270, h + above - 5), fill=(255, 176, 70, 90))
    o.alpha_composite(glow.filter(ImageFilter.GaussianBlur(26)))
    im = shadow(sign(drawing, 170), 8)
    middle(o, im, 145, (h + above) // 2 + 12)
    title(o, 290, above + 36, text, 5, most=1250)
    keep(o, name)


def button(name, text, drawing):
    o = sliced(SPRITES / "theatre" / "button.png", 500, 124, 5, 4)
    middle(o, shadow(sign(drawing, 80), 5), 76, 62)
    write(o, 138, 36, text, 42)
    keep(o, name)


# ------------------------------------------------------------------ cards
def c_promise():
    o = panel(W, 835, 3)
    cells = ((LANTERN, "A title screen\n*in one JSON file*", 0), (COMPASS, "A HUD players\n*arrange in game*", 0), (GEM, "Boss bars and titles\n*with an entrance*", 1),
             (ICON + "options", "Pause and options\n*in the same style*", 0), (ICON + "mods", "Your own screens,\n*buttons and lists*", 0), (STAR, "Six scenes to copy.\n_No Java_", 1))
    w, h = (W - 2 * M) // 2, 237
    for i, (s, t, rose) in enumerate(cells):
        e = niche(w - 16, h - 16, (104, 26, 62) if rose else (96, 58, 20))
        middle(e, shadow(sign(s, 150), 6), 124, (h - 16) // 2)
        write(e, 232, 52, t, 44)
        o.alpha_composite(e, (M + 8 + i % 2 * w, M + 4 + i // 2 * h))
    keep(o, "card-promise")


def c_scenes():
    o = panel(W, 1125, 5)
    words = ("Fireworks over the river", "Snow, fire and aurora", "Holograms in the rain", "Spotlights and confetti", "Waterfalls in the clouds", "Whales and jellyfish")
    w = (W - 2 * M - 60) // 3
    for i, ((scene, name, _), text) in enumerate(zip(SCENES, words)):
        x, y = M + 12 + i % 3 * (w + 30), M + 14 + i // 3 * 440
        framed(o, shot(f"store-{scene}", w - 24, 262), x, y)
        title(o, x + (w - 24) // 2, y + 284, name, 3, center=True, most=w - 10)
        write(o, x + (w - 24) // 2, y + 348, text, 34, anchor="m")
    write(o, W // 2, 968, "Each one is *a single JSON file*. Move the mouse: the scenery follows.\n_Every scene can become your template._", 42, anchor="m")
    keep(o, "card-scenes")


def c_json():
    o = panel(W, 960, 7)
    page = Image.new("RGB", (560, 640), (16, 10, 22))
    lines = (ROOT / "tools" / "page-extract.txt").read_text(encoding="utf-8").splitlines()
    draw, mono = ImageDraw.Draw(page), ImageFont.truetype("consolab.ttf", 34)
    for i, line in enumerate(lines):
        assert draw.textlength(line, mono) <= 530, line
        x = 20
        for k, part in enumerate(line.split('"')):                     # names and values in quotes are gold
            part = f'"{part}"' if k % 2 else part
            draw.text((x, 22 + i * 46), part, font=mono, fill=GOLD if k % 2 else (206, 190, 214))
            x += draw.textlength(part, mono)
    framed(o, page, M + 14, M + 14)
    framed(o, shot("store-festival", 860, 484), 680, M + 14)
    for i, (n, t) in enumerate((("SAVE", "the file"), ("F3+T", "in game"), ("LOOK", "at it live"))):
        e = niche(280, 128)
        title(e, 140, 14, n, 3, center=True)
        write(e, 140, 74, t, 34, MUTED, "m")
        o.alpha_composite(e, (670 + i * 298, 586))
    write(o, W // 2, 776, "Layers that follow the mouse, animated sprites, light, six kinds of particles,\na logo that drops in. *What you write is what you get*, without a restart.", 40, anchor="m")
    keep(o, "card-json")


def c_hud():
    o = panel(W, 1130, 9)
    framed(o, shot("hud-world", 920, 518, light=1.12), M + 14, M + 14)
    for i, (box, text) in enumerate((((6, 584, 360, 714), "Health, food, armour"), ((6, 4, 296, 96), "Where you are"), ((536, 126, 744, 170), "Warnings, when needed"))):
        e = niche(528, 160)
        im = Image.open(SHOTS / "hud-low-health.png").convert("RGB").crop(box)
        im.thumbnail((488, 94), Image.LANCZOS)
        e.paste(im, ((528 - im.width) // 2, 60 - im.height // 2))
        write(e, 264, 108, text, 34, anchor="m")
        o.alpha_composite(e, (1012, M + 6 + i * 178))
    title(o, M + 14, 640, "YOU WRITE IT. THEY MOVE IT.", 5, most=1460)
    framed(o, shot("hud-editor-selected", 560, 315, light=1.1), M + 14, 760, (255, 154, 200))
    write(o, 680, 756, "One file: texts, bars, images, items,\nand *when to show them*.", 44)
    write(o, 680, 890, "In game, *F7* opens the editor. Players\n_move, resize or hide_ every element,\nand their layout is saved.", 44)
    keep(o, "card-hud")


def c_menus():
    o = panel(W, 1130, 11)
    w = (W - 2 * M - 40) // 2
    for i, (name, text) in enumerate((("options", "OPTIONS"), ("worlds", "WORLDS"), ("pause", "PAUSE"), ("death", "DEATH"))):
        x, y = M + 14 + i % 2 * (w + 28), M + 14 + i // 2 * 440
        framed(o, shot(f"menu-{name}", w - 16, 340, (90, 0, 1190, 520) if name == "pause" else (0, 0, 1280, 620), 1.1), x, y)
        title(o, x + (w - 16) // 2, y + 362, text, 3, center=True)
    write(o, W // 2, 958, "Your scene behind, *your buttons, your colours*, down to the tooltips.\nAnyone who prefers the plain menus _turns it off_ in the config.", 42, anchor="m")
    keep(o, "card-menus")


def c_moments():
    o = panel(W, 1080, 13)
    framed(o, shot("card-title", 1448, 400, (350, 176, 930, 336), 1.12), M + 16, M + 14)
    title(o, M + 14, 492, "MAKE AN ENTRANCE", 5)
    write(o, M + 14, 596, "The titles of /title, datapacks and servers become *animated cards*.", 42)
    bar = Image.open(SHOTS / "moments-both.png").convert("RGB").crop((420, 556, 860, 612)).resize((1320, 168), Image.NEAREST)
    framed(o, ImageEnhance.Brightness(bar).enhance(1.1), (W - 1320) // 2, 700, (255, 154, 200))
    write(o, W // 2, 906, "Bars open, *shake when hit*, and _lost health lingers_ for a moment.\nThe dragon, the wither, raids, the bosses of other mods.", 42, anchor="m")
    keep(o, "card-moments")


def c_screens():
    o = panel(W, 900, 15)
    framed(o, shot("screen-shop", 860, 516, (330, 174, 950, 546), 1.15), M + 14, M + 14, (126, 224, 255))
    framed(o, shot("screen-camp", 540, 407, (380, 164, 900, 556), 1.15), 990, M + 14, (126, 224, 255))
    e = niche(558, 96, (24, 64, 92), (90, 160, 190))
    write(e, 279, 24, "Opens with *its own key*", 38, anchor="m")
    o.alpha_composite(e, (981, 500))
    title(o, M + 14, 632, "A SHOP, A CAMP, A LETTER", 5, "cyan", most=1460)
    write(o, M + 14, 740, "Panels, gauges, text fields, scrolling lists and buttons that ^run a command^,\n^open a link^ or lead to another screen.", 42)
    keep(o, "card-screens")


def c_voices():
    o = panel(W, 1150, 17)
    framed(o, shot("choice-hover", 1240, 630, (240, 150, 1040, 556), 1.2), (W - 1240) // 2, M + 14)
    title(o, M + 14, 730, "PICK A CARD", 5)
    write(o, M + 14, 836, "A class, a path, a gift:\n*up to eight cards* that arrive,\nlift under the pointer,\nthen run your command.", 42)
    framed(o, shot("bubble-near", 700, 340, (420, 26, 860, 240), 1.12), 832, 748, (255, 154, 200))
    keep(o, "card-voices")


HEADERS = {"head-scenes": ("SIX SCENES INSIDE", LANTERN), "head-yours": ("MAKE IT YOURS", STAR), "head-hud": ("A HUD OF YOUR OWN", COMPASS),
           "head-menus": ("THE MENUS FOLLOW", ICON + "options"), "head-moments": ("BIG MOMENTS", GEM), "head-screens": ("YOUR OWN SCREENS", ICON + "mods"),
           "head-voices": ("CHOICES AND VOICES", STAR),
           "head-first": ("YOUR FIRST SCREEN", FIRE), "head-developers": ("FOR DEVELOPERS", BALLOON), "head-install": ("BEFORE YOU INSTALL", MOON),
           "head-packs": ("FOR MODPACKS", HEART), "head-help": ("QUESTIONS", JELLY)}
BUTTONS = {"button-wiki": ("Read the wiki", ICON + "language"), "button-bug": ("Report a bug", ICON + "quit"), "button-source": ("Source code", ICON + "mods")}
CARDS = {"card-promise": c_promise, "card-scenes": c_scenes, "card-json": c_json, "card-hud": c_hud, "card-menus": c_menus, "card-moments": c_moments,
         "card-screens": c_screens, "card-voices": c_voices}


def main():
    names = ["banner", *HEADERS, *BUTTONS, *CARDS]
    if sys.argv[1:]:
        names = [n for n in names if any(n.startswith(a) for a in sys.argv[1:])]
    for name in names:
        if name == "banner":
            banner()
        elif name in HEADERS:
            header(name, *HEADERS[name])
        elif name in BUTTONS:
            button(name, *BUTTONS[name])
        else:
            CARDS[name]()
        path = OUT / f"{name}.webp"
        print(name, Image.open(path).size, path.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
