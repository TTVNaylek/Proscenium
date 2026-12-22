# For mod developers

Installation, title screens, announcements: see the
[README](https://github.com/TTVNaylek/Proscenium#use-it-in-your-mod).

## Add your own variables

Declare them on the client, while your mod is constructed, so that they exist when the files are read.

```java
HudVariables.number(ResourceLocation.fromNamespaceAndPath("mymod", "mana"), c -> mana(c.player()), 12);
HudVariables.text(ResourceLocation.fromNamespaceAndPath("mymod", "class"), c -> className(c.player()), "Mage");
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

## Declare elements in Java

For anything the JSON format cannot draw: see [HUD editor](HUD-Editor#for-mod-makers).
