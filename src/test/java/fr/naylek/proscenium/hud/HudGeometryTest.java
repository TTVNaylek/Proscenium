package fr.naylek.proscenium.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HudGeometryTest {
    private static Placement at(Anchor anchor, int x, int y) {
        return new Placement(anchor, x, y, 1F, "default", true);
    }

    private static Box box(Placement p, int w, int h, int screenW, int screenH, float s) {
        return HudGeometry.box(p, w, h, screenW, screenH, s);
    }

    private static float right(Box b) {
        return b.x() + b.width();
    }

    @Test
    void anchorsReproduceFixedLayouts() {
        assertEquals(new Box(227, 334, 186, 26), box(at(Anchor.BOTTOM, 0, 0), 186, 26, 640, 360, 1F));
        assertEquals(new Box(548, 8, 84, 63), box(at(Anchor.TOP_RIGHT, -8, 8), 84, 63, 640, 360, 1F));
        assertEquals(new Box(346, 176, 40, 17), box(at(Anchor.CENTER, 46, 4), 40, 17, 640, 360, 1F));
    }

    @Test
    void oddWidthUsesWholePixels() {
        assertEquals(227F, box(at(Anchor.BOTTOM, 0, 0), 186, 26, 641, 360, 1F).x());
    }

    @Test
    void rightEdgeStaysWhenWidthChanges() {
        assertEquals(630F, right(box(at(Anchor.TOP_RIGHT, -10, 0), 64, 11, 640, 360, 1F)));
        assertEquals(630F, right(box(at(Anchor.TOP_RIGHT, -10, 0), 244, 11, 640, 360, 1F)));
    }

    @Test
    void offScreenIsBroughtBack() {
        assertEquals(556F, box(at(Anchor.TOP_LEFT, 900, 0), 84, 63, 640, 360, 1F).x());
        assertEquals(0F, box(at(Anchor.TOP_LEFT, 0, 0), 900, 63, 640, 360, 1F).x());
        assertEquals(0F, box(at(Anchor.TOP_LEFT, -50, -50), 84, 63, 640, 360, 1F).y());
    }

    @Test
    void movedThenBoxGivesTheTargetBack() {
        int w = 84, h = 62;
        for (float s : new float[] {1F, 1.5F}) {
            for (Anchor anchor : Anchor.values()) {
                // une cible au coeur de chacune des neuf zones
                Box target = new Box(20 + anchor.fx() * 2 * 220, 10 + anchor.fy() * 2 * 120, w * s, h * s);
                Placement moved = HudGeometry.moved(at(Anchor.TOP_LEFT, 0, 0), target, w, h, 640, 360, s);
                assertEquals(anchor, moved.anchor());
                Box result = box(moved, w, h, 640, 360, s);
                assertEquals(target.x(), result.x(), s / 2, anchor + " x " + s);
                assertEquals(target.y(), result.y(), s / 2, anchor + " y " + s);
            }
        }
    }

    @Test
    void movedKeepsTheOtherSettings() {
        Placement p = new Placement(Anchor.TOP_LEFT, 0, 0, 1.5F, "slim", false);
        Placement moved = HudGeometry.moved(p, new Box(0, 0, 10, 10), 10, 10, 640, 360, 1F);
        assertEquals(p, moved);
    }

    @Test
    void scaleLandsOnWholePixels() {
        assertEquals(1F, HudScale.base(360, 2));
        assertEquals(1.5F, HudScale.base(540, 2));
        assertEquals(2F, HudScale.base(720, 2));   // 1.75 au plus, arrondi au pixel
        assertEquals(1.5F, HudScale.crisp(1.3F, 2));
        assertEquals(0.5F, HudScale.crisp(0.1F, 2));
    }
}
