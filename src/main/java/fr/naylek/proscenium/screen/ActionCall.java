package fr.naylek.proscenium.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Json;
import fr.naylek.proscenium.format.Template;
import fr.naylek.proscenium.hud.HudContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/** One entry of the {@code actions} of a button. */
record ActionCall(String where, String name, ScreenAction action, JsonObject json, Map<String, Template> texts) {
    private static final int MAX = 8;

    static List<ActionCall> list(String where, JsonElement json, Predicate<String> known) {
        if (!(json instanceof JsonArray array) || array.isEmpty() || array.size() > MAX) {
            throw new FormatException(where, "a list of 1 to " + MAX + " actions");
        }
        List<ActionCall> calls = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            String at = where + "[" + i + "]";
            if (!(array.get(i) instanceof JsonObject call)) {
                throw new FormatException(at, "expected an object");
            }
            calls.add(parse(at, call, known));
        }
        return List.copyOf(calls);
    }

    private static ActionCall parse(String where, JsonObject json, Predicate<String> known) {
        String name = Json.string(json, where, "do");
        ScreenActions.Entry entry = ScreenActions.get(name);
        if (entry == null) {
            throw new FormatException(Json.path(where, "do"), "unknown action " + name);
        }
        if (entry.spec() != null) {
            entry.spec().check(where, json);
        }
        if (name.equals("command") && json.get("command").getAsString().startsWith("/")) {
            throw new FormatException(Json.path(where, "command"), "write the command without its /");
        }
        if (name.equals("link") && !json.get("url").getAsString().startsWith("https://")) {
            throw new FormatException(Json.path(where, "url"), "only https:// addresses are allowed");
        }
        if (name.equals("open_screen")) {
            Json.location(json, where, "screen");
        }
        Map<String, Template> texts = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> argument : json.entrySet()) {
            if (!argument.getKey().equals("do") && argument.getValue() instanceof JsonPrimitive p && p.isString()) {
                texts.put(argument.getKey(), Template.parse(Json.path(where, argument.getKey()), p.getAsString(), known));
            }
        }
        return new ActionCall(where, name, entry.action(), json, texts);
    }

    /** The screen an {@code open_screen} leads to, or null. */
    ResourceLocation target() {
        return name.equals("open_screen") ? ResourceLocation.parse(json.get("screen").getAsString()) : null;
    }

    private JsonObject arguments(Function<String, Object> values) {
        JsonObject filled = json.deepCopy();
        texts.forEach((name, text) -> filled.addProperty(name, text.fill(values)));
        return filled;
    }

    /** Runs the actions in order, and stops at the first that fails. */
    static void run(List<ActionCall> calls, Function<String, Object> values, ScreenHandle screen, HudContext context,
            BiConsumer<ActionCall, RuntimeException> failed) {
        for (ActionCall call : calls) {
            try {
                call.action().run(new ActionContext(call.arguments(values), screen, context));
            } catch (RuntimeException e) {
                failed.accept(call, e);
                return;
            }
        }
    }
}
