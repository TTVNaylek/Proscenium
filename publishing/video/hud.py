"""Custom HUD of the video: JSON elements for config/proscenium/elements and their textures in the pack."""
import math
import os

import numpy as np
from PIL import Image, ImageDraw

from common import HERE, blank, rgba, save, write_json

ELEMENTS = os.path.join(HERE, "profile", "config", "proscenium", "elements")
GOLD, GOLD_D, INK = (232, 186, 96, 255), (128, 88, 48, 255), (14, 12, 24, 215)


def t(name, img):
    return save(img, "gui", "hud", name + ".png")


def panel(name, w, h):
    img = blank(w, h)
    d = ImageDraw.Draw(img)
    d.rectangle([1, 1, w - 2, h - 2], fill=INK)
    for y in range(2, h - 2, 2):
        d.line([(2, y), (w - 3, y)], fill=(24, 20, 40, 215))
    d.rectangle([0, 0, w - 1, h - 1], outline=(8, 6, 12, 255))
    d.rectangle([1, 1, w - 2, h - 2], outline=GOLD_D)
    for cx, cy, sx, sy in ((0, 0, 1, 1), (w - 1, 0, -1, 1), (0, h - 1, 1, -1), (w - 1, h - 1, -1, -1)):
        d.line([(cx + sx, cy + sy), (cx + 7 * sx, cy + sy)], fill=GOLD)
        d.line([(cx + sx, cy + sy), (cx + sx, cy + 7 * sy)], fill=GOLD)
        d.point((cx + 3 * sx, cy + 3 * sy), fill=GOLD)
    return t(name, img)


