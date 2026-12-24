package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Background of the tooltips. The game writes the colours in the method: unlike on NeoForge, there is nothing to compare. */
@Mixin(TooltipRenderUtil.class)
abstract class TooltipRenderUtilMixin {
    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void proscenium$background(GuiGraphics g, int x, int y, int width, int height, int z, CallbackInfo info) {
        if (MenuTheme.tooltip(g, x, y, width, height, z)) {
            info.cancel();
        }
    }
}
