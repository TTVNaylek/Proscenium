"""Send docs/wiki, plus the editor guide, to the GitHub wiki of the repository.

    python tools/publish_wiki.py

The first page of the wiki must have been created once by hand on the website, or there is no repository to clone.
Pages written on the website are replaced when they have the same name, the others are kept.
"""
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPO = "https://github.com/TTVNaylek/Proscenium"


def git(folder, *args, check=True):
    return subprocess.run(["git", "-C", str(folder), *args], check=check)


def main():
    identity = {key: subprocess.run(["git", "-C", str(ROOT), "config", key], capture_output=True, text=True,
                                    check=True).stdout.strip() for key in ("user.name", "user.email")}
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        wiki = Path(tmp) / "wiki"
        subprocess.run(["git", "clone", "-q", REPO + ".wiki.git", str(wiki)], check=True)
        for key, value in identity.items():
            git(wiki, "config", key, value)
        pages = sorted((ROOT / "docs" / "wiki").glob("*.md"))
        for page in pages:
            shutil.copy(page, wiki / page.name)
        shutil.copytree(ROOT / "docs" / "wiki" / "images", wiki / "images", dirs_exist_ok=True)
        # the editor guide lives one folder up in the repository
        editor = (ROOT / "docs" / "hud.md").read_text(encoding="utf-8").replace("](wiki/images/", "](images/")
        (wiki / "HUD-Editor.md").write_text(editor, encoding="utf-8", newline="\n")
        names = sorted([page.stem for page in pages] + ["HUD-Editor"], key=lambda name: (name != "Home", name))
        (wiki / "_Sidebar.md").write_text("".join(f"- [{n.replace('-', ' ')}]({n})\n" for n in names), encoding="utf-8",
                                          newline="\n")
        git(wiki, "add", "-A")
        if git(wiki, "diff", "--cached", "--quiet", check=False).returncode == 0:
            print("wiki already up to date")
            return
        git(wiki, "commit", "-qm", "docs: update from the repository")
        git(wiki, "push", "-q")
        print("wiki published:", REPO + "/wiki")


if __name__ == "__main__":
    main()
