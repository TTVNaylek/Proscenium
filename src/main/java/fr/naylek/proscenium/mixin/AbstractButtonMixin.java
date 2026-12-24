package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Label of the buttons in the colours of the theme. */
@Mixin(AbstractButton.class)
abstract class AbstractButtonMixin {
    @ModifyArg(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractButton;"
            + "renderString(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;I)V"))
    private int proscenium$label(int color) {
        AbstractButton button = (AbstractButton) (Object) this;
        return MenuTheme.label(color, button.active, button.isHoveredOrFocused());
    }
}
