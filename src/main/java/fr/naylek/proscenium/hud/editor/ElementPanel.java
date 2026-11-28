package fr.naylek.proscenium.hud.editor;

import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.HudScale;
import fr.naylek.proscenium.hud.Placement;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Settings of the selected element: model, size, visibility, reset. */
final class ElementPanel {
    static final int WIDTH = 128;
    static final int HEIGHT = 104;

    private final HudElement element;
    private final int x;
    private final int y;
    private final Button previous;
    private final Button next;
    private final Button smaller;
    private final Button bigger;
    private final Button visibility;
    private final Button reset;
    private Placement shown;

    /**
     * @param element  the selected element
     * @param x        left edge of the panel
     * @param y        top edge of the panel
     * @param guiH     screen height in interface pixels
     * @param guiScale interface scale
     * @param change   receives each new placement
     */
    ElementPanel(HudElement element, Placement placement, int x, int y, int guiH, double guiScale, Consumer<Placement> change) {
        this.element = element;
        this.x = x;
        this.y = y;
        this.shown = placement;
        previous = button("<", x + 4, y + 18, 16, b -> change.accept(model(-1)));
        next = button(">", x + WIDTH - 20, y + 18, 16, b -> change.accept(model(1)));
        smaller = button("-", x + 4, y + 40, 16, b -> change.accept(size(-1, guiH, guiScale)));
        bigger = button("+", x + WIDTH - 20, y + 40, 16, b -> change.accept(size(1, guiH, guiScale)));
        visibility = button("", x + 4, y + 62, WIDTH - 8, b -> change.accept(new Placement(shown.anchor(), shown.x(),
                shown.y(), shown.scale(), shown.model(), !shown.visible())));
        reset = button("", x + 4, y + 82, WIDTH - 8, b -> change.accept(Hud.defaultPlacement(element.id())));
        reset.setMessage(Component.translatable("proscenium.hud.reset"));
        update(placement);
    }

    HudElement element() {
        return element;
    }

    int x() {
        return x;
    }

    List<AbstractWidget> widgets() {
        return List.of(previous, next, smaller, bigger, visibility, reset);
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
    }

    /** Reflects a placement in the buttons. */
    void update(Placement placement) {
        shown = placement;
        previous.active = next.active = element.models().size() > 1;
        smaller.active = placement.scale() > Placement.MIN_SCALE;
        bigger.active = placement.scale() < Placement.MAX_SCALE;
        visibility.setMessage(Component.translatable(placement.visible() ? "proscenium.hud.hide" : "proscenium.hud.show"));
        reset.active = !placement.equals(Hud.defaultPlacement(element.id()));
    }

    void renderBackground(GuiGraphics graphics, Font font) {
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xE0101418);
        graphics.renderOutline(x, y, WIDTH, HEIGHT, 0xFF5A646C);
        text(graphics, font, element.name(), y + 5, 0xFFFFFFFF);
        text(graphics, font, Hud.model(element, shown).name(), y + 22, 0xFFC8D0D4);
        text(graphics, font, Component.translatable("proscenium.hud.size", Math.round(shown.scale() * 100)), y + 44,
                0xFFC8D0D4);
    }

    private void text(GuiGraphics graphics, Font font, Component text, int top, int color) {
        graphics.drawCenteredString(font, font.plainSubstrByWidth(text.getString(), WIDTH - 44), x + WIDTH / 2, top, color);
    }

    private Placement model(int step) {
        List<HudModel> models = element.models();
        int current = models.indexOf(Hud.model(element, shown));
        String id = models.get(Math.floorMod(current + step, models.size())).id();
        return new Placement(shown.anchor(), shown.x(), shown.y(), shown.scale(), id, shown.visible());
    }

    /** Next size that changes the drawing: sizes land on whole screen pixels, so smaller steps would show nothing. */
    private Placement size(int step, int guiH, double guiScale) {
        double perUnit = guiScale * (element.enlarge() ? HudScale.base(guiH, guiScale) : 1F);
        long pixels = Math.max(1, Math.round(perUnit * shown.scale()));
        float wanted = Math.round((pixels + step) / perUnit * 1000) / 1000F;
        float size = Math.max(Placement.MIN_SCALE, Math.min(Placement.MAX_SCALE, wanted));
        return new Placement(shown.anchor(), shown.x(), shown.y(), size, shown.model(), shown.visible());
    }

    private static Button button(String label, int x, int y, int width, Button.OnPress press) {
        return Button.builder(Component.literal(label), press).bounds(x, y, width, 16).build();
    }
}
