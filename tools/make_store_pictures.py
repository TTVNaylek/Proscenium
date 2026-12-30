"""Build the pictures of the store pages, the README and the wiki from the stills of `./gradlew runCapture`.

    ./gradlew runCapture
    python tools/make_store_pictures.py

Writes publishing/gallery/, docs/showcase.png, docs/themed-menus.png and docs/wiki/images/. The GIF of the menu opening needs ffmpeg on the PATH;
without it the GIF already there is kept. Run it again after a version bump: the title screens show the version.
"""
import shutil
import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "build" / "capture" / "screenshots"
GALLERY = ROOT / "publishing" / "gallery"
WIKI = ROOT / "docs" / "wiki" / "images"
SCENES = [("festival", "1-lantern-night", "Lantern night"), ("aurora", "2-northern-camp", "Northern camp"),
          ("neon", "3-neon-rain", "Neon rain"), ("theatre", "4-grand-stage", "Grand stage"),
          ("islands", "5-sky-islands", "Sky islands"), ("abyss", "6-deep-sea", "Deep sea")]
BACK = (14, 12, 24)


def font(name, size):
    for folder in ("C:/Windows/Fonts", "/usr/share/fonts/TTF", "/usr/share/fonts/truetype/dejavu"):
        path = Path(folder) / name
        if path.exists():
            return ImageFont.truetype(str(path), size)
    return ImageFont.load_default(size)


def shot(name):
    return Image.open(SHOTS / f"{name}.png").convert("RGB")


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)


