package fr.naylek.proscenium.format;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A text with variables: {@code {name}}, {@code {name:2}} for decimals, {@code {{} for a brace. */
public final class Template {
    /** A literal, or a variable when {@code name} is set. */
    private record Piece(String literal, String name, int decimals) {}

    private final List<Piece> pieces;

    private Template(List<Piece> pieces) {
        this.pieces = pieces;
    }

    /**
     * @param field  name of the field, for the error message
     * @param source the text
     * @param known  which variables exist
     */
    public static Template parse(String field, String source, Predicate<String> known) {
        List<Piece> pieces = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{' && i + 1 < source.length() && source.charAt(i + 1) == '{') {
                literal.append('{');
                i++;
            } else if (c == '}' && i + 1 < source.length() && source.charAt(i + 1) == '}') {
                literal.append('}');
                i++;
            } else if (c == '{') {
                int end = source.indexOf('}', i);
                if (end < 0) {
                    throw new FormatException(field, "a { is never closed (write {{ for a brace)");
                }
                if (!literal.isEmpty()) {
                    pieces.add(new Piece(literal.toString(), null, 0));
                    literal.setLength(0);
                }
                pieces.add(variable(field, source.substring(i + 1, end), known));
                i = end;
            } else {
                literal.append(c);
            }
        }
        if (!literal.isEmpty()) {
            pieces.add(new Piece(literal.toString(), null, 0));
        }
        return new Template(pieces);
    }

    /** The last colon separates the decimals, if digits follow it: {@code modid:name} stays a name. */
    private static Piece variable(String field, String inside, Predicate<String> known) {
        String name = inside;
        int decimals = 0;
        int colon = inside.lastIndexOf(':');
        if (colon > 0 && colon == inside.length() - 2 && Character.isDigit(inside.charAt(colon + 1))) {
            name = inside.substring(0, colon);
            decimals = inside.charAt(colon + 1) - '0';
        }
        if (!known.test(name)) {
            throw new FormatException(field, "unknown variable {" + name + "}");
        }
        return new Piece(null, name, decimals);
    }

    /** A text of a file: a string with variables, or {@code {"translate": key}}. */
    public static Function<Function<String, Object>, String> label(String field, JsonElement json, Predicate<String> known) {
        if (json instanceof JsonObject object) {
            return translated(Json.string(object, field, "translate"), known);
        }
        if (json instanceof JsonPrimitive text && text.isString()) {
            return parse(field, text.getAsString(), known)::fill;
        }
        throw new FormatException(field, json == null ? "missing" : "expected a text or {\"translate\": key}");
    }

    /** The translation may hold variables; a wrong one shows the translation as it is. */
    static Function<Function<String, Object>, String> translated(String key, Predicate<String> known) {
        return values -> {
            String raw = Component.translatable(key).getString();
            try {
                return parse(key, raw, known).fill(values);
            } catch (FormatException e) {
                return raw;
            }
        };
    }

    public String fill(Function<String, Object> values) {
        StringBuilder out = new StringBuilder();
        for (Piece piece : pieces) {
            if (piece.name() == null) {
                out.append(piece.literal());
            } else {
                out.append(format(values.apply(piece.name()), piece.decimals()));
            }
        }
        return out.toString();
    }

    private static String format(Object value, int decimals) {
        if (value instanceof Number number) {
            double d = number.doubleValue();
            // sans décimales, la valeur est arrondie vers le bas : la position suit celle des blocs
            return decimals == 0 ? Long.toString((long) Math.floor(d))
                    : String.format(Locale.ROOT, "%." + decimals + "f", d);
        }
        return value instanceof ItemStack stack ? itemName(stack) : String.valueOf(value);
    }

    /** Name of an item, empty text when there is none. */
    static String itemName(ItemStack stack) {
        return stack.isEmpty() ? "" : stack.getHoverName().getString();
    }
}
