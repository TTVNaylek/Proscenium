package fr.naylek.proscenium.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * One way of drawing an element, with its own size. The library moves and scales the drawing: a model works from
 * {@code 0, 0} in its own unscaled pixels. Ornaments may overflow the declared size.
 */
public interface HudModel {
    /**
     * Identifier stored in layout files.
     *
     * @return a name unique within the element
     */
    String id();

    /**
     * Name shown in the editor.
     *
     * @return the translated name
     */
    Component name();

    /**
     * Width of the drawing.
     *
     * @param context what is about to be drawn
     * @return the unscaled width
     */
    int width(HudContext context);

    /**
     * Height of the drawing.
     *
     * @param context what is about to be drawn
     * @return the unscaled height
     */
    int height(HudContext context);

    /**
     * Draws the element with its top left corner at {@code 0, 0}.
     *
     * @param graphics drawing surface, already moved and scaled
     * @param context  what to draw
     */
    void draw(GuiGraphics graphics, HudContext context);
}
