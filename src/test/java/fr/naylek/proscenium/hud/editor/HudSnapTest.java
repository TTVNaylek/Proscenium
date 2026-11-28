package fr.naylek.proscenium.hud.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.naylek.proscenium.hud.Box;
import java.util.List;
import org.junit.jupiter.api.Test;

class HudSnapTest {
    private static Box snap(Box moving, Box... others) {
        return HudSnap.snap(moving, List.of(others), 640, 360, 4F);
    }

    @Test
    void sticksToTheScreenWithinTheDistance() {
        assertEquals(0F, snap(new Box(3, 100, 50, 10)).x());
        assertEquals(5F, snap(new Box(5, 100, 50, 10)).x());
        assertEquals(590F, snap(new Box(588, 100, 50, 10)).x());
        assertEquals(270F, snap(new Box(268, 100, 100, 10)).x());   // centre
        assertEquals(175F, snap(new Box(100, 173, 50, 10)).y());
    }

    @Test
    void sticksToOtherElements() {
        Box other = new Box(200, 50, 40, 20);
        assertEquals(200F, snap(new Box(202, 100, 10, 10), other).x());   // bord à bord, aligné
        assertEquals(240F, snap(new Box(238, 100, 10, 10), other).x());   // à la suite
        assertEquals(190F, snap(new Box(188, 100, 10, 10), other).x());   // juste avant
        assertEquals(215F, snap(new Box(213, 100, 10, 10), other).x());   // centres alignés
    }

    @Test
    void closestCandidateWins() {
        assertEquals(103F, snap(new Box(102, 100, 10, 10), new Box(99, 0, 30, 5), new Box(103, 20, 30, 5)).x());
    }

    @Test
    void axesAreIndependent() {
        Box result = snap(new Box(2, 101, 50, 10));
        assertEquals(new Box(0, 101, 50, 10), result);
    }
}
