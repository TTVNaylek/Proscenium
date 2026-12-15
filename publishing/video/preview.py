#!/usr/bin/env python3
"""
Draws a scene outside the game, with the movement rules of ParallaxBackground and Emitters (particle places differ, the
mouse is centred): python publishing/video/preview.py <output folder> [seconds...]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from common import H, PACK, W  # noqa: E402

ASSETS = os.path.join(PACK, "assets")
CACHE = {}


def texture(location):
    ns, path = location.split(":")
    if location not in CACHE:
        CACHE[location] = Image.open(os.path.join(ASSETS, ns, *path.split("/"))).convert("RGBA")
    return CACHE[location]


def wave(t, period, phase):
    return math.sin((t / max(0.01, period) + phase) * 2 * math.pi)


def put(canvas, img, x, y, alpha, additive):
    x, y = int(round(x)), int(round(y))
    x0, y0, x1, y1 = max(0, x), max(0, y), min(W, x + img.width), min(H, y + img.height)
    if x1 <= x0 or y1 <= y0 or alpha <= 0:
        return
    src = np.asarray(img.crop((x0 - x, y0 - y, x1 - x, y1 - y)), float)
    a = src[..., 3:] / 255 * min(1, alpha)
    dst = canvas[y0:y1, x0:x1]
    if additive:
        dst += src[..., :3] * a
        np.clip(dst, 0, 255, out=dst)
    else:
        dst[:] = dst * (1 - a) + src[..., :3] * a


def render(theme, t):
    fill = theme["background"]["fill"]
    canvas = np.zeros((H, W, 3)) + [int(fill[i:i + 2], 16) for i in (0, 2, 4)]
    for layer in theme["background"]["layers"]:
        alpha = layer.get("opacity", 1.0)
        if "pulse" in layer:
            p = layer["pulse"]
            alpha *= 1 - p["amount"] * (0.5 + 0.5 * wave(t, p["period"], p["phase"]))
        dx = dy = 0.0
        if "drift" in layer:
            d = layer["drift"]
            dx = d["x"] * wave(t, d["period"], d["phase"])
            dy = d["y"] * wave(t, d["period"], d["phase"] + 0.25)
        additive = layer.get("additive", False)
        if "emitter" in layer:
            particles(canvas, layer["emitter"], t, alpha, additive, dx, dy)
            continue
        tex = texture(layer["texture"])
        area = layer.get("area")
        w, h = (area["width"], area["height"]) if area else (W, H)
        frames = max(1, layer.get("frames", 1))
        frame = int(t * 1000 / max(1, layer.get("frameMillis", 1))) % frames
        img = tex.crop((0, frame * h, w, frame * h + h))
        assert tex.size == (w, h * frames), (layer["texture"], tex.size, w, h, frames)
        sx, sy = layer.get("scrollX", 0), layer.get("scrollY", 0)
        if "sway" in layer:
            s = layer["sway"]
            angle = s["degrees"] * wave(t, s["period"], s["phase"])
            full = Image.new("RGBA", (W, H))
            full.paste(img, (area["x"], area["y"]) if area else (0, 0))
            img = full.rotate(-angle, center=(s["pivotX"], s["pivotY"]), resample=Image.NEAREST)
            put(canvas, img, dx, dy, alpha, additive)
        elif area:
            x, y = area["x"], area["y"]
            if sx:
                x = (area["x"] + w + t * sx) % (W + w) - w
            if sy:
                y = (area["y"] + h + t * sy) % (H + h) - h
            put(canvas, img, x + dx, y + dy, alpha, additive)
        else:
            ox, oy = (t * sx) % w if sx else 0, (t * sy) % h if sy else 0
            for i in range(2 if sx else 1):
                for j in range(2 if sy else 1):
                    put(canvas, img, ox - i * w + dx, oy - j * h + dy, alpha, additive)
    return canvas


def particles(canvas, e, t, opacity, additive, dx, dy):
    area, style, speed = e["area"], e["style"], e["speed"] or 1
    rng = np.random.default_rng(99 + area["x"] * 31 + len(style))
    tex = texture(e["texture"]) if "texture" in e else None
    for i in range(e["count"]):
        a, b, c = rng.random(3)
        color = e["colors"][i % len(e["colors"])]
        rgb = [int(color[k:k + 2], 16) for k in (0, 2, 4)]
        size = max(1, e["size"]) * (2 if i % 6 == 0 else 1)
        rate = 0.6 + 0.8 * b
        if style in ("rise", "fall"):
            p = (a + t * speed * rate / area["height"]) % 1
            x = area["x"] + c * area["width"] + math.sin(t * 0.8 + i) * (9 if style == "fall" else 4)
            y = area["y"] + (1 - p if style == "rise" else p) * area["height"]
            alpha = math.sin(math.pi * p)
        elif style == "drift":
            p = (a + t * speed * rate / area["width"]) % 1
            x, y = area["x"] + p * area["width"], area["y"] + c * area["height"] + math.sin(t * 1.1 + i) * 3
            alpha = math.sin(math.pi * p)
        elif style == "twinkle":
            x, y = area["x"] + a * area["width"], area["y"] + c * area["height"]
            alpha = 0.15 + 0.85 * max(0, math.sin(t * speed * rate * 1.7 + i * 2.4)) ** 3
        elif style == "wander":
            s = t * speed * rate * 0.35
            x = area["x"] + a * area["width"] + math.sin(s + i) * 18 + math.sin(s * 2.3 + i * 5) * 7
            y = area["y"] + c * area["height"] + math.cos(s * 1.4 + i * 3) * 12 + math.sin(s * 3.1 + i) * 4
            alpha = 0.2 + 0.8 * (0.5 + 0.5 * math.sin(t * speed * 2.1 * rate + i * 1.9)) ** 2
        else:
            period = 3.5 + a * 7
            age = (t + a * 31) % period
            if age > 0.9:
                continue
            for s in range(22):
                at = age - s * 1.6 / speed
                if at < 0:
                    break
                dot = Image.new("RGBA", (1, 1), (*rgb, 255))
                put(canvas, dot, area["x"] + b * area["width"] - at * speed, area["y"] + c * area["height"] + at * speed * 0.45,
                    math.sin(math.pi * age / 0.9) * (1 - s / 22) * opacity, False)
            continue
        if tex:
            tinted = np.asarray(tex.resize((size, size), Image.NEAREST), float)
            tinted[..., :3] *= np.array(rgb) / 255
            put(canvas, Image.fromarray(tinted.astype(np.uint8), "RGBA"), x - size // 2 + dx, y - size // 2 + dy,
                alpha * opacity, additive)
        else:
            put(canvas, Image.new("RGBA", (size, size), (*rgb, 255)), x + dx, y + dy, alpha * opacity, False)


def main():
    out = sys.argv[1]
    times = [float(v) for v in sys.argv[2:]] or [3.0]
    os.makedirs(out, exist_ok=True)
    for slot in ("aurora", "theatre", "abyss"):
        with open(os.path.join(ASSETS, "proscenium", "showcase", slot + ".json"), encoding="utf-8") as f:
            theme = json.load(f)
        for t in times:
            img = Image.fromarray(render(theme, t).astype(np.uint8)).convert("RGBA")
            logo = texture(theme["logo"]["texture"])
            img.alpha_composite(logo, (48, 90))
            button = texture("video:textures/gui/sprites/%sbutton.png" % theme["spritePrefix"].split(":")[1])
            for k in range(5):
                img.alpha_composite(button, (76, 158 + k * 26))
            img.crop((16, 9, 656, 369)).resize((1280, 720), Image.NEAREST).save(os.path.join(out, f"{slot}_{t:g}.png"))


if __name__ == "__main__":
    main()
