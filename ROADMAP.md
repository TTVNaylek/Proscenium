# Roadmap

Where Proscenium is heading. Order matters more than dates, and plans can change: tell us what you need in the
[issues](https://github.com/TTVNaylek/Proscenium/issues). What has shipped is detailed in [CHANGELOG.md](CHANGELOG.md).

A feature enters the library once it has proven itself in a real mod and has nothing specific to that mod.

| Version | Theme | Content | Status |
|---|---|---|---|
| 0.2 | Title screens | JSON themes, effects engine, three-scene showcase | published |
| 0.3 | Layout editor and announcements | Move, hide and restyle on-screen elements from an in-game screen, saved per player; queued on-screen messages | published (2026-11-29) |
| 0.4 | Custom HUD | Texts, images, bars and items described in JSON, with variables and display conditions, arranged in the editor; developers add their own variables; rebindable editor shortcuts; full documentation | published |
| 0.5 | Fabric | The whole library on Fabric 1.21.1, from the same sources; one-line title screen replacement | published (2026-12-07) |
| 0.6 | Showcase and modpacks | Six showcase scenes to use as templates, title screen chosen in the config file without Java, column on the left, centre or right, custom HUD elements that replace the vanilla parts they stand for | published (2026-12-15) |
| 0.7 | Custom screens | Panels and buttons described in JSON (command, link, open a screen, close) and one-line text fields, opened by a key or a command; developers add their own actions ([spec](docs/specs/0.7-custom-screens.md)) | published (2026-12-24) |
| 0.8 | Themed menus | Pause menu, menu sub-screens, tooltips, panels and widgets sharing the title theme; scrolling lists and items given by a variable in custom screens ([spec](docs/specs/0.8-themed-menus.md)) | published (2026-12-24) |
| 0.9 | Big moments | Animated title cards and boss bars, described in JSON ([spec](docs/specs/0.9-big-moments.md)) | published (2026-12-25) |
| 0.10 | Choices and voices | Card picking screen, speech bubbles above characters ([spec](docs/specs/0.10-choices-and-voices.md)) | published (2026-12-30) |
| 0.11 | Books | Illustrated journal screens with animated pages | planned |
| 0.12 | Sound | Menu music and interface sounds described by the theme | planned |
| 1.0 | Stable | Frozen theme format and API, migration notes | planned |

## Not tied to a version

- An in-game theme editor with live preview.
- Other Minecraft 1.21 releases.
- Maven coordinates in the README once published.
