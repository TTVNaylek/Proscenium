package fr.naylek.proscenium;

import fr.naylek.proscenium.hud.HudClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of the mod: the showcase and the HUD layer. */
@Mod(value = Proscenium.MOD_ID, dist = Dist.CLIENT)
public final class ProsceniumClient {
    /**
     * Called by the mod loader, which requires a public class.
     *
     * @param modBus    event bus of this mod
     * @param container container of this mod
     */
    public ProsceniumClient(IEventBus modBus, ModContainer container) {
        HudClientEvents.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, ProsceniumConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (mod, parent) -> ShowcaseScreen.create(parent).orElse(parent));
        // priorité basse : un mod qui installe son propre écran titre passe avant, et la vitrine s'efface
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ProsceniumClient::onScreenOpening);
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == TitleScreen.class && wanted()
                && !Minecraft.getInstance().isDemo()) {
            ShowcaseScreen.create(null).ifPresent(event::setNewScreen);
        }
    }

    private static boolean wanted() {
        if (!ProsceniumConfig.SPEC.isLoaded()) {
            return false;
        }
        return switch (ProsceniumConfig.SHOWCASE.get()) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> ModList.get().getMods().stream().noneMatch(mod -> !mod.getModId().equals(Proscenium.MOD_ID)
                    && mod.getDependencies().stream().anyMatch(d -> d.getModId().equals(Proscenium.MOD_ID)));
        };
    }
}
