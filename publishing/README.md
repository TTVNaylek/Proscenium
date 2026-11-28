# Publishing checklist (CurseForge and Modrinth)

Replace the version numbers as releases go on.

## Before the first release

1. Make the GitHub repository public, or remove the source links from `description.md`, `README.md` and
   `src/main/templates/META-INF/neoforge.mods.toml`. A public repository also shows the author e-mail stored in the commits.
2. Check that the name "Proscenium" is free on CurseForge (not checked yet; Modrinth showed no project of that name).
3. Build: `./gradlew build`. Upload `build/libs/proscenium-neoforge-1.21.1-0.2.0.jar` (not the `-sources` or `-javadoc` jar).

## Project page (both sites)

| Field | Value |
|---|---|
| Name | Proscenium |
| Slug / URL | `proscenium` |
| Summary | Animated title screens from a single JSON file: parallax layers, auroras and light beams, embers, snow, fireflies, mouse sparks and a logo that drops in. For modpack makers and mod developers. Install it alone to enjoy a three-scene showcase. |
| Description | `description.md` (its picture only shows once the repository is public) |
| Icon | `icon.png` (512x512) |
| Gallery | the pictures in `gallery/` |
| License | MIT |
| Source / Issues | https://github.com/TTVNaylek/Proscenium and `/issues` |
| Categories | Modrinth: Library, Decoration. CurseForge: API and Library, Cosmetic |

## Version file

| Field | Value |
|---|---|
| Version number | 0.2.0 |
| Release channel | Beta for the first one |
| Game version | 1.21.1 |
| Loader | NeoForge |
| Environment | Client required, server unsupported |
| Dependencies | none |
| Changelog | the matching section of `CHANGELOG.md` |

Both sites review new projects before they appear.

## After publishing

Add the Maven coordinates to the README: Modrinth serves `maven.modrinth:proscenium:0.2.0` from
`https://api.modrinth.com/maven`.
