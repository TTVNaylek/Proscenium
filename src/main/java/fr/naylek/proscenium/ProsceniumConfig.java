package fr.naylek.proscenium;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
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

    private static final ModConfigSpec.ConfigValue<String> TITLE_SCREEN = BUILDER
            .comment("For modpacks: theme shown instead of the vanilla title screen, such as mytitle:ui/title.json.",
                    "The file comes from a resource pack or a mod. Empty: no replacement.")
            .define("titleScreen", "");

    private static final ModConfigSpec.BooleanValue THEMED_MENUS = BUILDER
            .comment("Let the title theme dress the pause menu, the death screen, the options and the other menus.")
            .define("themedMenus", true);

    private static final ModConfigSpec.BooleanValue THEMED_TOOLTIPS = BUILDER
            .comment("Let the title theme colour the tooltips.")
            .define("themedTooltips", true);

    private static final ModConfigSpec.BooleanValue BOSS_BARS = BUILDER
            .comment("Let the files of mods, resource packs and the config folder dress the boss bars.")
            .define("bossBars", true);

    private static final ModConfigSpec.BooleanValue TITLE_CARDS = BUILDER
            .comment("Let those files dress the big titles, and show the cards of mods. Off: the titles of the game.")
            .define("titleCards", true);

    private static final ModConfigSpec.BooleanValue SPEECH_BUBBLES = BUILDER
            .comment("Show what characters say in bubbles above them. Off: in your chat.")
            .define("speechBubbles", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    /** Theme chosen by the modpack, empty if none or not a valid resource location. */
    static Optional<ResourceLocation> titleScreen() {
        String value = SPEC.isLoaded() ? TITLE_SCREEN.get().trim() : "";
        return value.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(value));
    }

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

    static boolean themedMenus() {
        return SPEC.isLoaded() && THEMED_MENUS.get();
    }

    static boolean themedTooltips() {
        return SPEC.isLoaded() && THEMED_TOOLTIPS.get();
    }

    /**
     * Whether files may dress the boss bars.
     *
     * @return the setting
     */
    public static boolean bossBars() {
        return SPEC.isLoaded() && BOSS_BARS.get();
    }

    /**
     * Whether title cards are shown.
     *
     * @return the setting
     */
    public static boolean titleCards() {
        return SPEC.isLoaded() && TITLE_CARDS.get();
    }

    /**
     * Whether speech bubbles are shown.
     *
     * @return the setting
     */
    public static boolean speechBubbles() {
        return SPEC.isLoaded() && SPEECH_BUBBLES.get();
    }

    static void hideShowcase() {
        SHOWCASE.set(Showcase.NEVER);
        SHOWCASE.save();
    }
}
