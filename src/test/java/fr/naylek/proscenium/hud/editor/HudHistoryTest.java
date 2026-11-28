package fr.naylek.proscenium.hud.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudHistoryTest {
    @Test
    void undoAndRedo() {
        HudHistory<String> history = new HudHistory<>("a");
        assertFalse(history.undo());
        history.push("b");
        history.push("c");
        assertTrue(history.undo());
        assertEquals("b", history.current());
        assertTrue(history.redo());
        assertEquals("c", history.current());
        assertFalse(history.redo());
    }

    @Test
    void newChangeForgetsRedo() {
        HudHistory<String> history = new HudHistory<>("a");
        history.push("b");
        history.undo();
        history.push("c");
        assertFalse(history.redo());
        history.undo();
        assertEquals("a", history.current());
    }

    @Test
    void identicalStateIsNotAStep() {
        HudHistory<String> history = new HudHistory<>("a");
        history.push("a");
        assertFalse(history.undo());
        assertFalse(history.dirty());
    }

    @Test
    void dirtyComparesWithTheSavedState() {
        HudHistory<String> history = new HudHistory<>("a");
        history.push("b");
        assertTrue(history.dirty());
        history.undo();
        assertFalse(history.dirty());
        history.redo();
        history.saved();
        assertFalse(history.dirty());
        history.undo();
        assertTrue(history.dirty());
    }

    @Test
    void keepsAHundredStates() {
        HudHistory<Integer> history = new HudHistory<>(0);
        for (int i = 1; i <= 150; i++) {
            history.push(i);
        }
        int steps = 0;
        while (history.undo()) {
            steps++;
        }
        assertEquals(99, steps);
        assertEquals(51, history.current());
    }
}
