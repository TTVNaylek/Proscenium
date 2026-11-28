package fr.naylek.proscenium.hud.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * Undo and redo over immutable states.
 *
 * @param <T> type of a state, compared with {@code equals}
 */
public final class HudHistory<T> {
    private static final int LIMIT = 100;

    private final List<T> states = new ArrayList<>();
    private int index;
    private T saved;

    /**
     * Starts from a saved state.
     *
     * @param initial first state
     */
    public HudHistory(T initial) {
        states.add(initial);
        saved = initial;
    }

    /**
     * State being edited.
     *
     * @return the current state
     */
    public T current() {
        return states.get(index);
    }

    /**
     * Adds a state after the current one, forgetting what could be redone. A state equal to the current one is ignored; at
     * most a hundred states are kept.
     *
     * @param state new state
     */
    public void push(T state) {
        if (state.equals(current())) {
            return;
        }
        states.subList(index + 1, states.size()).clear();
        states.add(state);
        if (states.size() > LIMIT) {
            states.remove(0);
        }
        index = states.size() - 1;
    }

    /**
     * Whether there is an earlier state.
     *
     * @return true if {@link #undo} would change the state
     */
    public boolean canUndo() {
        return index > 0;
    }

    /**
     * Whether there is an undone state.
     *
     * @return true if {@link #redo} would change the state
     */
    public boolean canRedo() {
        return index < states.size() - 1;
    }

    /**
     * Goes back one state.
     *
     * @return false if there was nothing to undo
     */
    public boolean undo() {
        if (!canUndo()) {
            return false;
        }
        index--;
        return true;
    }

    /**
     * Goes forward one state.
     *
     * @return false if there was nothing to redo
     */
    public boolean redo() {
        if (!canRedo()) {
            return false;
        }
        index++;
        return true;
    }

    /**
     * Whether the current state differs from the saved one.
     *
     * @return true if there is something to save
     */
    public boolean dirty() {
        return !current().equals(saved);
    }

    /** Remembers the current state as saved. */
    public void saved() {
        saved = current();
    }
}
