package fr.naylek.proscenium.speech;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.Motion;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.Anchor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The content of one bubble file. {@code frame} and {@code tail} may be null. */
record BubbleFile(int minWidth, Text text, Frame frame, Tail tail, List<Placed> parts, Map<String, Component> values,
        float speed, int hold, int distance, Motion enter, Motion leave) {
    /** Start of the variables of a bubble. */
    static final String PREFIX = "bubble:";

    private static final int VERSION = 1;
    private static final int PARTS = 16;
    private static final int WIDEST = 1000;
    private static final Set<String> BUILT_IN = Set.of("name", "page", "pages", "done");
    private static final Motion GROW = new Motion(0F, 0F, 0.55F, 0F, "", 0, 5);
    private static final Motion SHRINK = new Motion(0F, 0F, 0.75F, 0F, "", 0, 4);

    /** Where the speech stands: {@code x, y} from the top left corner, {@code right, bottom} from the other one. */
    record Text(int x, int y, int right, int bottom, int wrap, int lines, int lineHeight, int color, boolean shadow) {}

    /** A texture cut in nine: the corners stay as they are, the rest is repeated. */
    record Frame(ResourceLocation texture, int width, int height, int left, int top, int right, int bottom) {}

    /** The point turned towards the speaker, {@code overlap} pixels over the frame. */
    record Tail(ResourceLocation texture, int width, int height, int overlap) {}

    /** A part, counted from a point of the bubble. */
    record Placed(Anchor anchor, Part part) {}

    /**
     * @param json  content of the file
     * @param known which variables exist besides those of the bubble
     * @throws FormatException if the file cannot be used
     */
    static BubbleFile parse(String json, Names known) {
        JsonObject root = Json.root(json, VERSION);
        Map<String, Component> values = values(root);
        Names names = Names.of(name -> name.startsWith(PREFIX) && (BUILT_IN.contains(name.substring(PREFIX.length()))
                || values.containsKey(name.substring(PREFIX.length()))) || known.test(name), known::item);
        float speed = Json.decimal(root, "", "speed", 1.5F);
        if (!(speed >= 0F && speed <= 100F)) {
            throw new FormatException("speed", "expected a number from 0 to 100");
        }
        return new BubbleFile(between(root, "", "minWidth", 0, 0, WIDEST), text(object(root, "text", true)),
                frame(object(root, "frame", false)), tail(object(root, "tail", false)), parts(root, names), values, speed,
                between(root, "", "hold", 60, 0, 1200), between(root, "", "distance", 12, 2, 32),
                motion(root, "enter", GROW), motion(root, "leave", SHRINK));
    }

    private static Text text(JsonObject json) {
        return new Text(between(json, "text", "x", 6, 0, WIDEST), between(json, "text", "y", 6, 0, WIDEST),
                between(json, "text", "right", 6, 0, WIDEST), between(json, "text", "bottom", 6, 0, WIDEST),
                between(json, "text", "wrap", 180, 20, WIDEST), between(json, "text", "lines", 4, 1, 16),
                between(json, "text", "lineHeight", 11, 8, 32), Json.color(json, "text", "color", 0xFFFFFFFF),
                Json.bool(json, "text", "shadow", false));
    }

    private static Frame frame(JsonObject json) {
        if (json == null) {
            return null;
        }
        int border = between(json, "frame", "border", 0, 0, WIDEST);
        Frame frame = new Frame(Json.location(json, "frame", "texture"), size(json, "frame", "textureWidth"),
                size(json, "frame", "textureHeight"), between(json, "frame", "left", border, 0, WIDEST),
                between(json, "frame", "top", border, 0, WIDEST), between(json, "frame", "right", border, 0, WIDEST),
                between(json, "frame", "bottom", border, 0, WIDEST));
        if (frame.left() + frame.right() >= frame.width() || frame.top() + frame.bottom() >= frame.height()) {
            throw new FormatException("frame.border", "nothing of the texture is left between the borders");
        }
        return frame;
    }

    private static Tail tail(JsonObject json) {
        return json == null ? null : new Tail(Json.location(json, "tail", "texture"), size(json, "tail", "width"),
                size(json, "tail", "height"), between(json, "tail", "overlap", 0, 0, WIDEST));
    }

    private static List<Placed> parts(JsonObject root, Names names) {
        if (!root.has("parts")) {
            return List.of();
        }
        if (!(root.get("parts") instanceof JsonArray list) || list.size() > PARTS) {
            throw new FormatException("parts", "a list of at most " + PARTS + " parts");
        }
        List<Placed> parts = new ArrayList<>();
        for (JsonElement entry : list) {
            String where = "parts[" + parts.size() + "]";
            if (!(entry instanceof JsonObject part)) {
                throw new FormatException(where, "expected an object");
            }
            parts.add(new Placed(Json.anchor(part, where, "top_left"), Layout.hudPart(where, part, names)));
        }
        return List.copyOf(parts);
    }

    private static Map<String, Component> values(JsonObject root) {
        JsonObject json = object(root, "values", false);
        Map<String, Component> values = new LinkedHashMap<>();
        if (json != null) {
            for (String name : json.keySet()) {
                String where = "values." + name;
                if (!name.matches("[a-z][a-z0-9_]*") || BUILT_IN.contains(name)) {
                    throw new FormatException(where, BUILT_IN.contains(name) ? "already a variable of the bubble"
                            : "lower case letters, digits and _, starting with a letter");
                }
                values.put(name, json.get(name) instanceof JsonObject object
                        ? Component.translatable(Json.string(object, where, "translate"))
                        : Component.literal(Json.string(json, "values", name)));
            }
        }
        return Map.copyOf(values);
    }

    private static Motion motion(JsonObject root, String key, Motion fallback) {
        JsonObject json = object(root, key, false);
        if (json == null) {
            return fallback;
        }
        if (json.has("reveal")) {
            throw new FormatException(key + ".reveal", "not on a whole bubble");
        }
        return Motion.parse(key, json);
    }

    private static JsonObject object(JsonObject root, String key, boolean required) {
        if (!root.has(key) && !required) {
            return null;
        }
        if (!(root.get(key) instanceof JsonObject json)) {
            throw new FormatException(key, root.has(key) ? "expected an object" : "missing");
        }
        return json;
    }

    private static int size(JsonObject json, String where, String key) {
        Json.integer(json, where, key);
        return between(json, where, key, 0, 1, 4096);
    }

    private static int between(JsonObject json, String where, String key, int fallback, int min, int max) {
        int value = Json.integer(json, where, key, fallback);
        if (value < min || value > max) {
            throw new FormatException(Json.path(where, key), "expected a number from " + min + " to " + max);
        }
        return value;
    }

    /** A bubble with nothing to say yet. */
    Speech speech() {
        return new Speech(speed, hold, text.lines(), leave.end());
    }
}
