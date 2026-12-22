package fr.naylek.proscenium.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Arguments an action accepts, checked when the files are read: a mistake shows in the log at once, with its place in the
 * file, not when the button is clicked. Start from {@link #none()}.
 */
public final class ActionSpec {
    /** Type of an argument. */
    public enum Type {
        /** A string; it may hold variables such as {@code {health}} or {@code {input:name}}. */
        TEXT("a text"),
        /** A number. */
        NUMBER("a number"),
        /** True or false. */
        BOOLEAN("true or false");

        private final String expected;

        Type(String expected) {
            this.expected = expected;
        }

        private boolean accepts(JsonElement value) {
            return value instanceof JsonPrimitive p
                    && (this == TEXT ? p.isString() : this == NUMBER ? p.isNumber() : p.isBoolean());
        }
    }

    private record Argument(Type type, boolean required) {}

    private static final ActionSpec NONE = new ActionSpec(Map.of());

    private final Map<String, Argument> arguments;

    private ActionSpec(Map<String, Argument> arguments) {
        this.arguments = arguments;
    }

    /**
     * No argument at all.
     *
     * @return the empty list of arguments
     */
    public static ActionSpec none() {
        return NONE;
    }

    /**
     * Adds an argument the file must give.
     *
     * @param name name of the argument
     * @param type its type
     * @return a longer list of arguments
     */
    public ActionSpec required(String name, Type type) {
        return with(name, new Argument(type, true));
    }

    /**
     * Adds an argument the file may leave out.
     *
     * @param name name of the argument
     * @param type its type
     * @return a longer list of arguments
     */
    public ActionSpec optional(String name, Type type) {
        return with(name, new Argument(type, false));
    }

    private ActionSpec with(String name, Argument argument) {
        Map<String, Argument> more = new LinkedHashMap<>(arguments);
        if (name.equals("do") || more.put(name, argument) != null) {
            throw new IllegalArgumentException("Argument name already used: " + name);
        }
        return new ActionSpec(more);
    }

    void check(String where, JsonObject action) {
        for (String name : action.keySet()) {
            if (!name.equals("do") && !arguments.containsKey(name)) {
                throw new FormatException(Json.path(where, name), "unknown argument, expected " + arguments.keySet());
            }
        }
        arguments.forEach((name, argument) -> {
            if (!action.has(name)) {
                if (argument.required()) {
                    throw new FormatException(Json.path(where, name), "missing");
                }
            } else if (!argument.type().accepts(action.get(name))) {
                throw new FormatException(Json.path(where, name), "expected " + argument.type().expected);
            }
        });
    }
}
