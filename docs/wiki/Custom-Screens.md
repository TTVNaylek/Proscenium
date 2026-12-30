# Custom screens

*From version 0.7.*

One JSON file describes one screen: a panel with texts, images, gauges, items, text fields and buttons. A key or a command
opens it. No Java needed; mods add [their own button actions](Screen-Actions).

![A camp menu: title, text, health bar and four buttons](images/custom-screen-camp.png)

## Quick start

1. Create `config/proscenium/screens/camp.json` in your game folder.
2. Paste the file below.
3. Start the game, enter a world and press **K**.

```json
{
  "version": 1,
  "name": "Camp",
  "key": { "default": "key.keyboard.k", "label": "Open the camp menu" },
  "panel": { "anchor": "center", "width": 200, "height": 90 },
  "parts": [
    { "type": "text", "x": 100, "y": 12, "text": "Welcome, {name}", "align": "center", "scale": 1.5, "color": "FFE9B0" },
    { "type": "bar", "x": 12, "y": 34, "width": 176, "height": 5, "value": "health", "max": "max_health",
      "color": "D0453A", "background": "301010" }
  ],
  "buttons": [
    { "id": "players", "x": 12, "y": 54, "width": 84, "label": "Who is here?",
      "actions": [ { "do": "command", "command": "list" }, { "do": "close" } ] },
    { "id": "leave", "x": 104, "y": 54, "width": 84, "label": "Leave", "actions": [ { "do": "close" } ] }
  ]
}
```

After a change, close the screen, press **F3+T** and open it again: no restart needed, except for the `key`.

