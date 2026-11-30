package fr.naylek.proscenium.hud;

import fr.naylek.proscenium.hud.custom.CustomHud;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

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
                event.registerReloadListener((ResourceManagerReloadListener) manager -> {
                    Hud.reload();
                    CustomHud.reload(manager);
                }));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            if (!Minecraft.getInstance().isPaused()) {
                Announcer.tickAll();
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> Announcer.clearAll());
    }
}
