package fr.naylek.proscenium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MenuThemeTest {
    private static TitleTheme theme(String menus) {
        return TitleTheme.parse(new StringReader("""
                {"brand": "Test", "modId": "test", "spritePrefix": "test:title/", "buttons": [],
                 "logo": {"texture": "test:logo.png", "width": 100, "height": 20}, "layout": {},
                 "colors": {"veil": "101010", "veilAlpha": 90, "text": "AAAAAA", "textHover": "BBBBBB", "textDisabled": "CCCCCC",
                  "subtitle": "FFFFFF", "rule": "123456", "ruleShadow": "000000", "brandText": "FFFFFF", "versionText": "FFFFFF"},
                 "background": {"width": 512, "height": 288, "fill": "000000", "layers": []}%s}
                """.formatted(menus)));
    }

    private static String rejection(String menus) {
        return assertThrows(IllegalStateException.class, () -> theme(", \"menus\": " + menus)).getMessage();
    }

    @Test
    void aThemeWithoutMenusLeavesThemAlone() {
        assertNull(theme("").menus());
    }

    @Test
    void anEmptyObjectDressesEverythingButTheLogoAndTheTooltips() {
        TitleTheme.Menus menus = theme(", \"menus\": {}").menus();
        assertTrue(menus.background() && menus.widgets() && menus.panel());
        assertFalse(menus.logo());
        assertEquals(160, menus.veil());
        assertNull(menus.tooltip());
        assertNull(menus.list());
    }

    @Test
    void whatIsWrittenWins() {
        TitleTheme.Menus menus = theme(", \"menus\": {\"background\": false, \"veil\": 0, \"widgets\": false, \"panel\": false,"
                + "\"logo\": true, \"tooltip\": {}, \"list\": {\"hover\": \"00FF00\"}}").menus();
        assertFalse(menus.background() || menus.widgets() || menus.panel());
        assertTrue(menus.logo());
        assertEquals(0, menus.veil());
        assertEquals(244, menus.tooltip().alpha());
        assertEquals("00FF00", menus.list().hover());
    }

    @Test
    void aLogoOfItsOwnIsShownWithoutAskingTwice() {
        TitleTheme.Menus menus = theme(", \"menus\": {\"pauseLogo\": {\"texture\": \"test:s.png\", \"width\": 50, \"height\": 10}}").menus();
        assertTrue(menus.logo());
        assertEquals("test:s.png", menus.pauseLogo().texture());
    }

    @Test
    void aWrongValueIsNamed() {
        assertTrue(rejection("{\"pauseLogo\": {\"texture\": \"test:s.png\"}}").contains("menus.pauseLogo"));
        assertTrue(rejection("{\"pauseLogo\": {\"width\": 5, \"height\": 5}}").contains("menus.pauseLogo.texture"));
        assertTrue(rejection("{\"veil\": 256}").contains("menus.veil"));
        assertTrue(rejection("{\"tooltip\": {\"alpha\": -1}}").contains("menus.tooltip.alpha"));
        assertTrue(rejection("{\"tooltip\": {\"borderTop\": \"gold\"}}").contains("menus.tooltip.borderTop"));
        assertTrue(rejection("{\"list\": {\"selected\": \"#B48C49\"}}").contains("menus.list.selected"));
    }

    @Test
    void theSixScenesDressTheMenus() throws IOException {
        for (String scene : List.of("festival", "aurora", "neon", "theatre", "islands", "abyss")) {
            try (var in = MenuThemeTest.class.getResourceAsStream("/assets/proscenium/showcase/" + scene + ".json")) {
                assertTrue(TitleTheme.parse(new InputStreamReader(in, StandardCharsets.UTF_8)).menus() != null, scene);
            }
        }
    }

    private static String sprite(String name, String... files) {
        Set<String> there = Set.of(files);
        return MenuTheme.sprite(ResourceLocation.parse(name), "test:title/",
                id -> id.getNamespace().equals("test") && there.contains(id.getPath().substring("title/".length()))).toString();
    }

    @Test
    void aSpriteOfTheThemeReplacesTheOneOfTheSameName() {
        assertEquals("test:title/checkbox", sprite("widget/checkbox", "checkbox"));
        assertEquals("minecraft:widget/checkbox", sprite("widget/checkbox", "button"));
        assertEquals("minecraft:hud/heart/full", sprite("hud/heart/full", "hud/heart/full"));
        assertEquals("other:widget/button", sprite("other:widget/button", "button"));
    }

    @Test
    void slidersFallBackOnTheButtons() {
        String[] buttons = {"button", "button_highlighted", "button_disabled"};
        assertEquals("test:title/button_disabled", sprite("widget/slider", buttons));
        assertEquals("test:title/button_disabled", sprite("widget/slider_highlighted", buttons));
        assertEquals("test:title/button", sprite("widget/slider_handle", buttons));
        assertEquals("test:title/button_highlighted", sprite("widget/slider_handle_highlighted", buttons));
        assertEquals("test:title/slider", sprite("widget/slider_highlighted", "slider", "button_disabled"));
        assertEquals("minecraft:widget/slider", sprite("widget/slider"));
    }

    @Test
    void labelsTakeTheColoursOfTheThemeUnlessAModChoseOne() {
        TitleTheme.Colors colors = theme("").colors();
        assertEquals(0xFFAAAAAA, MenuTheme.label(0xFFFFFFFF, true, false, colors));
        assertEquals(0x80BBBBBB, MenuTheme.label(0x80FFFFFF, true, true, colors));
        assertEquals(0xFFCCCCCC, MenuTheme.label(0xFFA0A0A0, false, true, colors));
        assertEquals(0xFFFF5555, MenuTheme.label(0xFFFF5555, true, true, colors));
    }

    @Test
    void theLogoShrinksByWholePixelsThenGoesAway() {
        assertEquals(2, MenuTheme.logoPixels(66, 52, 2));
        assertEquals(3, MenuTheme.logoPixels(44, 52, 4));
        assertEquals(1, MenuTheme.logoPixels(36, 52, 2));
        assertEquals(0, MenuTheme.logoPixels(36, 52, 1));
        assertEquals(0, MenuTheme.logoPixels(20, 52, 4));
        assertEquals(0, MenuTheme.logoPixels(-6, 52, 1));
    }

    @Test
    void thePanelHoldsTheCentralColumnOnly() {
        MenuTheme.Edges wide = new MenuTheme.Edges(118, 60, 322, 80);
        MenuTheme.Edges half = new MenuTheme.Edges(224, 84, 322, 104);
        MenuTheme.Edges corner = new MenuTheme.Edges(400, 4, 420, 24);
        assertEquals(Optional.of(new MenuTheme.Edges(118, 60, 322, 104)), MenuTheme.column(List.of(wide, half, corner), 440));
        assertEquals(Optional.empty(), MenuTheme.column(List.of(corner), 440));
    }
}
