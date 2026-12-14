#!/usr/bin/env python3
"""
Builds the resource pack of the video showcase (needs Pillow and numpy):

    python publishing/video/make_pack.py

The three scenes replace those of the built-in showcase: no Java, only what Proscenium reads from JSON files.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import festival  # noqa: E402
import hud       # noqa: E402
import islands   # noqa: E402
import neon      # noqa: E402
from common import PACK, write_json  # noqa: E402

# the showcase has three fixed slots, shown in this order
SLOTS = {"aurora": festival, "theatre": neon, "abyss": islands}

LANG = {
    "en_us": {"proscenium.scene.aurora": "Lantern night", "proscenium.scene.theatre": "Neon rain",
              "proscenium.scene.abyss": "Sky islands", "video.subtitle.festival": "LANTERN NIGHT",
              "video.subtitle.neon": "NEON RAIN", "video.subtitle.islands": "SKY ISLANDS"},
    "fr_fr": {"proscenium.scene.aurora": "Nuit des lanternes", "proscenium.scene.theatre": "Pluie de néons",
              "proscenium.scene.abyss": "Îles du ciel", "video.subtitle.festival": "NUIT DES LANTERNES",
              "video.subtitle.neon": "PLUIE DE NÉONS", "video.subtitle.islands": "ÎLES DU CIEL"},
}


def main():
    write_json({"pack": {"pack_format": 34, "description": "Proscenium video showcase"}}, PACK, "pack.mcmeta")
    for slot, scene in SLOTS.items():
        theme = scene.build()
        write_json(theme, PACK, "assets", "proscenium", "showcase", slot + ".json")
        print(scene.N, len(theme["background"]["layers"]), "layers")
    for code, lines in LANG.items():
        # an empty label removes the "hide the showcase" link from the footage
        write_json({**lines, "proscenium.showcase.hide": ""}, PACK, "assets", "proscenium", "lang", code + ".json")
    hud.build()


if __name__ == "__main__":
    main()
