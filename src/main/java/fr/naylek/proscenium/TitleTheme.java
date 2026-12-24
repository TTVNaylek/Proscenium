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
 * @param cursor       effects following the mouse, or {@code null}
 * @param menus        how the other menus of the game follow the theme, or {@code null} to leave them alone
 */
public record TitleTheme(String brand, String modId, String subtitleKey, Logo logo, Layout layout, List<String> buttons,
        List<String> iconButtons, String spritePrefix, Colors colors, Background background, Cursor cursor,
        Menus menus) {

    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium");

    /**
     * Logo shown above the buttons.
     *
     * @param texture texture of the logo
     * @param width   width of the image, in pixels
     * @param height  height of the image, in pixels
     * @param bob     amplitude of a slow vertical float, in GUI pixels; 0 keeps it still
     * @param shine   whether a highlight sweeps across the logo every few seconds
     */
    public record Logo(String texture, int width, int height, float bob, boolean shine) {}

    /**
     * Placement of the button column, in GUI pixels unless stated otherwise.
     *
     * @param columnPercent left edge of the column, as a percentage of the screen width
     * @param logoGap       space between the logo and the first button
     * @param buttonWidth   width of the buttons
     * @param buttonStep    distance between the tops of two buttons (buttons are 22 pixels high)
     * @param fadeMillis    duration of the initial fade from black, in milliseconds
     * @param intro         whether the logo drops in and the buttons slide in one after the other on first display
     * @param align         side of the column: {@code "left"} (default when {@code null}), {@code "center"} or
     *                      {@code "right"}; {@code columnPercent} is then counted from the right edge
     */
    public record Layout(int columnPercent, int logoGap, int buttonWidth, int buttonStep, long fadeMillis, boolean intro,
            String align) {
        /** -1 for a column on the left, 0 in the centre, 1 on the right. */
        int side() {
            return "right".equals(align) ? 1 : "center".equals(align) ? 0 : -1;
        }
    }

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
     * All positions and sizes below are in artwork pixels, all periods in seconds.
     *
     * @param width  width of the artwork, in pixels
     * @param height height of the artwork, in pixels
     * @param fill   colour behind the layers
     * @param layers layers, drawn back to front
     */
    public record Background(int width, int height, String fill, List<Layer> layers) {}

    /**
     * One layer of the background: either an image ({@code texture}) or a particle {@code emitter}. An image covers the whole
     * artwork, unless {@code area} places it as a sprite.
     *
     * @param texture     texture of the layer, or {@code null} for an emitter layer
     * @param depth       amount of parallax: 0 does not move, 1 moves the most
     * @param area        position and size of one frame of a sprite, or {@code null} for a full-size layer
     * @param frames      number of animation frames stacked vertically in the texture; 0 or 1 for a still image
     * @param frameMillis duration of a frame, in milliseconds
     * @param scrollX     constant horizontal movement in pixels per second; full-size layers tile, sprites wrap around
     * @param scrollY     constant vertical movement in pixels per second, same rules
     * @param drift       back-and-forth movement, or {@code null}
     * @param sway        back-and-forth rotation, or {@code null}
     * @param pulse       breathing opacity, or {@code null}
     * @param opacity     opacity from 0 to 1; {@code null} means 1
     * @param additive    whether the layer adds light to what is behind instead of covering it
     * @param emitter     particles drawn by this layer, or {@code null}
     */
    public record Layer(String texture, float depth, Area area, int frames, int frameMillis, float scrollX, float scrollY,
            Drift drift, Sway sway, Pulse pulse, Float opacity, boolean additive, Emitter emitter) {}

    /**
     * A rectangle of the artwork.
     *
     * @param x      left edge
     * @param y      top edge
     * @param width  width
     * @param height height
     */
    public record Area(int x, int y, int width, int height) {}

    /**
     * Sinusoidal movement.
     *
     * @param x      horizontal amplitude, in pixels
     * @param y      vertical amplitude, in pixels
     * @param period duration of a cycle
     * @param phase  starting point of the cycle, from 0 to 1
     */
    public record Drift(float x, float y, float period, float phase) {}

    /**
     * Sinusoidal rotation around a pivot, for spotlights, light rays or hanging objects.
     *
     * @param degrees amplitude of the rotation
     * @param period  duration of a cycle
     * @param phase   starting point of the cycle, from 0 to 1
     * @param pivotX  horizontal position of the pivot, in artwork pixels
     * @param pivotY  vertical position of the pivot, in artwork pixels
     */
    public record Sway(float degrees, float period, float phase, int pivotX, int pivotY) {}

    /**
     * Opacity going down and back up.
     *
     * @param amount how much opacity is lost at the lowest point, from 0 to 1
     * @param period duration of a cycle
     * @param phase  starting point of the cycle, from 0 to 1
     */
    public record Pulse(float amount, float period, float phase) {}

    /**
     * Particles. Styles: {@code rise}, {@code fall}, {@code drift} (left to right), {@code twinkle} (still, blinking),
     * {@code wander} (fireflies) and {@code streak} (shooting stars).
     *
     * @param style   how the particles move
     * @param area    region they live in
     * @param count   number of particles; for {@code streak}, number of independent trails
     * @param colors  colours, used in turn; at least one
     * @param speed   pixels per second ({@code rise}, {@code fall}, {@code drift}, {@code streak}) or rate of the cycle
     *                ({@code twinkle}, {@code wander}, 1 being normal)
     * @param size    size in pixels; one particle in six is twice as big
     * @param texture white image tinted and used instead of a square, or {@code null}
     */
    public record Emitter(String style, Area area, int count, List<String> colors, float speed, int size, String texture) {}

    /**
     * Effects attached to the mouse pointer. Every part is optional.
     *
     * @param trail     colours of the sparks left behind the moving pointer
     * @param burst     colours of the sparks thrown on click
     * @param light     white radial texture lighting the scene around the pointer
     * @param lightSize diameter of that light, in GUI pixels
     * @param tint      colour of the light
     */
    public record Cursor(List<String> trail, List<String> burst, String light, int lightSize, String tint) {}

    /**
     * The menus of the game in the style of the theme. Every field is optional.
     *
     * @param background whether the scene replaces the panorama behind the menus, outside of a world; true by default
     * @param veil       opacity of the {@code veil} colour over that scene, from 0 to 255; 160 by default
     * @param widgets    whether buttons, sliders, checkboxes, tabs, text fields and scroll bars use the sprites of the
     *                   theme; true by default
     * @param panel      whether a panel stands behind the buttons of the pause menu and of the death screen; true by default
     * @param logo       whether the logo stands above the panel of the pause menu when there is room for it; false by default
     * @param pauseLogo  image shown there instead of the logo of the theme, or {@code null}; its {@code bob} and
     *                   {@code shine} are not used
     * @param tooltip    colours of the tooltips, or {@code null}
     * @param list       colours of the lists of custom screens, or {@code null}
     */
    public record Menus(Boolean background, Integer veil, Boolean widgets, Boolean panel, Boolean logo, Logo pauseLogo,
            Tooltip tooltip, Rows list) {
        /** Fills in the default values. */
        public Menus {
            background = background == null || background;
            veil = veil == null ? Integer.valueOf(160) : veil;
            widgets = widgets == null || widgets;
            panel = panel == null || panel;
            logo = pauseLogo != null || logo != null && logo;
        }

        /**
         * Colours of the tooltips.
         *
         * @param background   background, {@code null} for the {@code veil} colour
         * @param alpha        opacity of the background, from 0 to 255; 244 by default
         * @param borderTop    top of the border, {@code null} for the {@code rule} colour
         * @param borderBottom bottom of the border, {@code null} for the colour of the top
         */
        public record Tooltip(String background, Integer alpha, String borderTop, String borderBottom) {
            /** Fills in the default opacity. */
            public Tooltip {
                alpha = alpha == null ? Integer.valueOf(244) : alpha;
            }
        }

        /**
         * Colours of the rows of a list.
         *
         * @param selected selected row, {@code null} for the {@code rule} colour
         * @param hover    row under the pointer, {@code null} for the {@code rule} colour
         */
        public record Rows(String selected, String hover) {}
    }

    /** A veil made for a title screen may be nearly clear: a panel has to stay readable over the world. */
    private static final int MIN_PANEL_ALPHA = 0xD0;

    /**
     * Colour of a panel when the theme has no sprite for it: the veil, opaque enough for texts.
     *
     * @return the colour, ARGB
     */
    public int panelColor() {
        return Math.clamp(colors.veilAlpha(), MIN_PANEL_ALPHA, 255) << 24 | rgb(colors.veil());
    }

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
            return Optional.of(parse(reader));
        } catch (Exception e) {
            LOGGER.error("Invalid title theme: {}", location, e);
            return Optional.empty();
        }
    }

    static TitleTheme parse(Reader reader) {
        TitleTheme theme = new Gson().fromJson(reader, TitleTheme.class);
        if (theme == null) {
            throw new IllegalStateException("empty file");
        }
        theme.validate();
        return theme;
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
        if (layout.align() != null && !List.of("left", "center", "right").contains(layout.align())) {
            throw new IllegalStateException("unknown layout.align: " + layout.align());
        }
        require(colors, "colors");
        for (String color : new String[] {colors.veil(), colors.text(), colors.textHover(), colors.textDisabled(),
                colors.subtitle(), colors.rule(), colors.ruleShadow(), colors.brandText(), colors.versionText()}) {
            rgb(color);
        }
        require(background, "background");
        rgb(background.fill());
        require(background.layers(), "background.layers");
        for (int i = 0; i < background.layers().size(); i++) {
            validate(background.layers().get(i), "background.layers[" + i + "]");
        }
        if (cursor != null) {
            colorList(cursor.trail(), "cursor.trail");
            colorList(cursor.burst(), "cursor.burst");
            if (cursor.light() != null) {
                require(cursor.tint(), "cursor.tint");
                rgb(cursor.tint());
            }
        }
        if (menus != null) {
            opacity(menus.veil(), "menus.veil");
            if (menus.pauseLogo() != null) {
                require(menus.pauseLogo().texture(), "menus.pauseLogo.texture");
                size(menus.pauseLogo(), "menus.pauseLogo");
            } else if (menus.logo()) {
                size(logo, "logo");
            }
            if (menus.tooltip() != null) {
                opacity(menus.tooltip().alpha(), "menus.tooltip.alpha");
                optionalColor(menus.tooltip().background(), "menus.tooltip.background");
                optionalColor(menus.tooltip().borderTop(), "menus.tooltip.borderTop");
                optionalColor(menus.tooltip().borderBottom(), "menus.tooltip.borderBottom");
            }
            if (menus.list() != null) {
                optionalColor(menus.list().selected(), "menus.list.selected");
                optionalColor(menus.list().hover(), "menus.list.hover");
            }
        }
    }

    private static void validate(Layer layer, String name) {
        require(layer, name);
        Emitter emitter = layer.emitter();
        if (emitter == null) {
            require(layer.texture(), name + ".texture");
            return;
        }
        require(emitter.style(), name + ".emitter.style");
        if (!Emitters.STYLES.contains(emitter.style())) {
            throw new IllegalStateException("unknown particle style in " + name + ": " + emitter.style());
        }
        require(emitter.area(), name + ".emitter.area");
        require(emitter.colors(), name + ".emitter.colors");
        colorList(emitter.colors(), name + ".emitter.colors");
    }

    private static void size(Logo logo, String name) {
        if (logo.width() <= 0 || logo.height() <= 0) {
            throw new IllegalStateException(name + " needs a width and a height");
        }
    }

    private static void opacity(int value, String name) {
        if (value < 0 || value > 255) {
            throw new IllegalStateException(name + " goes from 0 to 255, got " + value);
        }
    }

    private static void optionalColor(String color, String name) {
        if (color != null && !color.matches("[0-9a-fA-F]{6}")) {
            throw new IllegalStateException(name + ": expected a color such as D0453A, got " + color);
        }
    }

    private static void colorList(List<String> colors, String name) {
        if (colors == null) {
            return;
        }
        if (colors.isEmpty()) {
            throw new IllegalStateException(name + " is empty");
        }
        colors.forEach(TitleTheme::rgb);
    }

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalStateException("missing field: " + name);
        }
    }
}
