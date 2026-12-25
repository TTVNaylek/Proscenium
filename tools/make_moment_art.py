"""Draw the pictures of the demonstration boss bar and title card.

    python tools/make_moment_art.py

Writes boss_*.png and card_*.png in src/main/resources/assets/proscenium/textures/showcase/hud/.
"""
import math
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/proscenium/textures/showcase/hud"
DARK, SHADE, GOLD, LIGHT = (18, 12, 26, 255), (104, 62, 30, 255), (214, 156, 72, 255), (255, 226, 150, 255)
RED = [(255, 150, 132), (236, 84, 84), (206, 48, 66), (170, 30, 58), (124, 18, 48)]


def new(width, height):
    return Image.new("RGBA", (width, height), (0, 0, 0, 0))


def rect(image, x1, y1, x2, y2, color):
    for y in range(max(0, y1), min(image.height, y2)):
        for x in range(max(0, x1), min(image.width, x2)):
            image.putpixel((x, y), color)


def diamond(image, cx, cy, radius, color):
    for dy in range(-radius, radius + 1):
        half = radius - abs(dy)
        rect(image, cx - half, cy + dy, cx + half + 1, cy + dy + 1, color)


def frame():
    """204x15, hollow: the gauge of 184x7 shows through at 10, 4."""
    out = new(204, 15)
    for color, d in ((DARK, 1), (SHADE, 2), (GOLD, 3)):
        rect(out, 6 + d, d, 198 - d, 15 - d, color)
    rect(out, 9, 3, 195, 4, LIGHT)
    rect(out, 10, 4, 194, 11, (0, 0, 0, 0))
    for x in (56, 102, 148):     # quarter marks
        rect(out, x, 3, x + 1, 5, SHADE)
        rect(out, x, 10, x + 1, 12, SHADE)
    for cx in (7, 196):          # a gem at each end
        diamond(out, cx, 7, 7, DARK)
        diamond(out, cx, 7, 6, SHADE)
        diamond(out, cx, 7, 5, GOLD)
        diamond(out, cx, 7, 3, DARK)
        diamond(out, cx, 7, 2, (206, 48, 66, 255))
        out.putpixel((cx, 6), (255, 190, 170, 255))
    return out


def fill():
    out = new(184, 7)
    for y in range(7):
        color = RED[min(4, y * 5 // 7)]
        for x in range(184):
            lit = 14 if (x + y) % 23 < 3 else 0
            out.putpixel((x, y), tuple(min(255, c + lit) for c in color) + (255,))
    return out


def band():
    out = new(280, 58)
    for x in range(280):
        side = min(1.0, (1 - abs(x - 139.5) / 140) * 2.2)
        for y in range(58):
            edge = min(1.0, min(y, 57 - y) / 5)
            # a coarse dither keeps the pixel look of the scenes
            noise = ((x * 7 + y * 13) % 16 - 8) / 90
            alpha = max(0.0, min(1.0, side * edge * 0.82 + (noise if 0 < side * edge < 1 else 0)))
            out.putpixel((x, y), (16, 11, 26, int(alpha * 255)))
    return out


def line():
    out = new(220, 9)
    for x in range(220):
        away = abs(x - 110) / 110
        if abs(x - 110) > 9:
            alpha = int(255 * (1 - away) ** 0.7)
            out.putpixel((x, 4), GOLD[:3] + (alpha,))
            if away < 0.55:
                out.putpixel((x, 5), SHADE[:3] + (alpha,))
    for cx in (92, 128):
        diamond(out, cx, 4, 1, LIGHT)
    return out


def gem():
    """Eight frames of 15x15, one above the other: a stone that turns."""
    out = new(15, 15 * 8)
    for index in range(8):
        top = index * 15
        wide = max(1, round(7 * abs(math.cos(math.pi * index / 8))))
        for dy in range(-7, 8):
            half = round((7 - abs(dy)) * wide / 7)
            for x in range(7 - half, 8 + half):
                border = abs(dy) + abs(x - 7) * 7 / wide >= 5.4
                left = x < 7
                color = GOLD if border and left else LIGHT if border else RED[1 if left == (index < 4) else 3] + (255,)
                out.putpixel((x, top + 7 + dy), color)
    return out


if __name__ == "__main__":
    for name, picture in (("boss_frame", frame()), ("boss_fill", fill()), ("card_band", band()), ("card_line", line()),
                          ("card_gem", gem())):
        picture.save(OUT / f"{name}.png", optimize=True)
        print(name, picture.size)
