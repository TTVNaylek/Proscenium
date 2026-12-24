package fr.naylek.proscenium.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.format.Condition;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.format.Template;
import fr.naylek.proscenium.hud.Anchor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The content of one screen file. */
record ScreenModel(Component name, ResourceLocation theme, boolean pause, String background, boolean closeOnEscape,
        Panel panel, List<Part> parts, List<Input> inputs, List<Rows> lists, List<Button> buttons, Key key) {
    /** Prefix of the variables holding what the player typed. */
    static final String INPUT = "input:";

    /** Prefixes of the variables reading the selected row of a list, and the row being drawn. */
    static final String LIST = "list:";
    static final String ROW = "row:";

    private static final int VERSION = 1;
    private static final int PARTS = 128;
    private static final int BUTTONS = 64;
    private static final int LISTS = 4;
    private static final int ROW_PARTS = 16;

    record Panel(Anchor anchor, int x, int y, int width, int height, String style) {}

    /** A line of text the player fills in; {@code hint} may be null. */
    record Input(String id, int x, int y, int width, int height, int maxLength, String value,
            Function<Function<String, Object>, String> hint, Condition when) {}

    /** A scrolling list; {@code empty} may be null. */
    record Rows(String where, String id, ResourceLocation source, int x, int y, int width, int height, int rowHeight,
            Function<Function<String, Object>, String> empty, Condition when, Condition enabled, List<Part> parts) {}

    /** {@code tooltip} and {@code icon} may be null. */
    record Button(String where, String id, int x, int y, int width, int height, Function<Function<String, Object>, String> label,
            Function<Function<String, Object>, String> tooltip, ResourceLocation icon, Condition when, Condition enabled,
            List<ActionCall> actions) {}

    /** The shortcut opening the screen; {@code label} is null for the default name. */
    record Key(String defaultKey, String label) {}

    static JsonObject root(String text) {
        return Json.root(text, VERSION);
    }

    /**
     * @param text      content of the file
     * @param fallback  name of the screen when the file gives none
     * @param variables which variables exist, besides the text fields and the lists of the file
     * @throws FormatException if the file cannot be used
     */
    static ScreenModel parse(String text, String fallback, Names variables) {
        JsonObject json = root(text);
        Panel panel = panel(json);

        List<JsonObject> partList = objects(json, "", "parts", PARTS);
        // the text fields and the lists first: any text or condition of the file can read them, wherever it stands
        Set<String> names = new HashSet<>();
        for (int i = 0; i < partList.size(); i++) {
            String where = "parts[" + i + "]";
            if (isInput(where, partList.get(i)) && !names.add(INPUT + id(where, partList.get(i)))) {
                throw new FormatException(where + ".id", "already used");
            }
        }
        List<JsonObject> listList = objects(json, "", "lists", LISTS);
        Map<String, ScreenLists.Columns> columns = new HashMap<>();
        for (int i = 0; i < listList.size(); i++) {
            String where = "lists[" + i + "]";
            ResourceLocation source = Json.location(listList.get(i), where, "rows");
            ScreenLists.Entry entry = ScreenLists.get(source);
            if (entry == null) {
                throw new FormatException(where + ".rows", "no mod declares the list " + source);
            }
            if (columns.put(id(where, listList.get(i)), entry.columns()) != null) {
                throw new FormatException(where + ".id", "already used");
            }
        }
        Names known = Names.of(name -> names.contains(name) || variables.test(name) || selected(name, columns) != null,
                name -> variables.item(name) || selected(name, columns) == ScreenLists.Type.ITEM);
        List<Rows> lists = new ArrayList<>();
        for (JsonObject list : listList) {
            lists.add(rows("lists[" + lists.size() + "]", list, known, columns));
        }
        List<Part> parts = new ArrayList<>();
        List<Input> inputs = new ArrayList<>();
        for (int i = 0; i < partList.size(); i++) {
            String where = "parts[" + i + "]";
            if (isInput(where, partList.get(i))) {
                inputs.add(input(where, partList.get(i), known));
            } else {
                parts.add(Part.parse(where, partList.get(i), known));
            }
        }

        List<Button> buttons = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonObject object : objects(json, "", "buttons", BUTTONS)) {
            Button button = button("buttons[" + buttons.size() + "]", object, known);
            if (!ids.add(button.id())) {
                throw new FormatException(button.where() + ".id", "already used: " + button.id());
            }
            buttons.add(button);
        }

        boolean escape = Json.bool(json, "", "closeOnEscape", true);
        if (!escape && buttons.stream().flatMap(b -> b.actions().stream())
                .allMatch(a -> a.name().equals("command") || a.name().equals("link"))) {
            throw new FormatException("closeOnEscape", "false needs a button that closes the screen");
        }
        return new ScreenModel(Json.name(json, fallback), json.has("theme") ? Json.location(json, "", "theme") : null,
                Json.bool(json, "", "pause", false),
                Json.oneOf(json, "", "background", "dim", Set.of("none", "dim", "blur")), escape, panel,
                List.copyOf(parts), List.copyOf(inputs), List.copyOf(lists), List.copyOf(buttons),
                key(json));
    }

    /** The {@code key} object, or null. Also read alone when the game starts, long before the rest of the file. */
    static Key key(JsonObject json) {
        if (!json.has("key")) {
            return null;
        }
        if (!(json.get("key") instanceof JsonObject key)) {
            throw new FormatException("key", "expected an object");
        }
        String fallback = Json.optionalString(key, "key", "default", "key.keyboard.unknown");
        if (!fallback.matches("key\\.(keyboard|mouse)\\.[a-z0-9.]+")) {
            throw new FormatException("key.default", "expected a key such as key.keyboard.k");
        }
        String label = Json.optionalString(key, "key", "label", null);
        // the game saves the shortcut under this name, in a file where : separates the name and the value
        if (label != null && (label.isBlank() || label.contains(":"))) {
            throw new FormatException("key.label", "a translation key, or a text without :");
        }
        return new Key(fallback, label);
    }

    /** The type of {@code list:<id>.<column>}, or null if there is no such variable. */
    private static ScreenLists.Type selected(String name, Map<String, ScreenLists.Columns> columns) {
        int dot = name.indexOf('.');
        ScreenLists.Columns of = !name.startsWith(LIST) || dot < 0 ? null : columns.get(name.substring(LIST.length(), dot));
        if (of == null) {
            return null;
        }
        return switch (name.substring(dot + 1)) {
            case ScreenLists.COUNT -> ScreenLists.Type.NUMBER;
            case ScreenLists.KEY -> ScreenLists.Type.TEXT;
            default -> of.type(name.substring(dot + 1));
        };
    }

    private static Rows rows(String where, JsonObject json, Names outside, Map<String, ScreenLists.Columns> columns) {
        String id = id(where, json);
        Function<String, ScreenLists.Type> column = name -> name.startsWith(ROW)
                ? columns.get(id).type(name.substring(ROW.length())) : null;
        Names known = Names.of(name -> column.apply(name) != null || outside.test(name),
                name -> column.apply(name) == ScreenLists.Type.ITEM || outside.item(name));
        int rowHeight = Json.integer(json, where, "rowHeight", 20);
        if (rowHeight < 8 || rowHeight > 64) {
            throw new FormatException(where + ".rowHeight", "expected a number from 8 to 64");
        }
        List<Part> parts = new ArrayList<>();
        for (JsonObject part : objects(json, where, "parts", ROW_PARTS)) {
            parts.add(Part.parse(where + ".parts[" + parts.size() + "]", part, known));
        }
        if (parts.isEmpty()) {
            throw new FormatException(where + ".parts", "a list of 1 to " + ROW_PARTS + " parts");
        }
        return new Rows(where, id, Json.location(json, where, "rows"), Json.integer(json, where, "x", 0),
                Json.integer(json, where, "y", 0), size(json, where, "width"), size(json, where, "height"), rowHeight,
                json.has("empty") ? Template.label(where + ".empty", json.get("empty"), outside) : null,
                condition(json, where, "when", outside), condition(json, where, "enabled", known), List.copyOf(parts));
    }

    private static Panel panel(JsonObject json) {
        if (!(json.get("panel") instanceof JsonObject panel)) {
            throw new FormatException("panel", json.has("panel") ? "expected an object" : "missing");
        }
        return new Panel(Json.anchor(panel, "panel", "center"), Json.integer(panel, "panel", "x", 0),
                Json.integer(panel, "panel", "y", 0), size(panel, "panel", "width"), size(panel, "panel", "height"),
                Json.oneOf(panel, "panel", "style", "framed", Set.of("framed", "flat", "none")));
    }

    private static boolean isInput(String where, JsonObject part) {
        return "input".equals(Json.optionalString(part, where, "type", null));
    }

    private static Input input(String where, JsonObject json, Predicate<String> known) {
        int max = Json.integer(json, where, "maxLength", 32);
        if (max < 1 || max > 256) {
            throw new FormatException(where + ".maxLength", "expected a number from 1 to 256");
        }
        return new Input(id(where, json), Json.integer(json, where, "x", 0), Json.integer(json, where, "y", 0),
                size(json, where, "width"), json.has("height") ? size(json, where, "height") : 20, max,
                Json.optionalString(json, where, "value", ""),
                json.has("hint") ? Template.label(where + ".hint", json.get("hint"), known) : null,
                condition(json, where, "when", known));
    }

    private static String id(String where, JsonObject json) {
        String id = Json.string(json, where, "id");
        if (!id.matches("[a-z][a-z0-9_]*")) {
            throw new FormatException(where + ".id", "lower case letters, digits and _, starting with a letter");
        }
        return id;
    }

    private static Button button(String where, JsonObject json, Predicate<String> known) {
        return new Button(where, Json.string(json, where, "id"), Json.integer(json, where, "x", 0),
                Json.integer(json, where, "y", 0), size(json, where, "width"),
                json.has("height") ? size(json, where, "height") : 20,
                Template.label(where + ".label", json.get("label"), known),
                json.has("tooltip") ? Template.label(where + ".tooltip", json.get("tooltip"), known) : null,
                json.has("icon") ? Json.location(json, where, "icon") : null,
                condition(json, where, "when", known), condition(json, where, "enabled", known),
                ActionCall.list(where + ".actions", json.get("actions"), known));
    }

    private static Condition condition(JsonObject json, String where, String key, Predicate<String> known) {
        return json.has(key) ? Condition.parse(Json.path(where, key), json.get(key), known) : Condition.ALWAYS;
    }

    private static int size(JsonObject json, String where, String key) {
        int value = Json.integer(json, where, key);
        if (value <= 0) {
            throw new FormatException(Json.path(where, key), "must be above zero");
        }
        return value;
    }

    private static List<JsonObject> objects(JsonObject json, String where, String key, int max) {
        if (!json.has(key)) {
            return List.of();
        }
        if (!(json.get(key) instanceof JsonArray list) || list.size() > max) {
            throw new FormatException(Json.path(where, key), "a list of at most " + max + " entries");
        }
        List<JsonObject> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof JsonObject object)) {
                throw new FormatException(Json.path(where, key) + "[" + i + "]", "expected an object");
            }
            out.add(object);
        }
        return out;
    }
}
