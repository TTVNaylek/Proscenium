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

The two screens pictured here are in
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

Inventories, scrolling lists, sliders, several lines in a text field, an in-game editor for screens.
