package fr.naylek.proscenium.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Names;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ScreenChoicesTest {
    private static final Names KNOWN = Names.of("name"::equals, name -> false);
    private static final String CARDS = "\"cards\":[{\"key\":\"a\",\"title\":\"For {name}\",\"cost\":3},{\"key\":\"b\"}],";
    private static final String PARTS = "\"parts\":[{\"type\":\"text\",\"text\":\"{row:title} {row:cost} {row:index} {row:hover}\"}],";
    private static final String CLOSE = "\"actions\":[{\"do\":\"close\"}]";

    static {
        ScreenLists.register(ResourceLocation.parse("test:relics"), ScreenLists.columns().text("title").number("cost"), c -> List.of());
        ScreenLists.register(ResourceLocation.parse("test:taken"), ScreenLists.columns().number("index"), c -> List.of());
    }

    private static ScreenModel parse(String choice, String more) {
        return ScreenModel.parse("{\"version\":1,\"panel\":{\"width\":200,\"height\":100},\"choices\":[{\"id\":\"path\","
                + "\"cardWidth\":60,\"cardHeight\":80," + choice + "}]" + more + "}", "a", KNOWN);
    }

    private static String rejection(String choice) {
        return assertThrows(FormatException.class, () -> parse(choice, "")).getMessage();
    }

    @Test
    void cardsOfTheFileBecomeRows() {
        ScreenModel.Choices choice = parse(CARDS + PARTS + CLOSE, "").choices().get(0);
        List<ScreenLists.Row> rows = choice.written(name -> "Naylek");
        assertEquals(List.of("a", "b"), rows.stream().map(ScreenLists.Row::key).toList());
        ListState state = new ListState(choice.columns(), ScreenModel.CARDS, 1);
        assertTrue(state.update(rows));
        assertEquals("For Naylek", state.value("title"));
        assertEquals(3.0, state.value("cost"));
        assertFalse(state.update(rows));
        state.select(1);
        assertEquals("", state.value("title"));
        assertEquals("b", state.value("key"));
    }

    @Test
    void theRestOfTheFileReadsTheSelectedCard() {
        parse("\"rows\":\"test:relics\"," + PARTS + CLOSE,
                ",\"parts\":[{\"type\":\"text\",\"text\":\"{list:path.title} {list:path.key} {list:path.count}\"}]");
        assertThrows(FormatException.class, () -> parse(CARDS + PARTS + CLOSE,
                ",\"parts\":[{\"type\":\"text\",\"text\":\"{list:path.weight}\"}]"));
        // the only way out of a screen that escape does not close
        parse(CARDS + PARTS + CLOSE, ",\"closeOnEscape\":false");
    }

    @Test
    void aWrongChoiceSaysWhy() {
        assertTrue(rejection(PARTS + CLOSE).contains("either rows or cards"));
        assertTrue(rejection(CARDS + "\"rows\":\"test:relics\"," + PARTS + CLOSE).contains("either rows or cards"));
        assertTrue(rejection("\"rows\":\"test:nothing\"," + PARTS + CLOSE).contains("no mod declares"));
        assertTrue(rejection("\"rows\":\"test:taken\"," + PARTS + CLOSE).contains("index or hover"));
        assertTrue(rejection("\"cards\":[]," + PARTS + CLOSE).startsWith("choices[0]"));
        assertTrue(rejection("\"cards\":[{\"title\":\"x\"}]," + CLOSE).contains("cards[0].key"));
        assertTrue(rejection("\"cards\":[{\"key\":\"a\"},{\"key\":\"a\"}]," + PARTS + CLOSE).contains("already used"));
        assertTrue(rejection("\"cards\":[{\"key\":\"a\",\"v\":1},{\"key\":\"b\",\"v\":\"x\"}]," + CLOSE).contains("cards[1].v"));
        assertTrue(rejection("\"cards\":[{\"key\":\"a\",\"hover\":1}]," + CLOSE).contains("every card already has"));
        assertTrue(rejection("\"cards\":[{\"key\":\"a\",\"Big\":1}]," + CLOSE).contains("cards[0].Big"));
        assertTrue(rejection(CARDS + CLOSE).contains("choices[0].parts"));
        assertTrue(rejection(CARDS + PARTS + "\"gap\":-1," + CLOSE).contains("choices[0].gap"));
        assertTrue(rejection(CARDS + PARTS + "\"stagger\":21," + CLOSE).contains("choices[0].stagger"));
        assertTrue(rejection(CARDS + PARTS + "\"hover\":{\"opacity\":0}," + CLOSE).contains("choices[0].hover"));
        assertTrue(rejection(CARDS + PARTS + "\"actions\":[]").contains("choices[0].actions"));
        assertTrue(assertThrows(FormatException.class, () -> parse(CARDS + PARTS + CLOSE,
                ",\"lists\":[{\"id\":\"path\",\"rows\":\"test:relics\",\"width\":9,\"height\":9,\"parts\":[]}]")).getMessage()
                .contains("already used"));
    }

    private static void pass(ChoiceState time, int ticks) {
        for (int i = 0; i < ticks; i++) {
            assertFalse(time.tick());
        }
    }

    @Test
    void nothingIsPickedBeforeEveryCardHasArrived() {
        ChoiceState time = new ChoiceState(5, 2, 3);
        assertFalse(time.pick(0, 3));
        time.show(true);
        pass(time, 8);
        assertFalse(time.pick(0, 3));
        pass(time, 1);
        assertFalse(time.pick(3, 3));
        assertTrue(time.pick(1, 3));
        assertFalse(time.pick(0, 3));
        assertEquals(1, time.picked());
        pass(time, 2);
        assertTrue(time.tick());
        time.restart();
        assertEquals(-1, time.picked());
        assertFalse(time.pick(0, 3));
    }

    @Test
    void theCardsArriveAgainWhenTheyAppear() {
        ChoiceState time = new ChoiceState(5, 0, 0);
        time.show(true);
        pass(time, 5);
        time.show(true);
        assertEquals(5F, time.age(0, 0F));
        time.show(false);
        assertFalse(time.pick(0, 1));
        time.show(true);
        assertEquals(0F, time.age(0, 0F));
        assertEquals(-1F, time.left(0.5F));
        pass(time, 5);
        assertTrue(time.pick(0, 1));
        assertTrue(time.due());
    }

    @Test
    void cardsWithoutMovementOnlyWaitForADoubleClickToEnd() {
        ChoiceState time = new ChoiceState(0, 4, 0);
        time.show(true);
        pass(time, 4);
        assertFalse(time.pick(7, 8));
        pass(time, 1);
        assertTrue(time.pick(7, 8));
    }
}
