package fr.naylek.proscenium.hud.editor;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import fr.naylek.proscenium.ProsceniumConfig;
import fr.naylek.proscenium.hud.Box;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudContext;
import fr.naylek.proscenium.hud.HudElement;
import fr.naylek.proscenium.hud.HudGeometry;
import fr.naylek.proscenium.hud.HudModel;
import fr.naylek.proscenium.hud.Placement;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * In-game editor of the HUD: drag the elements, pick their model and size, save. Every element is drawn with sample data.
 * Needs a world to be open.
 */
public final class HudEditorScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final float SNAP_DISTANCE = 4F;
    /** Items drawn by elements stand a few hundred units deep: everything of the editor goes above them. */
    private static final float ABOVE_ELEMENTS = 500F;

    private final Screen parent;
    private String modId;
    private final HudHistory<Map<ResourceLocation, Placement>> history;
    /** Placement being dragged or moved with the arrows, not yet an undo step. */
    private Map<ResourceLocation, Placement> pending;
    private ResourceLocation selected;
    private ElementPanel panel;
    private Button undo;
    private Button redo;
    private boolean dragging;
    private double grabX;
    private double grabY;
    private Component status = CommonComponents.EMPTY;
    private int statusColor;

    private HudEditorScreen(Screen parent, String modId) {
        super(Component.translatable("proscenium.hud.title"));
        this.parent = parent;
        List<String> mods = Hud.mods();
        this.modId = mods.contains(modId) ? modId : mods.isEmpty() ? null : mods.get(0);
        Map<ResourceLocation, Placement> initial = new LinkedHashMap<>();
        mods.forEach(mod -> Hud.elements(mod).forEach(e -> initial.put(e.id(), Hud.placement(e.id()))));
        history = new HudHistory<>(Map.copyOf(initial));
    }

    /**
     * Builds the editor, for instance for the config button of a mod. A world must be open.
     *
     * @param parent screen to return to, or null for the game
     * @param modId  mod to edit first; null or a mod without elements shows the first one
     * @return the screen
     */
    public static Screen create(Screen parent, String modId) {
        return new HudEditorScreen(parent, modId);
    }

    /**
     * Opens the editor. A world must be open.
     *
     * @param parent screen to return to, or null for the game
     * @param modId  mod to edit first; null or a mod without elements shows the first one
     */
    public static void open(Screen parent, String modId) {
        Minecraft.getInstance().setScreen(create(parent, modId));
    }

    @Override
    protected void init() {
        dragging = false;
        commit();
        List<Button> bar = new ArrayList<>();
        undo = barButton(bar, "undo", 50, () -> step(history.undo()));
        redo = barButton(bar, "redo", 50, () -> step(history.redo()));
        barButton(bar, "reset_all", 50, this::resetAll).active = modId != null;
        barButton(bar, "save", 66, this::save);
        barButton(bar, "close", 50, this::onClose);
        Path sources = ProsceniumConfig.hudSourceFolder().orElse(null);
        if (sources != null && modId != null) {
            barButton(bar, "export", 50, () -> export(sources));
        }
        layoutBar(bar);
        if (Hud.mods().size() > 1) {
            int top = height - 22;
            addRenderableWidget(Button.builder(Component.literal("<"), b -> switchMod(-1)).bounds(width / 2 - 90, top, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> switchMod(1)).bounds(width / 2 + 72, top, 18, 18).build());
        }
        panel = null;
        updateButtons();
    }

    private Button barButton(List<Button> bar, String key, int width, Runnable action) {
        Button button = Button.builder(Component.translatable("proscenium.hud." + key), b -> action.run())
                .size(width, 16).tooltip(Tooltip.create(tooltip(key))).build();
        bar.add(button);
        return button;
    }

    /** Undo and redo name the shortcut the player chose. */
    private static Component tooltip(String key) {
        HudKeys.all();
        KeyMapping shortcut = key.equals("undo") ? HudKeys.undo : key.equals("redo") ? HudKeys.redo : null;
        return shortcut == null ? Component.translatable("proscenium.hud." + key + ".tooltip")
                : Component.translatable("proscenium.hud." + key + ".tooltip", shortcut.getTranslatedKeyMessage());
    }

    /** One row at the top, or two where the screen is too narrow to leave the corners free. */
    private void layoutBar(List<Button> bar) {
        int perRow = width >= 520 ? bar.size() : 3;
        for (int start = 0, y = 4; start < bar.size(); start += perRow, y += 18) {
            List<Button> row = bar.subList(start, Math.min(bar.size(), start + perRow));
            int x = (width - row.stream().mapToInt(b -> b.getWidth() + 2).sum() + 2) / 2;
            for (Button button : row) {
                button.setPosition(x, y);
                x += button.getWidth() + 2;
                addRenderableWidget(button);
            }
        }
    }

    private Map<ResourceLocation, Placement> placements() {
        return pending != null ? pending : history.current();
    }

    private HudContext context(float partialTick) {
        return new HudContext(minecraft, minecraft.player, partialTick, true);
    }

    /** Rectangles of the elements of the edited mod, in drawing order. */
    private Map<HudElement, Box> boxes(float partialTick) {
        Map<HudElement, Box> boxes = new LinkedHashMap<>();
        if (modId != null && minecraft.player != null) {
            for (HudElement element : Hud.elements(modId)) {
                Hud.layout(element, placements().get(element.id()), context(partialTick), width, height)
                        .ifPresent(box -> boxes.put(element, box));
            }
        }
        return boxes;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // le monde reste net : on règle le HUD tel qu'il se verra en jeu
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.player == null) {
            return;
        }
        Map<HudElement, Box> boxes = boxes(partialTick);
        HudElement hovered = panel != null && panel.contains(mouseX, mouseY) ? null : elementAt(boxes, mouseX, mouseY);
        boxes.forEach((element, box) -> {
            Placement placement = placements().get(element.id());
            HudModel model = Hud.model(element, placement);
            float s = Hud.scale(element, placement, height, minecraft.getWindow().getGuiScale());
            Hud.draw(graphics, element, model, box, s, context(partialTick));
        });
        graphics.pose().pushPose();
        graphics.pose().translate(0F, 0F, ABOVE_ELEMENTS);
        boxes.forEach((element, box) -> {
            int left = (int) Math.floor(box.x());
            int top = (int) Math.floor(box.y());
            int w = (int) Math.ceil(box.width());
            int h = (int) Math.ceil(box.height());
            if (!placements().get(element.id()).visible()) {
                graphics.fill(left, top, left + w, top + h, 0x99000000);
                graphics.drawCenteredString(font, Component.translatable("proscenium.hud.hidden"), left + w / 2,
                        top + (h - 8) / 2, 0xFFB0B0B0);
            }
            boolean chosen = element.id().equals(selected);
            if (chosen || element == hovered) {
                graphics.renderOutline(left - 1, top - 1, w + 2, h + 2, chosen ? 0xFF2EE6C4 : 0xA0FFFFFF);
            }
        });
        if (hovered != null && !dragging) {
            graphics.renderTooltip(font, hovered.name(), mouseX, mouseY);
        }
        if (modId == null) {
            graphics.drawCenteredString(font, Component.translatable("proscenium.hud.empty"), width / 2, height / 2 - 20, 0xFFFFFFFF);
        } else if (Hud.mods().size() > 1) {
            String name = ModList.get().getModContainerById(modId).map(c -> c.getModInfo().getDisplayName()).orElse(modId);
            graphics.drawCenteredString(font, font.plainSubstrByWidth(name, 140), width / 2, height - 17, 0xFFFFFFFF);
        }
        // assez bas pour que l'infobulle du bouton qui vient d'être cliqué ne le recouvre pas
        if (status != CommonComponents.EMPTY) {
            int top = width >= 520 ? 52 : 70;
            int half = font.width(status) / 2 + 3;
            graphics.fill(width / 2 - half, top - 2, width / 2 + half, top + 10, 0xC0101418);
            graphics.drawCenteredString(font, status, width / 2, top, statusColor);
        }
        showPanel(boxes);
        if (panel != null) {
            panel.renderBackground(graphics, font);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    /** The panel stands on the side away from the selected element, and gets out of the way while dragging. */
    private void showPanel(Map<HudElement, Box> boxes) {
        HudElement element = null;
        for (HudElement candidate : boxes.keySet()) {
            if (candidate.id().equals(selected)) {
                element = candidate;
            }
        }
        boolean wanted = element != null && !dragging;
        int x = !wanted ? 0 : boxes.get(element).x() + boxes.get(element).width() / 2 < width / 2F
                ? width - ElementPanel.WIDTH - 4 : 4;
        if (panel != null && (!wanted || panel.element() != element || panel.x() != x)) {
            panel.widgets().forEach(this::removeWidget);
            panel = null;
        }
        if (wanted && panel == null) {
            panel = new ElementPanel(element, placements().get(element.id()), x, (height - ElementPanel.HEIGHT) / 2, height,
                    minecraft.getWindow().getGuiScale(), this::changeSelected);
            panel.widgets().forEach(this::addRenderableWidget);
        } else if (panel != null) {
            panel.update(placements().get(element.id()));
        }
    }

    /** Smallest element under the pointer, so that one lying inside another stays reachable. */
    private static HudElement elementAt(Map<HudElement, Box> boxes, double x, double y) {
        HudElement found = null;
        float smallest = Float.MAX_VALUE;
        for (Map.Entry<HudElement, Box> entry : boxes.entrySet()) {
            Box box = entry.getValue();
            float area = box.width() * box.height();
            if (x >= box.x() && x < box.x() + box.width() && y >= box.y() && y < box.y() + box.height() && area <= smallest) {
                found = entry.getKey();
                smallest = area;
            }
        }
        return found;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        commit();
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || panel != null && panel.contains(mouseX, mouseY)) {
            return false;
        }
        setFocused(null);
        Map<HudElement, Box> boxes = boxes(0F);
        HudElement element = elementAt(boxes, mouseX, mouseY);
        selected = element == null ? null : element.id();
        if (element == null) {
            return false;
        }
        dragging = true;
        grabX = mouseX - boxes.get(element).x();
        grabY = mouseY - boxes.get(element).y();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        Map<HudElement, Box> boxes = boxes(0F);
        boxes.forEach((element, box) -> {
            if (element.id().equals(selected)) {
                Box target = new Box((float) (mouseX - grabX), (float) (mouseY - grabY), box.width(), box.height());
                if (!hasAltDown()) {
                    List<Box> others = new ArrayList<>(boxes.values());
                    others.remove(box);
                    target = HudSnap.snap(target, others, width, height, SNAP_DISTANCE);
                }
                target = new Box(Math.max(0, Math.min(target.x(), width - box.width())),
                        Math.max(0, Math.min(target.y(), height - box.height())), box.width(), box.height());
                move(element, target, 0, 0);
            }
        });
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
            commit();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Puts an element on a rectangle, then shifts it by some of its own pixels. */
    private void move(HudElement element, Box target, int dx, int dy) {
        Placement placement = placements().get(element.id());
        HudModel model = Hud.model(element, placement);
        HudContext context = context(0F);
        float s = Hud.scale(element, placement, height, minecraft.getWindow().getGuiScale());
        Placement moved = HudGeometry.moved(placement, target, model.width(context), model.height(context), width, height, s);
        pending = with(element.id(), new Placement(moved.anchor(), moved.x() + dx, moved.y() + dy, moved.scale(),
                moved.model(), moved.visible()));
    }

    private Map<ResourceLocation, Placement> with(ResourceLocation id, Placement placement) {
        Map<ResourceLocation, Placement> next = new HashMap<>(placements());
        next.put(id, placement);
        return Map.copyOf(next);
    }

    /** Turns a pending move into one undo step. */
    private void commit() {
        if (pending != null) {
            history.push(pending);
            pending = null;
            status = CommonComponents.EMPTY;
            updateButtons();
        }
    }

    private void changeSelected(Placement placement) {
        pending = with(selected, placement);
        commit();
    }

    private void step(boolean changed) {
        if (changed) {
            status = CommonComponents.EMPTY;
            updateButtons();
        }
    }

    private void updateButtons() {
        if (undo != null) {
            undo.active = history.canUndo();
            redo.active = history.canRedo();
        }
    }

    private void resetAll() {
        Map<ResourceLocation, Placement> next = new HashMap<>(history.current());
        Hud.elements(modId).forEach(e -> next.put(e.id(), Hud.defaultPlacement(e.id())));
        pending = Map.copyOf(next);
        commit();
    }

    private void switchMod(int step) {
        List<String> mods = Hud.mods();
        modId = mods.get(Math.floorMod(mods.indexOf(modId) + step, mods.size()));
        selected = null;
        rebuildWidgets();
    }

    private void save() {
        commit();
        try {
            for (String mod : Hud.mods()) {
                Hud.save(mod, history.current());
            }
            history.saved();
            message(Component.translatable("proscenium.hud.saved"), 0xFF7FFFD4);
        } catch (IOException e) {
            LOGGER.warn("Could not save the HUD layout", e);
            message(Component.translatable("proscenium.hud.save_failed", e.getClass().getSimpleName()), 0xFFFF6B6B);
        }
    }

    private void export(Path sources) {
        commit();
        try {
            Path file = Hud.export(sources, modId, history.current());
            LOGGER.info("Default HUD layout written to {}", file);
            message(Component.translatable("proscenium.hud.exported"), 0xFF7FFFD4);
        } catch (IOException e) {
            LOGGER.warn("Could not export the HUD layout", e);
            message(Component.translatable("proscenium.hud.save_failed", e.getClass().getSimpleName()), 0xFFFF6B6B);
        }
    }

    private void message(Component text, int color) {
        status = text;
        statusColor = color;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        HudKeys.all();
        int dx = HudKeys.is(HudKeys.left, keyCode, scanCode) ? -1 : HudKeys.is(HudKeys.right, keyCode, scanCode) ? 1 : 0;
        int dy = HudKeys.is(HudKeys.up, keyCode, scanCode) ? -1 : HudKeys.is(HudKeys.down, keyCode, scanCode) ? 1 : 0;
        if ((dx != 0 || dy != 0) && selected != null && !dragging) {
            int step = hasShiftDown() ? 10 : 1;
            boxes(0F).forEach((element, box) -> {
                if (element.id().equals(selected)) {
                    move(element, box, dx * step, dy * step);
                }
            });
            return true;
        }
        if (!dragging) {
            var key = InputConstants.getKey(keyCode, scanCode);
            boolean undoes = HudKeys.undo.isActiveAndMatches(key);
            boolean redoes = HudKeys.redo.isActiveAndMatches(key)
                    // l'habitude Ctrl+Maj+Z rétablit aussi
                    || hasShiftDown() && hasControlDown() && HudKeys.is(HudKeys.undo, keyCode, scanCode);
            if (undoes || redoes) {
                commit();
                step(redoes ? history.redo() : history.undo());
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!dragging && Stream.of(HudKeys.left, HudKeys.right, HudKeys.up, HudKeys.down)
                .anyMatch(mapping -> HudKeys.is(mapping, keyCode, scanCode))) {
            commit();
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.level == null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        commit();
        if (!history.dirty()) {
            minecraft.setScreen(parent);
            return;
        }
        minecraft.setScreen(new ConfirmScreen(leave -> minecraft.setScreen(leave ? parent : this),
                Component.translatable("proscenium.hud.discard.title"), Component.translatable("proscenium.hud.discard.message")));
    }
}
