package fr.naylek.proscenium.screen;

import fr.naylek.proscenium.screen.ActionSpec.Type;
import java.net.URI;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/** The actions of the library. */
final class BuiltinActions {
    private BuiltinActions() {}

    static void declare() {
        // sent as if the player had typed it: the server applies the player's own permissions
        ScreenActions.add("command", ActionSpec.none().required("command", Type.TEXT), context -> {
            if (context.values().player() instanceof LocalPlayer player) {
                player.connection.sendCommand(context.arguments().get("command").getAsString());
            }
        });
        ScreenActions.add("link", ActionSpec.none().required("url", Type.TEXT), context -> {
            URI url = URI.create(context.arguments().get("url").getAsString());
            if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null) {
                throw new IllegalArgumentException("not an https address: " + url);
            }
            if (context.screen() instanceof Screen screen && context.values().minecraft().screen == screen) {
                ConfirmLinkScreen.confirmLinkNow(screen, url, false);
            }
        });
        ScreenActions.add("open_screen", ActionSpec.none().required("screen", Type.TEXT),
                context -> context.screen().open(ResourceLocation.parse(context.arguments().get("screen").getAsString())));
        ScreenActions.add("back", ActionSpec.none(), context -> context.screen().back());
        ScreenActions.add("close", ActionSpec.none(), context -> context.screen().close());
    }
}
