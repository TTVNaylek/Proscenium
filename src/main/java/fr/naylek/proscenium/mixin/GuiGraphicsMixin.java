package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The sprites of the theme in place of the ones of the game, inside the menus. */
@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
    @ModifyVariable(method = {"blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V",
            "blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIIII)V"}, at = @At("HEAD"), argsOnly = true)
    private ResourceLocation proscenium$sprite(ResourceLocation sprite) {
        return MenuTheme.sprite(sprite);
    }
}
