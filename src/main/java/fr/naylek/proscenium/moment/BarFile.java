package fr.naylek.proscenium.moment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.MovingPart;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.Placement;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.BossEvent;

/** The content of one boss bar file. {@code placement} is null for a bar that stays in the column of the game. */
record BarFile(Component name, Match match, Placement placement, boolean enlarge, int width, int height, int shake,
        List<MovingPart> parts) {
    private static final Set<String> VARIABLES =
            Set.of("boss:name", "boss:progress", "boss:percent", "boss:trail", "boss:hit", "boss:color");
    private static final int VERSION = 1;
    private static final Set<Integer> NOTCHES = Set.of(0, 6, 10, 12, 20);

    /** Which bars a file dresses; an empty or null field accepts all of them. */
    record Match(Set<String> names, String color, Integer notches) {
        static final Match ALL = new Match(Set.of(), null, null);

        /** The most precise first: a name, then the number of fields. */
        static final Comparator<Match> PRECISION = Comparator.comparing((Match m) -> m.names.isEmpty())
                .thenComparing(m -> (m.color == null ? 1 : 0) + (m.notches == null ? 1 : 0));

        boolean fits(BossEvent event) {
            return (names.isEmpty() || names.contains(key(event.getName())))
                    && (color == null || color.equals(event.getColor().getName()))
                    && (notches == null || notches == count(event.getOverlay()));
        }
    }

    /**
     * @param text     content of the file
     * @param fallback name shown in the editor when the file gives none
     * @param known    which variables exist besides those of the bar
     * @throws FormatException if the file cannot be used
     */
    static BarFile parse(String text, String fallback, Names known) {
        JsonObject json = Json.root(text, VERSION);
        Placement placement = null;
        if (json.has("anchor")) {
            placement = Layout.placement(json, "top");
        } else {
            for (String field : List.of("x", "y", "scale", "visible", "enlarge")) {
                if (json.has(field)) {
                    throw new FormatException(field, "needs anchor: without it, the bar stays in the column of the game");
                }
            }
        }
        int shake = Json.integer(json, "", "shake", 0);
        if (shake < 0 || shake > 4) {
            throw new FormatException("shake", "expected a number from 0 to 4");
        }
        Names names = Names.of(name -> VARIABLES.contains(name) || known.test(name), known::item);
        return new BarFile(Json.name(json, fallback), match(json), placement, Json.bool(json, "", "enlarge", false),
                Layout.size(json, "width"), Layout.size(json, "height"), shake,
                Layout.parts(json, (where, part) -> MovingPart.parse(where, part, names)));
    }

    private static Match match(JsonObject json) {
        if (!json.has("match")) {
            return Match.ALL;
        }
        if (!(json.get("match") instanceof JsonObject match)) {
            throw new FormatException("match", "expected an object");
        }
        for (String key : match.keySet()) {
            // a misspelt field would silently dress every bar
            if (!Set.of("name", "color", "notches").contains(key)) {
                throw new FormatException("match." + key, "expected name, color or notches");
            }
        }
        String color = Json.optionalString(match, "match", "color", null);
        if (color != null && List.of(BossEvent.BossBarColor.values()).stream().noneMatch(c -> c.getName().equals(color))) {
            throw new FormatException("match.color", "unknown color " + color);
        }
        Integer notches = match.has("notches") ? Json.integer(match, "match", "notches") : null;
        if (notches != null && !NOTCHES.contains(notches)) {
            throw new FormatException("match.notches", "expected 0, 6, 10, 12 or 20");
        }
        return new Match(match.has("name") ? keys("match.name", match.get("name")) : Set.of(), color, notches);
    }

    /** A text or a list of texts. */
    static Set<String> keys(String field, JsonElement json) {
        Set<String> keys = new LinkedHashSet<>();
        for (JsonElement entry : json instanceof JsonArray list ? list.asList() : List.of(json)) {
            if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                throw new FormatException(field, "expected a text or a list of texts");
            }
            keys.add(entry.getAsString());
        }
        if (keys.isEmpty()) {
            throw new FormatException(field, "the list is empty");
        }
        return Set.copyOf(keys);
    }

    /** What a file compares: the first translation key of a text, or the text itself when it has none. */
    static String key(Component text) {
        String key = firstKey(text);
        return key != null ? key : text.getString();
    }

    private static String firstKey(Component text) {
        if (text.getContents() instanceof TranslatableContents translated) {
            return translated.getKey();
        }
        return text.getSiblings().stream().map(BarFile::firstKey).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static int count(BossEvent.BossBarOverlay overlay) {
        return switch (overlay) {
            case PROGRESS -> 0;
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
        };
    }
}
