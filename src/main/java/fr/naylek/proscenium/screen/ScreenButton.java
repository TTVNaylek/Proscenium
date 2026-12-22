package fr.naylek.proscenium.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A button of a JSON screen, drawn with the sprites of its theme. */
final class ScreenButton extends AbstractButton {
    private static final int ICON = 16;

    final ScreenModel.Button model;
    private final ScreenTheme theme;
    private final Runnable action;
    /** Text of the tooltip, null for none; refreshed by the screen, which also draws it. */
    Component hint;

    ScreenButton(ScreenModel.Button model, ScreenTheme theme, Runnable action) {
        super(model.x(), model.y(), model.width(), model.height(), Component.empty());
        this.model = model;
        this.theme = theme;
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        g.blitSprite(theme.button().get(active, isHoveredOrFocused()), getX(), getY(), width, height);
        Font font = Minecraft.getInstance().font;
        String label = getMessage().getString();
        int gap = model.icon() == null ? 0 : label.isEmpty() ? ICON : ICON + 4;
        int room = width - 8 - gap;
        // cut rather than scrolled: the clipping of the game ignores the scale of the panel
        if (font.width(label) > room) {
            label = font.plainSubstrByWidth(label, Math.max(0, room - font.width("..."))) + "...";
        }
        int start = getX() + (width - gap - font.width(label)) / 2;
        if (model.icon() != null) {
            g.blitSprite(model.icon(), start, getY() + (height - ICON) / 2, ICON, ICON);
        }
        g.drawString(font, label, start + gap, getY() + (height - 8) / 2,
                !active ? theme.textDisabled() : isHoveredOrFocused() ? theme.textHover() : theme.text());
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
        if (hint != null) {
            output.add(NarratedElementType.HINT, hint);
        }
    }
}
