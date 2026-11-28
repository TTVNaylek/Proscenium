package fr.naylek.proscenium.hud;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Hooks the HUD into the game. Used by the library itself; mods have nothing to call here. */
public final class HudClientEvents {
    private HudClientEvents() {}

    /**
     * Registers the GUI layer and the reloading of layout files.
     *
     * @param modBus event bus of the library
     */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, Hud.LAYER,
                (graphics, delta) -> Hud.render(graphics, delta.getGameTimeDeltaPartialTick(false))));
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> Hud.reload()));
    }
}
