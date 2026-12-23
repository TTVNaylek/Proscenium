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

## Accessibility

The vanilla "Panorama Scroll Speed" option scales every movement of the background. At 0 the scene is still, and the intro and
cursor sparks are disabled.
