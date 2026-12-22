package fr.naylek.proscenium;

import com.mojang.blaze3d.platform.InputConstants;
import fr.naylek.proscenium.hud.Hud;
import fr.naylek.proscenium.hud.HudClientEvents;
import fr.naylek.proscenium.hud.editor.HudEditorScreen;
import fr.naylek.proscenium.screen.ScreenCommand;
import fr.naylek.proscenium.screen.ScreenFiles;
import fr.naylek.proscenium.screen.ScreenKeys;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

/** Fabric side of the mod: the showcase, the HUD layer and its editor. */
public final class ProsceniumClient implements ClientModInitializer {
    private static final KeyMapping HUD_EDITOR = new KeyMapping("key.proscenium.hud_editor", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F7, "key.categories.proscenium");

    @Override
    public void onInitializeClient() {
        ProsceniumConfig.load();
        HudClientEvents.register();
        KeyBindingHelper.registerKeyBinding(HUD_EDITOR);
        ScreenKeys.all().forEach(KeyBindingHelper::registerKeyBinding);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(ScreenCommand.create()));
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            while (HUD_EDITOR.consumeClick()) {
                if (minecraft.player != null && minecraft.screen == null) {
                    HudEditorScreen.open(null, null);
                }
            }
            ScreenKeys.tick();
        });
    }

    /** The screen to show instead of {@code screen}; called by the mixin before the game stores it. */
    public static Screen opening(Screen screen) {
        Screen themed = TitleScreens.replacement(screen).orElse(screen);
        if (themed != null && themed.getClass() == TitleScreen.class && wanted() && !Minecraft.getInstance().isDemo()) {
            return ShowcaseScreen.create(null).orElse(themed);
        }
        return themed;
    }

    private static boolean wanted() {
        return switch (ProsceniumConfig.showcase()) {
            case ALWAYS -> true;
            case NEVER -> false;
            // un modpack qui n'utilise que le HUD ou les écrans garde son menu
            case AUTO -> !TitleScreens.used() && !Hud.hasFileElements() && !ScreenFiles.usedByModpack()
                    && FabricLoader.getInstance().getAllMods().stream()
                    .noneMatch(mod -> mod.getMetadata().getDependencies().stream()
                            .anyMatch(d -> d.getKind() == ModDependency.Kind.DEPENDS && d.getModId().equals("proscenium")));
        };
    }
}
