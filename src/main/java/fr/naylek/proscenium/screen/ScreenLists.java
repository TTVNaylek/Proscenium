package fr.naylek.proscenium.screen;

import fr.naylek.proscenium.hud.HudContext;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Rows a mod gives to the {@code lists} of the screens described in JSON. Register them on the client while the mod is
 * constructed, so that they exist when the files are read.
 */
public final class ScreenLists {
    /** Type of a column, with the value it takes when a row gives none. */
    enum Type {
        NUMBER(() -> 0.0),
        TEXT(() -> ""),
        ITEM(() -> ItemStack.EMPTY);

        private final Supplier<Object> empty;

        Type(Supplier<Object> empty) {
            this.empty = empty;
        }

        Object empty() {
            return empty.get();
        }
    }

    /** What the rows of a list hold. Start from {@link ScreenLists#columns()}. */
    public static final class Columns {
        private final Map<String, Type> types;

        private Columns(Map<String, Type> types) {
            this.types = types;
        }

        /**
         * Adds a column of numbers.
         *
         * @param name lower case letters, digits and {@code _}, starting with a letter
         * @return a longer list of columns
         */
        public Columns number(String name) {
            return with(name, Type.NUMBER);
        }

        /**
         * Adds a column of texts.
         *
         * @param name lower case letters, digits and {@code _}, starting with a letter
         * @return a longer list of columns
         */
        public Columns text(String name) {
            return with(name, Type.TEXT);
        }

        /**
         * Adds a column of items.
         *
         * @param name lower case letters, digits and {@code _}, starting with a letter
         * @return a longer list of columns
         */
        public Columns item(String name) {
            return with(name, Type.ITEM);
        }

        private Columns with(String name, Type type) {
            if (!name.matches("[a-z][a-z0-9_]*") || name.equals(COUNT) || name.equals(KEY) || types.containsKey(name)) {
                throw new IllegalArgumentException("Column name not allowed or already used: " + name);
            }
            Map<String, Type> more = new LinkedHashMap<>(types);
            more.put(name, type);
            return new Columns(more);
        }

        /** The type of a column, or null. */
        Type type(String name) {
            return types.get(name);
        }

        /** Checks that a row only holds what was declared. */
        void check(Row row) {
            row.values.forEach((name, value) -> {
                Type expected = types.get(name);
                Type given = value instanceof Double ? Type.NUMBER : value instanceof String ? Type.TEXT : Type.ITEM;
                if (expected != given) {
                    throw new IllegalArgumentException("row " + row.key + ", column " + name + ": "
                            + (expected == null ? "not declared" : "declared as " + expected + ", given " + given));
                }
            });
        }
    }

    /** One row. Start from {@link ScreenLists#row}. */
    public static final class Row {
        private final String key;
        private final Map<String, Object> values = new HashMap<>();

        private Row(String key) {
            this.key = Objects.requireNonNull(key);
        }

        /**
         * Gives a number to a column.
         *
         * @param column a declared column
         * @param value  its value
         * @return this row
         */
        public Row set(String column, double value) {
            values.put(column, value);
            return this;
        }

        /**
         * Gives a text to a column.
         *
         * @param column a declared column
         * @param value  its value
         * @return this row
         */
        public Row set(String column, String value) {
            values.put(column, Objects.requireNonNull(value));
            return this;
        }

        /**
         * Gives an item to a column.
         *
         * @param column a declared column
         * @param value  its value, {@link ItemStack#EMPTY} for none
         * @return this row
         */
        public Row set(String column, ItemStack value) {
            values.put(column, Objects.requireNonNull(value));
            return this;
        }

        String key() {
            return key;
        }

        /** The value of a column, null when the row does not give it. */
        Object value(String column) {
            return values.get(column);
        }
    }

    record Entry(Columns columns, Function<HudContext, List<Row>> rows) {}

    /** Reserved names, next to the columns: how many rows, and the key of the selected one. */
    static final String COUNT = "count";
    static final String KEY = "key";

    private static final Map<ResourceLocation, Entry> ALL = new HashMap<>();

    private ScreenLists() {}

    /**
     * No column yet.
     *
     * @return the empty list of columns
     */
    public static Columns columns() {
        return new Columns(Map.of());
    }

    /**
     * An empty row.
     *
     * @param key identifies the row in its list; the selection follows it when the rows move
     * @return the row, to fill
     */
    public static Row row(String key) {
        return new Row(key);
    }

    /**
     * Declares a list. Its rows are asked for once per tick while a screen shows it, on the client thread.
     *
     * @param id      identifier of the list, in your namespace; files name it in {@code rows}
     * @param columns what the rows hold
     * @param rows    gives the rows, in the order to show; only the first 1000 are kept
     * @throws IllegalStateException if the identifier is already used
     */
    public static synchronized void register(ResourceLocation id, Columns columns, Function<HudContext, List<Row>> rows) {
        if (ALL.putIfAbsent(id, new Entry(columns, rows)) != null) {
            throw new IllegalStateException("Screen list already declared: " + id);
        }
    }

    /** The list, or null. */
    static synchronized Entry get(ResourceLocation id) {
        return ALL.get(id);
    }
}
