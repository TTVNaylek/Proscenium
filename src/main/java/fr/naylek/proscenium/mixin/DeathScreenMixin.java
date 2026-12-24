package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The death screen draws a background of its own: the panel goes under it. */
@Mixin(DeathScreen.class)
abstract class DeathScreenMixin {
    @Inject(method = "renderDeathBackground", at = @At("HEAD"))
    private static void proscenium$panel(GuiGraphics g, int width, int height, CallbackInfo info) {
        MenuTheme.death(g);
    }
}
