package fr.naylek.proscenium.speech;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.Anchor;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpeechTest {
    private static final Names KNOWN = Names.of("health"::equals, name -> false);

    private static BubbleFile file(String fields) {
        return BubbleFile.parse("{\"version\":1,\"text\":{}" + fields + "}", KNOWN);
    }

    private static String refused(String fields) {
        return assertThrows(FormatException.class, () -> file(fields)).getMessage();
    }

    private static Speech speech(float speed, int hold, int perPage, String... lines) {
        Speech speech = new Speech(speed, hold, perPage, 3);
        speech.say(List.of(lines));
        return speech;
    }

    private static void ticks(Speech speech, int count) {
        for (int i = 0; i < count; i++) {
            assertTrue(speech.tick());
        }
    }

    // ------------------------------------------------------------------------------------------------ files
    @Test
    void aFileNeedsAlmostNothing() {
        BubbleFile file = file("");
        assertEquals(12, file.distance());
        assertEquals(1.5F, file.speed());
        assertEquals(0F, file.enter().entering(0F).opacity());
        assertEquals(1F, file.enter().entering(5F).opacity());
        assertEquals(4, file.leave().end());
        assertTrue(refused(",\"text\":3").startsWith("text"));
        assertThrows(FormatException.class, () -> BubbleFile.parse("{\"version\":1}", KNOWN));
    }

    @Test
    void theVariablesAreThoseOfTheBubbleAndOfTheFile() {
        String part = ",\"parts\":[{\"type\":\"text\",\"anchor\":\"bottom_right\",\"text\":\"%s\"}]";
        assertEquals(Anchor.BOTTOM_RIGHT, file(part.formatted("{bubble:name} {bubble:page} {health}")).parts().get(0).anchor());
        assertTrue(refused(part.formatted("{bubble:job}")).contains("unknown variable"));
        BubbleFile file = file(part.formatted("{bubble:job}") + ",\"values\":{\"job\":\"Smith\"}");
        assertEquals("Smith", file.values().get("job").getString());
        assertTrue(refused(",\"values\":{\"page\":\"1\"}").startsWith("values.page"));
        assertTrue(refused(",\"values\":{\"A b\":\"1\"}").startsWith("values.A b"));
        assertTrue(refused(",\"values\":{\"job\":4}").startsWith("values.job"));
    }

    @Test
    void wrongFieldsAreNamed() {
        String frame = ",\"frame\":{\"texture\":\"a:b.png\",\"textureWidth\":48,\"textureHeight\":48,";
        assertEquals(12, file(frame + "\"border\":8,\"top\":12}").frame().top());
        assertEquals(8, file(frame + "\"border\":8,\"top\":12}").frame().bottom());
        assertTrue(refused(frame + "\"border\":24}").startsWith("frame.border"));
        assertTrue(refused(",\"tail\":{\"texture\":\"a:b.png\",\"width\":8}").startsWith("tail.height"));
        assertTrue(refused(",\"enter\":{\"reveal\":\"left\"}").startsWith("enter.reveal"));
        assertTrue(refused(",\"distance\":33").startsWith("distance"));
        assertTrue(refused(",\"speed\":-1").startsWith("speed"));
        assertTrue(refused(",\"parts\":[{\"type\":\"text\",\"text\":\"a\",\"enter\":{}}]").startsWith("parts[0].enter"));
        assertTrue(refused(",\"parts\":[{\"type\":\"item\",\"item\":\"a:b\",\"tooltip\":true}]").startsWith("parts[0].tooltip"));
    }

    // ------------------------------------------------------------------------------------------------ speaking
    @Test
    void lettersComeOneByOneThenThePageStays() {
        Speech speech = speech(2F, 10, 2, "abc", "de");
        assertEquals(List.of(), speech.shown(0F));
        ticks(speech, 1);
        assertEquals(List.of("ab"), speech.shown(0F));
        assertEquals(List.of("abc"), speech.shown(0.5F));
        ticks(speech, 1);
        assertEquals(List.of("abc", "d"), speech.shown(0F));
        assertFalse(speech.done());
        ticks(speech, 1);
        assertTrue(speech.done());
        // 10 ticks, and 1.2 for each of the 5 letters
        ticks(speech, 15);
        assertFalse(speech.leaving());
        ticks(speech, 1);
        assertTrue(speech.leaving());
        ticks(speech, 2);
        assertEquals(2.5F, speech.left(0.5F));
        assertFalse(speech.tick());
    }

    @Test
    void aLetterOutsideTheBasicPlaneIsNeverCutInHalf() {
        Speech speech = speech(1F, 0, 1, "a\uD83D\uDD25b");
        ticks(speech, 2);
        assertEquals(List.of("a\uD83D\uDD25"), speech.shown(0F));
    }

    @Test
    void pagesTurnByThemselvesOrOnDemand() {
        Speech speech = speech(1F, 0, 2, "ab", "cd", "ef");
        assertEquals(2, speech.pages().size());
        assertTrue(speech.advance());
        assertTrue(speech.done());
        assertEquals(1, speech.page());
        assertTrue(speech.advance());
        assertEquals(2, speech.page());
        assertFalse(speech.done());
        ticks(speech, 2);
        assertTrue(speech.done());
        assertFalse(speech.advance());
        assertFalse(speech.leaving());

        Speech alone = speech(0F, 5, 1, "a", "b");
        assertTrue(alone.done());
        ticks(alone, 6);
        assertEquals(2, alone.page());
    }

    @Test
    void anotherTextDoesNotStartTheBubbleAgain() {
        Speech speech = speech(1F, 0, 2, "ab");
        ticks(speech, 2);
        speech.say(List.of("cd"));
        assertEquals(2F, speech.age(0F));
        assertEquals(List.of(), speech.shown(0F));
        speech.close();
        assertFalse(speech.advance());
        speech.say(List.of());
        assertEquals(List.of(""), speech.pages().get(0));
    }
}
