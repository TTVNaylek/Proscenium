package fr.naylek.proscenium.hud;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Values that HUD elements described in JSON can show or test, written {@code {name}} in a text. The built-in ones have a
 * plain name; a mod adds its own, written {@code {modid:name}}. Declare them on the client while the mod is constructed,
 * so that they exist when the files are read.
 */
public final class HudVariables {
    /** A value: how to read it, and what the editor shows. */
    private record Variable(Function<HudContext, Object> value, Object sample) {}

    private static final Map<String, Variable> ALL = new LinkedHashMap<>();

    private HudVariables() {}

    /**
     * Declares a number.
     *
     * @param id     identifier of the variable, in your namespace
     * @param value  reads the current value, on the client
     * @param sample value shown in the editor
     * @throws IllegalStateException if the identifier is already used
     */
    public static void number(ResourceLocation id, ToDoubleFunction<HudContext> value, double sample) {
        add(id.toString(), value::applyAsDouble, sample);
    }

    /**
     * Declares a text.
     *
     * @param id     identifier of the variable, in your namespace
     * @param value  reads the current value, on the client
     * @param sample value shown in the editor
     * @throws IllegalStateException if the identifier is already used
     */
    public static void text(ResourceLocation id, Function<HudContext, String> value, String sample) {
        Objects.requireNonNull(sample);
        add(id.toString(), value::apply, sample);
    }

    /**
     * Declares an item, for the {@code item} parts. In a text it gives its name; in a condition, its identifier.
     *
     * @param id     identifier of the variable, in your namespace
     * @param value  reads the current stack, on the client; {@link ItemStack#EMPTY} for none
     * @param sample stack shown in the editor
     * @throws IllegalStateException if the identifier is already used
     */
    public static void item(ResourceLocation id, Function<HudContext, ItemStack> value, ItemStack sample) {
        Objects.requireNonNull(sample);
        add(id.toString(), value::apply, sample);
    }

    /**
     * Whether a variable holds an item.
     *
     * @param name plain name of a built-in variable, or {@code modid:name}
     * @return true if it exists and was declared with {@link #item}
     */
    public static synchronized boolean isItem(String name) {
        return ALL.containsKey(name) && ALL.get(name).sample() instanceof ItemStack;
    }

    /**
     * Whether a variable exists.
     *
     * @param name plain name of a built-in variable, or {@code modid:name}
     * @return true if it can be read
     */
    public static synchronized boolean exists(String name) {
        return ALL.containsKey(name);
    }

    /**
     * Current value of a variable.
     *
     * @param name    name of an existing variable
     * @param context what is about to be drawn; in the editor, the sample value is returned
     * @return a {@link Double}, a {@link String} or an {@link ItemStack}
     * @throws IllegalArgumentException if no variable has this name
     */
    public static Object read(String name, HudContext context) {
        Variable variable;
        synchronized (HudVariables.class) {
            variable = ALL.get(name);
        }
        if (variable == null) {
            throw new IllegalArgumentException("Unknown HUD variable: " + name);
        }
        return context.sample() ? variable.sample() : variable.value().apply(context);
    }

    static synchronized void add(String name, Function<HudContext, Object> value, Object sample) {
        if (ALL.putIfAbsent(name, new Variable(value, sample)) != null) {
            throw new IllegalStateException("HUD variable already declared: " + name);
        }
    }

    static {
        BuiltinVariables.declare();
    }
}
