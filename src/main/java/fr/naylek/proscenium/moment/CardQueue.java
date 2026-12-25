package fr.naylek.proscenium.moment;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.network.chat.Component;

/** The cards of one file, one after the other, with the same rules as {@link fr.naylek.proscenium.hud.Announcer}. */
final class CardQueue {
    /** Cards waiting behind the current one; beyond that the oldest is dropped. */
    private static final int WAITING = 3;

    /** The texts of a card; the subtitle may be null. */
    record Card(Component title, Component subtitle) {}

    private final int enter;
    private final int hold;
    private final int leave;
    private final Deque<Card> waiting = new ArrayDeque<>();
    private Card current;
    private int age;

    CardQueue(int enter, int hold, int leave) {
        this.enter = enter;
        this.hold = hold;
        this.leave = leave;
    }

    /** Shows a card after the ones already there. The current one, shown again, stays longer. */
    void show(Card card) {
        if (current == null) {
            current = card;
            age = 0;
        } else if (card.equals(current)) {
            age = Math.min(age, enter);
        } else if (!card.equals(waiting.peekLast())) {
            waiting.addLast(card);
            if (waiting.size() > WAITING) {
                waiting.removeFirst();
            }
        }
    }

    void tick() {
        if (current != null && ++age >= enter + hold + leave) {
            current = waiting.pollFirst();
            age = 0;
        }
    }

    void clear() {
        current = null;
        waiting.clear();
    }

    /** The card to draw, or null. */
    Card current() {
        return current;
    }

    float age(float partialTick) {
        return age + partialTick;
    }

    /** Ticks since the card began to leave, negative before. */
    float left(float partialTick) {
        float left = age + partialTick - enter - hold;
        return left < 0F ? -1F : left;
    }
}
