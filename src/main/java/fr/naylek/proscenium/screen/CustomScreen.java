package fr.naylek.proscenium.screen;

import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.format.Part;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudVariables;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector2i;
import org.slf4j.Logger;

/**
 * A screen described by a file. The panel may be shrunk, so everything inside, widgets included, lives in the coordinates
 * of the panel: the mouse is converted once, on its way in.
 */
final class CustomScreen extends Screen implements ScreenHandle {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Places already reported, so that a fault does not fill the log. */
    private static final Set<String> REPORTED = new HashSet<>();

    private record Field(ScreenModel.Input model, EditBox box) {}

    private final ResourceLocation id;
    private final ScreenModel model;
    /** Where {@code back} leads, or null. */
    private final CustomScreen previous;
    private final ScreenTheme theme;
    /** What was typed, kept when the window is resized and when coming back. */
    private final Map<String, String> typed = new HashMap<>();
    private final List<ScreenButton> buttons = new ArrayList<>();
    private final List<Field> fields = new ArrayList<>();
    private ScreenLayout layout = new ScreenLayout(0, 0, 1F);

    private CustomScreen(ResourceLocation id, ScreenModel model, CustomScreen previous) {
        super(model.name());
        this.id = id;
        this.model = model;
        this.previous = previous;
        this.theme = ScreenTheme.of(id, model.theme());
        model.inputs().forEach(input -> typed.put(input.id(), input.value()));
    }

    /** Shows a screen over the current one; false, with a message in the log, if that is not possible. */
    static boolean show(ResourceLocation id) {
        Minecraft minecraft = Minecraft.getInstance();
        ScreenModel model = ScreenFiles.get(id);
        if (model == null || minecraft.player == null) {
            LOGGER.warn("Screen {} not opened: {}", id, model == null ? "no valid file describes it" : "no world is loaded");
            return false;
        }
        minecraft.setScreen(new CustomScreen(id, model, minecraft.screen instanceof CustomScreen open ? open : null));
        return true;
    }

    // ------------------------------------------------------------------------------------------------ handle
    @Override
    public ResourceLocation id() {
        return id;
    }

    @Override
    public String input(String name) {
        return typed.getOrDefault(name, "");
    }

    @Override
    public void open(ResourceLocation screen) {
        if (ScreenFiles.get(screen) == null) {
            throw new IllegalArgumentException("no valid file describes the screen " + screen);
        }
        if (shown()) {
            show(screen);
        }
    }

    @Override
    public void back() {
        if (shown()) {
            minecraft.setScreen(previous);
        }
    }

    @Override
    public void close() {
        if (shown()) {
            onClose();
        }
    }

    private boolean shown() {
        return minecraft != null && minecraft.screen == this;
    }

    // ------------------------------------------------------------------------------------------------ content
    @Override
    protected void init() {
        layout = ScreenLayout.of(model.panel(), width, height, minecraft.getWindow().getGuiScale());
        buttons.clear();
        fields.clear();
        for (ScreenModel.Input input : model.inputs()) {
            EditBox box = new EditBox(font, input.x(), input.y(), input.width(), input.height(), Component.empty());
            box.setMaxLength(input.maxLength());
            box.setValue(typed.get(input.id()));
            box.setResponder(text -> {
                typed.put(input.id(), text);
                refresh();
            });
            fields.add(new Field(input, addWidget(box)));
        }
        for (ScreenModel.Button button : model.buttons()) {
            buttons.add(addWidget(new ScreenButton(button, theme, () -> press(button))));
        }
        refresh();
    }

    @Override
    public void tick() {
        refresh();
    }

    private HudContext context(float partialTick) {
        return new HudContext(minecraft, minecraft.player, partialTick, false);
    }

    private Function<String, Object> values(HudContext context) {
        return name -> {
            String field = name.startsWith(ScreenModel.INPUT) ? name.substring(ScreenModel.INPUT.length()) : null;
            return field != null && typed.containsKey(field) ? typed.get(field) : HudVariables.read(name, context);
        };
    }

    /** Texts and conditions of the widgets follow the game. */
    private void refresh() {
        if (minecraft.player == null) {
            return;
        }
        Function<String, Object> values = values(context(0F));
        for (Field field : fields) {
            guarded("input " + field.model().id(), () -> {
                field.box().visible = field.model().when().test(values);
                if (field.model().hint() != null) {
                    Component hint = Component.literal(field.model().hint().apply(values));
                    field.box().setHint(hint);
                    field.box().setMessage(hint);
                }
            });
        }
        for (ScreenButton button : buttons) {
            guarded(button.model.where(), () -> {
                button.visible = button.model.when().test(values);
                button.active = button.model.enabled().test(values);
                button.setMessage(Component.literal(button.model.label().apply(values)));
                button.hint = button.model.tooltip() == null ? null : Component.literal(button.model.tooltip().apply(values));
            });
        }
        if (getFocused() instanceof AbstractWidget focused && !focused.isActive()) {
            setFocused(null);
        }
    }

