# For mod developers

Installation, title screens, announcements: see the
[README](https://github.com/TTVNaylek/Proscenium#use-it-in-your-mod).

## Add your own variables

Declare them on the client, while your mod is constructed, so that they exist when the files are read.

```java
HudVariables.number(ResourceLocation.fromNamespaceAndPath("mymod", "mana"), c -> mana(c.player()), 12);
HudVariables.text(ResourceLocation.fromNamespaceAndPath("mymod", "class"), c -> className(c.player()), "Mage");
```

From 0.8, a variable can hold an item, shown by an `item` part with `"var": "mymod:relic"`. In a text it gives its name, in a
condition its identifier.

```java
HudVariables.item(ResourceLocation.fromNamespaceAndPath("mymod", "relic"), c -> relic(c.player()), new ItemStack(Items.CLOCK));
```

The last argument is the sample value shown in the editor. Packs then write `{mymod:mana}` in a text, or
`{ "var": "mymod:mana", "below": 5 }` in a condition.

A variable that throws disables the elements using it until the next F3+T, with one message in the log.

## Ship elements as files

Put them in `assets/<modid>/proscenium/hud/<name>.json`, format in [Custom HUD](Custom-HUD). They appear in the editor
under your mod, and a resource pack can replace them.

## Screens

Put them in `assets/<modid>/proscenium/screens/<name>.json`, format in [Custom screens](Custom-Screens). Open one with
`ScreenActions.open(ResourceLocation.fromNamespaceAndPath("mymod", "camp"))`, on the client thread, and give its buttons
[your own actions](Screen-Actions#add-your-own).

### Lists for screens

*From version 0.8.*

Declare the columns once, then give the rows. Do it on the client, while your mod is constructed.

```java
ScreenLists.register(ResourceLocation.fromNamespaceAndPath("mymod", "offers"),
        ScreenLists.columns().text("name").item("cost").number("left"),
        context -> offers().stream().map(o -> ScreenLists.row(o.id())
                .set("name", o.name()).set("cost", o.cost()).set("left", o.left())).toList());
```

- The key given to `row` must be unique in the list: the selection follows it when rows are added, moved or removed.
- The rows are asked for once per tick while a screen shows the list, on the client thread, and only the first 1000 are kept.
  Keep it cheap: read data you already have.
- A column left out of a row reads 0, an empty text or no item.
- In an [action](Screen-Actions#add-your-own), `context.screen().selected("offers")` gives the key of the selected row. Send it to
  your server, which checks it.
- A list that throws shows empty, with one message in the log.
- The same rows can fill a [choice](Custom-Screens#choices), a row of cards (from 0.10): the first 8 are shown, and
  `context.screen().selected("<id>")` gives the key of the card picked. A choice cannot use a list that has a column named `index` or
  `hover`.

## Title cards

*From version 0.9.*

Put them in `assets/<modid>/proscenium/cards/<name>.json`, format in [Boss bars and title cards](Boss-Bars-and-Title-Cards). Show one
on the client thread, for instance when your own packet arrives:

```java
TitleCards.show(ResourceLocation.fromNamespaceAndPath("mymod", "guardian"),
        Component.translatable("entity.mymod.guardian"), Component.translatable("entity.mymod.guardian.title"));
```

- The subtitle can be null.
- Cards of the same file follow each other: three wait at most, and the current one, shown again, only stays longer. Cards of
  different files can be on screen together.
- `TitleCards.waitWhile(id, condition)`, called once when your mod starts, holds a card back behind a loading screen.
  `TitleCards.clear(id)` takes its cards away.
- When the player has turned the cards off, the texts are shown as a title of the game.

## Speech bubbles

*From version 0.10.*

Put the look in `assets/<modid>/proscenium/bubbles/<name>.json`, format in [Speech bubbles](Speech-Bubbles). Then, on the client
thread, for instance when your own packet arrives:

```java
ResourceLocation smith = ResourceLocation.fromNamespaceAndPath("mymod", "smith");
SpeechBubbles.say(smith, entity, entity.getDisplayName(), Component.translatable("mymod.smith.hello"));

// the player clicks on the character: complete the page, turn it, then your own next line
if (!SpeechBubbles.advance(entity)) {
    askServerForNextLine(entity);
}
```

- The bubble is only on the client. If your characters live on the server, send your own packet with the entity and the text.
- A character already speaking in the same bubble changes its text, without the entrance playing again.
- `say(id, entity, name, text, Map.of("job", "Smith"))` fills the variables the file declares under `values`.
- `close(entity)` takes the bubble away. Nothing is shown for a speaker farther than the `distance` of the file.
- The text is plain: its colours and styles are left out.
- When the player has turned the bubbles off, `say` writes the text in their chat, and `advance` returns false.

## Boss bars

Nothing to call: send the ordinary boss bar of the game (`ServerBossEvent`), and ship
`assets/<modid>/proscenium/bossbars/<name>.json` with the translation key of its name in `match`. Players without Proscenium see
the bar of the game.

## Declare elements in Java

For anything the JSON format cannot draw: see [HUD editor](HUD-Editor#for-mod-makers).
