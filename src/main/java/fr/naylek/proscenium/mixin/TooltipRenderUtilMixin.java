package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Background of the tooltips. NeoForge gives this method the colours, which other mods can change: those are left alone. */
@Mixin(TooltipRenderUtil.class)
abstract class TooltipRenderUtilMixin {
    @Shadow @Final private static int BACKGROUND_COLOR;
    @Shadow @Final private static int BORDER_COLOR_TOP;
    @Shadow @Final private static int BORDER_COLOR_BOTTOM;

    @Inject(method = "renderTooltipBackground(Lnet/minecraft/client/gui/GuiGraphics;IIIIIIIII)V", at = @At("HEAD"), cancellable = true)
    private static void proscenium$background(GuiGraphics g, int x, int y, int width, int height, int z, int backgroundTop,
            int backgroundBottom, int borderTop, int borderBottom, CallbackInfo info) {
        if (backgroundTop == BACKGROUND_COLOR && backgroundBottom == BACKGROUND_COLOR && borderTop == BORDER_COLOR_TOP
                && borderBottom == BORDER_COLOR_BOTTOM && MenuTheme.tooltip(g, x, y, width, height, z)) {
            info.cancel();
        }
    }
}
