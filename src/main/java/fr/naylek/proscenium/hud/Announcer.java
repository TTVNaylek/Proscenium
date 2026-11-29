package fr.naylek.proscenium.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Messages shown one after the other for a short time, such as a title when the player enters a place. The mod draws them
 * with a {@link HudElement} of its own, so that the player places, sizes and styles them in the editor; the announcer keeps
 * the queue and the timing. The library advances it every client tick and empties it when the player leaves the world.
 * <p>
 * Use from the client thread.
 */
public final class Announcer {
    /** Messages waiting behind the current one; beyond that the oldest is dropped. */
    private static final int WAITING = 3;
    private static final List<Announcer> ALL = new CopyOnWriteArrayList<>();

    /**
     * A message.
     *
     * @param title    main line
     * @param subtitle second line, or null
     */
    public record Message(Component title, @Nullable Component subtitle) {
        /** Checks that there is a title. */
        public Message {
            Objects.requireNonNull(title, "title");
        }
    }

    private final int enter;
    private final int hold;
    private final int leave;
    private final Deque<Message> waiting = new ArrayDeque<>();
    private BooleanSupplier covered = () -> false;
    private Message current;
    private int age;

    private Announcer(int enter, int hold, int leave) {
        this.enter = enter;
        this.hold = hold;
        this.leave = leave;
    }

    /**
     * Creates an announcer, once per kind of message: it lives as long as the game.
     *
     * @param enterTicks ticks to appear
     * @param holdTicks  ticks fully shown
     * @param leaveTicks ticks to disappear
     * @return the announcer
     * @throws IllegalArgumentException if a duration is not positive
     */
    public static Announcer create(int enterTicks, int holdTicks, int leaveTicks) {
        if (enterTicks <= 0 || holdTicks <= 0 || leaveTicks <= 0) {
            throw new IllegalArgumentException("Durations must be positive");
        }
        Announcer announcer = new Announcer(enterTicks, holdTicks, leaveTicks);
        ALL.add(announcer);
        return announcer;
    }

    /**
     * Keeps messages back while something else covers the screen, such as a loading overlay.
     *
     * @param condition true while nothing may be shown and time must not pass
     */
    public void waitWhile(BooleanSupplier condition) {
        covered = Objects.requireNonNull(condition);
    }

    /**
     * Shows a message after those already waiting. Showing the current message again keeps it on screen instead.
     *
     * @param title    main line
     * @param subtitle second line, or null
     */
    public void show(Component title, @Nullable Component subtitle) {
        Message message = new Message(title, subtitle);
        if (current == null) {
            current = message;
            age = 0;
        } else if (message.equals(current)) {
            age = Math.min(age, enter);
        } else if (!message.equals(waiting.peekLast())) {
            waiting.addLast(message);
            if (waiting.size() > WAITING) {
                waiting.removeFirst();
            }
        }
    }

    /**
     * Message to draw now.
     *
     * @return the message, empty if there is none or the screen is covered
     */
    public Optional<Message> current() {
        return covered.getAsBoolean() ? Optional.empty() : Optional.ofNullable(current);
    }

    /**
     * How far the current message has appeared, for movements: it stays at 1 while leaving.
     *
     * @param partialTick fraction of the current tick
     * @return from 0 to 1, fast at first
     */
    public float entrance(float partialTick) {
        float left = 1F - Mth.clamp((age + partialTick) / enter, 0F, 1F);
        return 1F - left * left * left;
    }

    /**
     * Opacity of the current message, rising while it appears and falling while it leaves.
     *
     * @param partialTick fraction of the current tick
     * @return from 0 to 1
     */
    public float opacity(float partialTick) {
        float time = age + partialTick;
        return Mth.clamp(Math.min(time / enter, (enter + hold + leave - time) / leave), 0F, 1F);
    }

    /** Forgets every message. */
    public void clear() {
        current = null;
        waiting.clear();
    }

    void tick() {
        if (current != null && !covered.getAsBoolean() && ++age >= enter + hold + leave) {
            current = waiting.pollFirst();
            age = 0;
        }
    }

    static void tickAll() {
        ALL.forEach(Announcer::tick);
    }

    static void clearAll() {
        ALL.forEach(Announcer::clear);
    }
}
