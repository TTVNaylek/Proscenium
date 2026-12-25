# Boss bars and title cards

*From version 0.9.*

One JSON file dresses the boss bars of the game, or turns its big titles into animated cards. No Java needed, and it works on
servers that do not have the mod.

![A boss bar and a title card written in JSON](images/big-moments.png)

To see both at once, click "Try the demo HUD" in the showcase, enter a world and type:

```
/bossbar add demo:boss "Ancient Warden"
/bossbar set demo:boss players @s
/bossbar set demo:boss value 60
/title @s title "Lantern Night"
```

## Where the files go

| You are | Boss bars | Title cards |
|---|---|---|
| A modpack maker | `config/proscenium/bossbars/<name>.json` | `config/proscenium/cards/<name>.json` |
| A mod or resource pack author | `assets/<namespace>/proscenium/bossbars/<name>.json` | `assets/<namespace>/proscenium/cards/<name>.json` |

**F3+T** reads them again. A wrong file only drops itself, and the log says which field and why.

Both kinds hold a `width`, a `height` and `parts`: the [parts of the custom HUD](Custom-HUD#parts), with their
[variables](Variables) and [conditions](Conditions), plus the [movements](#movements) below.

## Boss bars

```json
{
  "version": 1,
  "match": { "name": "entity.minecraft.wither" },
  "width": 200, "height": 20, "shake": 2,
  "parts": [
    { "type": "text", "x": 100, "y": 0, "text": "{boss:name}", "align": "center", "fit": 190 },
    { "type": "bar", "x": 10, "y": 11, "width": 180, "height": 6, "value": "boss:trail", "max": 1,
      "color": "F0E0B0", "background": "C0100C10", "enter": { "reveal": "center", "ticks": 14 } },
    { "type": "bar", "x": 10, "y": 11, "width": 180, "height": 6, "value": "boss:progress", "max": 1, "color": "C23A4A",
      "enter": { "reveal": "left", "delay": 6, "ticks": 16 } }
  ]
}
```

| Field | Required | Default | Meaning |
|---|---|---|---|
| `version` | yes | | Always `1` |
| `width`, `height` | yes | | Size of one bar |
| `parts` | yes | | 1 to 64 parts |
| `match` | no | every bar | Which bars the file dresses |
| `shake` | no | 0 | Pixels, 0 to 4: the bar shakes when the boss loses health. Follows the "Distortion Effects" option of the game |
| `anchor`, `x`, `y`, `scale`, `visible`, `enlarge` | no | | A place of its own, see below. The others need `anchor` |
| `name` | no | file name | Name in the editor |

### Which bars

`match` holds up to three fields. A bar must satisfy all those given.

| Field | Compared with |
|---|---|
| `name` | The translation key of the name, or a list of keys: `entity.minecraft.ender_dragon`, `entity.minecraft.wither`, `event.minecraft.raid`. It works in every language. A name that has no key, such as the one of `/bossbar add` or of a name tag, is compared as text |
| `color` | `pink`, `blue`, `red`, `green`, `yellow`, `purple`, `white` |
| `notches` | `0`, `6`, `10`, `12`, `20` |

When several files fit, the one that gives a `name` wins, then the one that gives the most fields, then the first in
alphabetical order. A bar no file fits stays the game's.

### What a bar can show

| Variable | Value |
|---|---|
| `boss:name` | Name of the bar, without its colours |
| `boss:progress` | 0 to 1 |
| `boss:percent` | 0 to 100, rounded up |
| `boss:trail` | 0 to 1: stays behind after a hit, then catches up. Draw it under `boss:progress` |
| `boss:hit` | 1 on a hit, 0 half a second later: for a flash, with `"when": { "var": "boss:hit", "above": 0.7 }` |
| `boss:color` | Name of the colour |

They only exist in these files. The server sends a name and a fraction: the health points are not known. Change the look of a phase
with a condition: `"when": { "var": "boss:progress", "below": 0.33 }`.

### Where the bar goes

- **Without `anchor`**, the bar takes its turn in the column of the game, at the top of the screen, and pushes the next ones down
  by its own height. Best for a file that dresses many bars.
- **With `anchor`**, the bar is an element of the [HUD editor](HUD-Editor): players move, resize and hide it. Several bars using the
  same file pile up. When the player hides it, the bar of the game comes back.

Complete example: [`wither.json`](https://github.com/TTVNaylek/Proscenium/blob/main/docs/examples/bossbars/wither.json).

## Title cards

```json
{
  "version": 1,
  "titles": true,
  "anchor": "center", "y": -50,
  "width": 240, "height": 40, "hold": 60,
  "sample": { "title": "The Deep Forge", "subtitle": "Second stratum" },
  "parts": [
    { "type": "text", "x": 120, "y": 0, "text": "{card:title}", "align": "center", "scale": 2, "fit": 240, "color": "FFE2A0",
      "enter": { "y": -12, "opacity": 0, "ticks": 12 }, "leave": { "opacity": 0, "ticks": 12 } },
    { "type": "text", "x": 120, "y": 26, "text": "{card:subtitle}", "align": "center", "fit": 240,
      "enter": { "opacity": 0, "delay": 10, "ticks": 12 }, "leave": { "opacity": 0, "ticks": 12 } }
  ]
}
```

| Field | Required | Default | Meaning |
|---|---|---|---|
| `version`, `width`, `height`, `parts` | yes | | As above |
| `titles` | no | `false` | Dresses the titles of the game: `/title`, datapacks, servers. `true` for all of them, or a translation key, or a list of keys |
| `hold` | no | 60 | Ticks the card of a mod stays once everything has arrived, 1 to 1200. The titles of the game keep the times of `/title times` |
| `anchor`, `x`, `y`, `scale`, `visible`, `enlarge`, `name` | no | centre | As in the [custom HUD](Custom-HUD#the-element) |
| `sample` | no | `name` | `title` and `subtitle` shown in the editor and by the command below: a text, or `{ "translate": "key" }` |

`{card:title}` and `{card:subtitle}` give the two texts, without their colours. A subtitle that is not there is an empty text.

- A file that names a title wins over one that says `true`. A title no file fits stays the game's.
- A new title takes the place of the current one at once, and `/title clear` removes it, as in the game.
- Each card is an element of the HUD editor. If the player hides it, the title of the game comes back.
- `/proscenium card <id> [title]` shows a card, for instance `/proscenium card custom:arrival`.

Complete example: [`arrival.json`](https://github.com/TTVNaylek/Proscenium/blob/main/docs/examples/cards/arrival.json). Mods show
their own cards in one line: see [For mod developers](For-Developers#title-cards).

## Movements

Every part of a boss bar or of a card accepts `enter` and `leave`. They say how the part differs from its place at the start of
`enter`, or at the end of `leave`.

| Field | Default | Meaning |
|---|---|---|
| `x`, `y` | 0 | Distance from its place, in pixels |
| `scale` | 1 | Size, 0 to 4, around the `x`, `y` of the part |
| `opacity` | 1 | 0 to 1 |
| `reveal` | none | `left`, `right` or `center`: the part is uncovered from that side |
| `delay` | 0 | Ticks before the movement starts, up to 100 |
| `ticks` | 10 | Length, 1 to 100. A second is 20 ticks |

A part without `leave` stays until every other one has left, then goes away at once.

## Turning them off

In `config/proscenium-client.toml`, `bossBars = false` and `titleCards = false` give the bars and the titles back to the game. The
cards of mods are then shown as titles of the game.

## Not in this version

Camera movements, black bands, sounds, typed texts, cards triggered by a place (a datapack can run `/title` from an advancement),
and a colour that follows `boss:color` (use one part per colour, with `when`).
