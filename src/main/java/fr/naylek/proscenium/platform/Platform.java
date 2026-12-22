package fr.naylek.proscenium.platform;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.ModListScreen;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * What the shared code asks of the mod loader. This is the NeoForge side; the Fabric build replaces this class with its
 * own. Used by the library itself.
 */
public final class Platform {
    private Platform() {}

    /**
     * Configuration folder of the game.
     *
     * @return the folder
     */
    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    /**
     * The {@code assets} folder of every installed mod, readable before the game has a resource manager.
     *
     * @return the folders that exist
     */
    public static List<Path> modAssets() {
        return ModList.get().getModFiles().stream().map(mod -> mod.getFile().findResource("assets"))
                .filter(Files::isDirectory).toList();
    }

    /**
     * A shortcut that works while playing, not in menus.
     *
     * @param name     name of the shortcut: a translation key
     * @param key      default key
     * @param category category in the controls menu
     * @return the shortcut, to be registered
     */
    public static KeyMapping gameKey(String name, InputConstants.Key key, String category) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, key, category);
    }

    /**
     * Name of an installed mod.
     *
     * @param modId identifier of the mod
     * @return its display name, empty if it is not installed
     */
    public static Optional<String> modName(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getDisplayName());
    }

    /**
     * Version of an installed mod.
     *
     * @param modId identifier of the mod
     * @return its version, or {@code "?"}
     */
    public static String modVersion(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getVersion().toString()).orElse("?");
    }

    /**
     * Loader and its version, shown at the bottom of the title screen.
     *
     * @return for instance {@code "NeoForge 21.1.0"}
     */
    public static String loader() {
        return "NeoForge " + modVersion("neoforge");
    }

    /**
     * Screen listing the installed mods.
     *
     * @param parent screen to go back to
     * @return the screen, empty if the loader has none
     */
    public static Optional<Screen> modList(Screen parent) {
        return Optional.of(new ModListScreen(parent));
    }

    /**
     * Whether the loader can show a list of mods, so that a button for it makes sense.
     *
     * @return true if {@link #modList} gives a screen
     */
    public static boolean hasModList() {
        return true;
    }
}
