package fr.naylek.proscenium.fabric.mixin;

import fr.naylek.proscenium.ProsceniumClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The only mixin of the library: Fabric has no event letting a mod replace a screen that opens. It acts right before the
 * game stores the screen, so that the title screen the game creates itself is seen too; two instructions earlier than the
 * field write, which has already read the argument by then.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    @ModifyVariable(method = "setScreen", argsOnly = true, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.BY, by = -2))
    private Screen proscenium$replace(Screen screen) {
        return ProsceniumClient.opening(screen);
    }
}
