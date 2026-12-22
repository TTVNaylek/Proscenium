package fr.naylek.proscenium.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.hud.Anchor;
import fr.naylek.proscenium.screen.ActionSpec.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ScreenModelTest {
    private static final Map<String, Object> VALUES = Map.of("health", 5.5, "max_health", 20.0, "name", "Ada", "day", 3.0,
            "time", "12:00", "biome_name", "Plains");
    private static final Predicate<String> KNOWN = VALUES::containsKey;
    private static final List<String> RUN = new ArrayList<>();

    static {
        ScreenActions.register(ResourceLocation.parse("test:say"),
                ActionSpec.none().required("text", Type.TEXT).optional("times", Type.NUMBER),
                c -> RUN.add(c.arguments().get("text").getAsString()));
        ScreenActions.register(ResourceLocation.parse("test:fail"), c -> {
            throw new IllegalStateException("on purpose");
        });
    }

    private static ScreenModel parse(String fields) {
        return ScreenModel.parse("{\"version\":1,\"panel\":{\"width\":200,\"height\":100}" + (fields.isEmpty() ? "" : ",") + fields
                + "}", "fallback", KNOWN);
    }

    private static String button(String id, String actions) {
        return "{\"id\":\"" + id + "\",\"width\":50,\"label\":\"x\",\"actions\":[" + actions + "]}";
    }

    private static String rejection(String fields) {
        return assertThrows(FormatException.class, () -> parse(fields)).getMessage();
    }

    private static String actionRejection(String action) {
        return rejection("\"buttons\":[" + button("a", action) + "]");
    }

    @Test
    void examplesOfTheDocumentationAreValid() throws Exception {
        ScreenModel camp = ScreenModel.parse(Files.readString(Path.of("docs/examples/screens/camp.json")), "camp", KNOWN);
        assertEquals("Camp", camp.name().getString());
        assertEquals(4, camp.buttons().size());
        assertEquals("example:letter", camp.buttons().get(0).actions().get(0).target().toString());
        assertEquals("key.keyboard.k", camp.key().defaultKey());
        ScreenModel letter = ScreenModel.parse(Files.readString(Path.of("docs/examples/screens/letter.json")), "letter", KNOWN);
        assertEquals("message", letter.inputs().get(0).id());
        String guide = Files.readString(Path.of("docs/wiki/Custom-Screens.md")).replace("\r", "");
        int start = guide.indexOf("```json\n") + 8;
        assertEquals(2, ScreenModel.parse(guide.substring(start, guide.indexOf("```", start)), "camp", KNOWN).buttons().size());
    }

    @Test
    void defaultsAreSafe() {
        ScreenModel screen = parse("");
        assertEquals("fallback", screen.name().getString());
        assertEquals("dim", screen.background());
        assertEquals(Anchor.CENTER, screen.panel().anchor());
        assertTrue(screen.closeOnEscape() && !screen.pause());
        assertNull(screen.key());
    }

    @Test
    void errorsNameTheFieldAtFault() {
        assertTrue(assertThrows(FormatException.class, () -> ScreenModel.parse("{\"version\":1}", "a", KNOWN)).getMessage()
                .startsWith("panel: missing"));
        assertTrue(rejection("\"parts\":[{\"type\":\"video\"}]").startsWith("parts[0].type"));
        assertTrue(rejection("\"parts\":[{\"type\":\"text\",\"text\":\"{mana}\"}]").startsWith("parts[0].text"));
        assertTrue(rejection("\"parts\":[{\"type\":\"text\",\"text\":\"a\",\"scale\":9}]").startsWith("parts[0].scale"));
        assertTrue(rejection("\"buttons\":[" + button("a", "{\"do\":\"close\"}") + "," + button("a", "{\"do\":\"close\"}") + "]")
                .startsWith("buttons[1].id"));
        assertTrue(rejection("\"buttons\":[{\"id\":\"a\",\"width\":5,\"label\":\"x\",\"when\":{\"var\":\"mana\",\"is\":1}}]")
                .startsWith("buttons[0].when.var"));
        assertTrue(rejection("\"key\":{\"default\":\"K\"}").startsWith("key.default"));
        assertTrue(rejection("\"key\":{\"label\":\"a:b\"}").startsWith("key.label"));
    }

    @Test
    void actionsAreCheckedWhenRead() {
        assertTrue(actionRejection("{\"do\":\"explode\"}").startsWith("buttons[0].actions[0].do: unknown action explode"));
        assertTrue(actionRejection("{\"do\":\"link\",\"url\":\"http://a.b\"}").startsWith("buttons[0].actions[0].url"));
        assertTrue(actionRejection("{\"do\":\"command\",\"command\":\"/list\"}").startsWith("buttons[0].actions[0].command"));
        assertTrue(actionRejection("{\"do\":\"open_screen\",\"screen\":\"A b\"}").startsWith("buttons[0].actions[0].screen"));
        assertTrue(actionRejection("{\"do\":\"test:say\"}").startsWith("buttons[0].actions[0].text: missing"));
        assertTrue(actionRejection("{\"do\":\"test:say\",\"text\":\"a\",\"times\":\"2\"}").startsWith("buttons[0].actions[0].times"));
        assertTrue(actionRejection("{\"do\":\"test:say\",\"text\":\"a\",\"extra\":1}").startsWith("buttons[0].actions[0].extra"));
        assertTrue(actionRejection("{\"do\":\"close\"},".repeat(8) + "{\"do\":\"close\"}").startsWith("buttons[0].actions"));
    }

    @Test
    void aScreenThatIgnoresEscapeNeedsAWayOut() {
        assertTrue(rejection("\"closeOnEscape\":false").startsWith("closeOnEscape"));
        assertTrue(rejection("\"closeOnEscape\":false,\"buttons\":[" + button("a", "{\"do\":\"command\",\"command\":\"list\"}") + "]")
                .startsWith("closeOnEscape"));
        parse("\"closeOnEscape\":false,\"buttons\":[" + button("a", "{\"do\":\"back\"}") + "]");
    }

    @Test
    void textFieldsAreVariablesOfTheirScreen() {
        String field = "{\"type\":\"input\",\"id\":\"team\",\"width\":80}";
        String say = "{\"do\":\"test:say\",\"text\":\"{input:team} by {name}\"}";
        // the button reads the field even though a text using it comes first
        ScreenModel screen = parse("\"parts\":[{\"type\":\"text\",\"text\":\"{input:team}\"}," + field + "],\"buttons\":["
                + button("a", say) + "]");
        Map<String, Object> values = new HashMap<>(VALUES);
        values.put("input:team", "{health}");   // typed braces stay text
        RUN.clear();
        ActionCall.run(screen.buttons().get(0).actions(), values::get, null, null, (call, e) -> RUN.add(call.where()));
        assertEquals(List.of("{health} by Ada"), RUN);
        assertTrue(actionRejection(say).startsWith("buttons[0].actions[0].text"));
        assertTrue(rejection("\"parts\":[" + field + "," + field + "]").startsWith("parts[1].id"));
        assertTrue(rejection("\"parts\":[{\"type\":\"input\",\"id\":\"1\",\"width\":80}]").startsWith("parts[0].id"));
    }

    @Test
    void aFailedActionStopsTheNextOnes() {
        ScreenModel screen = parse("\"buttons\":[" + button("a", "{\"do\":\"test:say\",\"text\":\"one\"},{\"do\":\"test:fail\"},"
                + "{\"do\":\"test:say\",\"text\":\"two\"}") + "]");
        RUN.clear();
        ActionCall.run(screen.buttons().get(0).actions(), VALUES::get, null, null, (call, e) -> RUN.add(call.where()));
        assertEquals(List.of("one", "buttons[0].actions[1]"), RUN);
    }

    @Test
    void actionsKeepTheirNameToThemselves() {
        assertThrows(IllegalStateException.class, () -> ScreenActions.register(ResourceLocation.parse("test:say"), c -> { }));
        assertThrows(IllegalArgumentException.class, () -> ActionSpec.none().required("do", Type.TEXT));
        ActionSpec.none().check("a", JsonParser.parseString("{\"do\":\"x\"}").getAsJsonObject());
    }

    @Test
    void largePanelsShrinkByWholePixels() {
        ScreenModel.Panel panel = new ScreenModel.Panel(Anchor.CENTER, 0, 0, 200, 100, "framed");
        assertEquals(new ScreenLayout(110, 70, 1F), ScreenLayout.of(panel, 420, 240, 2));
        ScreenLayout small = ScreenLayout.of(panel, 150, 90, 4);
        assertEquals(0.75F, small.scale());
        assertEquals(0, small.left());
        assertEquals(0, small.localX(small.left()));
        assertEquals(200, small.localX(150));
    }
}
