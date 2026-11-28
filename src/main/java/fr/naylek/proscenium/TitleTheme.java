package fr.naylek.proscenium;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Description of a title screen, read from a JSON resource (so a resource pack can replace it). Load it each time the screen
 * opens: editing the JSON and reloading resources (F3+T) is then enough, no recompiling needed. Colours are written as
 * {@code "RRGGBB"} hexadecimal strings and textures as resource locations. The full format is in {@code docs/theme-format.md}.
 *
 * @param brand        name shown in the bottom left corner, followed by the version of {@code modId}
 * @param modId        mod whose version is shown next to the brand
 * @param subtitleKey  translation key of the subtitle under the logo, or {@code null} for none
 * @param logo         logo above the buttons
 * @param layout       placement of the button column
 * @param buttons      buttons of the column, top to bottom: {@code singleplayer}, {@code multiplayer}, {@code mods},
 *                     {@code options}, {@code quit}, {@code realms}, {@code language}, {@code accessibility}
 * @param iconButtons  same identifiers, shown as small icon buttons in the top right corner; may be {@code null}
 * @param spritePrefix prefix of the GUI sprites ({@code button}, {@code button_highlighted}, {@code button_disabled},
 *                     {@code icon_<id>}), for instance {@code "mymod:title/"}
 * @param colors       text and ornament colours
 * @param background   animated background
 */
public record TitleTheme(String brand, String modId, String subtitleKey, Logo logo, Layout layout, List<String> buttons,
        List<String> iconButtons, String spritePrefix, Colors colors, Background background) {

    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium");

    /**
     * Logo shown above the buttons.
     *
     * @param texture texture of the logo
     * @param width   width of the image, in pixels
     * @param height  height of the image, in pixels
     */
    public record Logo(String texture, int width, int height) {}

    /**
     * Placement of the button column, in GUI pixels unless stated otherwise.
     *
     * @param columnPercent left edge of the column, as a percentage of the screen width
     * @param logoGap       space between the logo and the first button
     * @param buttonWidth   width of the buttons
     * @param buttonStep    distance between the tops of two buttons (buttons are 22 pixels high)
     * @param fadeMillis    duration of the initial fade from black, in milliseconds
     */
    public record Layout(int columnPercent, int logoGap, int buttonWidth, int buttonStep, long fadeMillis) {}

    /**
     * Text and ornament colours, as {@code "RRGGBB"}.
     *
     * @param veil         veil darkening the area behind the buttons
     * @param veilAlpha    opacity of the veil, from 0 to 255
     * @param text         button label
     * @param textHover    button label when hovered or focused
     * @param textDisabled label of a disabled button
     * @param subtitle     subtitle
     * @param rule         line on each side of the subtitle
     * @param ruleShadow   shadow under those lines
     * @param brandText    brand line
     * @param versionText  game and loader version line
     */
    public record Colors(String veil, int veilAlpha, String text, String textHover, String textDisabled, String subtitle,
            String rule, String ruleShadow, String brandText, String versionText) {}

    /**
     * Animated background. The artwork is centred and drawn at an integer scale; keep a margin of 16 pixels on the left and
     * right and 9 pixels at the top and bottom for the parallax movement (512x288 leaves 480x270 always visible on 16:9).
     *
     * @param width     width of every layer, in pixels
     * @param height    height of every layer, in pixels
     * @param fill      colour behind the layers
     * @param layers    layers, drawn back to front
     * @param focus     point the glow and the particles are attached to; required if a layer has effects
     * @param glow      pulsing glow, or {@code null}
     * @param particles rising particles, or {@code null}
     */
    public record Background(int width, int height, String fill, List<Layer> layers, Point focus, Glow glow, Particles particles) {}

    /**
     * One layer of the background.
     *
     * @param texture texture of the layer
     * @param depth   amount of parallax: 0 does not move, 1 moves the most
     * @param effects whether the glow and the particles are drawn right after this layer, and move with it
     */
    public record Layer(String texture, float depth, boolean effects) {}

    /**
     * A point of the artwork.
     *
     * @param x horizontal position, in artwork pixels
     * @param y vertical position, in artwork pixels
     */
    public record Point(int x, int y) {}

    /**
     * Pulsing glow, horizontally centred on the focus point.
     *
     * @param texture texture of the glow
     * @param width   width of the image, in pixels
     * @param height  height of the image, in pixels
     * @param offsetY top of the glow relative to the focus point
     */
    public record Glow(String texture, int width, int height, int offsetY) {}

    /**
     * Particles rising from the focus point.
     *
     * @param count  number of particles
     * @param colors colours, used in turn; at least one
     * @param rise   height travelled, in artwork pixels
     */
    public record Particles(int count, List<String> colors, int rise) {}

    /**
     * Parses a colour.
     *
     * @param hex colour written {@code "RRGGBB"}
     * @return the colour as an integer without alpha channel
     * @throws NumberFormatException if the text is not hexadecimal
     */
    public static int rgb(String hex) {
        return Integer.parseInt(hex, 16);
    }

    /**
     * Loads and checks a theme from the client resources.
     *
     * @param location resource location of the JSON file, for instance {@code mymod:ui/title.json}
     * @return the theme, or empty (with a message in the log) if the file is missing or invalid
     */
    public static Optional<TitleTheme> load(ResourceLocation location) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            LOGGER.error("Title theme not found: {}", location);
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            TitleTheme theme = new Gson().fromJson(reader, TitleTheme.class);
            if (theme == null) {
                throw new IllegalStateException("empty file");
            }
            theme.validate();
            return Optional.of(theme);
        } catch (Exception e) {
            LOGGER.error("Invalid title theme: {}", location, e);
            return Optional.empty();
        }
    }

    /** Fails early, with the name of the culprit, rather than crashing while drawing. */
    private void validate() {
        require(brand, "brand");
        require(modId, "modId");
        require(spritePrefix, "spritePrefix");
        require(buttons, "buttons");
        require(logo, "logo");
        require(logo.texture(), "logo.texture");
        require(layout, "layout");
        require(colors, "colors");
        for (String color : new String[] {colors.veil(), colors.text(), colors.textHover(), colors.textDisabled(),
                colors.subtitle(), colors.rule(), colors.ruleShadow(), colors.brandText(), colors.versionText()}) {
            rgb(color);
        }
        require(background, "background");
        rgb(background.fill());
        require(background.layers(), "background.layers");
        for (Layer layer : background.layers()) {
            require(layer.texture(), "background.layers[].texture");
            if (layer.effects()) {
                require(background.focus(), "background.focus");
            }
        }
        if (background.glow() != null) {
            require(background.glow().texture(), "background.glow.texture");
        }
        if (background.particles() != null) {
            require(background.particles().colors(), "background.particles.colors");
            if (background.particles().colors().isEmpty()) {
                throw new IllegalStateException("background.particles.colors is empty");
            }
            background.particles().colors().forEach(TitleTheme::rgb);
        }
    }

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalStateException("missing field: " + name);
        }
    }
}
