package fr.naylek.proscenium.screen;

import net.minecraft.resources.ResourceLocation;

/** An open screen, as seen by an action. Its methods do nothing once another screen has taken its place. */
public interface ScreenHandle {
    /**
     * Identifier of the screen.
     *
     * @return namespace and file name, without {@code .json}
     */
    ResourceLocation id();

    /**
     * What the player typed in a text field.
     *
     * @param id identifier of the {@code input} part
     * @return the text, empty if there is no such field
     */
    String input(String id);

    /**
     * The selected row of a list.
     *
     * @param id identifier of the list in the file
     * @return the key of the row, empty if there is no such list or no row
     */
    String selected(String id);

    /**
     * Shows another screen; {@link #back} comes back to this one.
     *
     * @param screen identifier of the screen
     * @throws IllegalArgumentException if no valid file describes it
     */
    void open(ResourceLocation screen);

    /** Comes back to the previous screen, or closes this one if there is none. */
    void back();

    /** Closes the screen. */
    void close();
}
