package fr.naylek.proscenium;

import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The built-in tour of the library: a working title screen with a scene switcher. Shown at startup while no installed mod
 * uses Proscenium, and from the "Config" button of the mod list.
 */
final class ShowcaseScreen extends ThemedTitleScreen {
    static final List<String> SCENES = List.of("aurora", "theatre", "abyss");
    private static final int BAR_WIDTH = 150;
    private static int current;

    /** Screen to go back to when opened from the mod list; {@code null} when it replaces the title screen. */
    private final Screen parent;

    private ShowcaseScreen(TitleTheme theme, Screen parent) {
        super(theme);
        this.parent = parent;
    }

    /** The showcase on the current scene, or empty if its resources are broken. */
    static Optional<Screen> create(Screen parent) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(Proscenium.MOD_ID, "showcase/" + SCENES.get(current) + ".json");
        return TitleTheme.load(file).map(theme -> new ShowcaseScreen(theme, parent));
    }

    @Override
    protected void init() {
        super.init();
        int x = width - BAR_WIDTH - 4;
        // sous les boutons à icône : le bas de l'écran reste au décor
        int y = 34;
        addRenderableWidget(new ThemedButton(theme(), x, y, 22, Component.literal("<"), null, false, () -> turn(-1)));
        addRenderableWidget(new ThemedButton(theme(), x + BAR_WIDTH - 22, y, 22, Component.literal(">"), null, false, () -> turn(1)));
        Component leave = Component.translatable(parent == null ? "proscenium.showcase.hide" : "gui.back");
        int leaveWidth = Minecraft.getInstance().font.width(leave);
        addRenderableWidget(new PlainTextButton(width - leaveWidth - 3, height - 23, leaveWidth, 10, leave, b -> leave(),
                Minecraft.getInstance().font));
    }

    private void turn(int step) {
        current = Math.floorMod(current + step, SCENES.size());
        replayIntro();
        create(parent).ifPresent(minecraft::setScreen);
    }

    private void leave() {
        if (parent != null) {
            minecraft.setScreen(parent);
        } else {
            ProsceniumConfig.hideShowcase();
            minecraft.setScreen(new TitleScreen());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Component name = Component.translatable("proscenium.showcase.scene", current + 1, SCENES.size(),
                Component.translatable("proscenium.scene." + SCENES.get(current)));
        g.drawCenteredString(Minecraft.getInstance().font, name, width - BAR_WIDTH / 2 - 4, 41,
                0xFF000000 | TitleTheme.rgb(theme().colors().textHover()));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return parent != null;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
