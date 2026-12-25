package fr.naylek.proscenium.moment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.naylek.proscenium.format.FormatException;
import fr.naylek.proscenium.format.Names;
import fr.naylek.proscenium.hud.Anchor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.junit.jupiter.api.Test;

class MomentTest {
    private static final Names KNOWN = Names.of("health"::equals, name -> false);
    private static final Component RAID = Component.translatable("event.minecraft.raid").append(" - ")
            .append(Component.translatable("event.minecraft.raid.raiders_remaining", 3));

    private static BarFile bar(String fields) {
        return BarFile.parse("{\"version\":1,\"width\":200,\"height\":24," + fields
                + "\"parts\":[{\"type\":\"text\",\"text\":\"{boss:name} {boss:percent} {health}\"}]}", "name", KNOWN);
    }

    private static CardFile card(String fields) {
        return CardFile.parse("{\"version\":1,\"width\":200,\"height\":24," + fields
                + "\"parts\":[{\"type\":\"text\",\"text\":\"{card:title}\",\"enter\":{\"opacity\":0,\"delay\":2,\"ticks\":4},"
                + "\"leave\":{\"opacity\":0,\"ticks\":3}}]}", "name", KNOWN);
    }

    private static BossEvent event(Component name, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay) {
        return new BossEvent(UUID.randomUUID(), name, color, overlay) {};
    }

    private static String refused(Runnable parse) {
        return assertThrows(FormatException.class, parse::run).getMessage();
    }

    // ------------------------------------------------------------------------------------------------ which bars
    @Test
    void aBarIsKnownByItsKeyInEveryLanguage() {
        BarFile raid = bar("\"match\":{\"name\":\"event.minecraft.raid\"},");
        assertTrue(raid.match().fits(event(RAID, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10)));
        assertFalse(raid.match().fits(event(Component.literal("Raid"), BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10)));
        // a name decorated by a team or a command
        assertEquals("entity.minecraft.wither", BarFile.key(Component.literal("[").append(
                Component.empty().append(Component.translatable("entity.minecraft.wither")))));
        assertEquals("Old King", BarFile.key(Component.literal("Old ").append("King")));
    }

