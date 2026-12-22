package fr.naylek.proscenium.format;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import fr.naylek.proscenium.hud.Anchor;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Strict reading of the fields of a file: a wrong one rejects the element, with its name. */
public final class Json {
    private Json() {}

    public static String string(JsonObject object, String where, String key) {
        String value = optionalString(object, where, key, null);
        if (value == null) {
            throw new FormatException(path(where, key), "missing");
        }
        return value;
    }

    public static String optionalString(JsonObject object, String where, String key, String fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isString()) {
            throw new FormatException(path(where, key), "expected a text");
        }
        return p.getAsString();
    }

    /** The content of a file whose {@code version} is the one this library reads. */
    public static JsonObject root(String text, int version) {
        JsonElement root;
        try {
            root = JsonParser.parseString(text);
        } catch (JsonParseException e) {
            throw new FormatException("file", "not valid JSON");
        }
        if (!(root instanceof JsonObject json)) {
            throw new FormatException("file", "not a JSON object");
        }
        if (integer(json, "", "version") != version) {
            throw new FormatException("version", "this library reads version " + version);
        }
        return json;
    }

    /** {@code name}: a text, or {@code {"translate": key}}. */
    public static Component name(JsonObject json, String fallback) {
        if (json.get("name") instanceof JsonObject object) {
            return Component.translatable(string(object, "name", "translate"));
        }
        return Component.literal(optionalString(json, "", "name", fallback));
    }

    /** {@code anchor}, a point of the screen. */
    public static Anchor anchor(JsonObject json, String where, String fallback) {
        String name = optionalString(json, where, "anchor", fallback);
        try {
            return Anchor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new FormatException(path(where, "anchor"), "unknown anchor " + name);
        }
    }

    public static int integer(JsonObject object, String where, String key) {
        if (!object.has(key)) {
            throw new FormatException(path(where, key), "missing");
        }
        return integer(object, where, key, 0);
    }

    public static int integer(JsonObject object, String where, String key, int fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isNumber()) {
            throw new FormatException(path(where, key), "expected a number");
        }
        return p.getAsInt();
    }

    public static float decimal(JsonObject object, String where, String key, float fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isNumber()) {
            throw new FormatException(path(where, key), "expected a number");
        }
        return p.getAsFloat();
    }

    public static boolean bool(JsonObject object, String where, String key, boolean fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isBoolean()) {
            throw new FormatException(path(where, key), "expected true or false");
        }
        return p.getAsBoolean();
    }

    /** A namespaced identifier. */
    public static ResourceLocation location(JsonObject object, String where, String key) {
        ResourceLocation id = ResourceLocation.tryParse(string(object, where, key));
        if (id == null) {
            throw new FormatException(path(where, key), "expected namespace:path in lower case");
        }
        return id;
    }

    /** {@code RRGGBB} or {@code AARRGGBB}, with or without {@code #}; returns ARGB. */
    public static int color(JsonObject object, String where, String key, int fallback) {
        String text = optionalString(object, where, key, null);
        if (text == null) {
            return fallback;
        }
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (!hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            throw new FormatException(path(where, key), "expected a color such as D0453A");
        }
        int value = (int) Long.parseLong(hex, 16);
        return hex.length() == 6 ? 0xFF000000 | value : value;
    }

    /** A number, or the name of a variable. */
    public static Function<Function<String, Object>, Double> amount(String field, JsonElement value, Predicate<String> known) {
        if (value instanceof JsonPrimitive p && p.isNumber()) {
            double number = p.getAsDouble();
            return values -> number;
        }
        if (value instanceof JsonPrimitive p && p.isString() && known.test(p.getAsString())) {
            String name = p.getAsString();
            return values -> values.apply(name) instanceof Number n ? n.doubleValue() : 0.0;
        }
        throw new FormatException(field, value == null ? "missing" : "expected a number or a variable, got " + value);
    }

    public static String oneOf(JsonObject object, String where, String key, String fallback, Set<String> allowed) {
        String value = optionalString(object, where, key, fallback);
        if (!allowed.contains(value)) {
            throw new FormatException(path(where, key), "expected one of " + allowed);
        }
        return value;
    }

    public static String path(String where, String key) {
        return where.isEmpty() ? key : where + "." + key;
    }
}
