package fr.naylek.proscenium.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.naylek.proscenium.format.Motion;
import fr.naylek.proscenium.format.MovingPart;
import fr.naylek.proscenium.format.Part;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

/** A row of cards of a JSON screen, one of which the player picks. It lives in the coordinates of the panel. */
final class ScreenChoices extends AbstractWidget {
    /** Items and their count are drawn up to 200 above the panel: what covers them goes higher. */
    private static final int ABOVE_ITEMS = 250;
    /** Kept free on each side of the window when the row has to shrink. */
    private static final int MARGIN = 4;
    private static final float TICK_MILLIS = 50F;
    private static final float HOVER_MILLIS = 120F;

    final ScreenModel.Choices model;
    private final ListState state;
    private final ChoiceState time;
    private final ScreenTheme theme;
    private final Supplier<Part.Frame> frames;
    private final BiConsumer<String, Runnable> guarded;
    private final BooleanSupplier locked;
    private final Runnable picked;
    /** How far each card is lifted, from 0 to 1. */
    private final float[] lift = new float[ScreenModel.CARDS];
    private float shrink = 1F;
    private int pointerX = Integer.MIN_VALUE;
    private int pointerY;
    /** Whether the mouse was used after the keyboard. */
    private boolean pointing = true;
    private long tickedAt = Util.getMillis();
    private long drawnAt = Util.getMillis();
    /** The item under the pointer in the last frame, empty if none. */
    ItemStack hovered = ItemStack.EMPTY;

    /**
     * @param frames  the values outside of the cards
     * @param guarded runs a drawing and reports its failure under a name
     * @param locked  whether a card of the screen has just been picked
     * @param picked  called when the actions of the selected card are due
     */
    ScreenChoices(ScreenModel.Choices model, ListState state, ChoiceState time, ScreenTheme theme, Supplier<Part.Frame> frames,
            BiConsumer<String, Runnable> guarded, BooleanSupplier locked, Runnable picked) {
        super(0, model.y(), 1, 1, Component.empty());
        this.model = model;
        this.state = state;
        this.time = time;
        this.theme = theme;
        this.frames = frames;
        this.guarded = guarded;
        this.locked = locked;
        this.picked = picked;
    }

    /** Places the row in the middle, smaller when the window has no room for it. */
    void place(ScreenModel.Panel panel, ScreenLayout layout, int windowWidth, int windowHeight) {
        int count = Math.max(1, state.rows().size());
        int full = count * model.cardWidth() + (count - 1) * model.gap();
        float middle = panel.width() / 2F + model.x();
        double side = Math.min(middle - layout.localX(0), layout.localX(windowWidth) - middle) - MARGIN;
        double under = layout.localY(windowHeight) - model.y() - MARGIN;
        shrink = (float) Math.clamp(Math.min(2 * side / full, under / model.cardHeight()), 0.1, 1.0);
        setWidth(Math.round(full * shrink));
        setHeight(Math.round(model.cardHeight() * shrink));
        setX(Math.round(middle - full * shrink / 2F));
    }

    void tick() {
        tickedAt = Util.getMillis();
        if (time.tick()) {
            picked.run();
        }
    }

    // ------------------------------------------------------------------------------------------------ cards
    /** The card at rest under a point, or -1. */
    private int at(double x, double y) {
        double inside = (x - getX()) / shrink;
        int index = (int) Math.floor(inside / (model.cardWidth() + model.gap()));
        return inside >= 0 && index < state.rows().size() && inside - index * (model.cardWidth() + model.gap()) < model.cardWidth()
                && y >= getY() && y < getY() + model.cardHeight() * shrink ? index : -1;
    }

    /** The card lifted: the one pointed at, or the one the keyboard is on. */
    private int raised() {
        if (time.picked() >= 0) {
            return time.picked();
        }
        return pointing ? at(pointerX, pointerY) : isFocused() ? state.selected() : -1;
    }

    private Part.Frame frame(Part.Frame outside, int index) {
        ScreenLists.Row row = state.rows().get(index);
        boolean over = index == raised();
        Function<String, Object> values = name -> !name.startsWith(ScreenModel.ROW) ? outside.values().apply(name)
                : switch (name.substring(ScreenModel.ROW.length())) {
                    case ScreenModel.INDEX -> index + 1.0;
                    case ScreenModel.HOVER -> over ? 1.0 : 0.0;
                    default -> state.value(row, name.substring(ScreenModel.ROW.length()));
                };
        return new Part.Frame(values, outside.player(), outside.font(), false);
    }

    boolean enabled(int index) {
        boolean[] open = {false};
        guarded.accept(model.where() + ".enabled", () -> open[0] = model.enabled().test(frame(frames.get(), index).values()));
        return open[0];
    }

