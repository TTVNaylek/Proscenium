package fr.naylek.proscenium.format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class MotionTest {
    private static final Names KNOWN = Names.of("health"::equals, name -> false);

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static Motion motion(String text) {
        return Motion.parse("enter", json(text));
    }

    private static String refused(String text) {
        return assertThrows(FormatException.class, () -> motion(text)).getMessage();
    }

    @Test
    void anArrivalStartsAwayAndEndsAtItsPlace() {
        Motion motion = motion("{\"x\":-40,\"y\":8,\"scale\":2,\"opacity\":0,\"reveal\":\"left\",\"delay\":4,\"ticks\":10}");
        for (float age : new float[] {0F, 3F, 4F}) {
            Motion.State start = motion.entering(age);
            assertEquals(-40F, start.x());
            assertEquals(8F, start.y());
            assertEquals(2F, start.scale());
            assertTrue(start.empty());
        }
        Motion.State middle = motion.entering(9F);
        assertTrue(middle.x() > -20F && middle.x() < 0F, "fast at first: more than half way");
        assertEquals(new Motion.State(-0F, 0F, 1F, 1F, "left", 1F), motion.entering(14F));
        assertEquals(1F, motion.entering(100000F).opacity());
        assertEquals(14, motion.end());
    }

    @Test
    void aDepartureStartsAtItsPlaceAndEndsAway() {
        Motion motion = motion("{\"y\":-6,\"opacity\":0,\"delay\":2,\"ticks\":10}");
        assertEquals(1F, motion.leaving(2F).opacity());
        assertTrue(motion.leaving(7F).opacity() > 0.5F, "slow at first");
        assertEquals(0F, motion.leaving(12F).opacity());
        assertEquals(-6F, motion.leaving(50F).y());
        assertEquals(1F, motion.leaving(50F).shown(), "nothing is uncovered without reveal");
    }

    @Test
    void whatLeavesBeforeItHasArrivedKeepsBothMovements() {
        MovingPart part = MovingPart.parse("parts[0]", json("""
                {"type":"image","texture":"a:b.png","width":10,"height":10,
                 "enter":{"x":-10,"opacity":0,"ticks":10},"leave":{"x":6,"opacity":0,"ticks":10}}"""), KNOWN);
        Motion.State state = part.state(5F, 5F);
        assertEquals(-10F * 0.125F + 6F * 0.125F, state.x(), 0.001F);
        assertEquals(0.875F * 0.875F, state.opacity(), 0.001F);
        assertEquals(Motion.State.REST, new MovingPart(part.part(), null, null).state(0F, 3F));
        assertFalse(part.state(MovingPart.SETTLED, -1F).empty());
        assertEquals(10, MovingPart.entrance(List.of(part)));
        assertEquals(0, MovingPart.departure(List.of(new MovingPart(part.part(), null, null))));
    }

    @Test
    void wrongMovementsAreRefusedWithTheirPath() {
        assertTrue(refused("{\"ticks\":0}").startsWith("enter.ticks"));
        assertTrue(refused("{\"ticks\":500}").contains("1 to 100"));
        assertTrue(refused("{\"opacity\":2}").startsWith("enter.opacity"));
        assertTrue(refused("{\"scale\":-1}").startsWith("enter.scale"));
        assertTrue(refused("{\"reveal\":\"top\"}").startsWith("enter.reveal"));
        assertTrue(assertThrows(FormatException.class, () -> MovingPart.parse("parts[2]",
                json("{\"type\":\"text\",\"text\":\"a\",\"leave\":3}"), KNOWN)).getMessage().startsWith("parts[2].leave"));
    }

    @Test
    void movementsAreRefusedElsewhere() {
        String message = assertThrows(FormatException.class,
                () -> Part.parse("parts[0]", json("{\"type\":\"text\",\"text\":\"a\",\"enter\":{\"x\":2}}"), KNOWN)).getMessage();
        assertTrue(message.startsWith("parts[0].enter"), message);
    }

    @Test
    void aLongTextShrinksDownToHalfItsSize() {
        assertEquals(2F, Part.fitted(50, 2F, 0));
        assertEquals(2F, Part.fitted(50, 2F, 100));
        assertEquals(1.5F, Part.fitted(100, 2F, 150));
        assertEquals(1F, Part.fitted(500, 2F, 150));
    }

    @Test
    void fitAndFramesAreChecked() {
        for (String wrong : List.of("{\"type\":\"text\",\"text\":\"a\",\"fit\":20,\"wrap\":20}",
                "{\"type\":\"text\",\"text\":\"a\",\"fit\":-1}",
                "{\"type\":\"image\",\"texture\":\"a:b.png\",\"width\":8,\"height\":8,\"frames\":0}",
                "{\"type\":\"image\",\"texture\":\"a:b.png\",\"width\":8,\"height\":8,\"frames\":2,\"frameMillis\":0}")) {
            assertThrows(FormatException.class, () -> Part.parse("p", json(wrong), KNOWN), wrong);
        }
    }
}
