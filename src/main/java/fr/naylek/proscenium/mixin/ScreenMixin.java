package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The scene of the title theme behind the menus, and the moment a screen turns out to be a menu. */
@Mixin(Screen.class)
abstract class ScreenMixin {
    @Inject(method = "renderWithTooltip", at = {@At("HEAD"), @At("RETURN")})
    private void proscenium$reset(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo info) {
        MenuTheme.reset();
    }

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void proscenium$scene(GuiGraphics g, float partialTick, CallbackInfo info) {
        if (MenuTheme.panorama(g, (Screen) (Object) this)) {
            info.cancel();
        }
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void proscenium$sharp(float partialTick, CallbackInfo info) {
        if (MenuTheme.sharp()) {
            info.cancel();
        }
    }

    @Inject(method = "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("HEAD"), cancellable = true)
    private void proscenium$veil(GuiGraphics g, int x, int y, int width, int height, CallbackInfo info) {
        if (MenuTheme.background(g, x, y, width, height)) {
            info.cancel();
        }
    }

    @Inject(method = "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("RETURN"))
    private void proscenium$pause(GuiGraphics g, int x, int y, int width, int height, CallbackInfo info) {
        MenuTheme.pause(g, (Screen) (Object) this);
    }
}
