{{img banner | Proscenium. Set the stage.}}

<h2 style="text-align:center">Your modpack deserves an entrance.</h2>

<p style="text-align:center">Title screen, HUD, menus, boss bars: give Minecraft a new face, one JSON file at a time.<br><strong>No editor to learn. No Java needed.</strong></p>

{{buttons wiki>https://github.com/TTVNaylek/Proscenium/wiki | bug>https://github.com/TTVNaylek/Proscenium/issues | source>https://github.com/TTVNaylek/Proscenium}}

{{img card-promise | A title screen in one JSON file. A HUD players arrange in game. Boss bars and titles with an entrance. Pause and options in the same style. Your own screens, buttons and lists. Six scenes to copy, no Java.}}

Install it on its own and start the game: the curtain rises on a **showcase with six scenes**. Move the mouse, click, switch scenes. When one of them looks like your pack, take it. **It is yours to change.**

{{img head-scenes | Six scenes inside}}

{{img card-scenes | Lantern night: fireworks over the river. Northern camp: snow, fire and aurora. Neon rain: holograms in the rain. Grand stage: spotlights and confetti. Sky islands: waterfalls in the clouds. Deep sea: whales and jellyfish. Each one is a single JSON file, and can become your template.}}

Every scene is a plain file, not a video. Buttons on the left, in the centre or on the right, light and sparks around the pointer, and pixel art that stays crisp at every GUI scale.

{{img head-yours | Make it yours}}

{{img card-json | An extract of the file next to the scene it draws. Save the file, press F3+T in game, look at it live.}}

Single player, multiplayer, Realms, mods, options, language, accessibility, credits and quit are all there. **Nothing of the vanilla screen is lost**, and the "Panorama Scroll Speed" option slows or stops the motion.

{{img head-hud | A HUD of your own}}

{{img card-hud | You write it, they move it. One file: texts, bars, images, items, and when to show them. In game, F7 opens the editor: players move, resize or hide every element, and their layout is saved.}}

Position, biome, time, armour left, a warning when health is low. An element can **replace** the vanilla part it stands for: hide it, and the hearts come back. Click **Try the demo HUD** in the showcase to get ready-made files to study.

{{img head-menus | The menus follow}}

{{img card-menus | Options, worlds, pause and death screens with your scene behind, your buttons and your colours, down to the tooltips. Anyone who prefers the plain menus turns it off in the config.}}

{{img head-moments | Big moments}}

{{img card-moments | Make an entrance. The titles of /title, datapacks and servers become animated cards. Boss bars open, shake when hit, and lost health lingers for a moment. The dragon, the wither, raids, the bosses of other mods.}}

One file dresses the bosses you choose, by name, colour or notches. Another turns big titles into cards. **No file, no change**: the game keeps its own.

{{img head-screens | Your own screens}}

{{img card-screens | A shop, a camp, a letter. Panels, gauges, text fields, scrolling lists and buttons that run a command, open a link or lead to another screen. Each one can open with its own key.}}

Conditions show, hide or disable each button. The rows of a scrolling list come from a mod, everything else is in the file.

{{img head-voices | Choices and voices}}

{{img card-voices | Pick a card. A class, a path, a gift: up to eight cards that arrive, lift under the pointer, then run your command. Next to it, a speech bubble above a character.}}

The cards are written in the file, and picked with the mouse, the number keys or the arrows. **Mods can also make characters speak**, in bubbles that write letter by letter and turn their pages: a file gives them their look.

{{img head-first | Your first screen}}

1. Start the game with Proscenium alone, and pick the scene you like.
2. Click **Use this scene as a template**. It lands in `resourcepacks/`, with its images and a short guide.
3. Enable the pack, and set `titleScreen = "mytitle:ui/title.json"` in `config/proscenium-client.toml`.
4. Edit the file, press **F3+T**, look at the result.

{{img head-developers | For developers}}

```java
TitleScreens.use(ResourceLocation.fromNamespaceAndPath("yourmod", "ui/title.json"));
```

One line for a title screen. Mods can also add their own HUD variables, button actions and lists, show title cards, and make characters speak. It is all in the [wiki](https://github.com/TTVNaylek/Proscenium/wiki/For-Developers).

{{img head-install | Before you install}}

- **Minecraft 1.21.1**, Java 21
- **NeoForge** 21.1.267 or newer, or **Fabric** with Fabric API (Mod Menu optional)
- **Client side only**: nothing to install on the server

{{img head-packs | For modpacks}}

**Use it freely**: in any modpack, public, private or monetised, shipped with your mod, or in monetised videos. No need to ask. The full terms are the [MIT license](https://github.com/TTVNaylek/Proscenium/blob/main/LICENSE).

{{img head-help | Questions}}

**The showcase shows up in my pack.** Set your own `titleScreen`, or click **Hide the showcase** in its corner.

**A player wants the vanilla look back.** `themedMenus`, `themedTooltips`, `bossBars`, `titleCards` and `speechBubbles` can each be turned off in `config/proscenium-client.toml`, and every HUD element can be hidden with **F7**.

**Will it change before 1.0?** The format can still move. Each change is written in the [changelog](https://github.com/TTVNaylek/Proscenium/blob/main/CHANGELOG.md).

<p style="text-align:center"><em>Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</em></p>
