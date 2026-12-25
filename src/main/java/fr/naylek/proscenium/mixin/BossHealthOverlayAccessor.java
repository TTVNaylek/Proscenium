package fr.naylek.proscenium.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The boss bars the server has sent. */
@Mixin(BossHealthOverlay.class)
public interface BossHealthOverlayAccessor {
    /**
     * The bars.
     *
     * @return the map of the game itself, in order of arrival
     */
    @Accessor("events")
    Map<UUID, LerpingBossEvent> proscenium$events();
}
