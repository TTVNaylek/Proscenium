package fr.naylek.proscenium.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Names;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ScreenListTest {
    private static final ScreenLists.Columns COLUMNS = ScreenLists.columns().text("name").number("left").item("result");
    private static final Names KNOWN = Names.of(List.of("health", "test:relic")::contains, "test:relic"::equals);

    static {
        ScreenLists.register(ResourceLocation.parse("test:offers"), COLUMNS, c -> List.of());
    }

    private static List<ScreenLists.Row> rows(String... keys) {
        return List.of(keys).stream().map(k -> ScreenLists.row(k).set("name", "the " + k)).toList();
    }

    private static ListState state(String... keys) {
        ListState state = new ListState(COLUMNS, 50, 20);
        state.update(rows(keys));
        return state;
    }

    private static ScreenModel parse(String list, String more) {
        return ScreenModel.parse("{\"version\":1,\"panel\":{\"width\":200,\"height\":100},\"lists\":[{\"id\":\"offers\","
                + "\"rows\":\"test:offers\",\"width\":80,\"height\":50," + list + "}]" + more + "}", "a", KNOWN);
    }

    private static String rejection(String list, String more) {
        return assertThrows(FormatException.class, () -> parse(list, more)).getMessage();
    }

    private static final String TEXT = "\"parts\":[{\"type\":\"text\",\"text\":\"{row:name} {row:left:1}\"}]";

    @Test
    void theSelectionFollowsItsRow() {
        ListState state = state("a", "b", "c");
        assertEquals("a", state.key());
        assertTrue(state.select(1));
        assertFalse(state.select(1));
        state.update(rows("z", "a", "b", "c"));
        assertEquals("b", state.key());
        assertEquals("the b", state.value("name"));
        // gone: the row that took its place
        state.update(rows("z", "a", "c"));
        assertEquals("c", state.key());
        state.update(rows("z"));
        assertEquals("z", state.key());
        state.update(List.of());
        assertEquals("", state.key());
        assertFalse(state.select(0));
        state.update(rows("a", "b"));
        assertEquals("a", state.key());
        // another content altogether: back to the top
        state.select(1);
        state.update(rows("k", "l", "m", "n"));
        assertEquals("k", state.key());
        assertEquals(0, state.scroll());
    }

    @Test
    void scrollingStaysInsideAndShowsTheSelection() {
        ListState state = state("a", "b", "c", "d", "e");
        assertEquals(50, state.maxScroll());
        state.scrollTo(-5);
        assertEquals(0, state.scroll());
        assertEquals(1, state.at(25));
        assertEquals(-1, state.at(50));
        state.select(4);
        assertEquals(50, state.scroll());
        assertEquals(4, state.at(49));
        assertFalse(state.select(5));
        state.select(2);
        assertEquals(40, state.scroll());
        state.select(0);
        assertEquals(0, state.scroll());
        state.scrollTo(99);
        state.update(rows("a", "b"));
        assertEquals(0, state.scroll());
        assertEquals(-1, state.at(45));
    }

    @Test
    void missingValuesAreEmpty() {
        ListState state = state();
        assertEquals(0.0, state.value("count"));
        assertEquals("", state.value("key"));
        assertEquals("", state.value("name"));
        assertEquals(0.0, state.value("left"));
        assertEquals(0.0, state("a").value("left"));
    }

    @Test
    void rowsMustMatchTheirColumns() {
        ListState state = state("a");
        assertThrows(IllegalArgumentException.class, () -> state.update(rows("b", "b")));
        assertThrows(IllegalArgumentException.class, () -> state.update(List.of(ScreenLists.row("b").set("price", 2))));
        assertThrows(IllegalArgumentException.class, () -> state.update(List.of(ScreenLists.row("b").set("left", "2"))));
        assertEquals("a", state.key());
        assertThrows(IllegalArgumentException.class, () -> COLUMNS.number("left"));
        assertThrows(IllegalArgumentException.class, () -> COLUMNS.number("count"));
        assertThrows(IllegalArgumentException.class, () -> COLUMNS.text("a.b"));
        List<ScreenLists.Row> many = new ArrayList<>(IntStream.range(0, 1200).mapToObj(i -> ScreenLists.row("" + i)).toList());
        state.update(many);
        assertEquals(1000, state.rows().size());
    }

    @Test
    void theRestOfTheFileReadsTheSelectedRow() {
        ScreenModel screen = parse(TEXT, ",\"parts\":[{\"type\":\"item\",\"var\":\"list:offers.result\",\"tooltip\":true},"
                + "{\"type\":\"item\",\"var\":\"test:relic\"}],\"buttons\":[{\"id\":\"a\",\"width\":50,"
                + "\"label\":\"{list:offers.name}\",\"enabled\":{\"var\":\"list:offers.count\",\"above\":0},"
                + "\"actions\":[{\"do\":\"close\"}]}]");
        assertEquals(20, screen.lists().get(0).rowHeight());
        assertTrue(screen.parts().get(0).hover() != null && screen.parts().get(1).hover() == null);
        Map<String, Object> values = Map.of("list:offers.name", "Fiole", "list:offers.count", 2.0);
        assertEquals("Fiole", screen.buttons().get(0).label().apply(values::get));
        assertTrue(screen.buttons().get(0).enabled().test(values::get));
    }

    @Test
    void errorsNameTheirPlace() {
        assertTrue(rejection("\"parts\":[]", "").startsWith("lists[0].parts"));
        assertTrue(rejection("\"rowHeight\":4," + TEXT, "").startsWith("lists[0].rowHeight"));
        assertTrue(rejection("\"parts\":[{\"type\":\"text\",\"text\":\"{row:price}\"}]", "").startsWith("lists[0].parts[0].text"));
        assertTrue(rejection("\"parts\":[{\"type\":\"item\",\"var\":\"row:name\"}]", "")
                .startsWith("lists[0].parts[0].var: row:name is not an item"));
        assertTrue(rejection("\"parts\":[{\"type\":\"item\",\"var\":\"row:result\",\"item\":\"a:b\"}]", "")
                .startsWith("lists[0].parts[0]: only one"));
        // a row only exists inside of its list
        assertTrue(rejection("\"when\":{\"var\":\"row:left\",\"is\":1}," + TEXT, "").startsWith("lists[0].when.var"));
        assertTrue(rejection(TEXT, ",\"parts\":[{\"type\":\"text\",\"text\":\"{row:name}\"}]").startsWith("parts[0].text"));
        assertTrue(rejection(TEXT, ",\"parts\":[{\"type\":\"text\",\"text\":\"{list:other.name}\"}]").startsWith("parts[0].text"));
        assertTrue(assertThrows(FormatException.class, () -> ScreenModel.parse("{\"version\":1,\"panel\":{\"width\":9,\"height\":9},"
                + "\"lists\":[{\"id\":\"a\",\"rows\":\"test:none\"}]}", "a", KNOWN)).getMessage().startsWith("lists[0].rows: no mod"));
    }
}
