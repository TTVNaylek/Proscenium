package fr.naylek.proscenium.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.platform.Platform;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * The shortcuts declared by screen files. The game reads the player's keys once, before any resource pack: the files of
 * the mods and of the config folder are therefore looked at when it starts. Used by the library itself.
 */
public final class ScreenKeys {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Map<ResourceLocation, KeyMapping> keys = Map.of();
    private static boolean read;

    private ScreenKeys() {}

    /**
     * The shortcuts, created at the first call.
     *
     * @return the shortcuts to register
     */
    public static synchronized Collection<KeyMapping> all() {
        if (!read) {
            read = true;
            Map<ResourceLocation, KeyMapping> found = new LinkedHashMap<>();
            BiConsumer<ResourceLocation, String> reader = (id, text) -> {
                try {
                    ScreenModel.Key key = ScreenModel.key(ScreenModel.root(text));
                    if (key != null) {
                        create(found, id, key);
                    }
                } catch (FormatException e) {
                    // reported when the whole file is read, a moment later
                }
            };
            JsonFiles.mods(ScreenFiles.FOLDER, ScreenFiles.WHAT, reader);
            JsonFiles.config(ScreenFiles.CONFIG_FOLDER, ScreenFiles.WHAT, reader);
            keys = found;
        }
        return List.copyOf(keys.values());
    }

    private static void create(Map<ResourceLocation, KeyMapping> found, ResourceLocation id, ScreenModel.Key key) {
        String name = key.label() != null ? key.label()
                : "key.proscenium.screen." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        if (found.values().stream().anyMatch(k -> k.getName().equals(name))) {
            LOGGER.error("Screen {}: key.label: another screen already uses {}", id, name);
            return;
        }
        InputConstants.Key button;
        try {
            button = InputConstants.getKey(key.defaultKey());
        } catch (IllegalArgumentException e) {
            LOGGER.error("Screen {}: key.default: unknown key {}, left unbound", id, key.defaultKey());
            button = InputConstants.UNKNOWN;
        }
        found.put(id, Platform.gameKey(name, button, "key.categories.proscenium"));
    }

    static synchronized boolean has(ResourceLocation id) {
        return keys.containsKey(id);
    }

    /** Opens the screen whose key was pressed; called at the end of each client tick. */
    public static void tick() {
        Map<ResourceLocation, KeyMapping> all;
        synchronized (ScreenKeys.class) {
            all = keys;
        }
        Minecraft minecraft = Minecraft.getInstance();
        all.forEach((id, key) -> {
            while (key.consumeClick()) {
                if (minecraft.player != null && minecraft.screen == null) {
                    CustomScreen.show(id);
                }
            }
        });
    }
}
