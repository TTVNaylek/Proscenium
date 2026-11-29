# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), [SemVer](https://semver.org/).

## [Unreleased]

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
