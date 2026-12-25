package fr.naylek.proscenium.format;

import com.google.gson.JsonObject;
import java.util.Set;

/**
 * How a part arrives or leaves: what differs from its place at the start of {@code enter} or at the end of {@code leave}.
 * Without any drawing: an age goes in, a {@link State} comes out.
 *
 * @param x       distance from its place
 * @param y       distance from its place
 * @param scale   size at that moment, around the origin of the part
 * @param opacity from 0 to 1
 * @param reveal  side it is uncovered from, empty when it is not
 * @param delay   ticks before the movement starts
 * @param ticks   length
 */
public record Motion(float x, float y, float scale, float opacity, String reveal, int delay, int ticks) {
    /** What to draw: {@code shown} is the uncovered part, from 0 to 1. */
    public record State(float x, float y, float scale, float opacity, String reveal, float shown) {
        /** At its place, whole. */
        public static final State REST = new State(0F, 0F, 1F, 1F, "", 1F);

        /** Both at once, for a part that leaves before it has arrived. */
        public State and(State other) {
            return new State(x + other.x, y + other.y, scale * other.scale, opacity * other.opacity,
                    shown <= other.shown ? reveal : other.reveal, Math.min(shown, other.shown));
        }

        /** Whether nothing would show. */
        public boolean empty() {
            return scale < 0.01F || opacity < 0.01F || shown <= 0F;
        }
    }

    private static final int LONGEST = 100;
    private static final float FARTHEST = 1000F;
    private static final Set<String> SIDES = Set.of("left", "right", "center");

    /**
     * @param where path of the object, for the error messages
     * @throws FormatException if a field is wrong
     */
    public static Motion parse(String where, JsonObject json) {
        String reveal = "";
        if (json.has("reveal")) {
            reveal = Json.oneOf(json, where, "reveal", "center", SIDES);
        }
        return new Motion(range(json, where, "x", 0F, -FARTHEST, FARTHEST), range(json, where, "y", 0F, -FARTHEST, FARTHEST),
                range(json, where, "scale", 1F, 0F, 4F), range(json, where, "opacity", 1F, 0F, 1F), reveal,
                (int) range(json, where, "delay", 0F, 0F, LONGEST), (int) range(json, where, "ticks", 10F, 1F, LONGEST));
    }

    /** Ticks until the movement is over. */
    public int end() {
        return delay + ticks;
    }

    /** Arriving, {@code age} ticks after the beginning: fast at first. */
    public State entering(float age) {
        float left = 1F - progress(age);
        return at(left * left * left);
    }

    /** Leaving, {@code age} ticks after the departure: slow at first. */
    public State leaving(float age) {
        float done = progress(age);
        return at(done * done * done);
    }

    private float progress(float age) {
        return Math.clamp((age - delay) / ticks, 0F, 1F);
    }

    /** {@code away} is 0 at its place and 1 at the other end of the movement. */
    private State at(float away) {
        return new State(x * away, y * away, 1F + (scale - 1F) * away, 1F + (opacity - 1F) * away, reveal,
                reveal.isEmpty() ? 1F : 1F - away);
    }

    private static float range(JsonObject json, String where, String key, float fallback, float min, float max) {
        float value = Json.decimal(json, where, key, fallback);
        if (!(value >= min && value <= max)) {
            throw new FormatException(Json.path(where, key), "expected a number from " + plain(min) + " to " + plain(max));
        }
        return value;
    }

    private static String plain(float limit) {
        return Integer.toString((int) limit);
    }
}
