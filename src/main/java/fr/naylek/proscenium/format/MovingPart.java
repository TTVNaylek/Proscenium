package fr.naylek.proscenium.format;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A part of a boss bar or of a card, with its movements; both may be null. */
public record MovingPart(Part part, Motion enter, Motion leave) {
    /** Age of what has always been there. */
    public static final float SETTLED = 100000F;

    /**
     * @param where path of the part, for the error messages
     * @param known which variables exist
     * @throws FormatException if a field is wrong
     */
    public static MovingPart parse(String where, JsonObject json, Names known) {
        JsonObject still = json.deepCopy();
        still.remove("enter");
        still.remove("leave");
        return new MovingPart(Layout.hudPart(where, still, known), motion(where, json, "enter"), motion(where, json, "leave"));
    }

    /** The movement under a key, or null. */
    public static Motion motion(String where, JsonObject json, String key) {
        if (!json.has(key)) {
            return null;
        }
        if (!(json.get(key) instanceof JsonObject object)) {
            throw new FormatException(Json.path(where, key), "expected an object");
        }
        return Motion.parse(Json.path(where, key), object);
    }

    /** Ticks until every part has arrived. */
    public static int entrance(List<MovingPart> parts) {
        return parts.stream().filter(p -> p.enter != null).mapToInt(p -> p.enter.end()).max().orElse(0);
    }

    /** Ticks until every part has left. */
    public static int departure(List<MovingPart> parts) {
        return parts.stream().filter(p -> p.leave != null).mapToInt(p -> p.leave.end()).max().orElse(0);
    }

    /** Where the part is, {@code age} ticks after the beginning and {@code left} after the departure (negative before it). */
    Motion.State state(float age, float left) {
        Motion.State arriving = enter == null ? Motion.State.REST : enter.entering(age);
        return leave == null || left < 0F ? arriving : arriving.and(leave.leaving(left));
    }

    /**
     * Draws the parts, each where its movements put it.
     *
     * @param age  ticks since the beginning
     * @param left ticks since the departure, negative before it
     */
    public static void paint(GuiGraphics g, List<MovingPart> parts, Part.Frame frame, float age, float left) {
        Part.paint(g, parts.stream().map(MovingPart::part).toList(), frame, (index, draw) -> {
            MovingPart moving = parts.get(index);
            moved(g, moving.state(age, left), () -> moving.part().span().apply(frame), draw);
        });
    }

    /**
     * Draws something where a movement puts it, around the current origin. Moves the pose without putting it back.
     *
     * @param span how wide it is, asked for only when it is being uncovered
     */
    public static void moved(GuiGraphics g, Motion.State state, Supplier<Part.Span> span, Runnable draw) {
        if (state.empty()) {
            return;
        }
        PoseStack pose = g.pose();
        pose.translate(state.x(), state.y(), 0F);
        pose.scale(state.scale(), state.scale(), 1F);
        boolean cut = state.shown() < 1F;
        if (cut) {
            uncover(g, span.get(), state);
        }
        g.setColor(1F, 1F, 1F, state.opacity());
        try {
            draw.run();
        } finally {
            g.setColor(1F, 1F, 1F, 1F);
            if (cut) {
                g.disableScissor();
            }
        }
    }

    /** Only lets through the uncovered part. The game wants a rectangle of the screen: the current place gives it. */
    private static void uncover(GuiGraphics g, Part.Span span, Motion.State state) {
        float hidden = span.width() * (1F - state.shown());
        float from = span.left() + switch (state.reveal()) {
            case "left" -> 0F;
            case "right" -> hidden;
            default -> hidden / 2F;
        };
        Matrix4f matrix = g.pose().last().pose();
        float x1 = matrix.transformPosition(new Vector3f(from, 0F, 0F)).x();
        float x2 = matrix.transformPosition(new Vector3f(from + span.width() - hidden, 0F, 0F)).x();
        g.enableScissor(Math.round(x1), 0, Math.round(x2), g.guiHeight());
    }
}
