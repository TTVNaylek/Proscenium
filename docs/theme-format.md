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

Button identifiers: `singleplayer`, `multiplayer`, `mods`, `options`, `quit`, `realms`, `language`, `accessibility`. Unknown
identifiers are ignored. Labels come from the vanilla and NeoForge translations.

## `layout` (GUI pixels)

| Field | Meaning |
|---|---|
| `columnPercent` | Left edge of the column, percentage of the screen width |
| `logoGap` | Space between logo and first button |
| `buttonWidth` | Button width (height is 22) |
| `buttonStep` | Distance between the tops of two buttons |
| `fadeMillis` | Initial fade from black, once per session |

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

## `background`

| Field | Required | Meaning |
|---|---|---|
| `width`, `height` | yes | Size of every layer, in pixels |
| `fill` | yes | Colour behind the layers |
| `layers` | yes | Drawn back to front |
| `focus` | if a layer has effects | `x`, `y`: where the glow and particles are attached |
| `glow` | no | `texture`, `width`, `height`, `offsetY` (top of the glow relative to the focus) |
| `particles` | no | `count`, `colors` (at least one), `rise` (height travelled) |

Each layer has a `texture`, a `depth` (0 stays still, 1 moves the most) and optionally `effects: true`: the glow and the
particles are then drawn right after it and move with it.

The artwork is centred and scaled by the smallest integer that covers the screen while keeping 16 pixels hidden left and
right and 9 top and bottom. With 512x288 artwork, a 480x270 area is always enough to fill a 16:9 window. Keep important
elements well inside it: on other aspect ratios, more is cropped.
