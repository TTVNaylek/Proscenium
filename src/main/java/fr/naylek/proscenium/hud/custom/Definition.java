package fr.naylek.proscenium.hud.custom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import fr.naylek.proscenium.hud.Anchor;
import fr.naylek.proscenium.hud.VanillaParts;
import fr.naylek.proscenium.hud.Placement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/** The content of one element file. */
record Definition(Component name, Placement placement, boolean enlarge, int width, int height, Condition when,
        List<Part> parts, Set<String> replaces) {
    static final String MODEL = "custom";
    private static final int VERSION = 1;
    private static final int PARTS = 64;

    /**
     * @param text     content of the file
     * @param fallback name shown when the file gives none
     * @param known    which variables exist
     * @throws FormatException if the file cannot be used
     */
    static Definition parse(String text, String fallback, Predicate<String> known) {
        JsonElement root;
        try {
            root = JsonParser.parseString(text);
        } catch (JsonParseException e) {
            throw new FormatException("file", "not valid JSON");
        }
        if (!(root instanceof JsonObject json)) {
            throw new FormatException("file", "not a JSON object");
        }
        if (Json.integer(json, "", "version") != VERSION) {
            throw new FormatException("version", "this library reads version " + VERSION);
        }
        Anchor anchor;
        String anchorName = Json.optionalString(json, "", "anchor", "top_left");
        try {
            anchor = Anchor.valueOf(anchorName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new FormatException("anchor", "unknown anchor " + anchorName);
        }
        float scale = 1F;
        if (json.has("scale")) {
            JsonElement value = json.get("scale");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                throw new FormatException("scale", "expected a number");
            }
            scale = Math.clamp(value.getAsFloat(), Placement.MIN_SCALE, Placement.MAX_SCALE);
        }
        Placement placement = new Placement(anchor, Json.integer(json, "", "x", 0), Json.integer(json, "", "y", 0), scale,
                MODEL, Json.bool(json, "", "visible", true));
        int width = Json.integer(json, "", "width");
        int height = Json.integer(json, "", "height");
        if (width <= 0 || height <= 0) {
            throw new FormatException(width <= 0 ? "width" : "height", "must be above zero");
        }
        if (!(json.get("parts") instanceof JsonArray list) || list.isEmpty() || list.size() > PARTS) {
            throw new FormatException("parts", "a list of 1 to " + PARTS + " parts");
        }
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof JsonObject part)) {
                throw new FormatException("parts[" + i + "]", "expected an object");
            }
            parts.add(Part.parse("parts[" + i + "]", part, known));
        }
        Condition when = json.has("when") ? Condition.parse("when", json.get("when"), known) : Condition.ALWAYS;
        return new Definition(name(json, fallback), placement, Json.bool(json, "", "enlarge", false), width, height, when,
                List.copyOf(parts), replaces(json));
    }

    /** Parts of the vanilla HUD the element stands in for. */
    private static Set<String> replaces(JsonObject json) {
        if (!json.has("replaces")) {
            return Set.of();
        }
        if (!(json.get("replaces") instanceof JsonArray list)) {
            throw new FormatException("replaces", "expected a list");
        }
        Set<String> names = new LinkedHashSet<>();
        for (JsonElement entry : list) {
            String name = entry.isJsonPrimitive() ? entry.getAsString() : "";
            if (!VanillaParts.NAMES.contains(name)) {
                throw new FormatException("replaces", "unknown part " + entry + ", expected one of "
                        + VanillaParts.NAMES.stream().sorted().toList());
            }
            names.add(name);
        }
        return Set.copyOf(names);
    }

    private static Component name(JsonObject json, String fallback) {
        JsonElement name = json.get("name");
        if (name instanceof JsonObject object) {
            return Component.translatable(Json.string(object, "name", "translate"));
        }
        return Component.literal(Json.optionalString(json, "", "name", fallback));
    }
}