    private void press(ScreenModel.Button button) {
        // the values may have changed since the last tick
        refresh();
        if (minecraft.player == null || buttons.stream().noneMatch(b -> b.model == button && b.isActive())) {
            return;
        }
        HudContext context = context(0F);
        ActionCall.run(button.actions(), values(context), this, context, (call, e) -> report(call.where(), e));
    }

    private void guarded(String where, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            report(where, e);
        }
    }

    private void report(String where, RuntimeException e) {
        if (REPORTED.add(id + " " + where)) {
            LOGGER.error("Screen {}: {} failed (reported once)", id, where, e);
        }
    }

    // ------------------------------------------------------------------------------------------------ drawing
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (model.background().equals("blur")) {
            renderBlurredBackground(partialTick);
        }
        if (!model.background().equals("none")) {
            renderTransparentBackground(g);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        if (minecraft.player == null) {
            return;
        }
        Part.Frame frame = new Part.Frame(values(context(partialTick)), minecraft.player, font, false);
        int x = (int) Math.floor(layout.localX(mouseX));
        int y = (int) Math.floor(layout.localY(mouseY));
        g.pose().pushPose();
        g.pose().translate(layout.left(), layout.top(), 0);
        g.pose().scale(layout.scale(), layout.scale(), 1F);
        panel(g);
        for (Part part : model.parts()) {
            g.pose().pushPose();
            guarded("part at " + part.x() + "," + part.y(), () -> {
                if (part.when().test(frame.values())) {
                    g.pose().translate(part.x(), part.y(), 0F);
                    part.drawing().draw(g, frame);
                }
            });
            g.pose().popPose();
        }
        fields.forEach(field -> field.box().render(g, x, y, partialTick));
        buttons.forEach(button -> button.render(g, x, y, partialTick));
        if (minecraft.getDebugOverlay().showDebugScreen()) {
            outlines(g);
        }
        g.pose().popPose();
        buttons.forEach(this::tooltip);
    }

    private void tooltip(ScreenButton button) {
        if (!button.visible || button.hint == null) {
            return;
        }
        if (button.isHovered()) {
            setTooltipForNextRenderPass(font.split(button.hint, 200));
        } else if (button.isFocused() && minecraft.getLastInputType().isKeyboard()) {
            // under the button: the mouse may be anywhere
            int left = (int) (layout.left() + button.getX() * layout.scale());
            int bottom = (int) (layout.top() + (button.getY() + button.getHeight()) * layout.scale());
            setTooltipForNextRenderPass(font.split(button.hint, 200), (screenW, screenH, mouseX, mouseY, w, h) -> new Vector2i(
                    Math.max(4, Math.min(left + 4, screenW - w - 4)), Math.min(bottom + 6, screenH - h - 4)), false);
        }
    }

    private void panel(GuiGraphics g) {
        ScreenModel.Panel panel = model.panel();
        if (panel.style().equals("none")) {
            return;
        }
        boolean framed = panel.style().equals("framed");
        ResourceLocation sprite = framed ? theme.framed() : theme.flat();
        if (sprite != null) {
            g.blitSprite(sprite, 0, 0, panel.width(), panel.height());
            return;
        }
        g.fill(0, 0, panel.width(), panel.height(), theme.panel());
        if (framed) {
            g.renderOutline(0, 0, panel.width(), panel.height(), theme.border());
        }
    }

    /** While the F3 screen is on, shows where everything stands, to lay a file out by hand. */
    private void outlines(GuiGraphics g) {
        g.renderOutline(0, 0, model.panel().width(), model.panel().height(), 0xFFFF00FF);
        for (Part part : model.parts()) {
            g.fill(part.x() - 1, part.y() - 1, part.x() + 2, part.y() + 2, 0xFF00FFFF);
        }
        for (Field field : fields) {
            outline(g, field.model().id(), field.box());
        }
        for (ScreenButton button : buttons) {
            outline(g, button.model.id(), button);
        }
    }

    private void outline(GuiGraphics g, String name, AbstractWidget widget) {
        g.renderOutline(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), 0xFFFFFF00);
        g.pose().pushPose();
        g.pose().translate(widget.getX() + 2, widget.getY() + 2, 200F);
        g.pose().scale(0.5F, 0.5F, 1F);
        g.drawString(font, name, 0, 0, 0xFFFFFF00);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(layout.localX(x), layout.localY(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(layout.localX(x), layout.localY(y), button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        return super.mouseDragged(layout.localX(x), layout.localY(y), button, dragX / layout.scale(), dragY / layout.scale());
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return model.closeOnEscape();
    }

    /** The game itself never pauses while other players share the world. */
    @Override
    public boolean isPauseScreen() {
        return model.pause();
    }
}
