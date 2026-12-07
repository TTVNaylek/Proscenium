package fr.naylek.proscenium;

import java.util.Optional;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;

/**
 * The short way to replace the vanilla title screen, identical on every loader: call {@link #use} once on the client with
 * the theme of your mod.
 */
public final class TitleScreens {
    private static ResourceLocation theme;

    private TitleScreens() {}

    /**
     * Shows this theme instead of the vanilla title screen. A theme that cannot be read leaves the vanilla screen, and
     * the log says why. The last call wins.
     *
     * @param location resource of the theme, for instance {@code mymod:ui/title.json}
     */
    public static void use(ResourceLocation location) {
        theme = location;
    }

    static boolean used() {
        return theme != null;
    }

    /** The screen replacing {@code opening}, empty to leave it. Another mod's own title screen (a subclass) is left. */
    static Optional<Screen> replacement(Screen opening) {
        if (theme == null || opening == null || opening.getClass() != TitleScreen.class) {
            return Optional.empty();
        }
        return TitleTheme.load(theme).map(ThemedTitleScreen::new);
    }
}
