package fr.naylek.proscenium;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/**
 * Dresses the menus of the game with the {@link TitleTheme.Menus} of the title theme. The mixins only ask this class what
 * to draw: every decision is here. Used by the library itself; mods have nothing to call here.
 */
public final class MenuTheme {
    /** The two label colours of the game. Any other one was chosen by a mod, and is kept. */
    private static final int LABEL = 0xFFFFFF, LABEL_DISABLED = 0xA0A0A0;
    private static final String WIDGET = "widget/";
    /** Drawn instead of a sprite the theme does not have, best first; what is not listed stays the game's. */
    private static final Map<String, List<String>> FALLBACKS = Map.of(
            "slider", List.of("button_disabled"),
            "slider_highlighted", List.of("slider", "button_disabled"),
            "slider_handle", List.of("button"),
            "slider_handle_highlighted", List.of("slider_handle", "button_highlighted"));
    /** Stands for "no such sprite" in the cache. */
    private static final ResourceLocation NONE = ResourceLocation.fromNamespaceAndPath("proscenium", "none");
    /** Widest distance between the centre of a button and the one of the screen for it to belong to the column. */
    private static final int COLUMN = 115;
    private static final int PADDING = 12;
    /** Room for the title of the pause menu, between the top of the panel and the first button. */
    private static final int TITLE = 26;
    private static final int DEATH_TITLE_TOP = 44;

    /** Whether the screen being drawn is a menu, and whether the scene is behind it. */
    private static boolean menu, scene;
    /** The theme read last, and what it was read from: null before the first reading and after a reload. */
    private static ResourceLocation readFrom;
    private static TitleTheme theme;
    private static final Map<ResourceLocation, ResourceLocation> SPRITES = new HashMap<>();

    private MenuTheme() {}

    /** Forgets the theme and its sprites: the resources have changed. */
    public static void reload() {
        readFrom = null;
        theme = null;
        SPRITES.clear();
    }

    /** The theme in use when it dresses the menus, else null. */
    private static TitleTheme theme() {
        ResourceLocation wanted = ShowcaseScreen.scene().or(TitleScreens::theme).orElse(null);
        if (wanted == null) {
            return null;
        }
        if (!wanted.equals(readFrom)) {
            reload();
            readFrom = wanted;
            theme = TitleTheme.load(wanted).filter(read -> read.menus() != null).orElse(null);
        }
        return theme;
    }

    private static TitleTheme menuTheme() {
        return ProsceniumConfig.themedMenus() ? theme() : null;
    }

    // ------------------------------------------------------------------------------------------------ which screens
    /** A screen starts or ends being drawn: until it draws the standard background, it is not a menu. */
    public static void reset() {
        menu = false;
        scene = false;
    }

