package fr.naylek.proscenium;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings ({@code config/proscenium-client.toml}). */
public final class ProsceniumConfig {
    private ProsceniumConfig() {}

    enum Showcase {
        /** Only while no other installed mod depends on the library. */
        AUTO,
        ALWAYS,
        NEVER
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static final ModConfigSpec.EnumValue<Showcase> SHOWCASE = BUILDER
            .comment("Replace the title screen with the Proscenium showcase.",
                    "AUTO: only while no installed mod uses the library. ALWAYS or NEVER: as stated.")
            .defineEnum("showcase", Showcase.AUTO);

    private static final ModConfigSpec.ConfigValue<String> HUD_SOURCES = BUILDER
            .comment("For mod makers: resource folder of your sources, such as D:/mymod/src/main/resources.",
                    "When it exists, the HUD editor offers to export the layout as the default of the mod.")
            .define("hudSourcePath", "");

    static final ModConfigSpec SPEC = BUILDER.build();

    /**
     * Resource folder where the HUD editor exports default layouts.
     *
     * @return the configured folder, empty if none is set or it does not exist
     */
    public static Optional<Path> hudSourceFolder() {
        String path = SPEC.isLoaded() ? HUD_SOURCES.get().trim() : "";
        try {
            return path.isEmpty() ? Optional.empty() : Optional.of(Path.of(path)).filter(Files::isDirectory);
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    static void hideShowcase() {
        SHOWCASE.set(Showcase.NEVER);
        SHOWCASE.save();
    }
}
