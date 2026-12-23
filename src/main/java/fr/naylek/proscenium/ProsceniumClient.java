package fr.naylek.proscenium;

import com.mojang.blaze3d.platform.InputConstants;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudClientEvents;
import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import fr.naylek.proscenium.hud.editor.HudKeys;
import fr.naylek.proscenium.screen.ScreenCommand;
import fr.naylek.proscenium.screen.ScreenFiles;
import fr.naylek.proscenium.screen.ScreenKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client side of the mod: the showcase, the HUD layer and its editor. */
@Mod(value = Proscenium.MOD_ID, dist = Dist.CLIENT)
public final class ProsceniumClient {
    private static final KeyMapping HUD_EDITOR = new KeyMapping("key.proscenium.hud_editor", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.proscenium");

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
                (IConfigScreenFactory) (mod, parent) -> Minecraft.getInstance().player != null
                        ? HudEditorScreen.create(parent, null)
                        : ShowcaseScreen.create(parent).orElse(parent));
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(HUD_EDITOR);
            HudKeys.all().forEach(event::register);
            ScreenKeys.all().forEach(event::register);
        });
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> event.getDispatcher().register(ScreenCommand.create()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            openEditorOnKey();
            ScreenKeys.tick();
        });
        // priorité basse : un mod qui installe son propre écran titre passe avant, et la vitrine s'efface
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ProsceniumClient::onScreenOpening);
    }

    private static void openEditorOnKey() {
        Minecraft minecraft = Minecraft.getInstance();
        while (HUD_EDITOR.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                HudEditorScreen.open(null, null);
            }
        }
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        TitleScreens.replacement(event.getNewScreen()).ifPresent(event::setNewScreen);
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
            // un modpack qui n'utilise que le HUD ou les écrans garde son menu
            case AUTO -> !TitleScreens.used() && !Hud.hasFileElements() && !ScreenFiles.usedByModpack()
                    && ModList.get().getMods().stream().noneMatch(mod ->
                    !mod.getModId().equals(Proscenium.MOD_ID)
                    && mod.getDependencies().stream().anyMatch(d -> d.getModId().equals(Proscenium.MOD_ID)));
        };
    }
}
