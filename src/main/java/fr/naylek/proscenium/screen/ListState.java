package fr.naylek.proscenium.screen;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Rows, selection and scrolling of one list of an open screen. Kept when the window is resized. */
final class ListState {
    static final int MAX = 1000;

    private final ScreenLists.Columns columns;
    private final int height;
    private final int rowHeight;
    private List<ScreenLists.Row> rows = List.of();
    /** -1 without rows. */
    private int selected = -1;
    private double scroll;

    ListState(ScreenLists.Columns columns, int height, int rowHeight) {
        this.columns = columns;
        this.height = height;
        this.rowHeight = rowHeight;
    }

    /**
     * Takes the rows of this tick. The selection follows its key; if the row is gone, the one now in its place is selected.
     * When no row at all is left from before (another tab, another merchant), the list starts again from its top.
     *
     * @return whether no row is left from before
     * @throws IllegalArgumentException if a row breaks what was declared, or if a key is used twice; nothing is changed
     */
    boolean update(List<ScreenLists.Row> found) {
        List<ScreenLists.Row> kept = List.copyOf(found.size() > MAX ? found.subList(0, MAX) : found);
        String key = key();
        int same = -1;
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < kept.size(); i++) {
            ScreenLists.Row row = kept.get(i);
            columns.check(row);
            if (!keys.add(row.key())) {
                throw new IllegalArgumentException("two rows have the key " + row.key());
            }
            if (selected >= 0 && row.key().equals(key)) {
                same = i;
            }
        }
        boolean fresh = rows.stream().noneMatch(row -> keys.contains(row.key()));
        rows = kept;
        if (fresh) {
            selected = 0;
            scroll = 0;
        }
        selected = rows.isEmpty() ? -1 : same >= 0 ? same : Math.clamp(selected, 0, rows.size() - 1);
        scrollTo(scroll);
        return fresh;
    }

    List<ScreenLists.Row> rows() {
        return rows;
    }

    int selected() {
        return selected;
    }

    /** Key of the selected row, empty without rows. */
    String key() {
        return selected < 0 ? "" : rows.get(selected).key();
    }

    /** Selects a row and brings it into view; false if it was already selected. */
    boolean select(int index) {
        if (rows.isEmpty()) {
            return false;
        }
        int wanted = Math.clamp(index, 0, rows.size() - 1);
        boolean changed = wanted != selected;
        selected = wanted;
        double top = (double) wanted * rowHeight;
        scrollTo(Math.clamp(scroll, Math.min(top + rowHeight - height, top), top));
        return changed;
    }

    double scroll() {
        return scroll;
    }

    void scrollTo(double wanted) {
        scroll = Math.clamp(wanted, 0.0, maxScroll());
    }

    /** 0 when every row fits. */
    int maxScroll() {
        return Math.max(0, rows.size() * rowHeight - height);
    }

    /** The row under a height counted from the top of the list, or -1. */
    int at(double y) {
        int index = (int) Math.floor((y + scroll) / rowHeight);
        return y >= 0 && y < height && index < rows.size() ? index : -1;
    }

    /** What {@code list:<id>.<name>} reads: the selected row, or the values of an empty one. */
    Object value(String name) {
        return switch (name) {
            case ScreenLists.COUNT -> (double) rows.size();
            case ScreenLists.KEY -> key();
            default -> value(selected < 0 ? null : rows.get(selected), name);
        };
    }

    /** What {@code row:<name>} reads. */
    Object value(ScreenLists.Row row, String name) {
        Object value = row == null ? null : row.value(name);
        return value != null ? value : columns.type(name).empty();
    }
}