    /**
     * Instead of the panorama.
     *
     * @param g      graphics of the current frame
     * @param screen screen being drawn
     * @return whether the scene was drawn
     */
    public static boolean panorama(GuiGraphics g, Screen screen) {
        TitleTheme theme = menuTheme();
        if (theme == null || !theme.menus().background()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        ParallaxBackground.render(g, theme.background(), screen.width, screen.height,
                (float) (mc.mouseHandler.xpos() * 2 / Math.max(1, mc.getWindow().getScreenWidth()) - 1),
                (float) (mc.mouseHandler.ypos() * 2 / Math.max(1, mc.getWindow().getScreenHeight()) - 1));
        scene = true;
        return true;
    }

    /**
     * Whether the blur of the menus is left out: the scene is pixel art, and its veil already keeps the texts readable.
     *
     * @return true when the scene is behind the screen being drawn
     */
    public static boolean sharp() {
        return scene;
    }

    /**
     * The standard background is about to be drawn: the screen is a menu.
     *
     * @param g      graphics of the current frame
     * @param x      left edge of the background
     * @param y      top edge
     * @param width  width
     * @param height height
     * @return whether the veil of the theme was drawn instead
     */
    public static boolean background(GuiGraphics g, int x, int y, int width, int height) {
        menu = true;
        TitleTheme theme = scene ? menuTheme() : null;
        if (theme == null) {
            return false;
        }
        g.fill(x, y, x + width, y + height, theme.menus().veil() << 24 | TitleTheme.rgb(theme.colors().veil()));
        return true;
    }

    // ------------------------------------------------------------------------------------------------ panels
    /** A rectangle of the screen, by its edges. */
    record Edges(int left, int top, int right, int bottom) {
        private Edges with(Edges other) {
            return new Edges(Math.min(left, other.left), Math.min(top, other.top), Math.max(right, other.right),
                    Math.max(bottom, other.bottom));
        }
    }

    /** What the central column takes, empty without any button. Buttons other mods put in the corners do not count. */
    static Optional<Edges> column(List<Edges> buttons, int screenWidth) {
        return buttons.stream().filter(b -> Math.abs((b.left + b.right) / 2 - screenWidth / 2) <= COLUMN).reduce(Edges::with);
    }

    private static Optional<Edges> column(Screen screen) {
        return column(screen.children().stream().filter(c -> c instanceof AbstractButton b && b.visible)
                .map(c -> (AbstractButton) c).map(b -> new Edges(b.getX(), b.getY(), b.getRight(), b.getBottom())).toList(),
                screen.width);
    }

    /**
     * Panel and logo of the pause menu, once its background is drawn.
     *
     * @param g      graphics of the current frame
     * @param screen screen being drawn, a pause menu or not
     */
    public static void pause(GuiGraphics g, Screen screen) {
        TitleTheme theme = screen instanceof PauseScreen ? menuTheme() : null;
        Edges column = theme == null || !theme.menus().panel() ? null : column(screen).orElse(null);
        if (column == null) {
            return;
        }
        int top = column.top - TITLE;
        panel(g, theme, new Edges(column.left - PADDING, top, column.right + PADDING, column.bottom + PADDING));
        // the game puts its title at a fixed height: it comes down into the panel
        for (GuiEventListener child : screen.children()) {
            if (child instanceof StringWidget title && title.getMessage().equals(screen.getTitle())) {
                title.setY(column.top - 17);
            }
        }
        TitleTheme.Logo logo = theme.menus().pauseLogo() != null ? theme.menus().pauseLogo() : theme.logo();
        int guiScale = (int) Minecraft.getInstance().getWindow().getGuiScale();
        int pixels = theme.menus().logo() ? logoPixels(top, logo.height(), guiScale) : 0;
        if (pixels > 0) {
            float scale = pixels / (float) guiScale;
            RenderSystem.enableBlend();
            g.pose().pushPose();
            // on whole screen pixels, or the art would shimmer
            g.pose().translate(Math.round((screen.width - logo.width() * scale) / 2 * guiScale) / (float) guiScale,
                    Math.round((top - logo.height() * scale) / 2 * guiScale) / (float) guiScale, 0);
            g.pose().scale(scale, scale, 1);
            g.blit(ResourceLocation.parse(logo.texture()), 0, 0, 0, 0, logo.width(), logo.height(), logo.width(), logo.height());
            g.pose().popPose();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Screen pixels for one pixel of the logo, so that it fits above the panel and stays crisp: at most its size on the
     * interface, at least half of it, else 0 for no logo.
     */
    static int logoPixels(int room, int height, int guiScale) {
        int pixels = Math.min(guiScale, (room - 4) * guiScale / height);
        return pixels * 2 >= guiScale ? pixels : 0;
    }

    /**
     * The death screen, or the question it asks before leaving, is about to draw its red background, which tints the panel.
     *
     * @param g graphics of the current frame
     */
    public static void death(GuiGraphics g) {
        menu = true;
        Screen screen = Minecraft.getInstance().screen;
        TitleTheme theme = screen instanceof DeathScreen ? menuTheme() : null;
        if (theme == null || !theme.menus().panel()) {
            return;
        }
        column(screen).ifPresent(column -> {
            int left = Math.min(column.left - PADDING, screen.width / 2 - 130);
            panel(g, theme, new Edges(left, DEATH_TITLE_TOP, screen.width - left, column.bottom + PADDING));
        });
    }

    /** The panel sprite of the theme, else what the panel of a custom screen shows without it. */
    private static void panel(GuiGraphics g, TitleTheme theme, Edges at) {
        int width = at.right - at.left;
        int height = at.bottom - at.top;
        ResourceLocation sprite = own(theme, "panel");
        if (sprite != null) {
            RenderSystem.enableBlend();
            g.blitSprite(sprite, at.left, at.top, width, height);
            RenderSystem.disableBlend();
            return;
        }
        g.fill(at.left, at.top, at.right, at.bottom, theme.panelColor());
        g.renderOutline(at.left, at.top, width, height, 0xFF000000 | TitleTheme.rgb(theme.colors().rule()));
    }

    // ------------------------------------------------------------------------------------------------ widgets
    /** The sprite of the theme for a sprite of the game: the one of the same name, a fallback, or the same sprite. */
    static ResourceLocation sprite(ResourceLocation sprite, String prefix, Predicate<ResourceLocation> exists) {
        if (!sprite.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || !sprite.getPath().startsWith(WIDGET)) {
            return sprite;
        }
        String name = sprite.getPath().substring(WIDGET.length());
        ResourceLocation own = ResourceLocation.parse(prefix + name);
        if (exists.test(own)) {
            return own;
        }
        return FALLBACKS.getOrDefault(name, List.of()).stream().map(other -> ResourceLocation.parse(prefix + other))
                .filter(exists).findFirst().orElse(sprite);
    }

    private static boolean exists(ResourceLocation sprite) {
        return Minecraft.getInstance().getResourceManager()
                .getResource(sprite.withPath(path -> "textures/gui/sprites/" + path + ".png")).isPresent();
    }

    /** A sprite of the theme by its own name, null when it has none. */
    private static ResourceLocation own(TitleTheme theme, String name) {
        ResourceLocation found = SPRITES.computeIfAbsent(ResourceLocation.parse(theme.spritePrefix() + name),
                sprite -> exists(sprite) ? sprite : NONE);
        return found == NONE ? null : found;
    }

    private static TitleTheme widgets() {
        TitleTheme theme = menu ? menuTheme() : null;
        return theme != null && theme.menus().widgets() ? theme : null;
    }

    /**
     * The sprite to draw instead of another one.
     *
     * @param sprite sprite the game is about to draw
     * @return the one of the theme inside a menu, else the same
     */
    public static ResourceLocation sprite(ResourceLocation sprite) {
        TitleTheme theme = sprite.getPath().startsWith(WIDGET) ? widgets() : null;
        return theme == null ? sprite
                : SPRITES.computeIfAbsent(sprite, s -> sprite(s, theme.spritePrefix(), MenuTheme::exists));
    }

    /** The colour of a label: the one of the theme, with the opacity of the game, unless a mod chose another one. */
    static int label(int color, boolean active, boolean lit, TitleTheme.Colors colors) {
        if ((color & 0xFFFFFF) != (active ? LABEL : LABEL_DISABLED)) {
            return color;
        }
        return color & 0xFF000000 | TitleTheme.rgb(!active ? colors.textDisabled() : lit ? colors.textHover() : colors.text());
    }

    /**
     * The colour of the label of a button or of a slider.
     *
     * @param color  colour the game is about to use, ARGB
     * @param active whether the widget can be used
     * @param lit    whether it is hovered or focused
     * @return the one of the theme inside a menu, else the same
     */
    public static int label(int color, boolean active, boolean lit) {
        TitleTheme theme = widgets();
        return theme == null ? color : label(color, active, lit, theme.colors());
    }

    // ------------------------------------------------------------------------------------------------ tooltips
    /**
     * Instead of the background of a tooltip whose colours are the ones of the game.
     *
     * @param g      graphics of the current frame
     * @param x      left edge of the text
     * @param y      top edge of the text
     * @param width  width of the text
     * @param height height of the text
     * @param z      height the tooltip is drawn at
     * @return whether the background of the theme was drawn
     */
    public static boolean tooltip(GuiGraphics g, int x, int y, int width, int height, int z) {
        TitleTheme theme = ProsceniumConfig.themedTooltips() ? theme() : null;
        if (theme == null) {
            return false;
        }
        int left = x - 4;
        int top = y - 4;
        int right = x + width + 4;
        int bottom = y + height + 4;
        ResourceLocation sprite = own(theme, "tooltip");
        if (sprite != null) {
            RenderSystem.enableBlend();
            g.blitSprite(sprite, left, top, z, right - left, bottom - top);
            RenderSystem.disableBlend();
            return true;
        }
        TitleTheme.Menus.Tooltip colors = theme.menus().tooltip();
        if (colors == null) {
            return false;
        }
        int back = colors.alpha() << 24 | TitleTheme.rgb(or(colors.background(), theme.colors().veil()));
        String border = or(colors.borderTop(), theme.colors().rule());
        int from = 0xFF000000 | TitleTheme.rgb(border);
        int to = 0xFF000000 | TitleTheme.rgb(or(colors.borderBottom(), border));
        // the shape of the game: a box without its corners, and a border inside of it
        g.fill(left + 1, top, right - 1, bottom, z, back);
        g.fill(left, top + 1, left + 1, bottom - 1, z, back);
        g.fill(right - 1, top + 1, right, bottom - 1, z, back);
        g.fill(left + 1, top + 1, right - 1, top + 2, z, from);
        g.fill(left + 1, bottom - 2, right - 1, bottom - 1, z, to);
        g.fillGradient(left + 1, top + 2, left + 2, bottom - 2, z, from, to);
        g.fillGradient(right - 2, top + 2, right - 1, bottom - 2, z, from, to);
        return true;
    }

    private static String or(String color, String fallback) {
        return color == null ? fallback : color;
    }
}
