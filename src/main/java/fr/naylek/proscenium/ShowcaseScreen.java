package fr.naylek.proscenium;

import com.google.gson.Gson;
import fr.naylek.proscenium.hud.custom.CustomHud;
import fr.naylek.proscenium.platform.Platform;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The built-in tour of the library: a working title screen with a scene switcher, an export of the scene as a starter
 * resource pack and a demonstration HUD. Shown at startup while no installed mod uses Proscenium, and from the "Config"
 * button of the mod list. The scenes are listed by {@code assets/proscenium/showcase/scenes.json}.
 */
final class ShowcaseScreen extends ThemedTitleScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("proscenium");
    private static final int BAR_WIDTH = 170;
    private static final int PANEL_HEIGHT = 73;
    private static final String DEMO_PREFIX = "demo_";
    private static int current;
    /** The scene on screen, which also dresses the menus opened from it; null while the showcase is not in use. */
    private static ResourceLocation scene;
    /** Line shown above the switcher after an action, and until when. */
    private static Component notice;
    private static long noticeUntil;

    /** Content of {@code scenes.json}. */
    private record Index(List<String> scenes, List<String> demoHud, List<String> demoBossBars, List<String> demoCards) {
        /** The demonstration files: folder in the showcase, folder in the config, names. */
        private List<Demo> demo() {
            return List.of(new Demo("hud", "elements", demoHud), new Demo("bossbars", "bossbars", demoBossBars),
                    new Demo("cards", "cards", demoCards));
        }
    }

    private record Demo(String from, String to, List<String> names) {
        private Path target(String name) {
            return Platform.configDir().resolve("proscenium").resolve(to).resolve(DEMO_PREFIX + name + ".json");
        }
    }

    private final Index index;
    /** Screen to go back to when opened from the mod list; {@code null} when it replaces the title screen. */
    private final Screen parent;

    private ShowcaseScreen(TitleTheme theme, Index index, Screen parent) {
        super(theme);
        this.index = index;
        this.parent = parent;
    }

    /** The showcase on the current scene, or empty if its resources are broken. */
    static Optional<Screen> create(Screen parent) {
        Optional<Index> index = index();
        if (index.isEmpty()) {
            return Optional.empty();
        }
        current = Math.floorMod(current, index.get().scenes().size());
        return TitleTheme.load(file(index.get().scenes().get(current)))
                .map(theme -> new ShowcaseScreen(fitted(theme), index.get(), parent));
    }

    /** The scene that dresses the menus, from the opening of the showcase until it is left. */
    static Optional<ResourceLocation> scene() {
        return Optional.ofNullable(scene);
    }

    /** Another title screen takes over. */
    static void forgetScene() {
        scene = null;
    }

    /**
     * A centred column leaves no room for the panel of the showcase in a narrow window: the scene is then shown with its
     * column on the left. Only the showcase does this; a theme used as a title screen keeps its layout.
     */
    private static TitleTheme fitted(TitleTheme theme) {
        var window = Minecraft.getInstance().getWindow();
        int width = window.getGuiScaledWidth();
        int scale = Math.max(1, Math.min(width / 427, window.getGuiScaledHeight() / 240));
        TitleTheme.Layout layout = theme.layout();
        if (layout.side() != 0 || width >= theme.logo().width() * scale + 2 * (BAR_WIDTH + 16)) {
            return theme;
        }
        TitleTheme.Layout left = new TitleTheme.Layout(5, layout.logoGap(), layout.buttonWidth(), layout.buttonStep(),
                layout.fadeMillis(), layout.intro(), "left");
        return new TitleTheme(theme.brand(), theme.modId(), theme.subtitleKey(), theme.logo(), left, theme.buttons(),
                theme.iconButtons(), theme.spritePrefix(), theme.colors(), theme.background(), theme.cursor(),
                theme.menus());
    }

    /** The window changed size: the layout that fits may have changed too. */
    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        create(parent).ifPresentOrElse(minecraft::setScreen, () -> super.resize(minecraft, width, height));
    }

    private static ResourceLocation file(String scene) {
        return ResourceLocation.fromNamespaceAndPath(Proscenium.MOD_ID, "showcase/" + scene + ".json");
    }

    private static Optional<Index> index() {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file("scenes"));
        if (resource.isEmpty()) {
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            Index read = new Gson().fromJson(reader, Index.class);
            return read == null || read.scenes() == null || read.scenes().isEmpty() ? Optional.empty() : Optional.of(read);
        } catch (Exception e) {
            LOGGER.error("Invalid showcase index", e);
            return Optional.empty();
        }
    }

    private String sceneName() {
        return index.scenes().get(current);
    }

    /** The showcase panel sits in the bottom corner away from the column: left edge and top of its 170 pixels. */
    private int panelX() {
        return theme().layout().side() == 1 ? 4 : width - BAR_WIDTH - 4;
    }

    private int panelY() {
        return height - 28 - PANEL_HEIGHT;
    }

    /** Text of the panel hugs the screen edge. */
    private int alignedX(int textWidth) {
        return theme().layout().side() == 1 ? panelX() : panelX() + BAR_WIDTH - textWidth;
    }

    @Override
    protected void init() {
        super.init();
        scene = file(sceneName());
        Minecraft mc = Minecraft.getInstance();
        int x = panelX();
        int y = panelY() + 24;
        addRenderableWidget(new ThemedButton(theme(), x, y, 22, Component.literal("<"), null, false, () -> turn(-1)));
        addRenderableWidget(new ThemedButton(theme(), x + BAR_WIDTH - 22, y, 22, Component.literal(">"), null, false, () -> turn(1)));

        Component template = Component.translatable("proscenium.showcase.template");
        Component hud = Component.translatable(demoHudInstalled() ? "proscenium.showcase.hud.on" : "proscenium.showcase.hud.off");
        int templateW = mc.font.width(template);
        int hudW = mc.font.width(hud);
        PlainTextButton templateLink = new PlainTextButton(alignedX(templateW), y + 27, templateW, 10, template, b -> exportTemplate(), mc.font);
        templateLink.setTooltip(Tooltip.create(Component.translatable("proscenium.showcase.template.tooltip")));
        addRenderableWidget(templateLink);
        PlainTextButton hudLink = new PlainTextButton(alignedX(hudW), y + 39, hudW, 10, hud, b -> toggleDemoHud(), mc.font);
        hudLink.setTooltip(Tooltip.create(Component.translatable("proscenium.showcase.hud.tooltip")));
        addRenderableWidget(hudLink);

        Component leave = Component.translatable(parent == null ? "proscenium.showcase.hide" : "gui.back");
        int leaveWidth = mc.font.width(leave);
        addRenderableWidget(new PlainTextButton(width - leaveWidth - 3, height - 23, leaveWidth, 10, leave, b -> leave(), mc.font));
    }

    private void turn(int step) {
        current = Math.floorMod(current + step, index.scenes().size());
        // a message about the scene left behind would read as one about the new scene
        notice = null;
        replayIntro();
        create(parent).ifPresent(minecraft::setScreen);
    }

    private void leave() {
        if (parent != null) {
            onClose();
        } else {
            forgetScene();
            ProsceniumConfig.hideShowcase();
            minecraft.setScreen(new TitleScreen());
        }
    }

    private static void say(Component line) {
        notice = line;
        noticeUntil = Util.getMillis() + 9000;
    }

    /** Writes the scene as a resource pack a pack maker can edit, and says where. */
    private void exportTemplate() {
        try {
            Path pack = ShowcaseTemplate.write(sceneName(), file(sceneName()), Minecraft.getInstance().getResourcePackDirectory());
            say(Component.translatable("proscenium.showcase.template.done", "resourcepacks/" + pack.getFileName()));
            if (!Boolean.getBoolean("proscenium.quiet")) {
                Util.getPlatform().openFile(pack.toFile());
            }
        } catch (IOException e) {
            LOGGER.error("Could not export the scene", e);
            say(Component.translatable("proscenium.hud.save_failed", String.valueOf(e.getMessage())));
        }
    }

    private boolean demoHudInstalled() {
        return index.demoHud() != null && !index.demoHud().isEmpty()
                && Files.exists(index.demo().get(0).target(index.demoHud().get(0)));
    }

    /** Copies the demonstration files to the config folder, where a pack maker would put theirs, or removes them. */
    private void toggleDemoHud() {
        if (index.demoHud() == null) {
            return;
        }
        boolean remove = demoHudInstalled();
        int count = 0;
        try {
            for (Demo demo : index.demo()) {
                for (String name : demo.names() == null ? List.<String>of() : demo.names()) {
                    Path target = demo.target(name);
                    count++;
                    if (remove) {
                        Files.deleteIfExists(target);
                        continue;
                    }
                    Files.createDirectories(target.getParent());
                    Optional<Resource> source = minecraft.getResourceManager().getResource(file(demo.from() + "/" + name));
                    if (source.isPresent()) {
                        try (var in = source.get().open()) {
                            Files.write(target, in.readAllBytes());
                        }
                    }
                }
            }
            CustomHud.reload(minecraft.getResourceManager());
            say(Component.translatable(remove ? "proscenium.showcase.hud.removed" : "proscenium.showcase.hud.installed",
                    count));
        } catch (IOException e) {
            LOGGER.error("Could not change the demonstration HUD", e);
            say(Component.translatable("proscenium.hud.save_failed", String.valueOf(e.getMessage())));
        }
        rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // a soft backing keeps the panel readable on any scenery
        int veil = TitleTheme.rgb(theme().colors().veil());
        g.fill(panelX() - 4, panelY() - 4, panelX() + BAR_WIDTH + 4, panelY() + PANEL_HEIGHT + 2, 150 << 24 | veil);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var font = Minecraft.getInstance().font;
        int color = 0xFF000000 | TitleTheme.rgb(theme().colors().textHover());
        int soft = 0xFF000000 | TitleTheme.rgb(theme().colors().text());
        Component name = Component.translatable("proscenium.showcase.scene", current + 1, index.scenes().size(),
                Component.translatable("proscenium.scene." + sceneName()));
        g.drawCenteredString(font, name, panelX() + BAR_WIDTH / 2, panelY() + 31, color);

        List<TitleTheme.Layer> layers = theme().background().layers();
        long emitters = layers.stream().filter(l -> l.emitter() != null).count();
        Component facts = notice != null && Util.getMillis() < noticeUntil ? notice
                : Component.translatable("proscenium.showcase.facts", layers.size() - emitters, emitters);
        var lines = font.split(facts, BAR_WIDTH);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.drawString(font, lines.get(i), alignedX(font.width(lines.get(i))), panelY() + i * 10, soft);
        }
    }

    /** Read aloud by the narrator: the place in the tour, such as "5/6  Sky islands". */
    @Override
    public Component getTitle() {
        return Component.translatable("proscenium.showcase.scene", current + 1, index.scenes().size(),
                Component.translatable("proscenium.scene." + sceneName()));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return parent != null;
    }

    @Override
    public void onClose() {
        forgetScene();
        minecraft.setScreen(parent);
    }
}
