"""Assemble the CurseForge page, publishing/page/description.md, from publishing/page/source.md: python tools/make_page_text.py

Shortcuts: {{img name | alternative text}} and {{buttons name>link | name>link}}. The pictures (tools/make_page_art.py) are served
by the main branch of the repository: merge them before the text goes online. A preview is written to build/page.html, and the
page on a single line to build/page-line.html (needs the `markdown` module).
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PAGE = ROOT / "publishing" / "page"
BASE = "https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/page/images/"
BUTTONS = {"wiki": "Read the wiki", "bug": "Report a bug", "source": "Source code"}


def url(name):
    file = f"{name}.avif" if name == "banner" else f"{name}.webp"       # the banner is a film
    assert (PAGE / "images" / file).exists(), name
    return BASE + file


def image(match):
    name, alt = (v.strip() for v in match[1].split("|", 1))
    return f'<p style="text-align:center"><img src="{url(name)}" alt="{alt}"></p>'


def buttons(match):
    links = [v.strip().split(">", 1) for v in match[1].split("|")]
    return '<p style="text-align:center">' + " ".join(
        f'<a href="{link}"><img src="{url("button-" + name)}" alt="{BUTTONS[name]}" width="230"></a>' for name, link in links) + "</p>"


text = (PAGE / "source.md").read_text(encoding="utf-8")
text = re.sub(r"\{\{img (.+?)\}\}", image, text)
text = re.sub(r"\{\{buttons (.+?)\}\}", buttons, text)
assert "{{" not in text and "\u2014" not in text
(PAGE / "description.md").write_text(text, encoding="utf-8", newline="\n")
print("description.md:", len(text), "characters")

try:
    import markdown
except ImportError:
    print("no preview: install the markdown module")
else:
    body = markdown.markdown(text, extensions=["tables", "fenced_code", "sane_lists"])
    body = body.replace("&quot;", '"')                               # CurseForge would show the entity as it is written
    (ROOT / "build").mkdir(exist_ok=True)
    # the editor of CurseForge loses line breaks when it is filled from a browser: the same page on one line
    (ROOT / "build" / "page-line.html").write_text(re.sub(r"\s*\n\s*", "", body), encoding="utf-8", newline="\n")
    style = ("body{background:#1b1b1e;color:#ddd;font:16px/1.55 Lato,Segoe UI,sans-serif;max-width:800px;margin:20px auto}img{max-width:100%}"
             "a{color:#f16436}pre{background:#111;padding:10px}")
    (ROOT / "build" / "page.html").write_text(f"<!DOCTYPE html><meta charset=utf-8><style>{style}</style>"
                                              + body.replace(BASE, (PAGE / "images").as_uri() + "/"), encoding="utf-8")
    print("preview: build/page.html")
