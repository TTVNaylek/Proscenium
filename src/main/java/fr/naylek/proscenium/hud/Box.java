package fr.naylek.proscenium.hud;

/**
 * Rectangle of the screen, in interface pixels.
 *
 * @param x      left edge
 * @param y      top edge
 * @param width  width
 * @param height height
 */
public record Box(float x, float y, float width, float height) {}
