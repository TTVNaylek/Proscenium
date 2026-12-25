package fr.naylek.proscenium.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The title the game is showing. */
@Mixin(Gui.class)
public interface GuiAccessor {
    /**
     * Main text.
     *
     * @return the text, null if there is none
     */
    @Accessor("title")
    Component proscenium$title();

    /**
     * Second text.
     *
     * @return the text, null if there is none
     */
    @Accessor("subtitle")
    Component proscenium$subtitle();

    /**
     * Ticks before the title goes away.
     *
     * @return 0 when no title is shown
     */
    @Accessor("titleTime")
    int proscenium$titleTime();
}
