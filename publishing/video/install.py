#!/usr/bin/env python3
"""
Creates or updates the CurseForge profile used to film the videos:

    python publishing/video/install.py <CurseForge "Instances" folder>

A new profile is copied from the metadata of an existing NeoForge 1.21.1 profile. On an existing one, only the resource
pack and the files of the video are written again: options, keys and the HUD layout saved in game are kept.
"""
import glob
import json
import os
import shutil
import sys
import uuid
from datetime import datetime, timezone

HERE = os.path.dirname(os.path.abspath(__file__))
NAME = "Proscenium Showcase"
PACK_NAME = "Proscenium Showcase Pack"
OPTIONS = {
    "version": "3955", "onboardAccessibility": "false", "skipMultiplayerWarning": "true", "tutorialStep": "none",
    "joinedFirstServer": "true", "lang": "en_us", "fullscreen": "true", "guiScale": "3", "maxFps": "120",
    "enableVsync": "true", "pauseOnLostFocus": "false", "panoramaScrollSpeed": "1.0", "renderDistance": "16",
    "soundCategory_music": "0.0",
    "resourcePacks": '["vanilla","mod_resources","file/%s"]' % PACK_NAME,
}


def template(instances):
    for path in glob.glob(os.path.join(glob.escape(instances), "*", "minecraftinstance.json")):
        with open(path, encoding="utf-8-sig") as f:
            data = json.load(f)
        if data.get("gameVersion") == "1.21.1" and (data.get("baseModLoader") or {}).get("name") == "neoforge-21.1.267":
            return data
    raise SystemExit("create one NeoForge 21.1.267 profile in CurseForge first")


def main():
    instances = os.path.abspath(sys.argv[1])
    target = os.path.join(instances, NAME)
    metadata = os.path.join(target, "minecraftinstance.json")
    jars = glob.glob(os.path.join(glob.escape(os.path.join(HERE, "..", "..", "build", "libs")), "proscenium-neoforge-1.21.1-0.4.0.jar"))
    os.makedirs(os.path.join(target, "mods"), exist_ok=True)
    if not os.path.exists(metadata):
        data = template(instances)
        now = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")
        data.update(name=NAME, guid=str(uuid.uuid4()), installPath=target + os.sep, installDate=now, lastPlayed=now,
                    playedCount=0, timePlayed=0, installedAddons=[], cachedScans=[], installedModpack=None, manifest=None,
                    profileImagePath="", javaArgsOverride=None, isMemoryOverride=True, allocatedMemory=4096,
                    wasNameManuallyChanged=True)
        with open(metadata, "w", encoding="utf-8") as f:
            json.dump(data, f)
    if not glob.glob(os.path.join(glob.escape(target), "mods", "proscenium-*.jar")):
        if not jars:
            raise SystemExit("put the Proscenium jar in " + os.path.join(target, "mods"))
        shutil.copy(jars[0], os.path.join(target, "mods"))
    shutil.copytree(os.path.join(HERE, "pack"), os.path.join(target, "resourcepacks", PACK_NAME), dirs_exist_ok=True)
    elements = os.path.join(target, "config", "proscenium", "elements")
    shutil.copytree(os.path.join(HERE, "profile", "config", "proscenium", "elements"), elements, dirs_exist_ok=True)
    options = os.path.join(target, "options.txt")
    if not os.path.exists(options):
        with open(options, "w", encoding="utf-8", newline="\n") as f:
            f.write("".join(f"{k}:{v}\n" for k, v in OPTIONS.items()))
    config = os.path.join(target, "config", "proscenium-client.toml")
    if not os.path.exists(config):
        # custom HUD files would otherwise switch the showcase off
        with open(config, "w", encoding="utf-8", newline="\n") as f:
            f.write('showcase = "ALWAYS"\nhudSourcePath = ""\n')
    shutil.copytree(os.path.join(HERE, "extras"), os.path.join(target, "video-extras"), dirs_exist_ok=True)
    print("ready:", target)


if __name__ == "__main__":
    main()
