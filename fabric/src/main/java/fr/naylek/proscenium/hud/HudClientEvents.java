package fr.naylek.proscenium.hud;

import fr.naylek.proscenium.MenuTheme;
import fr.naylek.proscenium.hud.custom.CustomHud;
import fr.naylek.proscenium.moment.BossBars;
import fr.naylek.proscenium.moment.TitleCards;
import fr.naylek.proscenium.screen.ScreenFiles;
import fr.naylek.proscenium.speech.SpeechBubbles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** Hooks the HUD into the game. Used by the library itself; mods have nothing to call here. */
public final class HudClientEvents {
    private HudClientEvents() {}

    /** Registers the drawing, the reloading of layout files and the announcements. */
    public static void register() {
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            Hud.render(graphics, delta.getGameTimeDeltaPartialTick(false));
            BossBars.renderLeaving(graphics);
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Hud.LAYER;
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                Hud.reload();
                CustomHud.reload(manager);
                ScreenFiles.reload(manager);
                SpeechBubbles.reload(manager);
                MenuTheme.reload();
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (!minecraft.isPaused()) {
                Announcer.tickAll();
                BossBars.tick();
                TitleCards.tick();
                SpeechBubbles.tick();
            }
        });
        // it may come from the thread of the network, when the server cuts the line
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> minecraft.execute(() -> {
            Announcer.clearAll();
            BossBars.clear();
            TitleCards.clearAll();
            SpeechBubbles.clearAll();
        }));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> SpeechBubbles.render(context.camera(),
                context.projectionMatrix(), context.tickCounter().getGameTimeDeltaPartialTick(false)));
    }
}
