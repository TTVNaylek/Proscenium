package fr.naylek.proscenium;

import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** What "Config" opens: the HUD editor in a world, the showcase otherwise. */
public final class ConfigScreens {
    private ConfigScreens() {}

    /** @return the screen, or the parent if the showcase cannot be read */
    public static Screen open(Screen parent) {
        return Minecraft.getInstance().player != null ? HudEditorScreen.create(parent, null)
                : ShowcaseScreen.create(parent).orElse(parent);
    }
}
