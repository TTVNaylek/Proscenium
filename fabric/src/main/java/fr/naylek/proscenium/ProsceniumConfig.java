package fr.naylek.proscenium;

import fr.naylek.proscenium.platform.Platform;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client settings ({@code config/proscenium-client.toml}), the same file as on NeoForge. */
public final class ProsceniumConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium");
    private static final Pattern LINE = Pattern.compile("^\\s*(\\w+)\\s*=\\s*(?:\"(.*)\"|(true|false))\\s*$");

    enum Showcase {
        /** Only while no other installed mod depends on the library. */
        AUTO,
        ALWAYS,
        NEVER
    }

    private static Showcase showcase = Showcase.AUTO;
    private static String hudSources = "";
    private static String titleScreen = "";
    private static boolean themedMenus = true;
    private static boolean themedTooltips = true;
    private static boolean bossBars = true;
    private static boolean titleCards = true;
    private static boolean speechBubbles = true;

    private ProsceniumConfig() {}

    private static Path file() {
        return Platform.configDir().resolve("proscenium-client.toml");
    }

    static void load() {
        try {
            if (!Files.exists(file())) {
                save();
                return;
            }
            boolean complete = false;
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                Matcher found = LINE.matcher(line);
                if (!found.matches()) {
                    continue;
                }
                if (found.group(3) != null) {
                    if (found.group(1).equals("themedMenus")) {
                        themedMenus = Boolean.parseBoolean(found.group(3));
                    } else if (found.group(1).equals("themedTooltips")) {
                        themedTooltips = Boolean.parseBoolean(found.group(3));
                    } else if (found.group(1).equals("bossBars")) {
                        bossBars = Boolean.parseBoolean(found.group(3));
                    } else if (found.group(1).equals("titleCards")) {
                        titleCards = Boolean.parseBoolean(found.group(3));
                    } else if (found.group(1).equals("speechBubbles")) {
                        speechBubbles = Boolean.parseBoolean(found.group(3));
                        complete = true;
                    }
                } else if (found.group(1).equals("showcase")) {
                    try {
                        showcase = Showcase.valueOf(found.group(2).toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        LOGGER.warn("Unknown value for showcase: {}", found.group(2));
                    }
                } else if (found.group(1).equals("hudSourcePath")) {
                    hudSources = found.group(2);
                } else if (found.group(1).equals("titleScreen")) {
                    titleScreen = found.group(2);
                }
            }
            if (!complete) {
                // a file of an older version: the new settings are written so that they can be found
                save();
            }
        } catch (IOException e) {
            LOGGER.warn("Could not read {}", file(), e);
        }
    }

    private static void save() {
        String text = """
                #Replace the title screen with the Proscenium showcase.
                #AUTO: only while no installed mod uses the library. ALWAYS or NEVER: as stated.
                showcase = "%s"
                #For mod makers: resource folder of your sources, such as D:/mymod/src/main/resources.
                hudSourcePath = "%s"
                #For modpacks: theme shown instead of the vanilla title screen, such as mytitle:ui/title.json.
                titleScreen = "%s"
                #Let the title theme dress the pause menu, the death screen, the options and the other menus.
                themedMenus = %s
                #Let the title theme colour the tooltips.
                themedTooltips = %s
                #Let the files of mods, resource packs and the config folder dress the boss bars.
                bossBars = %s
                #Let those files dress the big titles, and show the cards of mods. Off: the titles of the game.
                titleCards = %s
                #Show what characters say in bubbles above them. Off: in your chat.
                speechBubbles = %s
                """.formatted(showcase.name(), hudSources, titleScreen, themedMenus, themedTooltips, bossBars,
                titleCards, speechBubbles);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", file(), e);
        }
    }

    /** Theme chosen by the modpack, empty if none or not a valid resource location. */
    static Optional<ResourceLocation> titleScreen() {
        String value = titleScreen.trim();
        return value.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(value));
    }

    static Showcase showcase() {
        return showcase;
    }

    /**
     * Resource folder where the HUD editor exports default layouts.
     *
     * @return the configured folder, empty if none is set or it does not exist
     */
    public static Optional<Path> hudSourceFolder() {
        String path = hudSources.trim();
        try {
            return path.isEmpty() ? Optional.empty() : Optional.of(Path.of(path)).filter(Files::isDirectory);
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    static boolean themedMenus() {
        return themedMenus;
    }

    static boolean themedTooltips() {
        return themedTooltips;
    }

    /**
     * Whether files may dress the boss bars.
     *
     * @return the setting
     */
    public static boolean bossBars() {
        return bossBars;
    }

    /**
     * Whether title cards are shown.
     *
     * @return the setting
     */
    public static boolean titleCards() {
        return titleCards;
    }

    /**
     * Whether speech bubbles are shown.
     *
     * @return the setting
     */
    public static boolean speechBubbles() {
        return speechBubbles;
    }

    static void hideShowcase() {
        showcase = Showcase.NEVER;
        save();
    }
}
