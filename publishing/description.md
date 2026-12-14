![Proscenium](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/banner.png)

# Proscenium

**An animated title screen and a custom HUD for your modpack, each written as a JSON file.** No editor to learn, no Java
needed: start from one of six working scenes and change what you want.

![The menu opening](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/menu-opening.gif)

## Try it in one minute

Install it on its own and start the game: the title screen becomes a **showcase with six scenes**. Move the mouse, click,
switch scenes. Each one is a single JSON file, and the screen tells you how many layers and particle emitters it holds.

![Six scenes](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/3-neon-rain.png)

## Make it yours, without Java

1. On the scene you like, click **Use this scene as a template**: Proscenium writes it to `resourcepacks/` with its
   images and a short guide.
2. Enable the pack and set `titleScreen = "mytitle:ui/title.json"` in `config/proscenium-client.toml`.
3. Edit the file, press **F3+T**, look at the result.

![The file and the screen](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/10-json-to-screen.png)

What a file can describe: parallax layers that follow the mouse, scrolling and floating scenery, animated sprites,
additive light, six kinds of particles, a light and sparks around the pointer, a logo that drops in, buttons on the left,
in the centre or on the right.

## A HUD written in JSON, arranged in game

One file adds an element made of texts, bars, images and items: position, biome, time, armour left, a warning when health
is low. Players move, resize or hide every element from an in-game editor (**F7**), and their layout is saved. Click
**Try the demo HUD** in the showcase to get eleven ready-made files to study.

![Demo HUD](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/8-json-hud.png)

## Proscenium or FancyMenu?

| | Proscenium | FancyMenu |
|---|---|---|
| How you work | Edit a JSON file, reload with F3+T | Visual editor in game |
| Screens covered | Title screen and HUD | Almost every menu, loading screen and HUD with its addons |
| Starting point | Six scenes to export and edit | Blank layout |
| Parallax, particles, pointer effects | Built in | Through elements and animations you assemble |
| For mod developers | Small API, one line to set a title screen | Not its purpose |

Pick FancyMenu to restyle every menu by hand. Pick Proscenium for a lively title screen and a HUD you can read, diff and
ship as plain files.

## Nothing is lost

Single player, multiplayer, Realms, mods, options, language, accessibility, credits and quit are all there, including the
vanilla multiplayer restrictions. The "Panorama Scroll Speed" accessibility option slows or stops the motion. Pixel art stays
crisp at every GUI scale.

## For developers

```java
TitleScreens.use(ResourceLocation.fromNamespaceAndPath("yourmod", "ui/title.json"));
```

Full instructions, theme format and examples: https://github.com/TTVNaylek/Proscenium

## Requirements

Minecraft 1.21.1, NeoForge 21.1.267 or newer, or Fabric with Fabric API (Mod Menu optional). Client side. MIT license.

## Modpacks, videos and other mods

**Use it freely**: include it in any modpack, public, private or monetised, ship it with your mod, record and monetise
videos. No need to ask. The full terms are the [MIT license](https://github.com/TTVNaylek/Proscenium/blob/main/LICENSE).
