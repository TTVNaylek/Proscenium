package fr.naylek.proscenium.screen;

/** Where a choice stands in time: the cards arrive, wait, then leave once one is picked. In ticks, without any drawing. */
final class ChoiceState {
    /** Even without a movement, a double click must not pick a card that has just appeared. */
    private static final int SHORTEST = 5;

    private final int entrance;
    private final int stagger;
    private final int departure;
    private int age;
    /** The card picked, -1 before that. */
    private int picked = -1;
    private int left;
    private boolean shown;

    /**
     * @param entrance  ticks a card takes to arrive
     * @param stagger   ticks between a card and the next
     * @param departure ticks the cards take to leave
     */
    ChoiceState(int entrance, int stagger, int departure) {
        this.entrance = entrance;
        this.stagger = stagger;
        this.departure = departure;
    }

    /** The cards arrive again. */
    void restart() {
        age = 0;
        left = 0;
        picked = -1;
    }

    /** Whether the row shows; it arrives each time it appears. */
    void show(boolean visible) {
        if (visible && !shown) {
            restart();
        }
        shown = visible;
    }

    /** Lets a tick pass; true when the actions of the card picked are due. */
    boolean tick() {
        age++;
        if (picked < 0) {
            return false;
        }
        left++;
        return due();
    }

    /** Whether every card has arrived. */
    boolean ready(int count) {
        return age >= Math.max(SHORTEST, entrance == 0 ? 0 : entrance + stagger * (count - 1));
    }

    /** Picks a card, once every card has arrived and if none is picked yet. */
    boolean pick(int index, int count) {
        if (!shown || picked >= 0 || index < 0 || index >= count || !ready(count)) {
            return false;
        }
        picked = index;
        left = 0;
        return true;
    }

    boolean due() {
        return picked >= 0 && left >= departure;
    }

    int picked() {
        return picked;
    }

    /** Age of a card, which may be negative while it waits for its turn. */
    float age(int index, float partialTick) {
        return age + partialTick - index * stagger;
    }

    /** Ticks since a card was picked, negative before that. */
    float left(float partialTick) {
        return picked < 0 ? -1F : left + partialTick;
    }
}
