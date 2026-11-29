#!/usr/bin/env python3
"""
Composes the banner of the project pages and of the README (publishing/banner.png) from the artwork of the built-in
showcase: the layers of the northern camp, its logo on the left, pixels enlarged without smoothing (needs Pillow):

    python tools/make_banner.py
"""
import os
import random

from PIL import Image, ImageChops, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SRC = os.path.join(ROOT, "src", "main", "resources", "assets", "proscenium", "textures", "showcase")
OUT = os.path.join(ROOT, "publishing", "banner.png")
WIDTH, HEIGHT, TOP, ZOOM = 512, 176, 88, 3


def load(*path):
    return Image.open(os.path.join(SRC, *path)).convert("RGBA")


def add(scene, layer, at=(0, 0), opacity=1.0):
    """Additive blending, as the game draws lights."""
    full = Image.new("RGBA", scene.size, (0, 0, 0, 0))
    full.paste(layer, at)
    alpha = full.getchannel("A").point(lambda a: int(a * opacity))
    lit = ImageChops.multiply(full.convert("RGB"), Image.merge("RGB", (alpha, alpha, alpha)))
    scene.paste(ImageChops.add(scene.convert("RGB"), lit).convert("RGBA"))


def main():
    rng = random.Random(11)
    scene = load("aurora", "sky.png")
    add(scene, load("aurora", "halo.png"), (397, TOP - 23), 0.8)
    scene.alpha_composite(load("aurora", "moon.png"), (430, TOP + 10))
    add(scene, load("aurora", "veil_a.png"), (0, 12))
    add(scene, load("aurora", "veil_b.png"), (0, 26), 0.8)
    scene.alpha_composite(load("aurora", "mountains.png"))
    scene.alpha_composite(load("aurora", "lake.png"))
    add(scene, load("aurora", "shimmer.png"))
    scene.alpha_composite(load("aurora", "forest.png"))
    scene.alpha_composite(load("aurora", "ground.png"))
    add(scene, load("aurora", "fireglow.png"), (316 - 64, 234 - 64), 0.9)
    scene.alpha_composite(load("aurora", "fire.png").crop((0, 0, 32, 40)), (300, 214))

    draw = ImageDraw.Draw(scene)
    for _ in range(45):                                            # falling snow
        draw.point((rng.randrange(WIDTH), rng.randrange(TOP, TOP + HEIGHT)), fill=(220, 235, 255, 255))
    for _ in range(26):                                            # sparks rising from the fire
        draw.point((int(rng.gauss(316, 9)), rng.randint(140, 215)),
                   fill=rng.choice([(255, 179, 71), (255, 224, 163), (255, 122, 48)]) + (255,))
    for _ in range(18):                                            # fireflies
        x, y = rng.randrange(20, 490), rng.randrange(206, 258)
        add(scene, load("light.png").resize((9, 9)), (x - 4, y - 4), 0.35)
        ImageDraw.Draw(scene).point((x, y), fill=(220, 255, 150, 255))

    banner = scene.crop((0, TOP, WIDTH, TOP + HEIGHT))
    veil = Image.new("RGBA", banner.size, (0, 0, 0, 0))            # darker on the left, under the logo
    pen = ImageDraw.Draw(veil)
    for x in range(300):
        pen.line([(x, 0), (x, HEIGHT)], fill=(3, 6, 16, int(150 * (1 - x / 300))))
    banner.alpha_composite(veil)
    logo = load("aurora", "logo.png")
    logo = logo.crop(logo.getbbox())
    banner.alpha_composite(logo, (28, (HEIGHT - logo.height) // 2))
    banner.resize((WIDTH * ZOOM, HEIGHT * ZOOM), Image.NEAREST).convert("RGB").save(OUT, optimize=True)
    print(OUT, logo.size)


if __name__ == "__main__":
    main()
