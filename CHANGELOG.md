# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), [SemVer](https://semver.org/).

## [0.10.0] - 2026-12-30

### Added
- **Choices** in custom screens: `choices`, a row of up to eight cards, one of which the player picks with the mouse, the keys 1 to 8 or the arrows. The cards are written in the file, no Java needed, or come from a mod through `ScreenLists`. They arrive one after the other, lift under the pointer and leave before their actions run ([guide](docs/wiki/Custom-Screens.md#choices)).
- **Speech bubbles** above characters of the world, described in JSON in `assets/<namespace>/proscenium/bubbles/` or `config/proscenium/bubbles/`: text written letter by letter, pages, a frame and a point of your own, and parts such as a name or a portrait. Mods make a character speak with `SpeechBubbles.say` ([guide](docs/wiki/Speech-Bubbles.md)).
- Client command `/proscenium bubble <id> [text]`, to try a bubble above the character you look at.
- Setting `speechBubbles` in `config/proscenium-client.toml`, on: off, the texts are written in the chat of the player.
- Development: `runCapture -Pchoices` and `runCapture -Pspeech` play the choices or the bubbles only.

## [0.9.0] - 2026-12-25

### Added
- **Boss bars** described in JSON, in `assets/<namespace>/proscenium/bossbars/` or `config/proscenium/bossbars/`: a file dresses the bars it matches by name, colour or notches, with the health just lost shown for a moment and a shake on hits. In the column of the game, or in a place of its own that players move with the HUD editor ([guide](docs/wiki/Boss-Bars-and-Title-Cards.md)).
- **Title cards** described in JSON, in `assets/<namespace>/proscenium/cards/` or `config/proscenium/cards/`: they turn the titles of `/title`, datapacks and servers into animated cards, without Java. Mods show their own with `TitleCards.show`.
- Movements for their parts: `enter` and `leave`, with a distance, a size, an opacity, a side to be uncovered from, a delay and a length.
- Everywhere: `fit` on `text` parts, a width that a longer text shrinks to, then is cut; `frames` and `frameMillis` on `image` parts, for animated textures.
- Client command `/proscenium card <id> [title]`, to try a card.
- Settings `bossBars` and `titleCards` in `config/proscenium-client.toml`, both on, to give the bars and the titles back to the game.
- The demo HUD of the showcase comes with a boss bar and a title card.
- Development: `runCapture -Pmoments` plays the boss bars and the cards only.

### Fixed
- Custom HUD: a translucent image could be drawn opaque, depending on what the game had drawn before it.

## [0.8.0] - 2026-12-24

### Added
- **Themed menus**: with a `menus` object in the title theme, the pause menu, the death screen, the options, the world and server lists and the tooltips follow it: animated scene behind the menus, sprites of the theme on the widgets, label colours, panel and logo ([format](docs/theme-format.md#menus)). Themes without it change nothing.
- Settings `themedMenus` and `themedTooltips` in `config/proscenium-client.toml`, both on, to give the menus back to the game.
- The six showcase scenes dress the menus opened from them.
- Themes: `menus.list` colours the selected and hovered rows of the lists of custom screens.
- Custom screens: scrolling `lists` whose rows come from a mod (`ScreenLists.register`), used with the mouse, the wheel, the scroll bar and the keyboard; the rest of the screen reads the selected row with `list:<id>.<column>` ([guide](docs/wiki/Custom-Screens.md#lists)).
- Items given by a variable: `HudVariables.item`, and `var` on `item` parts, in custom screens and in the custom HUD.
- Custom screens: `tooltip` on `item` parts shows the tooltip of the game.
- `ScreenHandle.selected`: the selected row, for the actions of a mod.
- Development: `runCapture -Pmenus` plays the menus of the game only.

### Changed
- The NeoForge version now uses mixins, for the themed menus: the game has no event for its sprites.

## [0.7.0] - 2026-12-24

### Added
- **Custom screens**: menus described by JSON files in `assets/<namespace>/proscenium/screens/` or `config/proscenium/screens/`, with a panel, the parts of the custom HUD, one-line text fields and buttons ([guide](docs/wiki/Custom-Screens.md)).
- Button actions: `command`, `link`, `open_screen`, `back`, `close`; mods add theirs with `ScreenActions.register`, with arguments checked when the files are read ([actions](docs/wiki/Screen-Actions.md)).
- A screen opens with its own key, listed in the controls menu, with `/proscenium screen open <id>` or with `ScreenActions.open`.
- Themes: optional `panel` and `panel_flat` sprites for the panel of custom screens.
- Custom HUD: `wrap` and `scale` for `text` parts.
- `TitleScreens.theme()`: the theme that replaces the title screen.
- Development: `runCapture` also plays the example screens, and exists on Fabric (`cd fabric && ../gradlew runCapture`); `-Pscreens` runs that part only.

### Changed
- The showcase also steps aside when the modpack has screens in its config folder.

## [0.6.0] - 2026-12-15

Custom screens move to 0.7 (see [ROADMAP.md](ROADMAP.md)).

### Added
- Showcase: six scenes instead of three (lantern night, neon rain and sky islands are new), listed by `showcase/scenes.json`, browsed from a corner panel that says what each scene is made of.
- Showcase: "Use this scene as a template" writes the scene as a resource pack to edit (theme, images, short guide).
- Showcase: "Try the demo HUD" installs a HUD made of JSON files in `config/proscenium/elements`.
- Modpacks: `titleScreen` in `config/proscenium-client.toml` replaces the title screen with a theme, without any Java.
- Themes: `layout.align` puts the column on the left, in the centre or on the right.
- Custom HUD: `replaces` lists the parts of the vanilla HUD (health, armor, food, air, experience...) the game stops drawing while the element is shown; `Hud.replace` does the same for elements declared in code.
- Showcase: in a narrow window, a scene with a centred column is shown with its column on the left.
- HUD editor: parts with a condition that share a place are previewed one at a time instead of on top of each other.
- HUD variables: `biome_name`, the biome's name in the player's language.
- Development: `./gradlew runCapture` plays through the showcase and the demo HUD and writes stills and a report to `build/capture`; the tool is a separate source set and is not in the jar.


## [0.5.0] - 2026-12-07

### Added
- **Fabric** version for Minecraft 1.21.1 (needs Fabric API; Mod Menu optional, for the mod list button and "Config").
- `TitleScreens.use(theme)`: replace the title screen in one line, the same on both loaders.

### Differences on Fabric
- The editor shortcuts (arrows, Ctrl+Z, Ctrl+Y) are fixed; only the key opening the editor can be changed.
- The "Mods" button of a themed title screen shows only when Mod Menu is installed.

## [0.4.0] - 2026-11-30

### Added
- **Custom HUD**: elements described by JSON files, with texts, images, bars and items, from `config/proscenium/elements/`
  or `assets/<namespace>/proscenium/hud/`. Read again by F3+T.
- Variables for the player, the place, the world, the held item, the armor, potion effects and the ping, and display
  conditions written in JSON.
- `HudVariables`: mods add their own variables.
- Every key of the HUD editor can be changed in the controls menu; undo and redo follow the keyboard layout.
- Full documentation in `docs/wiki` and examples in `docs/examples`.

### Changed
- The built-in showcase also steps aside when elements come from files.

## [0.3.0] - 2026-11-29

### Added
- **HUD library** (`fr.naylek.proscenium.hud`): a mod declares its HUD elements and their models; the library places,
  scales and draws them, from the player's layout, a resource pack's or the declaration.
- **In-game HUD editor** (F7, or the Config button of the mod list while a world is open): drag, model, size,
  visibility, undo and redo, save, and export as the mod's default.
- **Announcements** (`Announcer`): queue and timing of short on-screen messages, drawn by the mod's own elements.
- Publication of tagged versions to GitHub, Modrinth and CurseForge (`.github/workflows/release.yml`).

## [0.2.0]

### Added
- Mod icon.
- **Built-in showcase** with three scenes (northern camp, grand stage, deep sea), shown while no installed mod uses the library,
  reachable from the mod list, and switched off by one click or in the config.
- Layers: sprites, frame animation, scrolling, drift, sway, pulse, opacity and additive blending.
- Particle emitters: `rise`, `fall`, `drift`, `twinkle`, `wander`, `streak`, optionally textured.
- Cursor light, spark trail and click bursts.
- Intro animation, floating and shining logo.

### Changed
- **Breaking:** `background.focus`, `background.glow`, `background.particles` and `layers[].effects` are replaced by layers:
  a glow is an additive pulsing sprite, particles are an emitter layer.

### Removed
- The separate demo mod, replaced by the showcase.

## [0.1.0]

### Added
- `ThemedTitleScreen`: logo, button column, icon buttons, subtitle, version lines and an initial fade.
- `ParallaxBackground`: mouse-driven layers, pulsing glow and rising particles at an integer pixel scale.
- `TitleTheme`: JSON description with validation, reloadable with F3+T.
- A demo mod (`./gradlew runClient`) with generated artwork.
