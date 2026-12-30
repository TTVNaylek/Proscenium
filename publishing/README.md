# Publishing checklist (CurseForge and Modrinth)

Replace the version numbers as releases go on.

## Status of the first release (0.2.0)

Repository public; project pages created on Modrinth (`https://modrinth.com/mod/proscenium`) and CurseForge, waiting for
review. Upload `build/libs/proscenium-neoforge-1.21.1-0.2.0.jar` (not the `-sources` or `-javadoc` jar).

## Generative AI rules (read in November 2026, check again before each submission)

- **Modrinth** ([content rules](https://modrinth.com/legal/rules), section 6): the "Contains AI-generated content" disclosure
  is required (code, assets, text). No image on the project page (icon, gallery, description) may be created or derived from
  generative AI, and a project mostly or entirely produced by AI may not be listed publicly. This applies to this project:
  do not add `icon.png` or `gallery/` there unless that artwork is replaced by human-made art.
- **CurseForge** ([moderation policies](https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies)):
  AI-modified showcase images that could misrepresent the mod need a visible disclaimer. Not every linked policy was read.

## Project page (both sites)

| Field | Value |
|---|---|
| Name | Proscenium |
| Slug / URL | `proscenium` |
| Summary | Animated title screens from a single JSON file: parallax layers, auroras and light beams, embers, snow, fireflies, mouse sparks and a logo that drops in. For modpack makers and mod developers. Install it alone to enjoy a six-scene showcase, and turn any scene into your own title screen without Java. |
| Description, CurseForge | `page/description.md`, illustrated (see below) |
| Description, Modrinth | `description.md`, with `banner.png` at its top (`python tools/make_banner.py`) |
| Icon | `icon.png` (512x512) |
| Gallery | the pictures in `gallery/`, in file name order, `0-six-scenes.png` first (it makes a good cover). Title each one (Modrinth requires a title): "Six title screens", "Lantern night", "Northern camp", "Neon rain", "Grand stage", "Sky islands", "Deep sea", "A HUD written in JSON", "The in-game editor", "The file and the screen", "Low health warning", "A menu written in JSON", "The menus of the game in the style of the title", "Vanilla HUD back when an element is hidden", "A boss bar and a title card written in JSON", "Cards to pick from, written in JSON", "Speech bubbles above characters", "A scene exported as a template", and the GIF "The menu opening". CurseForge refuses pictures over 2 MB: send `menu-opening-curseforge.gif` there, and `menu-opening.gif` elsewhere. Rebuild them, and the wiki pictures, with `./gradlew runCapture`, `./gradlew runCapture -Popening` (the GIF) then `python tools/make_store_pictures.py` after each version bump: the title screens show the version |
| License | MIT |
| Source / Issues | https://github.com/TTVNaylek/Proscenium and `/issues` |
| Categories | Modrinth: Library, Decoration. CurseForge: API and Library, Cosmetic |

## Illustrated page (CurseForge)

`page/description.md` is generated, do not edit it by hand:

1. texts in `page/source.md`, pictures drawn by `python tools/make_page_art.py [name...]` from the assets of the showcase and
   the stills of `./gradlew runCapture`; the animated banner, `banner.avif`, from `./gradlew runCapture -Popening`, needs ffmpeg;
2. `python tools/make_page_text.py` assembles the page and a preview, `build/page.html` (needs the `markdown` module);
3. merge into `main` first, since the page shows the pictures of that branch, **then** put the text online, in the "Markdown"
   format. From a browser tool, which loses line breaks, use `build/page-line.html` and check the page after saving.

The upload token only sends files: the page and the gallery are updated by hand or from a browser. The page describes the
version that can be downloaded: read it again at each release.

## Version file

| Field | Value |
|---|---|
| Version number | 0.10.0 |
| Release channel | Beta for the first one |
| Game version | 1.21.1 |
| Loader | NeoForge, Fabric (two jars) |
| Environment | Client required, server unsupported |
| Dependencies | NeoForge: none. Fabric: Fabric API required, Mod Menu optional |
| Changelog | the matching section of `CHANGELOG.md` |

Both sites review new projects before they appear.

## After publishing

Add the Maven coordinates to the README: Modrinth serves `maven.modrinth:proscenium:0.2.0` from
`https://api.modrinth.com/maven`.

## Next releases: automatic publication

`.github/workflows/release.yml` publishes a version to GitHub, Modrinth and CurseForge when its tag is pushed. The first
version (0.2.0) was uploaded by hand: do not push a `v0.2.0` tag, it would be sent twice.

### Once

In the repository, **Settings > Secrets and variables > Actions**:

| Kind | Name | Value |
|---|---|---|
| Secret | `MODRINTH_TOKEN` | Modrinth personal access token with the "Create versions", "Read versions" and "Read projects" scopes, with an expiry date |
| Secret | `CURSEFORGE_TOKEN` | CurseForge **upload** API token (author portal, API tokens) |
| Variable | `CURSEFORGE_PROJECT_ID` | Numeric project ID shown on the CurseForge project page |

Never put a token in a file, a commit, an issue or a chat. Revoke it at once if it leaks.

### For each version

1. Set `mod_version` in `gradle.properties`, then rebuild the pictures (`./gradlew runCapture`, `python tools/make_store_pictures.py`).
2. Move the notes of `[Unreleased]` in `CHANGELOG.md` under `## [X.Y.Z]`.
3. Commit, push, wait for the build to pass.
4. `git tag vX.Y.Z` then `git push origin vX.Y.Z`. **This publishes publicly.**
5. Check the run in the Actions tab, then the pages of both sites.

Versions starting with `0.` are published as beta. If one site fails, the others may already have the file: fix the cause and
upload the missing one by hand rather than re-running everything.

