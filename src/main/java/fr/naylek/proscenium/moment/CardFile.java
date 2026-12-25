package fr.naylek.proscenium.moment;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.MovingPart;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.Placement;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** The content of one card file. */
record CardFile(Component name, Titles titles, int hold, Placement placement, boolean enlarge, int width, int height,
        List<MovingPart> parts, Component sampleTitle, Component sampleSubtitle) {
    private static final Set<String> VARIABLES = Set.of("card:title", "card:subtitle");
    private static final int VERSION = 1;
    private static final int LONGEST_HOLD = 1200;

    /** The titles of the game a card dresses: all of them, those of some keys, or none. */
    record Titles(boolean all, Set<String> keys) {
        boolean fits(Component title) {
            return all || keys.contains(BarFile.key(title));
        }

        /** A file that names its titles goes first. */
        boolean precise() {
            return !keys.isEmpty();
        }
    }

    /**
     * @param text     content of the file
     * @param fallback name shown in the editor when the file gives none
     * @param known    which variables exist besides those of the card
     * @throws FormatException if the file cannot be used
     */
    static CardFile parse(String text, String fallback, Names known) {
        JsonObject json = Json.root(text, VERSION);
        int hold = Json.integer(json, "", "hold", 60);
        if (hold < 1 || hold > LONGEST_HOLD) {
            throw new FormatException("hold", "expected a number from 1 to " + LONGEST_HOLD);
        }
        Component name = Json.name(json, fallback);
        Component title = name;
        Component subtitle = Component.empty();
        if (json.has("sample")) {
            if (!(json.get("sample") instanceof JsonObject sample)) {
                throw new FormatException("sample", "expected an object");
            }
            title = sample(sample, "title", name);
            subtitle = sample(sample, "subtitle", Component.empty());
        }
        Names names = Names.of(variable -> VARIABLES.contains(variable) || known.test(variable), known::item);
        return new CardFile(name, titles(json.get("titles")), hold, Layout.placement(json, "center"),
                Json.bool(json, "", "enlarge", false), Layout.size(json, "width"), Layout.size(json, "height"),
                Layout.parts(json, (where, part) -> MovingPart.parse(where, part, names)), title, subtitle);
    }

    private static Titles titles(JsonElement json) {
        if (json == null) {
            return new Titles(false, Set.of());
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            return new Titles(json.getAsBoolean(), Set.of());
        }
        return new Titles(false, BarFile.keys("titles", json));
    }

    private static Component sample(JsonObject json, String key, Component fallback) {
        if (json.get(key) instanceof JsonObject object) {
            return Component.translatable(Json.string(object, "sample." + key, "translate"));
        }
        String text = Json.optionalString(json, "sample", key, null);
        return text == null ? fallback : Component.literal(text);
    }

    CardQueue queue() {
        return new CardQueue(MovingPart.entrance(parts), hold, MovingPart.departure(parts));
    }
}
