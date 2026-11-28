package fr.naylek.proscenium.hud;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;

/**
 * Layout files: <code>{"version": 1, "elements": {"mod:element": {"anchor": "top_left", "x": 0, "y": 0, "scale": 1,
 * "model": "id", "visible": true}}}</code>, every field optional.
 */
public final class HudStore {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int VERSION = 1;

    private HudStore() {}

    /**
     * Reads the text of a layout file. A field of the wrong type or value is ignored on its own.
     *
     * @param json text of the file
     * @return the fields of each element, by element identifier
     * @throws IllegalArgumentException if the text is not a layout of a known version
     */
    public static Map<String, PartialPlacement> parse(String json) {
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("not valid JSON", e);
        }
        if (!root.isJsonObject()) {
            throw new IllegalArgumentException("not a JSON object");
        }
        Double version = number(root.getAsJsonObject(), "version");
        if (version != null && version != VERSION) {
            throw new IllegalArgumentException("unknown layout version " + version);
        }
        Map<String, PartialPlacement> elements = new LinkedHashMap<>();
        if (root.getAsJsonObject().get("elements") instanceof JsonObject list) {
            for (Map.Entry<String, JsonElement> entry : list.entrySet()) {
                if (entry.getValue() instanceof JsonObject fields) {
                    elements.put(entry.getKey(), placement(fields));
                }
            }
        }
        return elements;
    }

    /**
     * Text of a layout file.
     *
     * @param elements fields of each element, by element identifier
     * @return the JSON text
     */
    public static String write(Map<String, PartialPlacement> elements) {
        JsonObject list = new JsonObject();
        elements.forEach((id, p) -> {
            JsonObject fields = new JsonObject();
            if (p.anchor() != null) {
                fields.addProperty("anchor", p.anchor().name().toLowerCase(Locale.ROOT));
            }
            if (p.x() != null) {
                fields.addProperty("x", p.x());
            }
            if (p.y() != null) {
                fields.addProperty("y", p.y());
            }
            if (p.scale() != null) {
                fields.addProperty("scale", p.scale());
            }
            if (p.model() != null) {
                fields.addProperty("model", p.model());
            }
            if (p.visible() != null) {
                fields.addProperty("visible", p.visible());
            }
            list.add(id, fields);
        });
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.add("elements", list);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n";
    }

    /**
     * Reads a layout file.
     *
     * @param file file to read
     * @return its content; empty if the file is missing or unreadable, in which case the log says why
     */
    public static Map<String, PartialPlacement> read(Path file) {
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }
        try {
            return parse(text(file));
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Ignoring HUD layout {}: {}", file, e.toString());
            return new LinkedHashMap<>();
        }
    }

    /**
     * Writes a layout file, creating its folders. An existing file that cannot be understood is first renamed to
     * {@code <name>.bak}.
     *
     * @param file     file to write
     * @param elements fields of each element, by element identifier
     * @throws IOException if the file cannot be written
     */
    public static void save(Path file, Map<String, PartialPlacement> elements) throws IOException {
        if (Files.isDirectory(file)) {
            throw new IOException(file + " is a folder");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        if (Files.exists(file)) {
            try {
                parse(text(file));
            } catch (IllegalArgumentException e) {
                Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.writeString(temporary, write(elements));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** An invalid byte is a broken file, not an access error: it must not throw here. */
    private static String text(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static PartialPlacement placement(JsonObject fields) {
        Double x = number(fields, "x");
        Double y = number(fields, "y");
        Double scale = number(fields, "scale");
        Boolean visible = fields.get("visible") instanceof JsonPrimitive p && p.isBoolean() ? p.getAsBoolean() : null;
        return new PartialPlacement(anchor(string(fields, "anchor")), x == null ? null : x.intValue(),
                y == null ? null : y.intValue(),
                scale == null ? null : (float) Math.max(Placement.MIN_SCALE, Math.min(Placement.MAX_SCALE, scale)),
                string(fields, "model"), visible);
    }

    private static Double number(JsonObject fields, String name) {
        return fields.get(name) instanceof JsonPrimitive p && p.isNumber() && Double.isFinite(p.getAsDouble())
                ? p.getAsDouble() : null;
    }

    private static String string(JsonObject fields, String name) {
        return fields.get(name) instanceof JsonPrimitive p && p.isString() ? p.getAsString() : null;
    }

    private static Anchor anchor(String name) {
        for (Anchor anchor : Anchor.values()) {
            if (anchor.name().equalsIgnoreCase(name)) {
                return anchor;
            }
        }
        return null;
    }
}
