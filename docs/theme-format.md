# Theme format

A theme is a JSON file in your assets, for instance `assets/yourmod/ui/title.json`. Colours are `"RRGGBB"` strings, textures
are full resource locations (`yourmod:textures/gui/title/logo.png`). The file is read each time the screen opens: edit it,
press F3+T, reopen or resize the screen.

## Root

| Field | Required | Meaning |
|---|---|---|
| `brand` | yes | Name shown bottom left, followed by the version of `modId` |
| `modId` | yes | Mod whose version is shown |
| `subtitleKey` | no | Translation key of the letter-spaced subtitle under the logo |
| `logo` | yes | `texture`, `width`, `height` (pixels of the image) |
| `layout` | yes | Placement of the button column |
| `buttons` | yes | Buttons of the column, top to bottom |
| `iconButtons` | no | Small icon buttons, top right corner |
| `spritePrefix` | yes | Prefix of the GUI sprites, for instance `yourmod:title/` |
| `colors` | yes | Text and ornament colours |
| `background` | yes | Animated background |
| `cursor` | no | Effects following the mouse |
| `menus` | no | The other menus of the game in the style of the theme (from 0.8), see [below](#menus) |

Button identifiers: `singleplayer`, `multiplayer`, `mods`, `options`, `quit`, `realms`, `language`, `accessibility`. Unknown
identifiers are ignored. Labels come from the vanilla and NeoForge translations.

## `layout` (GUI pixels)

| Field | Meaning |
|---|---|
| `align` | `left` (default), `center` or `right`: side of the column. Icon buttons move to the left corner when it is `right` |
| `columnPercent` | Distance of the column from its side, percentage of the screen width (ignored when centred) |
| `logoGap` | Space between logo and first button |
| `buttonWidth` | Button width (height is 22) |
| `buttonStep` | Distance between the tops of two buttons |
| `fadeMillis` | Initial fade from black, once per session |
| `intro` | `true`: on first display the logo drops in and the buttons slide in one after the other |

## `logo`

`texture`, `width`, `height`, and optionally `bob` (amplitude of a slow float, GUI pixels) and `shine` (a highlight sweeps
across it every few seconds).

The logo is drawn at an integer scale that grows with the screen. Make `buttonWidth` no wider than the logo to keep the column
centred under it.

## `colors`

`veil` and `veilAlpha` (0 to 255) darken the area behind the buttons. `text`, `textHover`, `textDisabled` colour the labels.
`subtitle`, `rule`, `ruleShadow` style the subtitle line. `brandText` and `versionText` colour the two bottom lines. All are
required.

## Sprites

With `"spritePrefix": "yourmod:title/"`, put these files in `assets/yourmod/textures/gui/sprites/title/`:

- `button.png`, `button_highlighted.png`, `button_disabled.png`: give them a `.png.mcmeta` with
  [nine-slice scaling](https://minecraft.wiki/w/Resource_pack#GUI) so they stretch cleanly;
- `icon_<identifier>.png`, 16x16, for every identifier you list.

## Panels

[Custom screens](wiki/Custom-Screens.md) use the button sprites and the `text`, `textHover` and `textDisabled` colours of a
theme. Two optional sprites, next to the buttons, draw their panel (nine-slice, like the buttons):

- `panel.png` for the `framed` style;
- `panel_flat.png` for the `flat` style.

Without them, the panel is filled with `veil`, at least 82% opaque so that texts stay readable, and `framed` adds a border in the
`rule` colour.

## `background`

| Field | Meaning |
|---|---|
| `width`, `height` | Size of the artwork, in pixels |
| `fill` | Colour behind the layers |
| `layers` | Drawn back to front |

The artwork is centred and scaled by the smallest integer that covers the screen while keeping 16 pixels hidden left and
right and 9 top and bottom. With 512x288 artwork, a 480x270 area is always enough to fill a 16:9 window. Keep important
elements well inside it: on other aspect ratios, more is cropped. The bottom corners also carry the version and credits lines.

All positions below are in artwork pixels, all periods in seconds, all `phase` values from 0 to 1.

## Layers

A layer is either an **image** (`texture`) or a **particle emitter** (`emitter`). `depth` sets its parallax: 0 stays still, 1
moves the most.

| Field | Meaning |
|---|---|
| `texture` | Image covering the whole artwork, unless `area` is given |
| `area` | `x`, `y`, `width`, `height`: places the image as a sprite (size of **one frame**) |
| `frames`, `frameMillis` | Animation: frames stacked vertically in the texture |
| `scrollX`, `scrollY` | Constant speed in pixels per second. Full images tile (make them seamless); sprites leave one side and come back on the other |
| `drift` | `x`, `y` amplitudes, `period`, `phase`: back and forth movement |
| `sway` | `degrees`, `period`, `phase`, `pivotX`, `pivotY`: back and forth rotation |
| `opacity` | 0 to 1 |
| `pulse` | `amount` (0 to 1) of opacity lost and regained, `period`, `phase` |
| `additive` | `true`: adds light instead of covering |
| `depth` | Parallax amount |

```json
{ "texture": "yourmod:textures/gui/title/beam.png", "depth": 0.4, "additive": true,
  "sway": { "degrees": 30, "period": 7, "pivotX": 110, "pivotY": -10 } }
```

## Emitters

| Field | Meaning |
|---|---|
| `style` | `rise`, `fall`, `drift` (left to right), `twinkle` (still, blinking), `wander` (fireflies), `streak` (shooting stars) |
| `area` | Region the particles live in |
| `count` | Number of particles (of independent trails for `streak`) |
| `colors` | At least one colour, used in turn |
| `speed` | Pixels per second for `rise`, `fall`, `drift`, `streak`; rate of the cycle for `twinkle` and `wander` (1 is normal) |
| `size` | Size in pixels; one particle in six is twice as big |
| `texture` | Optional white image, tinted and used instead of a square (soft dots) |

`opacity`, `pulse`, `drift`, `additive` and `depth` of the layer apply to its particles. `additive` only affects textured
particles. Squares are cheap; textured particles are drawn one by one, so keep their number to a few dozen.

```json
{ "depth": 0.8, "emitter": { "style": "rise", "area": { "x": 300, "y": 130, "width": 32, "height": 100 },
  "count": 28, "colors": ["FFB347", "FFE0A3"], "speed": 22, "size": 1 } }
```

## `cursor`

| Field | Meaning |
|---|---|
| `trail` | Colours of the sparks left behind the moving pointer |
| `burst` | Colours of the sparks thrown on click |
| `light` | White radial texture drawn additively around the pointer, under the buttons |
| `lightSize` | Its diameter, in GUI pixels |
| `tint` | Its colour (required with `light`) |

## `menus`

Optional, from 0.8. With this object, the pause menu, the death screen, the options, the world and server lists and the
tooltips follow the theme. Without it, they stay as they are. `"menus": {}` is enough to start with.

![Options, world list, pause menu and death screen in the colours of a scene](themed-menus.png)

| Field | Default | Effect |
|---|---|---|
| `background` | `true` | Outside of a world, the animated scene replaces the panorama, without the blur of the menus |
| `veil` | 160 | Opacity, 0 to 255, of the `veil` colour over that scene, so that texts stay readable |
| `widgets` | `true` | Buttons, sliders, checkboxes, tabs, text fields and scroll bars use the sprites of the theme |
| `panel` | `true` | A panel behind the buttons of the pause menu and of the death screen: the sprite or the colours of [Panels](#panels) |
| `logo` | `false` | The logo of the theme above the panel of the pause menu. It shrinks down to half its size to fit, then goes away |
| `pauseLogo` | none | Another image in place of that logo, usually a smaller one: `texture`, `width`, `height` |
| `tooltip` | none | Colours of the tooltips: `background` (`veil` colour), `alpha` (244), `borderTop` (`rule` colour), `borderBottom` (same as the top) |
| `list` | none | Rows of the lists of custom screens: `selected` and `hover` (both the `rule` colour) |

```json
"menus": {
  "logo": true,
  "tooltip": { "background": "160F0A", "borderTop": "B48C49", "borderBottom": "1D8F7C" }
}
```

**Sprites.** Inside the menus, the sprite `widget/<name>` of the game is replaced by `<spritePrefix><name>` when that file
exists. With `"spritePrefix": "yourmod:title/"`, `title/checkbox.png` dresses the checkboxes. The names are the ones of
`assets/minecraft/textures/gui/sprites/widget/`: `checkbox`, `checkbox_selected`, `text_field`, `text_field_highlighted`,
`scroller`, `scroller_background`, `tab`, `tab_selected`... Without files of their own, sliders use the button sprites; any
other missing sprite stays the game's. A `tooltip.png` next to the buttons replaces the colours of `tooltip`.

**Which screens.** Every screen that draws the standard menu background, settings screens of other mods included.
Inventories, signs, books and the chat keep their look; tooltips are themed everywhere, inventories included. A button label
or a tooltip that a mod gave its own colour keeps it (on Fabric, the colours of the tooltips cannot be compared).

**The player decides.** `themedMenus = false` and `themedTooltips = false` in `config/proscenium-client.toml` bring the look
of the game back, or the one of a resource pack that changes the widgets.

The theme in use is the one of `TitleScreens.use` or of the `titleScreen` setting. A mod that opens its `ThemedTitleScreen`
by itself has to call `TitleScreens.use` for its menus to follow.

## Accessibility

The vanilla "Panorama Scroll Speed" option scales every movement of the background. At 0 the scene is still, and the intro and
cursor sparks are disabled.
