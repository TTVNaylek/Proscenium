package fr.naylek.proscenium.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import fr.naylek.proscenium.ConfigScreens;

/** The "Config" button of Proscenium in Mod Menu. Only loaded when Mod Menu is installed. */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ConfigScreens::open;
    }
}
