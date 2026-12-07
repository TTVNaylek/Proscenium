package fr.naylek.proscenium.platform;

import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;

/** What the shared code asks of the mod loader: the Fabric side. */
public final class Platform {
    private static final String MOD_MENU = "com.terraformersmc.modmenu.api.ModMenuApi";

    private Platform() {}

    /** Configuration folder of the game. */
    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    /** Display name of an installed mod. */
    public static Optional<String> modName(String modId) {
        return FabricLoader.getInstance().getModContainer(modId).map(mod -> mod.getMetadata().getName());
    }

    /** Version of an installed mod, or {@code "?"}. */
    public static String modVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    /** Loader and its version. */
    public static String loader() {
        return "Fabric " + modVersion("fabricloader");
    }

    /** The list of mods comes from Mod Menu, when it is installed. */
    public static boolean hasModList() {
        return FabricLoader.getInstance().isModLoaded("modmenu");
    }

    /** The screen of Mod Menu, asked by name so that the library runs without it. */
    public static Optional<Screen> modList(Screen parent) {
        if (!hasModList()) {
            return Optional.empty();
        }
        try {
            return Optional.of((Screen) Class.forName(MOD_MENU).getMethod("createModsScreen", Screen.class)
                    .invoke(null, parent));
        } catch (ReflectiveOperationException | ClassCastException e) {
            LoggerFactory.getLogger("proscenium").warn("Could not open the list of Mod Menu", e);
            return Optional.empty();
        }
    }
}
