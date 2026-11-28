package fr.naylek.proscenium.hud;

/**
 * Turns a placement into a rectangle of the screen and back. The scale {@code s} is the final one, chosen by the caller:
 * {@link Placement#scale()} is ignored here.
 */
public final class HudGeometry {
    private HudGeometry() {}

    /**
     * Rectangle covered by an element, brought back inside the screen if needed.
     *
     * @param p       placement of the element
     * @param width   unscaled width of the element
     * @param height  unscaled height of the element
     * @param screenW screen width in interface pixels
     * @param screenH screen height in interface pixels
     * @param s       final scale
     * @return the rectangle on screen
     */
    public static Box box(Placement p, int width, int height, int screenW, int screenH, float s) {
        float w = width * s;
        float h = height * s;
        float left = start(screenW, p.anchor().fx()) + (p.x() - start(width, p.anchor().fx())) * s;
        float top = start(screenH, p.anchor().fy()) + (p.y() - start(height, p.anchor().fy())) * s;
        return new Box(inside(left, screenW - w), inside(top, screenH - h), w, h);
    }

    /**
     * Placement that puts an element on a target rectangle, tied to the anchor of the screen third holding its center.
     *
     * @param p       current placement; size, model and visibility are kept
     * @param target  wanted rectangle on screen
     * @param width   unscaled width of the element
     * @param height  unscaled height of the element
     * @param screenW screen width in interface pixels
     * @param screenH screen height in interface pixels
     * @param s       final scale
     * @return the new placement
     */
    public static Placement moved(Placement p, Box target, int width, int height, int screenW, int screenH, float s) {
        int column = third(target.x() + target.width() / 2, screenW);
        int row = third(target.y() + target.height() / 2, screenH);
        Anchor anchor = Anchor.values()[row * 3 + column];
        int x = Math.round((target.x() - start(screenW, anchor.fx())) / s) + start(width, anchor.fx());
        int y = Math.round((target.y() - start(screenH, anchor.fy())) / s) + start(height, anchor.fy());
        return new Placement(anchor, x, y, p.scale(), p.model(), p.visible());
    }

    /** Position of an anchor along a length, in whole pixels. */
    private static int start(int length, float fraction) {
        return (int) Math.floor(length * fraction);
    }

    private static float inside(float value, float max) {
        return Math.max(0F, Math.min(value, max));
    }

    private static int third(float center, int length) {
        return Math.max(0, Math.min(2, (int) (center * 3 / length)));
    }
}
