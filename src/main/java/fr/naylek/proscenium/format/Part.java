package fr.naylek.proscenium.format;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * One thing drawn inside an element, at {@code x, y}, when its condition allows. {@code spoken} is what the narrator reads,
 * {@code hover} the item whose tooltip shows under the pointer; both may be null. {@code span} is how wide it is.
 */
public record Part(int x, int y, Condition when, Drawing drawing, Function<Frame, String> spoken, Function<Frame, ItemStack> hover,
        Function<Frame, Span> span) {
    /** Side of an item, in interface pixels. */
    private static final int ITEM = 16;

    /** What the drawing reads. */
    public record Frame(Function<String, Object> values, net.minecraft.client.player.AbstractClientPlayer player, Font font,
            boolean sample) {}

    @FunctionalInterface
    public interface Drawing {
        void draw(GuiGraphics graphics, Frame frame);
    }

    /** Width of a drawing and where it starts, counted from the {@code x} of the part. */
    public record Span(float left, float width) {}

    /** Draws a part, or not, once its place is set. */
    @FunctionalInterface
    public interface Painter {
        void paint(int index, Runnable draw);
    }

    private static final Set<String> DIRECTIONS = Set.of("right", "left", "up", "down");
    private static final Set<String> ALIGNMENTS = Set.of("left", "center", "right");

    /** Whether a point, counted from where {@code x, y} start, is on the item whose tooltip shows. */
    public boolean hovers(double pointX, double pointY) {
        return hover != null && pointX >= x && pointX < x + ITEM && pointY >= y && pointY < y + ITEM;
    }

    /**
     * Draws the parts whose condition holds. In the editor they are drawn with sample values, and parts with a condition that
     * share a place are alternatives (a text for each state, an icon for each biome): only one of them is drawn there, the
     * first whose condition holds for the sample values, or the first of all.
     *
     * @param painter called for each part to draw, with its index in the list
     */
    public static void paint(GuiGraphics graphics, List<Part> parts, Frame frame, Painter painter) {
        Map<Long, Part> chosen = new HashMap<>();
        if (frame.sample()) {
            for (Part part : parts) {
                if (part.when() == Condition.ALWAYS) {
                    continue;
                }
                Part current = chosen.get(part.place());
                if (current == null || !current.when().test(frame.values()) && part.when().test(frame.values())) {
                    chosen.put(part.place(), part);
                }
            }
        }
        PoseStack pose = graphics.pose();
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            boolean drawn = !frame.sample() ? part.when().test(frame.values())
                    : part.when() == Condition.ALWAYS || chosen.get(part.place()) == part;
            if (!drawn) {
                continue;
            }
            pose.pushPose();
            pose.translate(part.x(), part.y(), 0F);
            painter.paint(i, () -> part.drawing().draw(graphics, frame));
            pose.popPose();
        }
    }

    private long place() {
        return (long) x << 32 | y & 0xFFFFFFFFL;
    }

    public static Part parse(String where, JsonObject json, Names known) {
        int x = Json.integer(json, where, "x", 0);
        int y = Json.integer(json, where, "y", 0);
        Condition when = json.has("when") ? Condition.parse(Json.path(where, "when"), json.get("when"), known)
                : Condition.ALWAYS;
        String type = Json.string(json, where, "type");
        for (String movement : List.of("enter", "leave")) {
            if (json.has(movement)) {
                throw new FormatException(Json.path(where, movement), "only in boss bars and cards");
            }
        }
        return switch (type) {
            case "text" -> {
                Function<Function<String, Object>, String> content = content(where, json, known);
                Text text = Text.parse(where, json, content);
                yield new Part(x, y, when, text::draw, frame -> content.apply(frame.values()), null, text::span);
            }
            case "image" -> new Part(x, y, when, image(where, json), null, null, wide(Json.integer(json, where, "width")));
            case "bar" -> new Part(x, y, when, bar(where, json, known), null, null, wide(Json.integer(json, where, "width")));
            case "item" -> {
                Function<Frame, ItemStack> stack = stack(where, json, known);
                boolean count = Json.bool(json, where, "count", false);
                yield new Part(x, y, when, (g, frame) -> render(g, frame, stack.apply(frame), count),
                        frame -> Template.itemName(stack.apply(frame)), Json.bool(json, where, "tooltip", false) ? stack : null, wide(ITEM));
            }
            default -> throw new FormatException(Json.path(where, "type"), "unknown type " + type);
        };
    }

    private static Function<Function<String, Object>, String> content(String where, JsonObject json, Predicate<String> known) {
        String key = Json.optionalString(json, where, "translate", null);
        return key != null ? Template.translated(key, known)
                : Template.parse(Json.path(where, "text"), Json.string(json, where, "text"), known)::fill;
    }

    private static Function<Frame, Span> wide(int width) {
        Span span = new Span(0F, width);
        return frame -> span;
    }

    /** A text part. {@code wrap} and {@code fit} are widths, 0 for none. */
    private record Text(Function<Function<String, Object>, String> content, int color, boolean shadow, String align, int wrap,
            int fit, float scale) {
        private static final String CUT = "...";

        /** What is written on one line, and how big. */
        private record Line(String text, float scale) {}

        static Text parse(String where, JsonObject json, Function<Function<String, Object>, String> content) {
            int wrap = Json.integer(json, where, "wrap", 0);
            if (wrap < 0) {
                throw new FormatException(Json.path(where, "wrap"), "must be above zero");
            }
            int fit = Json.integer(json, where, "fit", 0);
            if (fit < 0) {
                throw new FormatException(Json.path(where, "fit"), "must be above zero");
            }
            if (wrap > 0 && fit > 0) {
                throw new FormatException(Json.path(where, "fit"), "not with wrap");
            }
            float scale = Json.decimal(json, where, "scale", 1F);
            if (scale < 0.5F || scale > 4F) {
                throw new FormatException(Json.path(where, "scale"), "expected a number from 0.5 to 4");
            }
            return new Text(content, Json.color(json, where, "color", 0xFFFFFFFF), Json.bool(json, where, "shadow", true),
                    Json.oneOf(json, where, "align", "left", ALIGNMENTS), wrap, fit, scale);
        }

        /** The text as it fits: smaller, down to half its size, then cut. */
        private Line line(Font font, String text) {
            float size = fitted(font.width(text), scale, fit);
            if (fit > 0 && font.width(text) * size > fit) {
                int room = Math.max(0, (int) (fit / size) - font.width(CUT));
                return new Line(font.plainSubstrByWidth(text, room).stripTrailing() + CUT, size);
            }
            return new Line(text, size);
        }

        void draw(GuiGraphics g, Frame frame) {
            Font font = frame.font();
            String text = content.apply(frame.values());
            g.pose().pushPose();
            if (wrap == 0) {
                Line line = line(font, text);
                // a smaller text stays in the middle of the height it would have had
                g.pose().translate(0F, (scale - line.scale()) * font.lineHeight / 2F, 0F);
                g.pose().scale(line.scale(), line.scale(), 1F);
                g.drawString(font, line.text(), shift(align, font.width(line.text())), 0, color, shadow);
            } else {
                g.pose().scale(scale, scale, 1F);
                int y = 0;
                for (FormattedCharSequence line : lines(font, text)) {
                    g.drawString(font, line, shift(align, font.width(line)), y, color, shadow);
                    y += font.lineHeight;
                }
            }
            g.pose().popPose();
        }

        private List<FormattedCharSequence> lines(Font font, String text) {
            return font.split(FormattedText.of(text), Math.max(1, (int) (wrap / scale)));
        }

        Span span(Frame frame) {
            Font font = frame.font();
            String text = content.apply(frame.values());
            Line line = wrap == 0 ? line(font, text) : new Line(text, scale);
            int width = wrap == 0 ? font.width(line.text()) : lines(font, text).stream().mapToInt(font::width).max().orElse(0);
            // one more pixel for the shadow
            return new Span(shift(align, width) * line.scale(), (width + 1) * line.scale());
        }
    }

    /** Scale of a text of this width so that it takes at most {@code fit} pixels, but never under half of {@code scale}. */
    static float fitted(int width, float scale, int fit) {
        return fit <= 0 || width * scale <= fit ? scale : Math.max(scale / 2F, (float) fit / width);
    }

    private static int shift(String align, int width) {
        return align.equals("center") ? -width / 2 : align.equals("right") ? -width : 0;
    }

    private static Drawing image(String where, JsonObject json) {
        ResourceLocation texture = Json.location(json, where, "texture");
        int width = Json.integer(json, where, "width");
        int height = Json.integer(json, where, "height");
        int u = Json.integer(json, where, "u", 0);
        int v = Json.integer(json, where, "v", 0);
        int sheetW = Json.integer(json, where, "textureWidth", width);
        int frames = Json.integer(json, where, "frames", 1);
        if (frames < 1 || frames > 256) {
            throw new FormatException(Json.path(where, "frames"), "expected a number from 1 to 256");
        }
        int frameMillis = Json.integer(json, where, "frameMillis", 100);
        if (frameMillis < 1) {
            throw new FormatException(Json.path(where, "frameMillis"), "must be above zero");
        }
        int sheetH = Json.integer(json, where, "textureHeight", height * frames);
        return (g, frame) -> {
            int current = frames == 1 ? 0 : (int) (Util.getMillis() / frameMillis % frames);
            blend();
            g.blit(texture, 0, 0, u, v + current * height, width, height, sheetW, sheetH);
        };
    }

    /** What the game drew just before may have left translucent images opaque. */
    private static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static Drawing bar(String where, JsonObject json, Predicate<String> known) {
        var value = Json.amount(Json.path(where, "value"), json.get("value"), known);
        var max = Json.amount(Json.path(where, "max"), json.get("max"), known);
        int width = Json.integer(json, where, "width");
        int height = Json.integer(json, where, "height");
        int color = Json.color(json, where, "color", 0xFFFFFFFF);
        int background = Json.color(json, where, "background", 0);
        ResourceLocation texture = json.has("texture") ? Json.location(json, where, "texture") : null;
        String direction = Json.oneOf(json, where, "direction", "right", DIRECTIONS);
        return (g, frame) -> {
            double top = max.apply(frame.values());
            double part = top > 0 ? Math.clamp(value.apply(frame.values()) / top, 0.0, 1.0) : 0.0;
            if (background != 0) {
                g.fill(0, 0, width, height, background);
            }
            boolean vertical = direction.equals("up") || direction.equals("down");
            int filled = (int) Math.round(part * (vertical ? height : width));
            if (filled <= 0) {
                return;
            }
            int left = direction.equals("left") ? width - filled : 0;
            int up = direction.equals("up") ? height - filled : 0;
            int w = vertical ? width : filled;
            int h = vertical ? filled : height;
            if (texture != null) {   // l'image garde sa place : la jauge en découvre une partie
                blend();
                g.blit(texture, left, up, left, up, w, h, width, height);
            } else {
                g.fill(left, up, left + w, up + h, color);
            }
        };
    }

    /** The item to draw: a fixed one, one the player wears or holds, or the value of a variable. */
    private static Function<Frame, ItemStack> stack(String where, JsonObject json, Names known) {
        String variable = Json.optionalString(json, where, "var", null);
        if (variable != null) {
            if (json.has("item") || json.has("slot")) {
                throw new FormatException(where, "only one of item, slot and var");
            }
            if (!known.item(variable)) {
                throw new FormatException(Json.path(where, "var"),
                        known.test(variable) ? variable + " is not an item" : "unknown variable " + variable);
            }
            return frame -> frame.values().apply(variable) instanceof ItemStack stack ? stack : ItemStack.EMPTY;
        }
        String slotName = Json.optionalString(json, where, "slot", null);
        if (slotName != null) {
            EquipmentSlot slot = switch (slotName) {
                case "mainhand" -> EquipmentSlot.MAINHAND;
                case "offhand" -> EquipmentSlot.OFFHAND;
                case "head" -> EquipmentSlot.HEAD;
                case "chest" -> EquipmentSlot.CHEST;
                case "legs" -> EquipmentSlot.LEGS;
                case "feet" -> EquipmentSlot.FEET;
                default -> throw new FormatException(Json.path(where, "slot"),
                        "expected mainhand, offhand, head, chest, legs or feet");
            };
            // dans l'éditeur, un emplacement vide montrerait du vide
            return frame -> {
                ItemStack worn = frame.player().getItemBySlot(slot);
                return worn.isEmpty() && frame.sample() ? new ItemStack(sample(slot)) : worn;
            };
        }
        ResourceLocation id = Json.location(json, where, "item");
        return frame -> new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    /** What the editor shows for an empty slot. */
    private static Item sample(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> Items.IRON_HELMET;
            case CHEST -> Items.IRON_CHESTPLATE;
            case LEGS -> Items.IRON_LEGGINGS;
            case FEET -> Items.IRON_BOOTS;
            case OFFHAND -> Items.SHIELD;
            default -> Items.IRON_SWORD;
        };
    }

    private static void render(GuiGraphics g, Frame frame, ItemStack stack, boolean count) {
        if (stack.isEmpty()) {
            return;
        }
        g.renderItem(stack, 0, 0);
        if (count) {
            g.renderItemDecorations(frame.font(), stack, 0, 0);
        }
    }
}