def gauge(name, w, h, top, bottom, ticks=10):
    """A textured fill: the library uncovers it as the value grows."""
    k = np.linspace(0, 1, h)[:, None, None]
    a = np.zeros((h, w, 4))
    a[..., :3] = np.array(top) * (1 - k) + np.array(bottom) * k
    a[..., 3] = 255
    a[0, :, :3] = np.minimum(np.array(top) * 1.45, 255)
    for x in range(w // ticks, w, w // ticks):
        a[:, x, :3] *= 0.55
    return t(name, rgba(a))


def vial(name, w, h, top, bottom):
    k = np.linspace(0, 1, h)[:, None, None]
    a = np.zeros((h, w, 4))
    a[..., :3] = np.array(top) * (1 - k) + np.array(bottom) * k
    a[..., 3] = 255
    a[:, 1, :3] = np.minimum(a[:, 1, :3] * 1.6, 255)
    for y in range(5, h, 7):
        a[y, w // 2:, :3] *= 0.6
    return t(name, rgba(a))


def icon(name, draw, size=9):
    img = blank(size, size)
    draw(ImageDraw.Draw(img))
    return t(name, img)


def compass(direction):
    img = blank(32, 32)
    d = ImageDraw.Draw(img)
    d.ellipse([0, 0, 31, 31], fill=INK, outline=GOLD)
    d.ellipse([3, 3, 28, 28], outline=GOLD_D)
    for k in range(8):
        a = k * math.pi / 4
        d.line([(16 + math.cos(a) * 10, 16 + math.sin(a) * 10), (16 + math.cos(a) * 12, 16 + math.sin(a) * 12)], fill=GOLD)
    a = {"east": 0, "south": math.pi / 2, "west": math.pi, "north": -math.pi / 2}[direction]
    ux, uy = math.cos(a), math.sin(a)
    for sign, color in ((1, (236, 72, 72, 255)), (-1, (220, 224, 236, 255))):
        d.polygon([(15.5 + ux * 12 * sign, 15.5 + uy * 12 * sign), (15.5 - uy * 4, 15.5 + ux * 4),
                   (15.5 + uy * 4, 15.5 - ux * 4)], fill=color)
    d.ellipse([14, 14, 17, 17], fill=GOLD)
    return t("compass_" + direction, img)


# parts of the vanilla HUD each element stands in for: the game stops drawing them while the element is shown
REPLACES = {"vitals": ["health", "armor", "food", "experience"], "vials": ["health", "food"], "breath": ["air"],
            "effects": ["effects"], "held": ["item_name"]}


def element(name, title, anchor, x, y, w, h, parts, **extra):
    if name in REPLACES:
        extra["replaces"] = REPLACES[name]
    assert 1 <= len(parts) <= 64, name
    write_json({"version": 1, "name": title, "anchor": anchor, "x": x, "y": y, "width": w, "height": h, **extra,
                "parts": parts}, ELEMENTS, name + ".json")


def image(tex, x, y, w, h, **extra):
    return {"type": "image", "x": x, "y": y, "texture": tex, "width": w, "height": h, **extra}


def text(value, x, y, color="FFFFFF", **extra):
    return {"type": "text", "x": x, "y": y, "text": value, "color": color, **extra}


def bar(x, y, w, h, value, top, **extra):
    return {"type": "bar", "x": x, "y": y, "width": w, "height": h, "value": value, "max": top, **extra}


def when(var, **tests):
    return {"var": var, **tests}


def vitals():
    heart = icon("heart", lambda d: (d.polygon([(0, 2), (2, 0), (4, 2), (6, 0), (8, 2), (8, 4), (4, 8), (0, 4)],
                 fill=(232, 62, 74, 255)), d.point((2, 2), fill=(255, 200, 200, 255))))
    food = icon("food", lambda d: (d.ellipse([2, 0, 8, 6], fill=(214, 142, 62, 255)),
                d.line([(1, 7), (4, 4)], fill=(240, 232, 210, 255), width=2)))
    armor = icon("armor", lambda d: d.polygon([(0, 1), (4, 0), (8, 1), (7, 6), (4, 8), (1, 6)], fill=(170, 200, 232, 255)))
    # the bars stop at x=122 and the numbers are right-aligned at x=168: "100/100" still fits between them
    parts = [
        image(panel("panel_vitals", 176, 64), 0, 0, 176, 64),
        text("{name}", 8, 6, "FFE2A8"), text("Lv {level}", 168, 6, "8CF08C", align="right"),
        image(heart, 8, 19, 9, 9),
        bar(22, 19, 100, 9, "health", "max_health", texture=gauge("health", 100, 9, (244, 92, 92), (140, 24, 44)),
            background="C0200810"),
        text("{health}/{max_health}", 168, 20, "FFB4B4", align="right", when=when("absorption", below=1)),
        text("{health}+{absorption}", 168, 20, "FFE060", align="right", when=when("absorption", above=0)),
        image(food, 8, 31, 9, 9),
        bar(22, 32, 100, 7, "food", 20, texture=gauge("hunger", 100, 7, (240, 178, 80), (146, 86, 30)),
            background="C0201408"),
        text("{food}", 168, 32, "FFD498", align="right"),
        image(armor, 8, 43, 9, 9),
        bar(22, 44, 100, 7, "armor", 20, texture=gauge("shield", 100, 7, (196, 222, 250), (74, 106, 156), 20),
            background="C00C1420"),
        text("{armor}", 168, 44, "C8E0FF", align="right"),
        bar(8, 56, 160, 3, "xp", 1, color="7CF060", background="C0102008"),
    ]
    element("vitals", "Vitals", "bottom_left", 4, -4, 176, 64, parts, when=when("gamemode", **{"is": ["survival", "adventure"]}))


def compass_card():
    parts = [image(panel("panel_compass", 142, 44), 0, 0, 142, 44)]
    for direction in ("north", "south", "east", "west"):
        parts.append(image(compass(direction), 6, 6, 32, 32, when=when("facing", **{"is": direction})))
        parts.append(text(direction.upper(), 44, 7, "FFD470", when=when("facing", **{"is": direction})))
    parts += [text("X {x}", 44, 20, "FF9C9C"), text("Z {z}", 94, 20, "9CC0FF"), text("Y {y}", 44, 31, "B4F0A0"),
              text("light {light}", 136, 31, "FFF0A0", align="right"),
              text("!", 128, 7, "FF5050", when={"all": [when("light", below=8),
                                                        when("dimension", **{"is": "minecraft:overworld"})]})]
    element("compass", "Compass", "top_left", 4, 4, 142, 44, parts)


def location():
    biomes = [("plains", "Open Plains", "A8E870", "minecraft:grass_block"),
              ("cherry_grove", "Cherry Grove", "FFA8D0", "minecraft:cherry_sapling"),
              ("forest", "Whispering Forest", "70D060", "minecraft:oak_sapling"),
              ("dark_forest", "Dark Forest", "5CA868", "minecraft:dark_oak_sapling"),
              ("desert", "Burning Sands", "FFD470", "minecraft:cactus"),
              ("snowy_plains", "Frozen Fields", "C8F0FF", "minecraft:snowball"),
              ("jungle", "Deep Jungle", "60E080", "minecraft:jungle_sapling"),
              ("ocean", "Open Ocean", "70B8FF", "minecraft:heart_of_the_sea"),
              ("nether_wastes", "Nether Wastes", "FF7050", "minecraft:netherrack"),
              ("crimson_forest", "Crimson Forest", "FF4C6C", "minecraft:crimson_fungus"),
              ("warped_forest", "Warped Forest", "50F0D0", "minecraft:warped_fungus"),
              ("the_end", "The End", "D8A8FF", "minecraft:ender_eye"),
              ("taiga", "Pine Taiga", "8CD8B0", "minecraft:spruce_sapling"),
              ("snowy_taiga", "Snowy Taiga", "D8F4FF", "minecraft:snow_block"),
              ("birch_forest", "Birch Woods", "E0F0A0", "minecraft:birch_sapling"),
              ("savanna", "Golden Savanna", "E8C060", "minecraft:acacia_sapling"),
              ("swamp", "Murky Swamp", "90B070", "minecraft:lily_pad"),
              ("beach", "Sandy Shore", "F8E8A8", "minecraft:sand"),
              ("river", "Riverside", "80C8FF", "minecraft:water_bucket")]
    parts = [image(panel("panel_location", 164, 34), 0, 0, 164, 34)]
    known = []
    for biome, label, color, item in biomes:
        cond = when("biome", **{"is": "minecraft:" + biome})
        known.append("minecraft:" + biome)
        parts.append({"type": "item", "x": 8, "y": 9, "item": item, "when": cond})
        parts.append(text(label, 94, 7, color, align="center", when=cond))
    other = {"not": when("biome", **{"is": known})}
    parts += [{"type": "item", "x": 8, "y": 9, "item": "minecraft:filled_map", "when": other},
              text("{biome_name}", 94, 7, "FFFFFF", align="center", when=other),
              text("Day {day}  -  {time}", 94, 20, "C8C0E0", align="center")]
    element("location", "Location", "top", 0, 4, 164, 34, parts)


def performance():
    parts = [image(panel("panel_perf", 92, 32), 0, 0, 92, 32),
             text("{fps} FPS", 8, 6, "8CF08C", when=when("fps", above=59)),
             text("{fps} FPS", 8, 6, "FF8C70", when=when("fps", below=60)),
             text("{ping} ms", 8, 18, "A8D8FF"),
             bar(66, 6, 18, 20, "fps", 165, direction="up", color="D07CF08C", background="80000000")]
    element("performance", "Performance", "top_right", -4, 4, 92, 32, parts)


def equipment():
    parts = [image(panel("panel_gear", 72, 96), 0, 0, 72, 96)]
    for i, slot in enumerate(("mainhand", "head", "chest", "legs", "feet")):
        y = 5 + i * 18
        parts.append({"type": "item", "x": 6, "y": y, "slot": slot, "count": True})
        prefix = "held" if slot == "mainhand" else slot
        worn = when(prefix + "_max_durability", above=0)
        parts.append(bar(27, y + 10, 38, 3, prefix + "_durability", prefix + "_max_durability", color="60E060",
                         background="C0000000", when=worn))
        parts.append(text("{" + prefix + "_durability}", 27, y + 1, "E8E8F0", when=worn))
    element("equipment", "Equipment", "right", -4, 0, 72, 96, parts)


def held():
    parts = [image(panel("panel_held", 150, 18), 0, 0, 150, 18),
             text("{held}", 75, 5, "FFE8B0", align="center", when=when("held_count", below=2)),
             text("{held}  x{held_count}", 75, 5, "FFE8B0", align="center", when=when("held_count", above=1))]
    element("held", "Held item", "bottom", 0, -88, 150, 18, parts, when=when("held_count", above=0))


def warnings():
    def banner(name, color):
        w, h = 150, 22
        img = blank(w, h)
        d = ImageDraw.Draw(img)
        for x in range(w):
            a = int(230 * min(1, min(x, w - 1 - x) / 34))
            d.line([(x, 1), (x, h - 2)], fill=(color[0] // 3, color[1] // 3, color[2] // 3, a))
            d.point((x, 0), fill=(*color, a))
            d.point((x, h - 1), fill=(*color, a))
        return t(name, img)

    element("low_health", "Low health", "center", 0, -62, 150, 22,
            [image(banner("warn_health", (255, 60, 70)), 0, 0, 150, 22),
             text("LOW HEALTH  {health}", 75, 7, "FF9C9C", align="center")],
            when={"all": [when("health", above=0, below=7), when("gamemode", **{"is": ["survival", "adventure"]})]})
    element("breath", "Breath", "center", 0, 44, 150, 22,
            [image(banner("warn_air", (90, 190, 255)), 0, 0, 150, 22), text("BREATH", 75, 4, "C8ECFF", align="center"),
             bar(35, 15, 80, 3, "air", "max_air", color="8CD8FF", background="C0001830")],
            when=when("air", below="max_air"))
    element("effects", "Effects", "top_right", -4, 40, 220, 12,
            [text("{effects}", 220, 2, "E0B0FF", align="right")], when=when("effect_count", above=0))
    element("nether", "Nether badge", "top", 0, 40, 130, 20,
            [image(banner("warn_nether", (255, 130, 40)), 0, 0, 130, 22),
             text("HOSTILE DIMENSION", 65, 7, "FFC080", align="center")],
            when=when("dimension", **{"is": "minecraft:the_nether"}))


def vials():
    parts = [image(panel("panel_vials", 40, 62), 0, 0, 40, 62),
             bar(7, 7, 10, 48, "health", "max_health", direction="up", background="C0200810",
                 texture=vial("vial_health", 10, 48, (255, 110, 110), (130, 16, 40))),
             bar(23, 7, 10, 48, "food", 20, direction="up", background="C0201408",
                 texture=vial("vial_food", 10, 48, (255, 196, 90), (140, 76, 24)))]
    element("vials", "Vials (live demo)", "left", 4, -20, 40, 62, parts, visible=False)


def build():
    vitals()
    compass_card()
    location()
    performance()
    equipment()
    held()
    warnings()
    vials()
