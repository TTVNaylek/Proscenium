package fr.naylek.proscenium.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.hud.Placement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/** The fields shared by the files that describe something of the HUD: its place, its size and its parts. */
public final class Layout {
    /** Name of the only model of an element described by a file. */
    public static final String MODEL = "custom";
    private static final int PARTS = 64;

    private Layout() {}

    /** {@code anchor}, {@code x}, {@code y}, {@code scale} and {@code visible}. */
    public static Placement placement(JsonObject json, String anchor) {
        float scale = Math.clamp(Json.decimal(json, "", "scale", 1F), Placement.MIN_SCALE, Placement.MAX_SCALE);
        return new Placement(Json.anchor(json, "", anchor), Json.integer(json, "", "x", 0), Json.integer(json, "", "y", 0), scale,
                MODEL, Json.bool(json, "", "visible", true));
    }

    /** {@code width} or {@code height}. */
    public static int size(JsonObject json, String key) {
        int size = Json.integer(json, "", key);
        if (size <= 0) {
            throw new FormatException(key, "must be above zero");
        }
        return size;
    }

    /**
     * {@code parts}.
     *
     * @param reader reads one part, given its path
     */
    public static <T> List<T> parts(JsonObject json, BiFunction<String, JsonObject, T> reader) {
        if (!(json.get("parts") instanceof JsonArray list) || list.isEmpty() || list.size() > PARTS) {
            throw new FormatException("parts", "a list of 1 to " + PARTS + " parts");
        }
        List<T> parts = new ArrayList<>();
        for (JsonElement entry : list) {
            String where = "parts[" + parts.size() + "]";
            if (!(entry instanceof JsonObject part)) {
                throw new FormatException(where, "expected an object");
            }
            parts.add(reader.apply(where, part));
        }
        return List.copyOf(parts);
    }

    /** A part of the HUD, which has no pointer: {@code tooltip} is refused. */
    public static Part hudPart(String where, JsonObject json, Names known) {
        Part part = Part.parse(where, json, known);
        if (part.hover() != null) {
            throw new FormatException(where + ".tooltip", "only in custom screens: the HUD has no pointer");
        }
        return part;
    }
}
