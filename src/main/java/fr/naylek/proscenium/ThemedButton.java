package fr.naylek.proscenium;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Title screen button: sprite background and icon, grows and changes colour when hovered or focused. */
final class ThemedButton extends AbstractButton {
    private final WidgetSprites sprites;
    private final TitleTheme.Colors colors;
    private final ResourceLocation icon;
    private final boolean iconOnly;
    private final Runnable action;
    /** Hover growth, from 0 to 1, animated in real time. */
    private float grow;
    private long lastFrame;
    /** Moment (horloge du jeu, ms) où le bouton commence à glisser à sa place ; 0 : déjà en place. */
    private long appearAt;
    private int slideX, slideY;

    ThemedButton(TitleTheme theme, int x, int y, int width, Component label, String icon, boolean iconOnly, Runnable action) {
        super(x, y, width, 22, label);
        String prefix = theme.spritePrefix();
        this.sprites = new WidgetSprites(sprite(prefix, "button"), sprite(prefix, "button_disabled"),
                sprite(prefix, "button_highlighted"));
        this.colors = theme.colors();
        this.icon = icon == null ? null : sprite(prefix, "icon_" + icon);
        this.iconOnly = iconOnly;
        this.action = action;
    }

    /** Fait arriver le bouton depuis un décalage donné, à partir de l'instant {@code at}. */
    void appear(long at, int fromX, int fromY) {
        appearAt = at;
        slideX = fromX;
        slideY = fromY;
    }

    private static ResourceLocation sprite(String prefix, String name) {
        return ResourceLocation.parse(prefix + name);
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean lit = active && isHoveredOrFocused();
        // only the drawing grows: the clickable area does not move
        long now = net.minecraft.Util.getMillis();
        float seconds = lastFrame == 0L ? 0F : Math.min(0.1F, (now - lastFrame) / 1000F);
        lastFrame = now;
        grow += ((lit ? 1F : 0F) - grow) * (1F - (float) Math.exp(-16F * seconds));
        int x = getX();
        float centerX = x + width / 2F;
        float centerY = getY() + height / 2F;
        float scale = 1F + (iconOnly ? 0.12F : 0.06F) * grow;
        float left = 0F;
        if (appearAt != 0L) {
            float p = Math.max(0F, Math.min(1F, (now - appearAt) / 420F));
            left = (1F - p) * (1F - p) * (1F - p);
            if (p >= 1F) {
                appearAt = 0L;
            }
        }
        g.pose().pushPose();
        g.pose().translate(slideX * left, slideY * left, 0);
        g.pose().translate(centerX, centerY, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(-centerX, -centerY, 0);
        g.setColor(1, 1, 1, alpha);
        RenderSystem.enableBlend();
        g.blitSprite(sprites.get(active, isHoveredOrFocused()), x, getY(), width, height);
        if (icon != null) {
            g.blitSprite(icon, x + (iconOnly ? 3 : 8), getY() + 3, 16, 16);
        }
        g.setColor(1, 1, 1, 1);
        if (!iconOnly) {
            int color = TitleTheme.rgb(!active ? colors.textDisabled() : lit ? colors.textHover() : colors.text())
                    | Mth.ceil(alpha * 255) << 24;
            Font font = Minecraft.getInstance().font;
            int start = x + (icon == null ? 8 : 31);
            if (icon == null) {
                g.drawCenteredString(font, getMessage(), x + width / 2, getY() + 7, color);
            } else if (font.width(getMessage()) <= width - 39) {
                g.drawString(font, getMessage(), start, getY() + 7, color);
            } else {
                renderScrollingString(g, font, getMessage(), start, getY(), x + width - 8, getY() + height, color);
            }
        }
        g.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
