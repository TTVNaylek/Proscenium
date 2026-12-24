package fr.naylek.proscenium.format;

import com.google.gson.JsonObject;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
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
 * {@code hover} the item whose tooltip shows under the pointer; both may be null.
 */
public record Part(int x, int y, Condition when, Drawing drawing, Function<Frame, String> spoken, Function<Frame, ItemStack> hover) {
    /** Side of an item, in interface pixels. */
    private static final int ITEM = 16;

    /** What the drawing reads. */
    public record Frame(Function<String, Object> values, net.minecraft.client.player.AbstractClientPlayer player, Font font,
            boolean sample) {}

    @FunctionalInterface
    public interface Drawing {
        void draw(GuiGraphics graphics, Frame frame);
    }

    private static final Set<String> DIRECTIONS = Set.of("right", "left", "up", "down");
    private static final Set<String> ALIGNMENTS = Set.of("left", "center", "right");

    /** Whether a point, counted from where {@code x, y} start, is on the item whose tooltip shows. */
    public boolean hovers(double pointX, double pointY) {
        return hover != null && pointX >= x && pointX < x + ITEM && pointY >= y && pointY < y + ITEM;
    }

    public static Part parse(String where, JsonObject json, Names known) {
        int x = Json.integer(json, where, "x", 0);
        int y = Json.integer(json, where, "y", 0);
        Condition when = json.has("when") ? Condition.parse(Json.path(where, "when"), json.get("when"), known)
                : Condition.ALWAYS;
        String type = Json.string(json, where, "type");
        return switch (type) {
            case "text" -> {
                Function<Function<String, Object>, String> content = content(where, json, known);
                yield new Part(x, y, when, text(where, json, content), frame -> content.apply(frame.values()), null);
            }
            case "image" -> new Part(x, y, when, image(where, json), null, null);
            case "bar" -> new Part(x, y, when, bar(where, json, known), null, null);
            case "item" -> {
                Function<Frame, ItemStack> stack = stack(where, json, known);
                boolean count = Json.bool(json, where, "count", false);
                yield new Part(x, y, when, (g, frame) -> render(g, frame, stack.apply(frame), count),
                        frame -> Template.itemName(stack.apply(frame)), Json.bool(json, where, "tooltip", false) ? stack : null);
            }
            default -> throw new FormatException(Json.path(where, "type"), "unknown type " + type);
        };
    }

    private static Function<Function<String, Object>, String> content(String where, JsonObject json, Predicate<String> known) {
        String key = Json.optionalString(json, where, "translate", null);
        return key != null ? Template.translated(key, known)
                : Template.parse(Json.path(where, "text"), Json.string(json, where, "text"), known)::fill;
    }

    private static Drawing text(String where, JsonObject json, Function<Function<String, Object>, String> content) {
        int color = Json.color(json, where, "color", 0xFFFFFFFF);
        boolean shadow = Json.bool(json, where, "shadow", true);
        String align = Json.oneOf(json, where, "align", "left", ALIGNMENTS);
        int wrap = Json.integer(json, where, "wrap", 0);
        if (wrap < 0) {
            throw new FormatException(Json.path(where, "wrap"), "must be above zero");
        }
        float scale = Json.decimal(json, where, "scale", 1F);
        if (scale < 0.5F || scale > 4F) {
            throw new FormatException(Json.path(where, "scale"), "expected a number from 0.5 to 4");
        }
        return (g, frame) -> {
            String text = content.apply(frame.values());
            g.pose().pushPose();
            g.pose().scale(scale, scale, 1F);
            if (wrap == 0) {
                g.drawString(frame.font(), text, shift(align, frame.font().width(text)), 0, color, shadow);
            } else {
                int y = 0;
                for (FormattedCharSequence line : frame.font().split(FormattedText.of(text), Math.max(1, (int) (wrap / scale)))) {
                    g.drawString(frame.font(), line, shift(align, frame.font().width(line)), y, color, shadow);
                    y += frame.font().lineHeight;
                }
            }
            g.pose().popPose();
        };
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
        int sheetH = Json.integer(json, where, "textureHeight", height);
        return (g, frame) -> g.blit(texture, 0, 0, u, v, width, height, sheetW, sheetH);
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
