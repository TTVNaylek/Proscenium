# Screen actions

What the buttons of a [custom screen](Custom-Screens) do: `{ "do": "<action>", ... }`. A button runs its actions in order;
if one fails, the next ones are skipped and the log says why.

## Built in

| `do` | Argument | Effect |
|---|---|---|
| `command` | `command`, without its `/` | Sends the command as if the player had typed it |
| `link` | `url`, `https://` only | Asks the player, then opens the browser |
| `open_screen` | `screen`, an identifier | Shows another screen; `back` returns to this one |
| `back` | | Previous screen, or closes if there is none |
| `close` | | Closes the screen |

- A command has **the permissions of the player**, nothing more. What needs more rights belongs to an action of your mod,
  which asks your server code.
- Every text argument may hold [variables](Variables), and `{input:<id>}` for a text field: `"command": "me {input:message}"`.
  What the player types stays plain text: braces in it are not read again.
- After `open_screen` or `back`, the actions that follow act on a screen that is gone: `close` then does nothing.

## Add your own

Register it on the client, while your mod is constructed, so that it exists when the files are read.

```java
ScreenActions.register(ResourceLocation.fromNamespaceAndPath("mymod", "create_team"),
        ActionSpec.none().required("name", ActionSpec.Type.TEXT).optional("size", ActionSpec.Type.NUMBER),
        context -> {
            String name = context.arguments().get("name").getAsString();
            PacketDistributor.sendToServer(new CreateTeam(name));     // NeoForge; use your own packet
            context.screen().close();
        });
```

```json
{ "do": "mymod:create_team", "name": "{input:team}", "size": 4 }
```

- The `ActionSpec` is checked when the files are read: a missing, unknown or mistyped argument is reported with its place in
  the file. Without it (`register(id, action)`), nothing is checked.
- The action runs on the client thread. An exception goes to the log and leaves the screen open.
- **Never trust the client**: the server must check what your packet asks for.
- `context.screen()` can open, go back, close, read text fields and the selected row of a list; `context.values()` gives the game and the player.

To show data of your mod in a screen, declare [variables](For-Developers#add-your-own-variables).
