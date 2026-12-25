package fr.naylek.proscenium.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.moment.TitleCards;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaves out the parts of the vanilla HUD that a shown element replaces. NeoForge has an event for this; here each part is
 * the method of the game that draws it. The air bubbles have no method of their own: the two tests that decide to draw
 * them are answered "no".
 */
@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void proscenium$health(CallbackInfo info) {
        cancel("health", info);
    }

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void proscenium$armor(CallbackInfo info) {
        cancel("armor", info);
    }

    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void proscenium$food(CallbackInfo info) {
        cancel("food", info);
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"), cancellable = true)
    private void proscenium$mount(CallbackInfo info) {
        cancel("mount_health", info);
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void proscenium$experienceBar(CallbackInfo info) {
        cancel("experience", info);
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void proscenium$experienceLevel(CallbackInfo info) {
        cancel("experience", info);
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void proscenium$effects(CallbackInfo info) {
        cancel("effects", info);
    }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void proscenium$itemName(CallbackInfo info) {
        cancel("item_name", info);
    }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void proscenium$hotbar(CallbackInfo info) {
        cancel("hotbar", info);
    }

    @Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
    private void proscenium$title(CallbackInfo info) {
        if (TitleCards.replacesTitle()) {
            info.cancel();
        }
    }

    @ModifyExpressionValue(method = "renderPlayerHealth", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;isEyeInFluid(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean proscenium$airUnderWater(boolean inWater) {
        return inWater && !Hud.hides("air");
    }

    @ModifyExpressionValue(method = "renderPlayerHealth", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAirSupply()I"))
    private int proscenium$airLeft(int air) {
        return Hud.hides("air") ? Integer.MAX_VALUE : air;
    }

    private static void cancel(String part, CallbackInfo info) {
        if (Hud.hides(part)) {
            info.cancel();
        }
    }
}
