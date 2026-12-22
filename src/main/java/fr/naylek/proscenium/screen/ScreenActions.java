package fr.naylek.proscenium.screen;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * Actions that the buttons of JSON screens can run, and the way to open such a screen from code. Register your actions on
 * the client while the mod is constructed, so that they exist when the files are read; a file then uses them with
 * {@code {"do": "mymod:name", ...}}.
 */
public final class ScreenActions {
    /** An action and the check of its arguments, null when unchecked. */
    record Entry(ActionSpec spec, ScreenAction action) {}

    private static final Map<String, Entry> ALL = new HashMap<>();

    private ScreenActions() {}

    /**
     * Registers an action whose arguments are not checked when the files are read.
     *
     * @param id     identifier of the action, in your namespace
     * @param action what it does
     * @throws IllegalStateException if the identifier is already used
     */
    public static void register(ResourceLocation id, ScreenAction action) {
        add(id.toString(), null, action);
    }

    /**
     * Registers an action.
     *
     * @param id     identifier of the action, in your namespace
     * @param spec   arguments it accepts
     * @param action what it does
     * @throws IllegalStateException if the identifier is already used
     */
    public static void register(ResourceLocation id, ActionSpec spec, ScreenAction action) {
        add(id.toString(), Objects.requireNonNull(spec), action);
    }

    /**
     * Opens a screen; to be called on the client thread. If another JSON screen is open, the {@code back} action returns to
     * it. Screens read the player: nothing opens outside a world.
     *
     * @param screen namespace and file name, for instance {@code mymod:camp} for
     *               {@code assets/mymod/proscenium/screens/camp.json}
     * @return false, with a message in the log, if there is no such screen or no world
     */
    public static boolean open(ResourceLocation screen) {
        return CustomScreen.show(screen);
    }

    /** The action with this name, or null. */
    static synchronized Entry get(String name) {
        return ALL.get(name);
    }

    static synchronized void add(String name, ActionSpec spec, ScreenAction action) {
        if (ALL.putIfAbsent(name, new Entry(spec, Objects.requireNonNull(action))) != null) {
            throw new IllegalStateException("Screen action already registered: " + name);
        }
    }

    static {
        BuiltinActions.declare();
    }
}
