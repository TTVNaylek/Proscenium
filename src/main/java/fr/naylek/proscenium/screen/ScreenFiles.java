package fr.naylek.proscenium.screen;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.HudVariables;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * The screens found in {@code assets/<namespace>/proscenium/screens/} of mods and resource packs, and in
 * {@code config/proscenium/screens/} for modpacks. Used by the library itself; mods have nothing to call here.
 */
public final class ScreenFiles {
    static final String FOLDER = "proscenium/screens";
    static final String CONFIG_FOLDER = "screens";
    static final String WHAT = "Screen";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, ScreenModel> screens = Map.of();

    private ScreenFiles() {}

    /**
     * Reads every file again. A wrong file drops its own screen only, and the log says which field and why.
     *
     * @param resources resources of the game
     */
    public static void reload(ResourceManager resources) {
        Map<ResourceLocation, ScreenModel> found = new LinkedHashMap<>();
        JsonFiles.read(resources, FOLDER, CONFIG_FOLDER, WHAT,
                (id, text) -> found.put(id, ScreenModel.parse(text, id.getPath(), Names.of(HudVariables::exists, HudVariables::isItem))));
        found.forEach((id, model) -> {
            Stream.concat(model.buttons().stream().map(ScreenModel.Button::actions), model.choices().stream().map(ScreenModel.Choices::actions))
                    .flatMap(List::stream)
                    .filter(a -> a.target() != null && !found.containsKey(a.target()))
                    .forEach(a -> LOGGER.warn("Screen {}: {}.screen: there is no valid screen {}", id, a.where(), a.target()));
            if (model.key() != null && !ScreenKeys.has(id)) {
                LOGGER.warn("Screen {}: its key is not active. Keys are read when the game starts, from mods and from "
                        + "config/proscenium/screens, not from resource packs", id);
            }
        });
        screens = Map.copyOf(found);
        if (!found.isEmpty()) {
            LOGGER.info("{} screen(s) read from files", found.size());
        }
    }

    /**
     * Whether the modpack describes screens in its config folder.
     *
     * @return true if at least one of them is valid
     */
    public static boolean usedByModpack() {
        return screens.keySet().stream().anyMatch(id -> id.getNamespace().equals(JsonFiles.CONFIG_NAMESPACE));
    }

    static Set<ResourceLocation> ids() {
        return screens.keySet();
    }

    /** The screen, or null. */
    static ScreenModel get(ResourceLocation id) {
        return screens.get(id);
    }
}
