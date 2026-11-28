package fr.naylek.proscenium.hud;

/** Point of the screen, and of the element, from which an offset is measured. */
public enum Anchor {
    /** Top left corner. */
    TOP_LEFT(0F, 0F),
    /** Middle of the top edge. */
    TOP(0.5F, 0F),
    /** Top right corner. */
    TOP_RIGHT(1F, 0F),
    /** Middle of the left edge. */
    LEFT(0F, 0.5F),
    /** Center of the screen. */
    CENTER(0.5F, 0.5F),
    /** Middle of the right edge. */
    RIGHT(1F, 0.5F),
    /** Bottom left corner. */
    BOTTOM_LEFT(0F, 1F),
    /** Middle of the bottom edge. */
    BOTTOM(0.5F, 1F),
    /** Bottom right corner. */
    BOTTOM_RIGHT(1F, 1F);

    private final float fx;
    private final float fy;

    Anchor(float fx, float fy) {
        this.fx = fx;
        this.fy = fy;
    }

    /**
     * Horizontal position of the anchor.
     *
     * @return 0 on the left, 0.5 in the middle, 1 on the right
     */
    public float fx() {
        return fx;
    }

    /**
     * Vertical position of the anchor.
     *
     * @return 0 at the top, 0.5 in the middle, 1 at the bottom
     */
    public float fy() {
        return fy;
    }
}
