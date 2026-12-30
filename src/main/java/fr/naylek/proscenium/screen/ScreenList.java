package fr.naylek.proscenium.screen;

import fr.naylek.proscenium.format.Part;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** A scrolling list of a JSON screen. Like the other widgets, it lives in the coordinates of the panel. */
final class ScreenList extends AbstractWidget {
    private static final int BAR = 4;
    /** Items and their count are drawn up to 200 above the panel: what covers them goes higher. */
    private static final int ABOVE_ITEMS = 250;

    final ScreenModel.Rows model;
    private final ListState state;
    private final ScreenTheme theme;
    private final Supplier<ScreenLayout> layout;
    private final Supplier<Part.Frame> frames;
    private final BiConsumer<String, Runnable> guarded;
    private boolean dragging;
    /** The item under the pointer in the last frame, empty if none. */
    ItemStack hovered = ItemStack.EMPTY;

    /**
     * @param layout  where the panel stands
     * @param frames  the values outside of the rows
     * @param guarded runs a drawing and reports its failure under a name
     */
    ScreenList(ScreenModel.Rows model, ListState state, ScreenTheme theme, Supplier<ScreenLayout> layout,
            Supplier<Part.Frame> frames, BiConsumer<String, Runnable> guarded) {
        super(model.x(), model.y(), model.width(), model.height(), Component.empty());
        this.model = model;
        this.state = state;
        this.theme = theme;
        this.layout = layout;
        this.frames = frames;
        this.guarded = guarded;
    }

    private Part.Frame frame(Part.Frame outside, ScreenLists.Row row) {
        Function<String, Object> values = name -> name.startsWith(ScreenModel.ROW)
                ? state.value(row, name.substring(ScreenModel.ROW.length())) : outside.values().apply(name);
        return new Part.Frame(values, outside.player(), outside.font(), false);
    }

