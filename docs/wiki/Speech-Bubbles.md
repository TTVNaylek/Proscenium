# Speech bubbles

*From version 0.10.*

A bubble above a character of the world, whose text is written letter by letter and turns its pages. One JSON file says how it
looks; a mod says who speaks and what.

![Two villagers speaking](images/speech-bubbles.png)

**A mod is needed to make someone speak.** Without one, a file can only be tried with the [command](#try-it) below. A resource pack
can restyle the bubbles of a mod, by shipping a file with the same name.

```json
{
  "version": 1,
  "text": { "x": 10, "y": 20, "right": 10, "bottom": 10, "wrap": 160, "color": "E8E0D0" },
  "minWidth": 90,
  "parts": [
    { "type": "text", "x": 10, "y": 7, "text": "{bubble:name}", "color": "FFC979" },
    { "type": "text", "anchor": "bottom_right", "x": -6, "y": -9, "align": "right", "scale": 0.7, "color": "9AA7B8",
      "text": "{bubble:page}/{bubble:pages}", "when": { "var": "bubble:pages", "above": 1 } }
  ]
}
```

## Where the files go

| You are | File | Identifier |
|---|---|---|
| A mod or resource pack author | `assets/<namespace>/proscenium/bubbles/<name>.json` | `<namespace>:<name>` |
| Someone trying things out | `config/proscenium/bubbles/<name>.json` | `custom:<name>` |

**F3+T** reads them again. A wrong file only drops itself, and the log says which field and why.

## Fields

| Field | Required | Default | Meaning |
|---|---|---|---|
| `version` | yes | | Always `1` |
| `text` | yes | | Where the speech stands, see below. `{}` keeps every default |
| `frame` | no | a dark panel | Texture around the text |
| `tail` | no | a small point, or none with a `frame` | Texture of the point turned towards the speaker |
| `minWidth` | no | 0 | The bubble follows its text, but is never narrower |
| `parts` | no | none | Up to 16 [parts](Custom-HUD#parts) (not `input`): the name, a portrait, the page |
| `values` | no | none | More variables, given by the mod |
| `speed` | no | 1.5 | Letters per tick, up to 100. 0 shows the page at once |
| `hold` | no | 60 | Ticks a finished page stays, plus 1.2 per letter |
| `distance` | no | 12 | Blocks, 2 to 32: farther than that, the bubble closes |
| `enter`, `leave` | no | grows, shrinks | [Movement](Boss-Bars-and-Title-Cards#movements) of the whole bubble, around the tip of its point. No `reveal` |

**`text`**

| Field | Default | Meaning |
|---|---|---|
| `x`, `y`, `right`, `bottom` | 6 | Space between the text and each side of the bubble |
| `wrap` | 180 | Width of a line, in pixels |
| `lines` | 4 | Lines of a page, 1 to 16. A longer text is cut into pages |
| `lineHeight` | 11 | 8 to 32 |
| `color` | white | One colour for the whole text |
| `shadow` | false | |

**`frame`**: `texture`, `textureWidth`, `textureHeight`, and `border`, the width of the edges. The corners stay as they are, the
edges and the middle are repeated, so pixel art stays sharp. `left`, `top`, `right`, `bottom` replace `border` on one side.

**`tail`**: `texture`, `width`, `height`, and `overlap`, how many pixels it covers of the frame.

**The place of a part.** `x` and `y` are counted from the top left corner of the bubble. As its size follows the text, `anchor` counts
them from another point: `top`, `top_right`, `left`, `center`, `right`, `bottom_left`, `bottom`, `bottom_right`.

## Variables

| Variable | Meaning |
|---|---|
| `bubble:name` | Name of the speaker |
| `bubble:page`, `bubble:pages` | Current page, from 1, and how many there are |
| `bubble:done` | 1 when the page is fully written, else 0 |
| `bubble:<value>` | A text declared under `values` |

`"values": { "job": "", "mood": "calm" }` declares `bubble:job` and `bubble:mood`, with the text shown when the mod gives none.
[All the others](Variables) work too.

## Try it

The example above is in
[`docs/examples/bubbles/smith.json`](https://github.com/TTVNaylek/Proscenium/blob/main/docs/examples/bubbles/smith.json): put it in
`config/proscenium/bubbles/`, press F3+T, look at a character and type `/proscenium bubble <id> [text]`, for instance `/proscenium bubble custom:smith Good evening.`

## In the world

- The bubble faces the player and stays readable at night. It shows as long as the player sees the speaker, through glass and water
  too, and fades out when a wall hides them. Up close it keeps the same size on screen, farther
  away it shrinks.
- One bubble per character and four at most, the nearest ones.
- It goes away with its speaker, and hides with the HUD (F1). The name the game writes above the speaker is hidden meanwhile.

In `config/proscenium-client.toml`, `speechBubbles = false` writes the texts in the player's chat instead.

To make characters speak from your mod: [For mod developers](For-Developers#speech-bubbles).

## Not in this version

Bubbles without a mod, sounds, several colours in one text, and answers to pick in the bubble: use the
[choices](Custom-Screens#choices) of a screen.
