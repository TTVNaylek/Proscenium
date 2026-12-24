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

## Declare elements in Java

For anything the JSON format cannot draw: see [HUD editor](HUD-Editor#for-mod-makers).
