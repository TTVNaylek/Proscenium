package fr.naylek.proscenium.hud.custom;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Strict reading of the fields of a file: a wrong one rejects the element, with its name. */
final class Json {
    private Json() {}

    static String string(JsonObject object, String where, String key) {
        String value = optionalString(object, where, key, null);
        if (value == null) {
            throw new FormatException(path(where, key), "missing");
        }
        return value;
    }

    static String optionalString(JsonObject object, String where, String key, String fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isString()) {
            throw new FormatException(path(where, key), "expected a text");
        }
        return p.getAsString();
    }

    static int integer(JsonObject object, String where, String key) {
        if (!object.has(key)) {
            throw new FormatException(path(where, key), "missing");
        }
        return integer(object, where, key, 0);
    }

    static int integer(JsonObject object, String where, String key, int fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isNumber()) {
            throw new FormatException(path(where, key), "expected a number");
        }
        return p.getAsInt();
    }

    static boolean bool(JsonObject object, String where, String key, boolean fallback) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof JsonPrimitive p) || !p.isBoolean()) {
            throw new FormatException(path(where, key), "expected true or false");
        }
        return p.getAsBoolean();
    }

    /** {@code RRGGBB} or {@code AARRGGBB}, with or without {@code #}; returns ARGB. */
    static int color(JsonObject object, String where, String key, int fallback) {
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
    static Function<Function<String, Object>, Double> amount(String field, JsonElement value, Predicate<String> known) {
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

    static String oneOf(JsonObject object, String where, String key, String fallback, Set<String> allowed) {
        String value = optionalString(object, where, key, fallback);
        if (!allowed.contains(value)) {
            throw new FormatException(path(where, key), "expected one of " + allowed);
        }
        return value;
    }

    static String path(String where, String key) {
        return where.isEmpty() ? key : where + "." + key;
    }
}
