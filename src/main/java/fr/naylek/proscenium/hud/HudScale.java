package fr.naylek.proscenium.hud;

/** Scales that keep pixel art crisp: a whole number of screen pixels for each pixel of the element. */
public final class HudScale {
    /** Screen height, in interface pixels, up to which enlarged elements keep their original size. */
    private static final double BASE_HEIGHT = 360;
    private static final double MAX_ENLARGEMENT = 1.75;

    private HudScale() {}

    /**
     * Enlargement of the elements that follow the screen size: the smaller the interface scale compared to the screen, the
     * more they grow.
     *
     * @param guiHeight screen height in interface pixels
     * @param guiScale  interface scale of the player
     * @return the crisp scale, at least 1
     */
    public static float base(int guiHeight, double guiScale) {
        return crisp((float) Math.max(1, Math.min(MAX_ENLARGEMENT, guiHeight / BASE_HEIGHT)), guiScale);
    }

    /**
     * Crisp scale closest to the wanted one.
     *
     * @param wanted   wanted scale
     * @param guiScale interface scale of the player
     * @return a scale giving a whole number of screen pixels, at least one
     */
    public static float crisp(float wanted, double guiScale) {
        return (float) (Math.max(1, Math.round(guiScale * wanted)) / guiScale);
    }
}