The screens pictured here are in
[`docs/examples/screens`](https://github.com/TTVNaylek/Proscenium/tree/main/docs/examples/screens).

## Where the files go

| You are | Folder | Screen identifier |
|---|---|---|
| A modpack maker | `config/proscenium/screens/<name>.json` | `custom:<name>` |
| A mod or resource pack author | `assets/<namespace>/proscenium/screens/<name>.json` | `<namespace>:<name>` |

A resource pack higher in the list replaces a file of the same name.

## Opening a screen

- **Key**: the `key` of the file, which the player can change in the controls menu.
- **Command**: `/proscenium screen open <identifier>`. It runs on the client, so it also works from a clickable chat
  message, but not from a command block or a function.
- **Another screen**: the [`open_screen`](Screen-Actions) action.
- **Java**: `ScreenActions.open(id)`.

Screens read the player, so they only open in a world.

## The screen

| Field | Required | Default | Meaning |
|---|---|---|---|
| `version` | yes | | Always `1` |
| `panel` | yes | | See below |
| `parts` | no | none | Up to 128 [parts](#parts), drawn in order |
| `buttons` | no | none | Up to 64 [buttons](#buttons) |
| `lists` | no | none | Up to 4 [lists](#lists) (from 0.8) |
| `choices` | no | none | Up to 4 [rows of cards](#choices) (from 0.10) |
| `name` | no | file name | Read by the narrator: a text, or `{ "translate": "key" }` |
| `theme` | no | see [Look](#look) | A title theme, such as `mymod:ui/title` |
| `background` | no | `dim` | Behind the panel: `none`, `dim` or `blur` |
| `pause` | no | false | Pauses the game, in single player only |
| `closeOnEscape` | no | true | `false` needs a button that closes the screen |
| `key` | no | none | See below |

### `panel`

| Field | Required | Default | Meaning |
|---|---|---|---|
| `width`, `height` | yes | | Size in interface pixels. A panel larger than the window is shrunk |
| `anchor` | no | `center` | Same anchors as the [custom HUD](Custom-HUD#the-element) |
| `x`, `y` | no | 0 | Offset from the anchor |
| `style` | no | `framed` | `framed`, `flat` or `none` |

### `key`

| Field | Default | Meaning |
|---|---|---|
| `default` | unbound | Such as `key.keyboard.k` or `key.mouse.4` |
| `label` | `key.proscenium.screen.<namespace>.<name>` | Name in the controls menu: a translation key, or a text without `:` |

Keys are read when the game starts, from mods and from the config folder. A key declared in a resource pack is ignored,
and the log says so.

## Parts

`x` and `y` start from the top left corner of the panel. `text`, `bar`, `image` and `item` are the parts of the
[custom HUD](Custom-HUD#parts), with the same fields, [variables](Variables) and [conditions](Conditions).

From 0.8, `"tooltip": true` on an `item` part shows the tooltip of the game when the pointer is on it.

### `input`

A line the player types in. Its content is the variable `{input:<id>}`, for every text, condition and action of the same
screen.

![A text field, a preview of the message, and the Send and Back buttons](images/custom-screen-input.png)

| Field | Required | Default | Meaning |
|---|---|---|---|
| `id` | yes | | Lower case letters, digits and `_`, starting with a letter |
| `width` | yes | | |
| `height` | no | 20 | |
| `maxLength` | no | 32 | 1 to 256 |
| `value` | no | empty | Text at the start |
| `hint` | no | none | Shown while the field is empty: a text, or `{ "translate": "key" }` |

To test for an empty field: `{ "var": "input:message", "is": "" }`.

## Buttons

| Field | Required | Default | Meaning |
|---|---|---|---|
| `id` | yes | | Unique in the file |
| `x`, `y` | no | 0 | |
| `width` | yes | | |
| `height` | no | 20 | |
| `label` | yes | | A text with variables, or `{ "translate": "key" }`. Cut with `...` when too long |
| `tooltip` | no | none | Same forms as `label` |
| `icon` | no | none | A 16x16 GUI sprite, such as `minecraft:icon/checkmark` |
| `when` | no | always | [Condition](Conditions) to show the button |
| `enabled` | no | always | Condition to make it clickable |
| `actions` | yes | | 1 to 8 [actions](Screen-Actions), run in order |

## Lists

*From version 0.8.*

A scrolling list. **Its rows come from a mod**, which [declares them in Java](For-Developers#lists-for-screens); the file says
how they look. Lists are drawn over the parts and under the buttons.

![A shop: a scrolling list of offers, the selected one in detail, a Trade button](images/custom-screen-list.png)

```json
"lists": [
  { "id": "offers", "rows": "mymod:offers", "x": 10, "y": 30, "width": 140, "height": 100,
    "enabled": { "var": "row:left", "above": 0 },
    "empty": "Nothing to sell today.",
    "parts": [
      { "type": "item", "x": 4, "y": 2, "var": "row:cost", "count": true },
      { "type": "text", "x": 28, "y": 6, "text": "{row:name}" }
    ] }
]
```

| Field | Required | Default | Meaning |
|---|---|---|---|
| `id` | yes | | Unique in the file, same rules as the `id` of an `input` |
| `rows` | yes | | The list declared by the mod |
| `width`, `height` | yes | | What goes past them is cut |
| `x`, `y` | no | 0 | |
| `rowHeight` | no | 20 | 8 to 64 |
| `parts` | yes | | 1 to 16 parts (not `input`), placed from the top left corner of each row |
| `enabled` | no | always | [Condition](Conditions); rows that fail it are dimmed, but can still be selected |
| `empty` | no | nothing | Shown when there is no row: a text, or `{ "translate": "key" }` |
| `when` | no | always | Condition to show the list |

- `row:<column>`, inside `parts` and `enabled` of the list: the row being drawn.
- `list:<id>.<column>`, everywhere in the file: the selected row. A detail panel, a button or an action follows it:
  `"label": "Buy {list:offers.name}"`.
- `list:<id>.count` is the number of rows. `list:<id>.key` identifies the selected one.

The first row is selected when the screen opens, and when the whole content of the list changes, as behind tabs. Click, wheel and scroll bar work as expected; with the keyboard, Tab
reaches the list, then Up, Down, Home and End.

## Choices

*From version 0.10.*

A row of cards, one of which the player picks: a class at the start of a pack, a path, a gift, a relic. The cards are written
in the file, no Java needed, or [come from a mod](For-Developers#lists-for-screens), like the rows of a list.

![Three cards to pick from](images/custom-screen-choices.png)

```json
"choices": [
  { "id": "path", "y": 28, "cardWidth": 112, "cardHeight": 152, "gap": 10,
    "cards": [
      { "key": "miner", "name": "Miner", "icon": { "item": "minecraft:iron_pickaxe" } },
      { "key": "scout", "name": "Scout", "icon": { "item": "minecraft:spyglass" } }
    ],
    "parts": [
      { "type": "item", "x": 48, "y": 22, "var": "row:icon" },
      { "type": "text", "x": 56, "y": 56, "align": "center", "text": "{row:name}", "fit": 100 }
    ],
    "enter": { "y": 60, "opacity": 0, "ticks": 6 },
    "hover": { "y": -5 },
    "actions": [ { "do": "command", "command": "trigger path_{list:path.key}" }, { "do": "close" } ] }
]
```

| Field | Required | Default | Meaning |
|---|---|---|---|
| `id` | yes | | Unique among the lists and the choices of the file |
| `cards` or `rows` | one of them | | `cards`: 1 to 8 cards, see below. `rows`: a list declared by a mod, of which the first 8 rows are shown |
| `cardWidth`, `cardHeight` | yes | | Size of a card |
| `x`, `y` | no | 0 | The row is centred in the panel, `y` pixels under its top. `x` moves it sideways |
| `gap` | no | 8 | Between two cards |
| `parts` | yes | | 1 to 32 parts (not `input`), placed from the top left corner of each card |
| `enabled` | no | always | [Condition](Conditions); a card that fails it is dimmed and cannot be picked |
| `when` | no | always | Condition to show the row |
| `enter` | no | none | [Movement](Boss-Bars-and-Title-Cards#movements) of each card as it arrives |
| `stagger` | no | 2 | Ticks between a card and the next, 0 to 20 |
| `hover` | no | none | `x`, `y` and `scale` of the card under the pointer, or reached with the keyboard |
| `picked`, `leave` | no | none | Movement of the card picked, and of the others |
| `actions` | yes | | 1 to 8 [actions](Screen-Actions), run once the cards have left |

**The fields of a card.** `key` is required and different on each card. The others are yours, with the same rules as the `id` of an
`input`: a number, a text (with variables, or `{ "translate": "key" }`), or an item, `{ "item": "minecraft:spyglass" }`. A field
missing on a card is empty there.

**Reading them.** `row:<field>` inside the `parts` and `enabled` of the choice, and `list:<id>.<field>` everywhere, as for the lists:
it is the card pointed at, then the one picked. Each card also has `row:index`, its number from 1, and `row:hover`, 1 on the card
pointed at.

**Picking.** A click, the keys 1 to 8, or Tab, the arrows and Enter. Nothing can be picked while the cards arrive, so a click meant
for the game does not choose. Once a card is picked, the rest of the screen waits for its actions, Escape included. If the screen is still
open after them, the cards arrive again. With several rows, the number keys go to the one reached with Tab, else to the first.

A choice in the file only sends its actions: **the server must check** that the player may choose, and may still choose. `trigger` does
this well, since a player can only use it once until the datapack allows it again.

A complete example to copy is in
[`docs/examples/screens/path.json`](https://github.com/TTVNaylek/Proscenium/blob/main/docs/examples/screens/path.json).

## Look

Buttons and colours come from a title theme: the `theme` of the file, else the title screen of the same mod or of your
modpack, else vanilla buttons on a dark panel. A theme can add sprites for the panel, see
[Panels](https://github.com/TTVNaylek/Proscenium/blob/main/docs/theme-format.md#panels).

## Laying a screen out

Turn the **F3** screen on, then open yours: the panel, the text fields and the buttons are outlined with their `id`, and a
dot marks the origin of each other part. Hidden buttons are outlined too.

## Errors

A wrong file drops **its own screen only**. The log (`logs/latest.log`) gives the file, the field and the reason:

```
Screen custom:camp ignored (.../camp.json): buttons[2].actions[0].do: unknown action explode
```

## Not in this version

Inventories, sliders, several lines in a text field, an in-game editor for screens.
