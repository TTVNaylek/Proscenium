package fr.naylek.proscenium;

import java.util.Optional;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;

/**
 * The short way to replace the vanilla title screen, identical on every loader: call {@link #use} once on the client with
 * the theme of your mod. The other menus of the game follow it when it has a {@code menus} object. Without any code, a
 * modpack sets {@code titleScreen} in {@code config/proscenium-client.toml}.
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

    /**
     * The theme shown instead of the vanilla title screen, set by {@link #use} or by the {@code titleScreen} setting.
     *
     * @return resource of the theme, empty when the title screen is left alone
     */
    public static Optional<ResourceLocation> theme() {
        return Optional.ofNullable(chosen());
    }

    static boolean used() {
        return chosen() != null;
    }

    /** The theme set by code, else the one of the {@code titleScreen} setting, else {@code null}. */
    private static ResourceLocation chosen() {
        return theme != null ? theme : ProsceniumConfig.titleScreen().orElse(null);
    }

    /** The screen replacing {@code opening}, empty to leave it. Another mod's own title screen (a subclass) is left. */
    static Optional<Screen> replacement(Screen opening) {
        if (opening == null || opening.getClass() != TitleScreen.class) {
            return Optional.empty();
        }
        // back at the title: if the showcase replaces it, it says so again when it opens
        ShowcaseScreen.forgetScene();
        ResourceLocation chosen = chosen();
        return chosen == null ? Optional.empty() : TitleTheme.load(chosen).map(ThemedTitleScreen::new);
    }
}