def cover():
    """The six scenes on one picture, with a title: first picture of the gallery and top of the README."""
    width, height = 1920, 1080
    out = Image.new("RGB", (width, height), BACK)
    draw = ImageDraw.Draw(out)
    draw.text((width // 2, 80), "Six animated title screens", font=font("segoeuib.ttf", 64), fill=(255, 226, 150), anchor="mm")
    draw.text((width // 2, 140), "Each one is a single JSON file. Export any of them as your own.",
              font=font("segoeui.ttf", 32), fill=(214, 218, 236), anchor="mm")
    gap = 18
    tile_w = (width - 4 * gap) // 3
    tile_h = tile_w * 9 // 16
    label = font("segoeuib.ttf", 26)
    for i, (scene, _, title) in enumerate(SCENES):
        x = gap + (i % 3) * (tile_w + gap)
        y = 215 + (i // 3) * (tile_h + gap + 44)
        out.paste(shot(f"store-{scene}").resize((tile_w, tile_h), Image.LANCZOS), (x, y))
        draw.rectangle([x - 1, y - 1, x + tile_w, y + tile_h], outline=(70, 64, 100))
        draw.text((x + tile_w // 2, y + tile_h + 22), title, font=label, fill=(236, 236, 246), anchor="mm")
    return out


def json_and_screen():
    """An extract of the real lantern night theme next to the scene it draws."""
    out = Image.new("RGB", (1920, 720), (20, 18, 30))
    out.paste(shot("store-festival").resize((1280, 720), Image.LANCZOS), (640, 0))
    draw = ImageDraw.Draw(out)
    draw.text((28, 24), "festival.json (extract)", font=font("segoeuib.ttf", 28), fill=(255, 214, 120))
    extract = (ROOT / "tools" / "festival-extract.txt").read_text(encoding="utf-8").splitlines()
    mono = font("consola.ttf", 19)
    for i, line in enumerate(extract):
        draw.text((28, 78 + i * 25), line, font=mono, fill=(214, 222, 240))
    draw.text((28, 664), "F3+T reloads it in game", font=font("segoeuib.ttf", 28), fill=(140, 240, 140))
    return out


def zoom(image, box, factor=2):
    part = image.crop(box)
    return part.resize((part.width * factor, part.height * factor), Image.NEAREST)


def side_by_side(left, right, gap=8):
    out = Image.new("RGB", (left.width + gap + right.width, max(left.height, right.height)), (255, 255, 255))
    out.paste(left, (0, 0))
    out.paste(right, (left.width + gap, 0))
    return out


def menus():
    """Four menus of the game in the colours of the first scene."""
    out = Image.new("RGB", (1920, 1080), BACK)
    for i, name in enumerate(("options", "worlds", "pause", "death")):
        out.paste(shot(f"menu-{name}").resize((956, 536), Image.LANCZOS), (i % 2 * 964, i // 2 * 544))
    return out


def gif():
    if shutil.which("ffmpeg") is None:
        print("ffmpeg not found: menu-opening.gif kept as it is")
        return
    frames = SHOTS / "intro-festival"
    with tempfile.TemporaryDirectory() as tmp:
        palette = Path(tmp) / "palette.png"
        scale = "fps=15,scale=720:-1:flags=neighbor"
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", "20", "-i", str(frames / "%04d.png"),
                        "-vf", f"{scale},palettegen=max_colors=160", str(palette)], check=True)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", "20", "-i", str(frames / "%04d.png"),
                        "-i", str(palette), "-lavfi", f"{scale}[a];[a][1:v]paletteuse=dither=bayer:bayer_scale=4",
                        str(GALLERY / "menu-opening.gif")], check=True)
    # CurseForge refuses pictures over 2 MB: a lighter one for its gallery
    light = GALLERY / "menu-opening-curseforge.gif"
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", "20", "-i", str(frames / "%04d.png"), "-lavfi",
                    "fps=10,scale=560:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=64[p];"
                    "[b][p]paletteuse=dither=none:diff_mode=rectangle", str(light)], check=True)
    if light.stat().st_size > 2_000_000:
        print(f"{light.name} is over 2 MB: lower its size or its colours")


def main():
    six = cover()
    save(six, GALLERY / "0-six-scenes.png")
    save(six.resize((1288, 725), Image.LANCZOS), ROOT / "docs" / "showcase.png")
    for scene, name, _ in SCENES:
        save(shot(f"store-{scene}"), GALLERY / f"{name}.png")
    save(shot("hud-world"), GALLERY / "8-json-hud.png")
    save(shot("hud-editor-selected"), GALLERY / "9-hud-editor.png")
    save(json_and_screen(), GALLERY / "10-json-to-screen.png")
    save(shot("hud-low-health"), GALLERY / "11-low-health.png")
    save(shot("hud-vitals-hidden"), GALLERY / "14-vitals-hidden.png")
    save(shot("screen-camp"), GALLERY / "12-json-menu.png")
    save(menus(), GALLERY / "13-themed-menus.png")
    save(menus().resize((1288, 725), Image.LANCZOS), ROOT / "docs" / "themed-menus.png")
    save(shot("moments-both"), GALLERY / "15-big-moments.png")
    save(shot("choice-hover"), GALLERY / "16-choices.png")
    save(shot("bubble-two"), GALLERY / "17-speech-bubbles.png")
    save(shot("template-export"), GALLERY / "x-template-export.png")
    gif()

    world, low = shot("hud-world"), shot("hud-low-health")
    save(zoom(low, (6, 584, 360, 714)), WIKI / "custom-hud-vitals.png")
    save(zoom(world, (1126, 262, 1274, 458)), WIKI / "custom-hud-equipment.png")
    full, hurt = world.crop((0, 200, 800, 720)), low.crop((0, 200, 800, 720))
    save(side_by_side(full.resize((600, 390), Image.LANCZOS), hurt.resize((600, 390), Image.LANCZOS)),
         WIKI / "conditions-low-health.png")
    save(shot("hud-editor-selected"), WIKI / "hud-editor.png")
    save(world, WIKI / "replaces-vanilla.png")
    save(shot("screen-camp").crop((380, 164, 900, 556)), WIKI / "custom-screen-camp.png")
    save(shot("screen-letter").crop((380, 230, 900, 490)), WIKI / "custom-screen-input.png")
    save(shot("screen-shop").crop((330, 174, 950, 546)), WIKI / "custom-screen-list.png")
    save(shot("moments-both"), WIKI / "big-moments.png")
    save(shot("choice-hover").crop((240, 150, 1040, 560)), WIKI / "custom-screen-choices.png")
    save(shot("bubble-two"), WIKI / "speech-bubbles.png")
    print("pictures written to publishing/gallery, docs and docs/wiki/images")


if __name__ == "__main__":
    main()
