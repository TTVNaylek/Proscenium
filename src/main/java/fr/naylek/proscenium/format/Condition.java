package fr.naylek.proscenium.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** A {@code when} object: when something is shown. */
@FunctionalInterface
public interface Condition {
    boolean test(Function<String, Object> values);

    Condition ALWAYS = values -> true;

    static Condition parse(String field, JsonElement json, Predicate<String> known) {
        if (!(json instanceof JsonObject object)) {
            throw new FormatException(field, "a condition is an object");
        }
        if (object.has("all")) {
            List<Condition> parts = list(field + ".all", object.get("all"), known);
            return values -> parts.stream().allMatch(c -> c.test(values));
        }
        if (object.has("any")) {
            List<Condition> parts = list(field + ".any", object.get("any"), known);
            return values -> parts.stream().anyMatch(c -> c.test(values));
        }
        if (object.has("not")) {
            Condition inner = parse(field + ".not", object.get("not"), known);
            return values -> !inner.test(values);
        }
        String name = Json.string(object, field, "var");
        if (!known.test(name)) {
            throw new FormatException(field + ".var", "unknown variable " + name);
        }
        List<Condition> tests = new ArrayList<>();
        if (object.has("is")) {
            tests.add(equal(field + ".is", name, object.get("is")));
        }
        if (object.has("below")) {
            Function<Function<String, Object>, Double> limit = Json.amount(field + ".below", object.get("below"), known);
            tests.add(values -> number(values.apply(name)) < limit.apply(values));
        }
        if (object.has("above")) {
            Function<Function<String, Object>, Double> limit = Json.amount(field + ".above", object.get("above"), known);
            tests.add(values -> number(values.apply(name)) > limit.apply(values));
        }
        if (tests.isEmpty()) {
            throw new FormatException(field, "needs is, below or above");
        }
        return values -> tests.stream().allMatch(c -> c.test(values));
    }

    private static List<Condition> list(String field, JsonElement json, Predicate<String> known) {
        if (!(json instanceof JsonArray array) || array.isEmpty()) {
            throw new FormatException(field, "a non empty list of conditions");
        }
        List<Condition> out = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            out.add(parse(field + "[" + i + "]", array.get(i), known));
        }
        return out;
    }

    /** A value, or a list meaning "one of". */
    private static Condition equal(String field, String name, JsonElement json) {
        List<JsonElement> wanted = new ArrayList<>();
        if (json instanceof JsonArray array) {
            array.forEach(wanted::add);
        } else {
            wanted.add(json);
        }
        if (wanted.isEmpty() || !wanted.stream().allMatch(e -> e instanceof JsonPrimitive)) {
            throw new FormatException(field, "a text, a number, or a list of them");
        }
        return values -> {
            Object value = plain(values.apply(name));
            return wanted.stream().map(JsonElement::getAsJsonPrimitive).anyMatch(w -> value instanceof Number n
                    ? w.isNumber() && w.getAsDouble() == n.doubleValue()
                    : w.getAsString().equals(String.valueOf(value)));
        };
    }

    /** An item is compared by its identifier, empty text when there is none. */
    private static Object plain(Object value) {
        return !(value instanceof ItemStack stack) ? value
                : stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** A text compared with below or above is never true. */
    private static double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : Double.NaN;
    }
}