    @Test
    void everyFieldOfAMatchCounts() {
        BarFile file = bar("\"match\":{\"name\":[\"a\",\"b\"],\"color\":\"red\",\"notches\":0},");
        assertTrue(file.match().fits(event(Component.literal("b"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS)));
        assertFalse(file.match().fits(event(Component.literal("b"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS)));
        assertFalse(file.match().fits(event(Component.literal("b"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6)));
        assertFalse(file.match().fits(event(Component.literal("c"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS)));
        assertTrue(bar("").match().fits(event(RAID, BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_20)));
    }

    @Test
    void theMostPreciseFileGoesFirst() {
        BarFile.Match all = bar("").match();
        BarFile.Match red = bar("\"match\":{\"color\":\"red\"},").match();
        BarFile.Match both = bar("\"match\":{\"color\":\"red\",\"notches\":6},").match();
        BarFile.Match name = bar("\"match\":{\"name\":\"a\"},").match();
        BarFile.Match precise = bar("\"match\":{\"name\":\"a\",\"color\":\"red\"},").match();
        assertEquals(List.of(precise, name, both, red, all),
                Stream.of(all, red, both, name, precise).sorted(BarFile.Match.PRECISION).toList());
    }

    @Test
    void wrongBarsAreRefusedWithTheirField() {
        assertTrue(refused(() -> bar("\"match\":{\"colour\":\"red\"},")).startsWith("match.colour"));
        assertTrue(refused(() -> bar("\"match\":{\"color\":\"orange\"},")).startsWith("match.color"));
        assertTrue(refused(() -> bar("\"match\":{\"notches\":7},")).startsWith("match.notches"));
        assertTrue(refused(() -> bar("\"match\":{\"name\":[]},")).startsWith("match.name"));
        assertTrue(refused(() -> bar("\"shake\":9,")).startsWith("shake"));
        assertTrue(refused(() -> bar("\"y\":4,")).startsWith("y: needs anchor"));
        assertTrue(refused(() -> BarFile.parse("""
                {"version":1,"width":20,"height":4,"parts":[{"type":"text","text":"{card:title}"}]}""", "n", KNOWN))
                .startsWith("parts[0].text"));
    }

    @Test
    void anAnchorGivesABarItsOwnPlace() {
        assertNull(bar("").placement());
        BarFile file = bar("\"anchor\":\"bottom\",\"y\":-50,");
        assertNotNull(file.placement());
        assertEquals(Anchor.BOTTOM, file.placement().anchor());
        assertEquals(-50, file.placement().y());
    }

    // ------------------------------------------------------------------------------------------------ life of a bar
    @Test
    void lostHealthWaitsThenCatchesUp() {
        BarState state = new BarState(1F);
        state.tick(1F);
        assertEquals(0F, state.hit(0F));
        state.tick(0.5F);
        assertEquals(1F, state.hit(0F));
        assertEquals(1F, state.trail(1F));
        for (int i = 0; i < 8; i++) {
            state.tick(0.5F);
        }
        assertEquals(1F, state.trail(1F), "still waiting");
        state.tick(0.5F);
        assertTrue(state.trail(1F) < 1F);
        assertTrue(state.trail(0F) > state.trail(1F), "smooth between two ticks");
        for (int i = 0; i < 60; i++) {
            state.tick(0.5F);
        }
        assertEquals(0.5F, state.trail(1F));
        assertEquals(0F, state.hit(0F));
        state.tick(0.8F);
        assertEquals(0.8F, state.trail(1F), "healing takes the trail along");
        assertEquals(0F, state.hit(0F));
    }

    @Test
    void aBossStillAliveNeverReadsZero() {
        assertEquals(55, new BarState(0.55F).percent());
        assertEquals(100, new BarState(1F).percent());
        assertEquals(41, new BarState(0.401F).percent());
        assertEquals(1, new BarState(0.00001F).percent());
        assertEquals(0, new BarState(0F).percent());
    }

    @Test
    void aBarIsGoneAfterItsDeparture() {
        BarState state = new BarState(1F);
        assertEquals(-1F, state.left(0.5F));
        state.leave();
        assertTrue(state.leaving());
        assertTrue(state.gone(0));
        assertFalse(state.gone(2));
        state.tick(0F);
        state.leave();
        state.tick(0F);
        assertTrue(state.gone(2));
    }

    // ------------------------------------------------------------------------------------------------ cards
    @Test
    void aCardDressesTheTitlesItIsAskedTo() {
        assertFalse(card("").titles().fits(Component.literal("a")));
        assertTrue(card("\"titles\":true,").titles().fits(Component.literal("a")));
        CardFile named = card("\"titles\":[\"boss.one\",\"boss.two\"],");
        assertTrue(named.titles().fits(Component.translatable("boss.two")));
        assertFalse(named.titles().fits(Component.translatable("boss.three")));
        assertTrue(named.titles().precise());
        assertFalse(card("\"titles\":true,").titles().precise());
        assertTrue(refused(() -> card("\"titles\":4,")).startsWith("titles"));
        assertTrue(refused(() -> card("\"hold\":0,")).startsWith("hold"));
        assertTrue(refused(() -> card("\"sample\":3,")).startsWith("sample"));
        assertEquals("A", card("\"sample\":{\"title\":\"A\"},").sampleTitle().getString());
        assertEquals("name", card("").sampleTitle().getString());
    }

    @Test
    void cardsFollowEachOther() {
        CardQueue queue = card("\"hold\":5,").queue();
        CardQueue.Card one = new CardQueue.Card(Component.literal("1"), null);
        CardQueue.Card two = new CardQueue.Card(Component.literal("2"), null);
        queue.show(one);
        queue.show(two);
        queue.show(two);
        assertEquals(-1F, queue.left(0F));
        pass(queue, 11);     // 6 to arrive, 5 there
        assertEquals(0F, queue.left(0F));
        queue.show(one);     // again while it leaves: it stays
        assertEquals(-1F, queue.left(0F));
        pass(queue, 5 + 3);
        assertEquals(two, queue.current());
        assertEquals(0F, queue.age(0F));
        pass(queue, 14);
        assertNull(queue.current());
    }

    @Test
    void onlyTheLastCardsWait() {
        CardQueue queue = card("").queue();
        for (int i = 0; i < 9; i++) {
            queue.show(new CardQueue.Card(Component.literal("" + i), null));
        }
        pass(queue, 6 + 60 + 3);
        assertEquals("6", queue.current().title().getString());
        queue.clear();
        assertNull(queue.current());
    }

    private static void pass(CardQueue queue, int ticks) {
        for (int i = 0; i < ticks; i++) {
            queue.tick();
        }
    }

    // ------------------------------------------------------------------------------------------------ our own files
    @Test
    void theFilesOfTheShowcaseAndTheDocsAreRead() throws IOException {
        Path showcase = Path.of("src/main/resources/assets/proscenium/showcase");
        BarFile bar = BarFile.parse(Files.readString(showcase.resolve("bossbars/every_boss.json")), "n", KNOWN);
        assertEquals(BarFile.Match.ALL, bar.match());
        assertEquals(Anchor.BOTTOM, bar.placement().anchor());
        CardFile card = CardFile.parse(Files.readString(showcase.resolve("cards/every_title.json")), "n", KNOWN);
        assertTrue(card.titles().all());
        BarFile.parse(Files.readString(Path.of("docs/examples/bossbars/wither.json")), "n", KNOWN);
        CardFile.parse(Files.readString(Path.of("docs/examples/cards/arrival.json")), "n", KNOWN);
    }
}
