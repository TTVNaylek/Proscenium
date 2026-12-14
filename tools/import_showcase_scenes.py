#!/usr/bin/env python3
"""
Copies the three scenes and the demo HUD of publishing/video/pack into the resources of the mod, under its own namespace:

    python publishing/video/make_pack.py
    python tools/import_showcase_scenes.py
"""
import json
import os
import shutil

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
VIDEO = os.path.join(ROOT, "publishing", "video")
PACK = os.path.join(VIDEO, "pack", "assets")
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "proscenium")
# slot of the video pack -> scene, column side
SCENES = {"aurora": ("festival", "center"), "theatre": ("neon", "right"), "abyss": ("islands", "left")}


def rewrite(text):
    for scene, _ in SCENES.values():
        text = text.replace(f"video:textures/{scene}/", f"proscenium:textures/showcase/{scene}/")
        text = text.replace(f"video:{scene}/", f"proscenium:showcase/{scene}/")
    text = text.replace("video:textures/gui/hud/", "proscenium:textures/showcase/hud/")
    return text.replace("video.subtitle.", "proscenium.subtitle.")


def copy(source, target):
    shutil.rmtree(target, ignore_errors=True)
    shutil.copytree(source, target)


def main():
    for slot, (scene, align) in SCENES.items():
        copy(os.path.join(PACK, "video", "textures", scene), os.path.join(ASSETS, "textures", "showcase", scene))
        copy(os.path.join(PACK, "video", "textures", "gui", "sprites", scene),
             os.path.join(ASSETS, "textures", "gui", "sprites", "showcase", scene))
        with open(os.path.join(PACK, "proscenium", "showcase", slot + ".json"), encoding="utf-8") as f:
            theme = json.loads(rewrite(f.read()))
        theme["layout"]["align"] = align
        with open(os.path.join(ASSETS, "showcase", scene + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(theme, f, indent=2)
            f.write("\n")
    copy(os.path.join(PACK, "video", "textures", "gui", "hud"), os.path.join(ASSETS, "textures", "showcase", "hud"))
    demo = os.path.join(ASSETS, "showcase", "hud")
    shutil.rmtree(demo, ignore_errors=True)
    os.makedirs(demo)
    elements = os.path.join(VIDEO, "profile", "config", "proscenium", "elements")
    names = sorted(n for n in os.listdir(elements) if n.endswith(".json"))
    for name in names:
        with open(os.path.join(elements, name), encoding="utf-8") as f:
            text = rewrite(f.read())
        with open(os.path.join(demo, name), "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
    with open(os.path.join(ASSETS, "showcase", "scenes.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"scenes": ["festival", "aurora", "neon", "theatre", "islands", "abyss"],
                   "demoHud": [n[:-5] for n in names]}, f, indent=2)
        f.write("\n")
    print("imported", ", ".join(s for s, _ in SCENES.values()), "and", len(names), "HUD elements")


if __name__ == "__main__":
    main()
