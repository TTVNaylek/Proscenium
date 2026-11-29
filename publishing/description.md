![Proscenium](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/banner.png)

# Proscenium

**Animated title screens described by a JSON file.** For modpack makers and mod developers: no mixins, a few lines of code,
and your main menu comes alive.

![Northern camp](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/1-aurora.png)

## See what it can do

Install it on its own and start the game: the title screen becomes a **showcase with three scenes** (northern camp, grand
stage, deep sea). Move the mouse, click, switch scenes.

As soon as another installed mod depends on Proscenium, the showcase stays out of the way. You can also hide it with one
click, and reopen it from the **Config** button of the mod list.

## What you can build

- **Parallax** layers that follow the mouse
- **Moving scenery**: endless scrolling, floating, swaying spotlights, animated sprite sheets
- **Light**: additive auroras, glows and god rays
- **Particles**: embers, snow, confetti, plankton, twinkling stars, fireflies, shooting stars
- **Mouse effects**: a light around the pointer, a trail of sparks, bursts on click
- **Showmanship**: a logo that drops in, floats and shines; buttons that slide into place

Everything is a **JSON file** a resource pack can replace; press F3+T to reload while you edit.

## A HUD players can arrange

Mod makers declare the parts of their HUD; players move, resize, restyle or hide them from an in-game editor (**F7**), and
the layout is saved for each of them. Packs can ship their own default layout. On-screen announcements come with a queue
and their timing.

## Nothing is lost

Single player, multiplayer, Realms, mods, options, language, accessibility, credits and quit are all there, including the
vanilla multiplayer restrictions. The "Panorama Scroll Speed" accessibility option slows or stops the motion. Pixel art stays
crisp at every GUI scale.

## For developers

```java
TitleTheme.load(theme).ifPresent(t -> event.setNewScreen(new ThemedTitleScreen(t)));
```

Full instructions, theme format and examples: https://github.com/TTVNaylek/Proscenium

## Requirements

Minecraft 1.21.1, NeoForge 21.1.267 or newer. Client side. No other dependency. MIT license.
