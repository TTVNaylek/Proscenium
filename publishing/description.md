![Proscenium](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/banner.png)

# Proscenium

**An animated title screen, a custom HUD and menus for your modpack, each written as a JSON file.** No editor to learn, no Java
needed: start from one of six working scenes and change what you want.

![The menu opening](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/menu-opening.gif)

## Try it in one minute

Install it on its own and start the game: the title screen becomes a **showcase with six scenes**. Move the mouse, click,
switch scenes. Each one is a single JSON file, and the screen tells you how many layers and particle emitters it holds.

![Six scenes](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/0-six-scenes.png)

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
**Try the demo HUD** in the showcase to get ready-made files to study.

![Demo HUD](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/8-json-hud.png)

## The menus of the game follow

Pause, options, world list, death screen and tooltips take the look of your title screen: animated scene behind, your
buttons, your colours. Players can turn it off in the config file.

![Themed menus](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/13-themed-menus.png)

## Boss bars and big titles

One file dresses the bars of the bosses you choose: the dragon, the wither, the raids, the bosses of other mods. Another turns the
titles of `/title`, of datapacks and of servers into animated cards. Texts slide in, frames open, lost health lingers for a moment.

![A boss bar and a title card](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/15-big-moments.png)

## Menus with buttons, in JSON too

Describe a panel, texts, gauges, a text field and buttons, and choose the key that opens it. Buttons send a command, open a
link or lead to another menu. Conditions show, hide or disable them.

![A menu written in JSON](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/12-json-menu.png)

## Cards to pick from, characters that speak

A menu can offer up to eight cards: a class, a path, a gift. They arrive one after the other, lift under the pointer, and the one
picked runs your command. Written in the file, no Java needed.

![A choice written in JSON](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/16-choices.png)

Mods can make their characters speak in bubbles above their heads, written letter by letter, with pages. A JSON file gives them
their look.

![A speech bubble](https://raw.githubusercontent.com/TTVNaylek/Proscenium/main/publishing/gallery/17-speech-bubbles.png)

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
