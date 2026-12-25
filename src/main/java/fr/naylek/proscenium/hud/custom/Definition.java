package fr.naylek.proscenium.hud.custom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.format.Condition;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.VanillaParts;
import fr.naylek.proscenium.hud.Placement;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** The content of one element file. */
record Definition(Component name, Placement placement, boolean enlarge, int width, int height, Condition when,
        List<Part> parts, Set<String> replaces) {
    private static final int VERSION = 1;

    /**
     * @param text     content of the file
     * @param fallback name shown when the file gives none
     * @param known    which variables exist
     * @throws FormatException if the file cannot be used
     */
    static Definition parse(String text, String fallback, Names known) {
        JsonObject json = Json.root(text, VERSION);
        Placement placement = Layout.placement(json, "top_left");
        int width = Layout.size(json, "width");
        int height = Layout.size(json, "height");
        List<Part> parts = Layout.parts(json, (where, part) -> Layout.hudPart(where, part, known));
        Condition when = json.has("when") ? Condition.parse("when", json.get("when"), known) : Condition.ALWAYS;
        return new Definition(Json.name(json, fallback), placement, Json.bool(json, "", "enlarge", false), width, height, when,
                parts, replaces(json));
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
}
