package fr.naylek.proscenium.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class AnnouncerTest {
    private static String title(Announcer announcer) {
        return announcer.current().map(m -> m.title().getString()).orElse("");
    }

    private static void pass(Announcer announcer, int ticks) {
        for (int i = 0; i < ticks; i++) {
            announcer.tick();
        }
    }

    @Test
    void messagesFollowEachOther() {
        Announcer announcer = Announcer.create(2, 3, 2);
        announcer.show(Component.literal("a"), null);
        announcer.show(Component.literal("b"), null);
        assertEquals("a", title(announcer));
        pass(announcer, 7);
        assertEquals("b", title(announcer));
        pass(announcer, 7);
        assertEquals("", title(announcer));
    }

    @Test
    void sameMessageStaysInsteadOfRepeating() {
        Announcer announcer = Announcer.create(2, 3, 2);
        announcer.show(Component.literal("a"), null);
        pass(announcer, 6);
        announcer.show(Component.literal("a"), null);
        assertEquals(1F, announcer.opacity(0F));
        pass(announcer, 5);
        assertEquals("", title(announcer));
    }

    @Test
    void onlyTheLatestMessagesWait() {
        Announcer announcer = Announcer.create(1, 1, 1);
        for (String text : new String[] {"a", "b", "c", "d", "e"}) {
            announcer.show(Component.literal(text), null);
        }
        pass(announcer, 3);
        assertEquals("c", title(announcer));
    }

    @Test
    void timeStopsWhileCovered() {
        Announcer announcer = Announcer.create(2, 3, 2);
        AtomicBoolean covered = new AtomicBoolean(true);
        announcer.waitWhile(covered::get);
        announcer.show(Component.literal("a"), null);
        pass(announcer, 20);
        assertEquals("", title(announcer));
        covered.set(false);
        assertEquals("a", title(announcer));
        assertEquals(0F, announcer.opacity(0F));
    }
}