    // ------------------------------------------------------------------------------------------------ drawing
    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hovered = ItemStack.EMPTY;
        Part.Frame outside = frames.get();
        ScreenLayout at = layout.get();
        // the clipping of the game ignores the place and the scale of the panel
        g.enableScissor((int) Math.floor(at.left() + getX() * at.scale()), (int) Math.floor(at.top() + getY() * at.scale()),
                (int) Math.ceil(at.left() + getRight() * at.scale()), (int) Math.ceil(at.top() + getBottom() * at.scale()));
        List<ScreenLists.Row> rows = state.rows();
        if (rows.isEmpty() && model.empty() != null) {
            guarded.accept(model.where() + ".empty", () -> empty(g, outside));
        }
        int scroll = (int) Math.round(state.scroll());
        int under = isMouseOver(mouseX, mouseY) && mouseX < rowsRight() ? state.at(mouseY - getY()) : -1;
        int last = Math.min(rows.size(), (scroll + height + model.rowHeight() - 1) / model.rowHeight());
        for (int i = scroll / model.rowHeight(); i < last; i++) {
            row(g, frame(outside, rows.get(i)), i, getY() + i * model.rowHeight() - scroll, i == under, mouseX, mouseY);
        }
        g.disableScissor();
        bar(g);
        if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
            g.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, theme.textHover());
        }
    }

    private void empty(GuiGraphics g, Part.Frame outside) {
        Font font = outside.font();
        int y = getY() + 6;
        Component text = Component.literal(model.empty().apply(outside.values()));
        for (FormattedCharSequence line : font.split(text, Math.max(1, width - 12))) {
            g.drawString(font, line, getX() + (width - font.width(line)) / 2, y, theme.textDisabled());
            y += font.lineHeight;
        }
    }

    private void row(GuiGraphics g, Part.Frame frame, int index, int top, boolean over, int mouseX, int mouseY) {
        int bottom = top + model.rowHeight();
        if (index == state.selected() || over) {
            g.fill(getX(), top, rowsRight(), bottom,
                    index == state.selected() ? 0x70000000 | theme.selected() : 0x30000000 | theme.hover());
        }
        g.pose().pushPose();
        g.pose().translate(getX(), top, 0F);
        ItemStack found = parts(g, model.where(), model.parts(), frame, over, mouseX - getX(), mouseY - top, guarded);
        g.pose().popPose();
        if (!found.isEmpty()) {
            hovered = found;
        }
        guarded.accept(model.where() + ".enabled", () -> {
            if (!model.enabled().test(frame.values())) {
                g.fill(getX(), top, rowsRight(), bottom, ABOVE_ITEMS, 0xA0000000 | theme.panel() & 0xFFFFFF);
            }
        });
    }

    /**
     * Draws the parts of a row from the current origin.
     *
     * @param over whether the pointer, at {@code mouseX, mouseY} from that origin, is on the row
     * @return the item whose tooltip shows, empty if none
     */
    static ItemStack parts(GuiGraphics g, String where, List<Part> parts, Part.Frame frame, boolean over, double mouseX, double mouseY,
            BiConsumer<String, Runnable> guarded) {
        ItemStack[] found = {ItemStack.EMPTY};
        for (Part part : parts) {
            g.pose().pushPose();
            guarded.accept(where + " part at " + part.x() + "," + part.y(), () -> {
                if (!part.when().test(frame.values())) {
                    return;
                }
                g.pose().translate(part.x(), part.y(), 0F);
                part.drawing().draw(g, frame);
                if (over && part.hovers(mouseX, mouseY)) {
                    found[0] = part.hover().apply(frame);
                }
            });
            g.pose().popPose();
        }
        return found[0];
    }

    /** Reads a row aloud: its texts, then its place among the others. */
    static void narrate(NarrationElementOutput output, String where, List<Part> parts, Part.Frame frame, int index, int count,
            BiConsumer<String, Runnable> guarded) {
        guarded.accept(where + " narration", () -> output.add(NarratedElementType.TITLE, parts.stream()
                .filter(part -> part.spoken() != null && part.when().test(frame.values()))
                .map(part -> part.spoken().apply(frame)).filter(text -> !text.isBlank()).collect(Collectors.joining(", "))));
        output.add(NarratedElementType.POSITION, Component.translatable("narrator.position.list", index + 1, count));
    }

    /** Right edge of the rows: the bar takes its place only when it is needed. */
    private int rowsRight() {
        return getRight() - (state.maxScroll() > 0 ? BAR + 1 : 0);
    }

    private int thumb() {
        return Math.min(height, Math.max(8, height * height / (height + state.maxScroll())));
    }

    private void bar(GuiGraphics g) {
        if (state.maxScroll() == 0) {
            return;
        }
        int top = getY() + (int) Math.round((height - thumb()) * state.scroll() / state.maxScroll());
        g.fill(getRight() - BAR, getY(), getRight(), getBottom(), 0x60000000);
        g.fill(getRight() - BAR, top, getRight(), top + thumb(), 0xFF000000 | theme.selected());
    }

    // ------------------------------------------------------------------------------------------------ input
    @Override
    public void onClick(double mouseX, double mouseY) {
        dragging = mouseX >= rowsRight();
        if (dragging) {
            drag(mouseY);
        } else {
            int index = state.at(mouseY - getY());
            if (index >= 0) {
                state.select(index);
            }
        }
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        if (dragging) {
            drag(mouseY);
        }
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        dragging = false;
    }

    private void drag(double mouseY) {
        state.scrollTo((mouseY - getY() - thumb() / 2.0) / Math.max(1, height - thumb()) * state.maxScroll());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!visible || state.maxScroll() == 0) {
            return false;
        }
        state.scrollTo(state.scroll() - scrollY * model.rowHeight());
        return true;
    }

    /** A key that changes nothing is left to the screen, which moves the focus. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return switch (key) {
            case GLFW.GLFW_KEY_UP -> state.select(state.selected() - 1);
            case GLFW.GLFW_KEY_DOWN -> state.select(state.selected() + 1);
            case GLFW.GLFW_KEY_HOME -> state.select(0);
            case GLFW.GLFW_KEY_END -> state.select(state.rows().size() - 1);
            default -> false;
        };
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        Part.Frame outside = frames.get();
        if (state.selected() < 0) {
            if (model.empty() != null) {
                guarded.accept(model.where() + ".empty",
                        () -> output.add(NarratedElementType.TITLE, model.empty().apply(outside.values())));
            }
            return;
        }
        Part.Frame frame = frame(outside, state.rows().get(state.selected()));
        narrate(output, model.where(), model.parts(), frame, state.selected(), state.rows().size(), guarded);
    }
}
