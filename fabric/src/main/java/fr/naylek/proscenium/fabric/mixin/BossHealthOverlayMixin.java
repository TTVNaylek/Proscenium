package fr.naylek.proscenium.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import fr.naylek.proscenium.moment.BossBars;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The boss bars dressed by a file. NeoForge has an event for each bar; here its two drawings are replaced. */
@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {
    /** What the game adds to the height of the column for each bar. */
    private static final int GAME_HEIGHT = 19;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;drawBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/BossEvent;)V"))
    private void proscenium$bar(BossHealthOverlay overlay, GuiGraphics graphics, int x, int y, BossEvent event,
            Operation<Void> original, @Share("height") LocalIntRef height) {
        height.set(BossBars.dress(graphics, event, y));
        if (height.get() < 0) {
            original.call(overlay, graphics, x, y, event);
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"))
    private int proscenium$name(GuiGraphics graphics, Font font, Component name, int x, int y, int color,
            Operation<Integer> original, @Share("height") LocalIntRef height, @Local(ordinal = 1) LocalIntRef column) {
        if (height.get() < 0) {
            return original.call(graphics, font, name, x, y, color);
        }
        column.set(column.get() + height.get() - GAME_HEIGHT);
        return x;
    }
}
