package fr.naylek.proscenium.hud.custom;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.platform.Platform;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.HudVariables;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * HUD elements described by JSON files, read from {@code assets/<namespace>/proscenium/hud/} in mods and resource packs
 * and from {@code config/proscenium/elements/} for modpacks. Reading resources again (F3+T) reads both.
 */
public final class CustomHud {
    /** Namespace of the elements of the config folder. */
    public static final String CONFIG_NAMESPACE = "custom";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FOLDER = "proscenium/hud";

    private CustomHud() {}

    /**
     * Reads every element file and hands the valid ones to the {@link Hud}. A wrong file drops its own element only, and
     * the log says which field and why.
     *
     * @param resources resources of the game
     */
    public static void reload(ResourceManager resources) {
        Map<ResourceLocation, HudElement> found = new LinkedHashMap<>();
        resources.listResources(FOLDER, file -> file.getPath().endsWith(".json")).forEach((file, resource) -> {
            String name = file.getPath().substring(FOLDER.length() + 1, file.getPath().length() - ".json".length());
            read(found, ResourceLocation.fromNamespaceAndPath(file.getNamespace(), name), file.toString(), text(resource));
        });
        Path folder = Platform.configDir().resolve("proscenium").resolve("elements");
        for (Path file : files(folder)) {
            String fileName = file.getFileName().toString();
            String name = fileName.substring(0, fileName.length() - ".json".length());
            ResourceLocation id = ResourceLocation.tryBuild(CONFIG_NAMESPACE, name);
            if (id == null) {
                LOGGER.error("HUD element {} ignored: file names use lower case letters, digits, _ - and .", file);
                continue;
            }
            read(found, id, file.toString(), () -> Files.readString(file, StandardCharsets.UTF_8));
        }
        Hud.replaceFileElements(List.copyOf(found.values()));
        if (!found.isEmpty()) {
            LOGGER.info("{} HUD element(s) read from files", found.size());
        }
    }

    @FunctionalInterface
    private interface Text {
        String read() throws IOException;
    }

    private static Text text(Resource resource) {
        return () -> {
            try (InputStream in = resource.open()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        };
    }

    private static List<Path> files(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            LOGGER.error("Could not list {}", folder, e);
            return List.of();
        }
    }

    private static void read(Map<ResourceLocation, HudElement> found, ResourceLocation id, String file, Text text) {
        try {
            Definition definition = Definition.parse(text.read(), id.getPath(), HudVariables::exists);
            found.put(id, element(id, definition));
            Hud.replace(id, definition.replaces());
        } catch (IOException | FormatException e) {
            LOGGER.error("HUD element {} ignored ({}): {}", id, file, e.getMessage());
        }
    }

    private static HudElement element(ResourceLocation id, Definition definition) {
        HudModel model = new HudModel() {
            @Override
            public String id() {
                return Definition.MODEL;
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

    /**
     * In the editor the element is drawn with sample values. Parts with a condition that share a place are alternatives
     * (a text for each state, an icon for each biome): only one of them is drawn there, the first whose condition holds
     * for the sample values, or the first of all.
     */
    private static void paint(GuiGraphics graphics, Definition definition, HudContext context) {
        Part.Frame frame = new Part.Frame(values(context),
                (net.minecraft.client.player.AbstractClientPlayer) context.player(), context.minecraft().font, context.sample());
        Map<Long, Part> chosen = new java.util.HashMap<>();
        if (context.sample()) {
            for (Part part : definition.parts()) {
                if (part.when() == Condition.ALWAYS) {
                    continue;
                }
                long place = (long) part.x() << 32 | part.y() & 0xFFFFFFFFL;
                Part current = chosen.get(place);
                if (current == null || !current.when().test(frame.values()) && part.when().test(frame.values())) {
                    chosen.put(place, part);
                }
            }
        }
        PoseStack pose = graphics.pose();
        for (Part part : definition.parts()) {
            boolean drawn = !context.sample() ? part.when().test(frame.values())
                    : part.when() == Condition.ALWAYS || chosen.get((long) part.x() << 32 | part.y() & 0xFFFFFFFFL) == part;
            if (!drawn) {
                continue;
            }
            pose.pushPose();
            pose.translate(part.x(), part.y(), 0F);
            part.drawing().draw(graphics, frame);
            pose.popPose();
        }
    }
}
