package fr.naylek.proscenium.demo;

import fr.naylek.proscenium.ThemedTitleScreen;
import fr.naylek.proscenium.TitleTheme;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The smallest possible user of the library: it swaps the vanilla title screen for the themed one. */
@Mod(value = DemoMod.MOD_ID, dist = Dist.CLIENT)
public final class DemoMod {
    static final String MOD_ID = "proscenium_demo";
    private static final ResourceLocation THEME = ResourceLocation.fromNamespaceAndPath(MOD_ID, "ui/title.json");

    public DemoMod() {
        NeoForge.EVENT_BUS.addListener(DemoMod::onScreenOpening);
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        // exact class: another mod's own title screen (a subclass) is left alone
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == TitleScreen.class) {
            TitleTheme.load(THEME).ifPresent(theme -> event.setNewScreen(new ThemedTitleScreen(theme)));
        }
    }
}
