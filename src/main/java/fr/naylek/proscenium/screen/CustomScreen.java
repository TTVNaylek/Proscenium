package fr.naylek.proscenium.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.format.Motion;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;
import org.lwjgl.glfw.GLFW;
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
    private final Map<String, ListState> states = new HashMap<>();
    private final List<ScreenList> lists = new ArrayList<>();
    private final Map<String, ChoiceState> times = new HashMap<>();
    private final List<ScreenChoices> choices = new ArrayList<>();
    /** Keys down: the game sends a key again and again while it is held. */
    private final Set<Integer> held = new HashSet<>();
    private static final Set<Integer> PICKING = IntStream.concat(IntStream.of(GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE),
            IntStream.concat(IntStream.rangeClosed(GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_8), IntStream.rangeClosed(GLFW.GLFW_KEY_KP_1, GLFW.GLFW_KEY_KP_8)))
            .boxed().collect(Collectors.toUnmodifiableSet());
    private ScreenLayout layout = new ScreenLayout(0, 0, 1F);

    private CustomScreen(ResourceLocation id, ScreenModel model, CustomScreen previous) {
        super(model.name());
        this.id = id;
        this.model = model;
        this.previous = previous;
        this.theme = ScreenTheme.of(id, model.theme());
        model.inputs().forEach(input -> typed.put(input.id(), input.value()));
        model.lists().forEach(list -> states.put(list.id(),
                new ListState(ScreenLists.get(list.source()).columns(), list.height(), list.rowHeight())));
        // a row of cards does not scroll
        model.choices().forEach(choice -> {
            states.put(choice.id(), new ListState(choice.columns(), ScreenModel.CARDS, 1));
            times.put(choice.id(), new ChoiceState(end(choice.enter()), choice.stagger(),
                    Math.max(end(choice.picked()), end(choice.leave()))));
        });
    }

    private static int end(Motion motion) {
        return motion == null ? 0 : motion.end();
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
    public String selected(String list) {
        return states.containsKey(list) ? states.get(list).key() : "";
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
        lists.clear();
        choices.clear();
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
        for (ScreenModel.Rows list : model.lists()) {
            lists.add(addWidget(new ScreenList(list, states.get(list.id()), theme, () -> layout, () -> frame(0F), this::guarded)));
        }
        for (ScreenModel.Choices choice : model.choices()) {
            choices.add(addWidget(new ScreenChoices(choice, states.get(choice.id()), times.get(choice.id()), theme, () -> frame(0F),
                    this::guarded, this::leaving, () -> chosen(choice))));
        }
        for (ScreenModel.Button button : model.buttons()) {
            buttons.add(addWidget(new ScreenButton(button, theme, () -> press(button))));
        }
        refresh();
    }

    @Override
    public void tick() {
        refresh();
        // an action may open another screen: the rest of this one no longer matters
        List.copyOf(choices).forEach(choice -> {
            if (shown()) {
                choice.tick();
            }
        });
    }

    private HudContext context(float partialTick) {
        return new HudContext(minecraft, minecraft.player, partialTick, false);
    }

    private Function<String, Object> values(HudContext context) {
        return name -> {
            if (name.startsWith(ScreenModel.LIST)) {
                int dot = name.indexOf('.');
                return states.get(name.substring(ScreenModel.LIST.length(), dot)).value(name.substring(dot + 1));
            }
            String field = name.startsWith(ScreenModel.INPUT) ? name.substring(ScreenModel.INPUT.length()) : null;
            return field != null && typed.containsKey(field) ? typed.get(field) : HudVariables.read(name, context);
        };
    }

    private Part.Frame frame(float partialTick) {
        return new Part.Frame(values(context(partialTick)), minecraft.player, font, false);
    }

    /** A list that fails is shown empty. */
    private void refreshRows() {
        HudContext context = context(0F);
        for (ScreenModel.Rows list : model.lists()) {
            ListState state = states.get(list.id());
            try {
                List<ScreenLists.Row> rows = ScreenLists.get(list.source()).rows().apply(context);
                if (rows.size() > ListState.MAX && REPORTED.add(id + " " + list.where() + " size")) {
                    LOGGER.warn("Screen {}: {} gives {} rows, only the first {} are shown", id, list.source(), rows.size(), ListState.MAX);
                }
                state.update(rows);
            } catch (RuntimeException e) {
                state.update(List.of());
                report(list.where() + ".rows", e);
            }
        }
        for (ScreenModel.Choices choice : model.choices()) {
            ListState state = states.get(choice.id());
            ChoiceState time = times.get(choice.id());
            // the cards that are leaving stay as they were
            if (time.picked() >= 0) {
                continue;
            }
            boolean fresh;
            try {
                fresh = state.update(cards(choice, context));
            } catch (RuntimeException e) {
                fresh = state.update(List.of());
                report(choice.where() + ".rows", e);
            }
            if (fresh) {
                time.restart();
            }
        }
    }

    private List<ScreenLists.Row> cards(ScreenModel.Choices choice, HudContext context) {
        if (choice.source() == null) {
            return choice.written(values(context));
        }
        List<ScreenLists.Row> rows = ScreenLists.get(choice.source()).rows().apply(context);
        if (rows.size() <= ScreenModel.CARDS) {
            return rows;
        }
        if (REPORTED.add(id + " " + choice.where() + " size")) {
            LOGGER.warn("Screen {}: {} gives {} cards, only the first {} are shown", id, choice.source(), rows.size(), ScreenModel.CARDS);
        }
        return rows.subList(0, ScreenModel.CARDS);
    }

    /** Texts and conditions of the widgets follow the game. */
    private void refresh() {
        if (minecraft.player == null) {
            return;
        }
        // first: everything else may read the selected row
        refreshRows();
        Function<String, Object> values = values(context(0F));
        for (ScreenList list : lists) {
            guarded(list.model.where(), () -> list.visible = list.model.when().test(values));
        }
        for (ScreenChoices choice : choices) {
            guarded(choice.model.where(), () -> {
                choice.visible = choice.model.when().test(values);
                times.get(choice.model.id()).show(choice.visible);
            });
            choice.place(model.panel(), layout, width, height);
        }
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

    /** The cards have left: the actions of the one picked, if it is still there and still allowed. */
    private void chosen(ScreenModel.Choices choice) {
        ListState state = states.get(choice.id());
        String key = state.key();
        times.get(choice.id()).restart();
        refresh();
        boolean still = state.key().equals(key) && choices.stream()
                .anyMatch(row -> row.model == choice && row.visible && row.enabled(state.selected()));
        if (minecraft.player != null && still) {
            HudContext context = context(0F);
            ActionCall.run(choice.actions(), values(context), this, context, (call, e) -> report(call.where(), e));
        }
    }

    /** Whether a card has been picked and its actions have not run yet: nothing else can be chosen meanwhile. */
    private boolean leaving() {
        return times.values().stream().anyMatch(time -> time.picked() >= 0);
    }

    private void press(ScreenModel.Button button) {
        if (leaving()) {
            return;
        }
        // the values may have changed since the last tick; the player chose a row, not the one that took its place
        List<String> chosen = model.lists().stream().map(list -> selected(list.id())).toList();
        refresh();
        if (!chosen.equals(model.lists().stream().map(list -> selected(list.id())).toList())) {
            return;
        }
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
        Part.Frame frame = frame(partialTick);
        ItemStack[] hovered = {ItemStack.EMPTY};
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
                    if (part.hovers(x, y)) {
                        hovered[0] = part.hover().apply(frame);
                    }
                }
            });
            g.pose().popPose();
        }
        for (ScreenList list : lists) {
            list.render(g, x, y, partialTick);
            if (list.visible && !list.hovered.isEmpty()) {
                hovered[0] = list.hovered;
            }
        }
        for (ScreenChoices choice : choices) {
            choice.render(g, x, y, partialTick);
            if (choice.visible && !choice.hovered.isEmpty()) {
                hovered[0] = choice.hovered;
            }
        }
        fields.forEach(field -> field.box().render(g, x, y, partialTick));
        buttons.forEach(button -> button.render(g, x, y, partialTick));
        if (minecraft.getDebugOverlay().showDebugScreen()) {
            outlines(g);
        }
        g.pose().popPose();
        if (!hovered[0].isEmpty()) {
            g.renderTooltip(font, hovered[0], mouseX, mouseY);
        }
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
        for (ScreenList list : lists) {
            outline(g, list.model.id(), list);
        }
        for (ScreenChoices choice : choices) {
            outline(g, choice.model.id(), choice);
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
        return leaving() || super.mouseClicked(layout.localX(x), layout.localY(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(layout.localX(x), layout.localY(y), button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        return leaving() || super.mouseDragged(layout.localX(x), layout.localY(y), button, dragX / layout.scale(), dragY / layout.scale());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return leaving() || super.mouseScrolled(layout.localX(x), layout.localY(y), scrollX, scrollY);
    }

    /** The keys 1 to 8 pick a card, unless the player is typing. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        int number = key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8 ? key - GLFW.GLFW_KEY_1
                : key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_8 ? key - GLFW.GLFW_KEY_KP_1 : -1;
        boolean repeated = !held.add(key);
        // the actions about to run use what is chosen and typed on the screen: nothing changes until then
        if (leaving()) {
            return true;
        }
        ScreenChoices focused = getFocused() instanceof ScreenChoices choice && choice.visible ? choice : null;
        if (repeated && (focused != null && PICKING.contains(key) || number >= 0 && !(getFocused() instanceof EditBox))) {
            return true;
        }
        if (number >= 0 && !(getFocused() instanceof EditBox)) {
            for (ScreenChoices choice : focused != null ? List.of(focused) : choices) {
                if (choice.visible) {
                    return choice.pick(number);
                }
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        held.remove(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        return leaving() || super.charTyped(typed, modifiers);
    }

    /** A key still down from the screen before does not pick here. */
    @Override
    public void added() {
        super.added();
        long window = Minecraft.getInstance().getWindow().getWindow();
        held.clear();
        PICKING.stream().filter(key -> InputConstants.isKeyDown(window, key)).forEach(held::add);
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