    /** Picks a card if it can be; the actions follow once the cards have left. */
    boolean pick(int index) {
        if (!visible || locked.getAsBoolean() || index < 0 || index >= state.rows().size() || !enabled(index) || !time.pick(index, state.rows().size())) {
            return false;
        }
        state.select(index);
        playDownSound(Minecraft.getInstance().getSoundManager());
        if (time.due()) {
            picked.run();
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ drawing
    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hovered = ItemStack.EMPTY;
        if (pointerX == Integer.MIN_VALUE) {
            // a new widget, after a resize for instance: the mouse has not moved
            pointing = !Minecraft.getInstance().getLastInputType().isKeyboard();
        } else if (mouseX != pointerX || mouseY != pointerY) {
            pointing = true;
        }
        pointerX = mouseX;
        pointerY = mouseY;
        // at every frame: the cards may have changed under a pointer that did not move
        if (pointing && !locked.getAsBoolean() && at(mouseX, mouseY) >= 0) {
            state.select(at(mouseX, mouseY));
        }
        long now = Util.getMillis();
        float step = (now - drawnAt) / HOVER_MILLIS;
        drawnAt = now;
        float partial = Math.min(1F, (now - tickedAt) / TICK_MILLIS);
        Part.Frame outside = frames.get();
        int raised = raised();
        for (int i = 0; i < state.rows().size(); i++) {
            lift[i] = Math.clamp(lift[i] + (i == raised ? step : -step), 0F, 1F);
            if (i != raised) {
                card(g, outside, i, false, partial, mouseX, mouseY);
            }
        }
        // last, and over the items of its neighbours, which it may cover
        if (raised >= 0 && raised < state.rows().size()) {
            g.flush();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            card(g, outside, raised, true, partial, mouseX, mouseY);
        }
    }

    private void card(GuiGraphics g, Part.Frame outside, int index, boolean over, float partial, int mouseX, int mouseY) {
        Part.Frame frame = frame(outside, index);
        float left = time.left(partial);
        Motion leaving = index == time.picked() ? model.picked() : model.leave();
        Motion.State moved = model.enter() == null ? Motion.State.REST : model.enter().entering(time.age(index, partial));
        if (model.hover() != null) {
            // at its place when nothing lifts it: the movement is read from its other end
            moved = moved.and(model.hover().entering(model.hover().ticks() * (1F - smooth(lift[index]))));
        }
        if (left >= 0F && leaving != null) {
            moved = moved.and(leaving.leaving(left));
        }
        float halfW = model.cardWidth() / 2F;
        float halfH = model.cardHeight() / 2F;
        float cornerX = getX() + index * (model.cardWidth() + model.gap()) * shrink;
        g.pose().pushPose();
        g.pose().translate(cornerX + halfW * shrink, getY() + halfH * shrink, 0F);
        g.pose().scale(shrink, shrink, 1F);
        MovingPart.moved(g, moved, () -> new Part.Span(-halfW, model.cardWidth()), () -> {
            g.pose().translate(-halfW, -halfH, 0F);
            ItemStack found = ScreenList.parts(g, model.where(), model.parts(), frame, over && pointing,
                    (mouseX - cornerX) / shrink, (mouseY - getY()) / shrink, guarded);
            if (!found.isEmpty()) {
                hovered = found;
            }
            if (!enabled(index)) {
                g.fill(0, 0, model.cardWidth(), model.cardHeight(), ABOVE_ITEMS, 0xA0000000 | theme.panel() & 0xFFFFFF);
            }
            if (over && !pointing) {
                g.pose().translate(0F, 0F, ABOVE_ITEMS);
                g.renderOutline(-1, -1, model.cardWidth() + 2, model.cardHeight() + 2, theme.textHover());
            }
        });
        g.pose().popPose();
    }

    /** The entering movement slows down as a cube: this gives back a lift that starts and ends gently. */
    private static float smooth(float lift) {
        return (float) Math.cbrt(lift * lift * (3F - 2F * lift));
    }

    // ------------------------------------------------------------------------------------------------ input
    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return active && visible && at(mouseX, mouseY) >= 0;
    }

    /** The sound is for a card that is picked, not for every click. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return isValidClickButton(button) && clicked(mouseX, mouseY) && pick(at(mouseX, mouseY));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!visible || time.picked() >= 0) {
            return false;
        }
        boolean used = switch (key) {
            case GLFW.GLFW_KEY_LEFT -> state.select(state.selected() - 1);
            case GLFW.GLFW_KEY_RIGHT -> state.select(state.selected() + 1);
            case GLFW.GLFW_KEY_HOME -> state.select(0);
            case GLFW.GLFW_KEY_END -> state.select(state.rows().size() - 1);
            // with no card shown as chosen, the first press only shows which one it is
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> raised() < 0 || pick(state.selected());
            default -> false;
        };
        pointing &= !used;
        return used;
    }

    /** Reached with Tab: the keyboard leads until the mouse moves. */
    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (focused && Minecraft.getInstance().getLastInputType().isKeyboard()) {
            pointing = false;
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        List<ScreenLists.Row> rows = state.rows();
        if (state.selected() >= 0) {
            ScreenList.narrate(output, model.where(), model.parts(), frame(frames.get(), state.selected()), state.selected(),
                    rows.size(), guarded);
        }
    }
}
