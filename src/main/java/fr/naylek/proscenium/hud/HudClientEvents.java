package fr.naylek.proscenium.hud;

import fr.naylek.proscenium.MenuTheme;
import fr.naylek.proscenium.hud.custom.CustomHud;
import fr.naylek.proscenium.moment.BossBars;
import fr.naylek.proscenium.moment.TitleCards;
import fr.naylek.proscenium.screen.ScreenFiles;
import fr.naylek.proscenium.speech.SpeechBubbles;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;

/** Hooks the HUD into the game. Used by the library itself; mods have nothing to call here. */
public final class HudClientEvents {
    private static final Map<ResourceLocation, String> VANILLA = Map.ofEntries(
            Map.entry(VanillaGuiLayers.PLAYER_HEALTH, "health"), Map.entry(VanillaGuiLayers.ARMOR_LEVEL, "armor"),
            Map.entry(VanillaGuiLayers.FOOD_LEVEL, "food"), Map.entry(VanillaGuiLayers.AIR_LEVEL, "air"),
            Map.entry(VanillaGuiLayers.EXPERIENCE_BAR, "experience"), Map.entry(VanillaGuiLayers.EXPERIENCE_LEVEL, "experience"),
            Map.entry(VanillaGuiLayers.VEHICLE_HEALTH, "mount_health"), Map.entry(VanillaGuiLayers.EFFECTS, "effects"),
            Map.entry(VanillaGuiLayers.SELECTED_ITEM_NAME, "item_name"), Map.entry(VanillaGuiLayers.HOTBAR, "hotbar"));

    private HudClientEvents() {}

    /**
     * Registers the GUI layer and the reloading of layout files.
     *
     * @param modBus event bus of the library
     */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerAbove(VanillaGuiLayers.CROSSHAIR, Hud.LAYER,
                (graphics, delta) -> {
                    Hud.render(graphics, delta.getGameTimeDeltaPartialTick(false));
                    BossBars.renderLeaving(graphics);
                }));
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) manager -> {
                    Hud.reload();
                    CustomHud.reload(manager);
                    ScreenFiles.reload(manager);
                    SpeechBubbles.reload(manager);
                    MenuTheme.reload();
                }));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            if (!Minecraft.getInstance().isPaused()) {
                Announcer.tickAll();
                BossBars.tick();
                TitleCards.tick();
                SpeechBubbles.tick();
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            Announcer.clearAll();
            BossBars.clear();
            TitleCards.clearAll();
            SpeechBubbles.clearAll();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderNameTagEvent event) -> {
            if (SpeechBubbles.hidesName(event.getEntity())) {
                event.setCanRender(TriState.FALSE);
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                SpeechBubbles.render(event.getCamera(), event.getProjectionMatrix(),
                        event.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
        });
        // last, so that a mod drawing its own bar goes first: one that is already cancelled does not come here
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (CustomizeGuiOverlayEvent.BossEventProgress event) -> {
            int height = BossBars.dress(event.getGuiGraphics(), event.getBossEvent(), event.getY());
            if (height >= 0) {
                event.setIncrement(height);
                event.setCanceled(true);
            }
        });
        // the game leaves out the parts of its HUD that a shown element replaces
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre event) -> {
            String part = VANILLA.get(event.getName());
            if (part != null && Hud.hides(part)
                    || event.getName().equals(VanillaGuiLayers.TITLE) && TitleCards.replacesTitle()) {
                event.setCanceled(true);
            }
        });
    }
}
