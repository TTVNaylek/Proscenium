<p align="center"><img src="publishing/banner.png" alt="Proscenium" width="100%"></p>

# Proscenium

A client side interface library for **Minecraft 1.21.1**, on **NeoForge** and **Fabric**:

- **Animated title screens**, entirely described by a JSON file;
- **themed menus**: pause, options, world list, death screen and tooltips in the style of the title theme ([format](docs/theme-format.md#menus));
- a **movable HUD**: your mod declares its elements and their styles, players arrange them with an in-game editor (**F7**);
- a **custom HUD** written in JSON, no Java needed ([guide](docs/wiki/Custom-HUD.md));
- **custom screens**: menus with buttons and text fields, written in JSON too ([guide](docs/wiki/Custom-Screens.md));
- **boss bars and title cards**, animated and written in JSON ([guide](docs/wiki/Boss-Bars-and-Title-Cards.md));
- queued **on-screen announcements**.

A few lines of code. Used by [Abysse](https://github.com/TTVNaylek/Abysse-wiki).

![The six scenes of the built-in showcase](docs/showcase.png)

## Title screens: what you can build

- **Parallax** layers that follow the mouse.
- **Moving scenery**: endless scrolling, floating, swaying spotlights, animated sprite sheets, breathing opacity.
- **Light**: additive layers for auroras, glows, god rays.
- **Particles**: rising embers, falling snow or confetti, drifting plankton, twinkling stars, fireflies, shooting stars.
- **Mouse magic**: a light around the pointer, a trail of sparks, bursts on click.
- **Showmanship**: the logo drops in, floats and catches the light; buttons slide in one after the other.

## See it

Drop the jar in your `mods` folder and start the game: while **no other installed mod uses Proscenium**, the title screen
becomes a showcase with six scenes. It never overrides the menu of a pack whose mods rely on the library.

- The arrows of the corner panel go through the scenes; each one is a single JSON file.
- "Use this scene as a template" writes the scene as a resource pack in `resourcepacks/`, with its images and a short
  guide: edit the JSON, then point the config at it (below).
- "Try the demo HUD" installs eleven HUD elements, a boss bar and a title card in `config/proscenium`; the same link removes
  them.
- "Hide the showcase" brings the vanilla screen back for good.
- The **Config** button of the mod list opens the showcase again at any time.
- `config/proscenium-client.toml`: `showcase = "AUTO"`, `"ALWAYS"` or `"NEVER"`.

All six scenes are plain themes you can copy: [JSON files](src/main/resources/assets/proscenium/showcase). Artwork generated
by [`tools/make_showcase_art.py`](tools/make_showcase_art.py) and the scripts of [`publishing/video`](publishing/video).

## Modpacks: a title screen without Java

1. Export a scene with "Use this scene as a template", or write a theme ([format](docs/theme-format.md)).
2. Enable the resource pack, or ship it with a mod that holds the files.
3. In `config/proscenium-client.toml`, set `titleScreen = "mytitle:ui/title.json"`.

The setting wins over the showcase; a theme set by a mod in code wins over the setting.

When the theme has a `menus` object, the other menus follow it. Players and packs turn that off with `themedMenus` and
`themedTooltips`, in the same file.

![Options, world list, pause menu and death screen in the colours of a scene](docs/themed-menus.png)

## What you get for free

- Everything the vanilla title screen offers stays reachable (single player, multiplayer, Realms, mods, options, language,
  accessibility, credits, quit), including the multiplayer restrictions of banned or restricted accounts.
- Pixel art stays crisp: the background is drawn at an integer scale in screen pixels.
- The "Panorama Scroll Speed" accessibility option dampens the motion.
- A resource pack can replace the whole theme; F3+T reloads it.

## Run it from the sources

Requires a JDK 21.

```
./gradlew runClient
```

## Use it in your mod

The library is not published to a Maven repository yet. Build it and publish it to a local folder:

```
./gradlew publish          # writes ./repo
```

Then, in your mod's `build.gradle`:

```groovy
repositories {
    maven { url = uri('/path/to/Proscenium/repo') }
}

dependencies {
    implementation 'fr.naylek.proscenium:proscenium:0.4.0'
}
```

and declare the dependency in your `neoforge.mods.toml`:

```toml
[[dependencies.yourmod]]
modId="proscenium"
type="required"
versionRange="[0.4,)"
ordering="AFTER"
side="CLIENT"
```

Replace the vanilla screen:

```java
@Mod(value = "yourmod", dist = Dist.CLIENT)
public final class YourModClient {
    private static final ResourceLocation THEME = ResourceLocation.fromNamespaceAndPath("yourmod", "ui/title.json");

    public YourModClient() {
        TitleScreens.use(THEME);
    }
}
```

If the theme is missing or invalid, the log says why and the vanilla screen is shown. Another mod's own title screen is left
alone. The other menus of the game follow the theme when it has a [`menus`](docs/theme-format.md#menus) object.

Declaring the dependency also switches the showcase off.

Describe your screen in `assets/yourmod/ui/title.json`: see the [theme format](docs/theme-format.md) and the
[showcase themes](src/main/resources/assets/proscenium/showcase).

`ParallaxBackground.render` also works on its own, for instance behind a screen of your mod.

## On Fabric

The jar is `proscenium-fabric-1.21.1-<version>.jar`, with Fabric API; Mod Menu is optional. Build it with
`./gradlew -p fabric build`, run it with `./gradlew -p fabric runClient`.

In your mod, in your client initializer (the same call works on NeoForge):

```java
TitleScreens.use(ResourceLocation.fromNamespaceAndPath("yourmod", "ui/title.json"));
```

Declare the dependency in `fabric.mod.json` (`"depends": { "proscenium": ">=0.5.0" }`), which also switches the showcase
off. Themes, HUD elements, custom HUD files and announcements are the same as on NeoForge.

## Movable HUD

Declare each part of your HUD once, on the client. The library places and scales it; you only draw from `0, 0`.

```java
HudModel bar = new HudModel() {
    public String id() { return "bar"; }
    public Component name() { return Component.translatable("yourmod.hud.bar"); }
    public int width(HudContext c) { return 60; }
    public int height(HudContext c) { return 5; }
    public void draw(GuiGraphics g, HudContext c) {
        float health = c.sample() ? 0.7F : c.player().getHealth() / c.player().getMaxHealth();
        g.fill(0, 0, (int) (60 * health), 5, 0xFFD0453A);
    }
};
Hud.register(new HudElement(ResourceLocation.fromNamespaceAndPath("yourmod", "health"),
        Component.translatable("yourmod.hud.health"),
        new Placement(Anchor.TOP_LEFT, 10, 10, 1F, "bar", true), false, c -> true, List.of(bar)));
```

Players arrange the elements in game with **F7** (or the Config button of the mod list): see the [HUD guide](docs/hud.md).
Open the editor from your own menu with `HudEditorScreen.open(parent, "yourmod")`.

Ship another default layout in `assets/yourmod/ui/hud.json`; the player's own is read from
`config/proscenium/hud/yourmod.json`. Both use the same format, every field being optional:

```json
{ "version": 1, "elements": { "yourmod:health": { "anchor": "bottom_left", "x": 10, "y": -10, "scale": 1.5 } } }
```

## Custom HUD without Java

Drop a JSON file in `config/proscenium/elements/` and press F3+T: texts with variables (health, position, time, ping...),
bars, images and items, shown when your conditions say so. See the [guide](docs/wiki/Custom-HUD.md) and the
[examples](docs/examples). Mods add their own variables:

```java
HudVariables.number(ResourceLocation.fromNamespaceAndPath("yourmod", "mana"), c -> mana(c.player()), 12);
```

## Custom screens without Java

Drop a JSON file in `config/proscenium/screens/`: a panel, texts, gauges, text fields, lists, cards to pick from
and buttons that send a command, open a link or another screen. A key or `/proscenium screen open <id>` shows it. See the [guide](docs/wiki/Custom-Screens.md) and
the [examples](docs/examples/screens). Mods add their own [actions](docs/wiki/Screen-Actions.md):

```java
ScreenActions.register(ResourceLocation.fromNamespaceAndPath("yourmod", "trade"),
        ActionSpec.none().required("npc", ActionSpec.Type.TEXT), context -> askServer(context.arguments().get("npc").getAsString()));
```

![A camp menu written in JSON](docs/wiki/images/custom-screen-camp.png)

## Boss bars and title cards without Java

A JSON file in `config/proscenium/bossbars/` dresses the bars of the bosses you choose; one in `config/proscenium/cards/` turns
the big titles of `/title` into animated cards. Each part slides, fades or is uncovered. See the [guide](docs/wiki/Boss-Bars-and-Title-Cards.md).
Mods send the ordinary boss bar of the game, and show their own cards from the client:

```java
TitleCards.show(ResourceLocation.fromNamespaceAndPath("yourmod", "guardian"), title, subtitle);
```

![A boss bar and a title card written in JSON](docs/wiki/images/big-moments.png)

## Speech bubbles

A bubble above a character of the world, with text written letter by letter and pages. A JSON file in
`assets/<yourmod>/proscenium/bubbles/` says how it looks, your mod says who speaks, on the client. See the
[guide](docs/wiki/Speech-Bubbles.md).

```java
SpeechBubbles.say(ResourceLocation.fromNamespaceAndPath("yourmod", "smith"), entity, entity.getDisplayName(), text);
```

![Two villagers speaking](docs/wiki/images/speech-bubbles.png)

## Announcements

Short messages shown one after the other, such as a title when the player enters a place. The library keeps the queue
and the timing; your mod draws them with a HUD element of its own, so players place, size and style them.

```java
Announcer places = Announcer.create(10, 50, 10);          // ticks to appear, to stay, to leave
places.show(Component.literal("The Roots"), null);        // client thread
// in your HudModel: places.current() gives the message, opacity() and entrance() animate it
```

## Documentation

- [Theme format](docs/theme-format.md)
- [HUD elements and editor](docs/hud.md)
- [Custom HUD](docs/wiki/Custom-HUD.md), [variables](docs/wiki/Variables.md), [conditions](docs/wiki/Conditions.md)
- [Custom screens](docs/wiki/Custom-Screens.md), [screen actions](docs/wiki/Screen-Actions.md)
- [Boss bars and title cards](docs/wiki/Boss-Bars-and-Title-Cards.md)
- [Roadmap](ROADMAP.md)
- Javadoc: `./gradlew javadoc`, then open `build/docs/javadoc/index.html`

## License

[MIT](LICENSE). **Use it freely**: in any modpack, public, private or monetised, bundled with your mod, in videos; no
need to ask, keep the license text with the code you redistribute. The showcase artwork is generated by `tools/make_showcase_art.py` and the scripts of `publishing/video`, and is covered by the same license.
