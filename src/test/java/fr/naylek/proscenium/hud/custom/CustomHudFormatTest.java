package fr.naylek.proscenium.hud.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import fr.naylek.proscenium.format.Condition;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Template;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class CustomHudFormatTest {
    private static final Map<String, Object> VALUES = Map.of("health", 5.5, "max_health", 20.0, "x", -0.4, "gamemode",
            "survival", "mymod:mana", 12.0);
    private static final Predicate<String> KNOWN = VALUES::containsKey;
    private static final Function<String, Object> READ = VALUES::get;

    private static String fill(String text) {
        return Template.parse("text", text, KNOWN).fill(READ);
    }

    private static boolean test(String json) {
        return Condition.parse("when", JsonParser.parseString(json), KNOWN).test(READ);
    }

    private static String rejection(String json) {
        return assertThrows(FormatException.class, () -> Definition.parse(json, "name", KNOWN)).getMessage();
    }

    @Test
    void templatesFillValuesDecimalsAndBraces() {
        assertEquals("5 / 20", fill("{health} / {max_health}"));
        assertEquals("5.50 {x}", fill("{health:2} {{x}}"));
        assertEquals("-1", fill("{x}"));
        assertEquals("12 / 12.0", fill("{mymod:mana} / {mymod:mana:1}"));
    }

    @Test
    void templatesRejectUnknownVariablesAndOpenBraces() {
        assertThrows(FormatException.class, () -> fill("{mana}"));
        assertThrows(FormatException.class, () -> fill("{health"));
    }

    @Test
    void conditionsCompareAndCombine() {
        assertTrue(test("{\"var\":\"health\",\"below\":6}"));
        assertTrue(test("{\"var\":\"health\",\"below\":\"max_health\"}"));
        assertFalse(test("{\"var\":\"health\",\"above\":6}"));
        assertTrue(test("{\"var\":\"gamemode\",\"is\":[\"creative\",\"survival\"]}"));
        assertTrue(test("{\"var\":\"max_health\",\"is\":20}"));
        assertTrue(test("{\"all\":[{\"var\":\"health\",\"below\":6},{\"not\":{\"var\":\"gamemode\",\"is\":\"creative\"}}]}"));
        assertFalse(test("{\"any\":[{\"var\":\"health\",\"above\":6},{\"var\":\"gamemode\",\"is\":\"creative\"}]}"));
        assertFalse(test("{\"var\":\"gamemode\",\"below\":6}"));
    }

    @Test
    void conditionsRejectWhatTheyCannotTest() {
        assertThrows(FormatException.class, () -> test("{\"var\":\"health\"}"));
        assertThrows(FormatException.class, () -> test("{\"var\":\"mana\",\"is\":1}"));
        assertThrows(FormatException.class, () -> test("{\"all\":[]}"));
    }

    @Test
    void definitionIsRead() {
        Definition d = Definition.parse("""
                {"version":1,"anchor":"bottom_right","x":-4,"width":90,"height":30,"scale":9,
                 "parts":[{"type":"text","text":"{health}"},{"type":"bar","value":"health","max":20,"width":90,"height":5},
                          {"type":"item","slot":"head"},{"type":"image","texture":"a:b.png","width":8,"height":8}]}""",
                "vie", KNOWN);
        assertEquals("vie", d.name().getString());
        assertEquals(4, d.parts().size());
        assertEquals(2F, d.placement().scale());
        assertEquals(-4, d.placement().x());
    }

    @Test
    void definitionNamesTheFieldAtFault() {
        assertTrue(rejection("[").startsWith("file"));
        assertTrue(rejection("{\"width\":1}").startsWith("version"));
        assertTrue(rejection("{\"version\":1,\"width\":9,\"height\":9,\"parts\":[]}").startsWith("parts"));
        assertTrue(rejection("{\"version\":1,\"width\":9,\"height\":9,\"parts\":[{\"type\":\"video\"}]}")
                .startsWith("parts[0].type"));
        assertTrue(rejection("{\"version\":1,\"width\":9,\"height\":9,\"parts\":[{\"type\":\"bar\",\"value\":\"mana\"}]}")
                .startsWith("parts[0].value"));
    }

    @Test
    void replacesListsKnownVanillaParts() {
        String start = "{\"version\":1,\"width\":10,\"height\":10,\"parts\":[{\"type\":\"text\",\"text\":\"a\"}],";
        assertEquals(java.util.Set.of("health", "food"),
                Definition.parse(start + "\"replaces\":[\"health\",\"food\"]}", "name", KNOWN).replaces());
        assertTrue(Definition.parse(start + "\"x\":0}", "name", KNOWN).replaces().isEmpty());
        assertThrows(FormatException.class, () -> Definition.parse(start + "\"replaces\":[\"hearts\"]}", "name", KNOWN));
        assertThrows(FormatException.class, () -> Definition.parse(start + "\"replaces\":\"health\"}", "name", KNOWN));
    }
}
