package fr.naylek.proscenium.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.naylek.proscenium.speech.SpeechBubbles;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The name above an entity gives way to its speech bubble. NeoForge has an event for it. */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean proscenium$name(boolean shown, @Local(argsOnly = true) Entity entity) {
        return shown && !SpeechBubbles.hidesName(entity);
    }
}
