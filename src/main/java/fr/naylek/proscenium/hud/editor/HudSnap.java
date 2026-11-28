package fr.naylek.proscenium.hud.editor;

import fr.naylek.proscenium.hud.Box;
import java.util.ArrayList;
import java.util.List;

/** Magnetism of a dragged element towards the screen and the other elements. */
public final class HudSnap {
    private HudSnap() {}

    /**
     * Moves a rectangle onto the closest guide, on each axis separately: edges and center of the screen, edges and centers of
     * the other rectangles.
     *
     * @param moving   rectangle being dragged
     * @param others   the other rectangles
     * @param screenW  screen width
     * @param screenH  screen height
     * @param distance furthest a guide can attract from
     * @return the attracted rectangle, with the same size
     */
    public static Box snap(Box moving, List<Box> others, int screenW, int screenH, float distance) {
        List<Float> across = guides(screenW);
        List<Float> down = guides(screenH);
        for (Box other : others) {
            add(across, other.x(), other.width());
            add(down, other.y(), other.height());
        }
        return new Box(moving.x() + shift(moving.x(), moving.width(), across, distance),
                moving.y() + shift(moving.y(), moving.height(), down, distance), moving.width(), moving.height());
    }

    private static List<Float> guides(int length) {
        List<Float> guides = new ArrayList<>();
        add(guides, 0F, length);
        return guides;
    }

    private static void add(List<Float> guides, float start, float length) {
        guides.add(start);
        guides.add(start + length / 2);
        guides.add(start + length);
    }

    /** Smallest move bringing the start, middle or end of a segment onto a guide, within the distance; 0 otherwise. */
    private static float shift(float start, float length, List<Float> guides, float distance) {
        float best = 0F;
        float closest = Float.MAX_VALUE;
        for (float guide : guides) {
            for (float point : new float[] {start, start + length / 2, start + length}) {
                float move = guide - point;
                if (Math.abs(move) <= distance && Math.abs(move) < closest) {
                    best = move;
                    closest = Math.abs(move);
                }
            }
        }
        return best;
    }
}
