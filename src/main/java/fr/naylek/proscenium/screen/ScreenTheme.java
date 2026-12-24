package fr.naylek.proscenium.screen;

import fr.naylek.proscenium.TitleScreens;
import fr.naylek.proscenium.TitleTheme;
import fr.naylek.proscenium.format.JsonFiles;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.resources.ResourceLocation;

/**
 * Sprites and colours of a screen, taken from a title theme. Colours are ARGB, except {@code row}
 * (selected rows), which has no alpha; {@code framed} and {@code flat} are null
 * when the theme has no sprite for the panel.
 */
record ScreenTheme(WidgetSprites button, ResourceLocation framed, ResourceLocation flat, int panel, int border, int row, int text,
        int textHover, int textDisabled) {
    /** Vanilla buttons on a dark panel. */
    private static final ScreenTheme NEUTRAL = new ScreenTheme(new WidgetSprites(
            ResourceLocation.withDefaultNamespace("widget/button"), ResourceLocation.withDefaultNamespace("widget/button_disabled"),
            ResourceLocation.withDefaultNamespace("widget/button_highlighted")), null, null, 0xE0101014, 0xFF6A6A74, 0xFFFFFF, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFFA0A0A0);
    /** A veil made for a title screen may be nearly clear: a panel has to stay readable over the world. */
    private static final int MIN_ALPHA = 0xD0;

    /** The theme named by the file, else the title theme of the same mod or of the modpack, else the neutral one. */
    static ScreenTheme of(ResourceLocation screen, ResourceLocation wanted) {
        Optional<ResourceLocation> location = wanted != null
                ? Optional.of(wanted.getPath().endsWith(".json") ? wanted : wanted.withSuffix(".json"))
                : TitleScreens.theme().filter(t -> t.getNamespace().equals(screen.getNamespace())
                        || screen.getNamespace().equals(JsonFiles.CONFIG_NAMESPACE));
        return location.flatMap(TitleTheme::load).map(ScreenTheme::from).orElse(NEUTRAL);
    }

    private static ScreenTheme from(TitleTheme theme) {
        String prefix = theme.spritePrefix();
        TitleTheme.Colors colors = theme.colors();
        return new ScreenTheme(new WidgetSprites(ResourceLocation.parse(prefix + "button"),
                ResourceLocation.parse(prefix + "button_disabled"), ResourceLocation.parse(prefix + "button_highlighted")),
                sprite(prefix + "panel"), sprite(prefix + "panel_flat"),
                Math.clamp(colors.veilAlpha(), MIN_ALPHA, 255) << 24 | TitleTheme.rgb(colors.veil()), opaque(colors.rule()),
                TitleTheme.rgb(colors.rule()),
                opaque(colors.text()), opaque(colors.textHover()), opaque(colors.textDisabled()));
    }

    private static int opaque(String color) {
        return 0xFF000000 | TitleTheme.rgb(color);
    }

    private static ResourceLocation sprite(String name) {
        ResourceLocation id = ResourceLocation.parse(name);
        return Minecraft.getInstance().getResourceManager()
                .getResource(id.withPath(p -> "textures/gui/sprites/" + p + ".png")).map(found -> id).orElse(null);
    }
}
