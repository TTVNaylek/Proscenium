package fr.naylek.proscenium.mixin;

import fr.naylek.proscenium.MenuTheme;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Label of the sliders in the colours of the theme. */
@Mixin(AbstractSliderButton.class)
abstract class AbstractSliderButtonMixin {
    @ModifyArg(method = "renderWidget", index = 3, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractSliderButton;"
            + "renderScrollingString(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;II)V"))
    private int proscenium$label(int color) {
        AbstractSliderButton slider = (AbstractSliderButton) (Object) this;
        return MenuTheme.label(color, slider.active, slider.isHoveredOrFocused());
    }
}
