package fr.naylek.proscenium.format;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.platform.Platform;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/** Finds the files of one kind, in {@code assets/<namespace>/<folder>/} and in {@code config/proscenium/<folder>/}. */
public final class JsonFiles {
    /** Namespace of the files of the config folder. */
    public static final String CONFIG_NAMESPACE = "custom";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SUFFIX = ".json";

    private JsonFiles() {}

    @FunctionalInterface
    private interface Text {
        String read() throws IOException;
    }

    /**
     * Reads every file. One that {@code reader} rejects is left out, and the log says which field and why.
     *
     * @param folder       folder in the assets
     * @param configFolder folder in {@code config/proscenium}
     * @param what         what a file describes, for the log
     */
    public static void read(ResourceManager resources, String folder, String configFolder, String what,
            BiConsumer<ResourceLocation, String> reader) {
        resources.listResources(folder, file -> file.getPath().endsWith(SUFFIX)).forEach((file, resource) -> {
            String name = file.getPath().substring(folder.length() + 1, file.getPath().length() - SUFFIX.length());
            one(what, ResourceLocation.fromNamespaceAndPath(file.getNamespace(), name), file.toString(), () -> {
                try (InputStream in = resource.open()) {
                    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }, reader);
        });
        config(configFolder, what, reader);
    }

    /** Reads the files of the config folder only. */
    public static void config(String configFolder, String what, BiConsumer<ResourceLocation, String> reader) {
        folder(CONFIG_NAMESPACE, Platform.configDir().resolve("proscenium").resolve(configFolder), 1, what, reader);
    }

    /** Reads the files of the installed mods, before the game has any resource manager. */
    public static void mods(String folder, String what, BiConsumer<ResourceLocation, String> reader) {
        for (Path assets : Platform.modAssets()) {
            try (Stream<Path> namespaces = Files.list(assets)) {
                for (Path namespace : namespaces.toList()) {
                    // a folder of a jar may be listed with its slash
                    String name = namespace.getFileName().toString().replace("/", "");
                    folder(name, namespace.resolve(folder), Integer.MAX_VALUE, what, reader);
                }
            } catch (IOException e) {
                LOGGER.error("Could not list {}", assets, e);
            }
        }
    }

    private static void folder(String namespace, Path folder, int depth, String what, BiConsumer<ResourceLocation, String> reader) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> found = Files.walk(folder, depth)) {
            files = found.filter(f -> f.toString().endsWith(SUFFIX)).sorted().toList();
        } catch (IOException e) {
            LOGGER.error("Could not list {}", folder, e);
            return;
        }
        for (Path file : files) {
            String path = folder.relativize(file).toString().replace('\\', '/');
            ResourceLocation id = ResourceLocation.tryBuild(namespace, path.substring(0, path.length() - SUFFIX.length()));
            if (id == null) {
                LOGGER.error("{} {} ignored: file names use lower case letters, digits, _ - and .", what, file);
                continue;
            }
            one(what, id, file.toString(), () -> Files.readString(file, StandardCharsets.UTF_8), reader);
        }
    }

    private static void one(String what, ResourceLocation id, String file, Text text, BiConsumer<ResourceLocation, String> reader) {
        try {
            reader.accept(id, text.read());
        } catch (IOException | FormatException e) {
            LOGGER.error("{} {} ignored ({}): {}", what, id, file, e.getMessage());
        }
    }
}
