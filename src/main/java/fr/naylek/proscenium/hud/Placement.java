package fr.naylek.proscenium.hud;

/**
 * Where and how an element is shown.
 *
 * @param anchor  point of the screen the offset is measured from, matched to the same point of the element
 * @param x       horizontal offset, in pixels of the element (they grow with its size)
 * @param y       vertical offset, in pixels of the element
 * @param scale   size chosen by the player, 1 for the original size
 * @param model   identifier of the chosen {@link HudModel}
 * @param visible whether the element is shown
 */
public record Placement(Anchor anchor, int x, int y, float scale, String model, boolean visible) {
    /** Smallest size that can be chosen. */
    public static final float MIN_SCALE = 0.5F;
    /** Largest size that can be chosen. */
    public static final float MAX_SCALE = 2F;
}
