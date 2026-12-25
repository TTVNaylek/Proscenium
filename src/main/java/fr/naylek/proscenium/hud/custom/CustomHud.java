package fr.naylek.proscenium.hud.custom;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.format.JsonFiles;
import fr.naylek.proscenium.format.Layout;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.HudVariables;
import fr.naylek.proscenium.moment.BossBars;
import fr.naylek.proscenium.moment.TitleCards;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * HUD elements described by JSON files, read from {@code assets/<namespace>/proscenium/hud/} in mods and resource packs
 * and from {@code config/proscenium/elements/} for modpacks. Reading resources again (F3+T) reads both.
 */
public final class CustomHud {
    /** Namespace of the elements of the config folder. */
    public static final String CONFIG_NAMESPACE = JsonFiles.CONFIG_NAMESPACE;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FOLDER = "proscenium/hud";

    private CustomHud() {}

    /**
     * Reads every element file, boss bars and title cards included, and hands the valid ones to the {@link Hud}. A wrong file drops its own element only, and
     * the log says which field and why.
     *
     * @param resources resources of the game
     */
    public static void reload(ResourceManager resources) {
        Map<ResourceLocation, HudElement> found = new LinkedHashMap<>();
        JsonFiles.read(resources, FOLDER, "elements", "HUD element", (id, text) -> {
            Definition definition = Definition.parse(text, id.getPath(), Names.of(HudVariables::exists, HudVariables::isItem));
            found.put(id, element(id, definition));
            Hud.replace(id, definition.replaces());
        });
        List<HudElement> all = new ArrayList<>(found.values());
        all.addAll(BossBars.reload(resources));
        all.addAll(TitleCards.reload(resources));
        Hud.replaceFileElements(all);
        if (!found.isEmpty()) {
            LOGGER.info("{} HUD element(s) read from files", found.size());
        }
    }

    private static HudElement element(ResourceLocation id, Definition definition) {
        HudModel model = new HudModel() {
            @Override
            public String id() {
                return Layout.MODEL;
            }

            @Override
            public Component name() {
                return Component.translatable("proscenium.hud.model.custom");
            }

            @Override
            public int width(HudContext context) {
                return definition.width();
            }

            @Override
            public int height(HudContext context) {
                return definition.height();
            }

            @Override
            public void draw(GuiGraphics graphics, HudContext context) {
                paint(graphics, definition, context);
            }
        };
        return new HudElement(id, definition.name(), definition.placement(), definition.enlarge(),
                context -> definition.when().test(values(context)), List.of(model));
    }

    private static Function<String, Object> values(HudContext context) {
        return name -> HudVariables.read(name, context);
    }

    private static void paint(GuiGraphics graphics, Definition definition, HudContext context) {
        Part.Frame frame = new Part.Frame(values(context),
                (net.minecraft.client.player.AbstractClientPlayer) context.player(), context.minecraft().font, context.sample());
        Part.paint(graphics, definition.parts(), frame, (index, draw) -> draw.run());
    }
}
